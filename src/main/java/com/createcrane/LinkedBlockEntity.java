package com.createcrane;

import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A block that sends redstone link signals and has a link menu. */
public abstract class LinkedBlockEntity extends BlockEntity {
    public static final double MAX_DISTANCE = 8;

    /** Two frequency items per channel, exactly like a Redstone Link. */
    private final ItemStack[] frequencies = new ItemStack[Channel.COUNT * 2];
    private final Link[] links = new Link[Channel.COUNT];

    /** A Create Redstone Link set up by the Link Remote, stored relative to this block. */
    public record Target(BlockPos offset, int channel) {
    }

    private static final String SOURCE_KEY = "CreateCraneSource";

    private final List<Target> targets = new ArrayList<>();
    /** Channels whose frequencies the remote picked itself. */
    private int autoChannels;

    protected LinkedBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        Arrays.fill(frequencies, ItemStack.EMPTY);
        for (Channel channel : Channel.values())
            links[channel.ordinal()] = new Link(channel);
    }

    /** Whether this block currently sends the channel. */
    public abstract boolean isActive(Channel channel);

    /** Redstone strength of an active channel, 0 to 15. */
    protected abstract int strength(Channel channel);

    protected void updateLinks() {
        for (Link link : links) {
            if (isActive(link.channel))
                link.update(strength(link.channel));
            else
                link.disconnect();
        }
    }

    /** Distance check that also works when the block is on a physics vehicle. */
    public boolean isInReach(Player player) {
        return SableCompanion.INSTANCE.distanceSquaredWithSubLevels(level, player.position(),
                Vec3.atCenterOf(worldPosition)) <= MAX_DISTANCE * MAX_DISTANCE;
    }

    // ---------------------------------------------------------------- link menu

    public int[] activeChannels() {
        return Arrays.stream(Channel.values()).filter(this::isActive).mapToInt(Enum::ordinal).toArray();
    }

    public void openLinkMenu(ServerPlayer player) {
        int[] channels = activeChannels();
        if (channels.length == 0) {
            player.displayClientMessage(Component.translatable("message.createcrane.empty"), true);
            return;
        }
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new LinkMenu(id, inventory, this, channels),
                Component.translatable("menu.createcrane.links")), buffer -> {
            buffer.writeBlockPos(worldPosition);
            buffer.writeVarIntArray(channels);
        });
    }

    public ItemStack getFrequency(int slot) {
        return frequencies[slot];
    }

    public void setFrequency(int slot, ItemStack stack) {
        links[slot / 2].disconnect();
        frequencies[slot] = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        autoChannels &= ~(1 << (slot / 2));
        setChanged();
        if (level != null && !level.isClientSide)
            for (Target target : targets)
                if (target.channel() == slot / 2)
                    tune(worldPosition.offset(target.offset()), slot / 2);
    }

    // ---------------------------------------------------------------- remote linking

    public List<Target> getTargets() {
        return targets;
    }

    /** Sets a Redstone Link up as the receiver for one channel. */
    public boolean link(BlockPos pos, Channel channel) {
        BlockState state = level.getBlockState(pos);
        boolean drive = level.getBlockEntity(pos) instanceof HydraulicBlockEntity;
        if (!drive && (!(state.getBlock() instanceof RedstoneLinkBlock)
                || BlockEntityBehaviour.get(level, pos, LinkBehaviour.TYPE) == null))
            return false;

        LinkedBlockEntity previous = sourceOf(level, pos);
        if (previous != null && (!drive || previous != this))
            previous.cut(pos);

        int id = channel.ordinal();
        if (frequencies[id * 2].isEmpty() && frequencies[id * 2 + 1].isEmpty()) {
            ItemStack[] pair = unusedPair();
            setFrequency(id * 2, pair[0]);
            setFrequency(id * 2 + 1, pair[1]);
            autoChannels |= 1 << id;
        }
        if (level.getBlockEntity(pos) instanceof HydraulicBlockEntity hydraulic)
            hydraulic.attach(this, id);
        else {
            tune(pos, id);
            level.setBlock(pos, level.getBlockState(pos).setValue(RedstoneLinkBlock.RECEIVER, true), Block.UPDATE_ALL);
        }

        BlockEntity receiver = level.getBlockEntity(pos);
        BlockPos back = worldPosition.subtract(pos);
        receiver.getPersistentData().putIntArray(SOURCE_KEY, new int[]{back.getX(), back.getY(), back.getZ()});
        receiver.setChanged();

        targets.add(new Target(pos.subtract(worldPosition), id));
        setChanged();
        sync();
        return true;
    }

    public static boolean isReceiverBlock(BlockState state) {
        return state.getBlock() instanceof RedstoneLinkBlock || state.getBlock() instanceof HydraulicBlock;
    }

    private void tune(BlockPos pos, int channel) {
        if (level.getBlockEntity(pos) instanceof HydraulicBlockEntity hydraulic) {
            hydraulic.retune(this, channel);
            return;
        }
        LinkBehaviour behaviour = BlockEntityBehaviour.get(level, pos, LinkBehaviour.TYPE);
        if (behaviour == null)
            return;
        behaviour.setFrequency(true, frequencies[channel * 2]);
        behaviour.setFrequency(false, frequencies[channel * 2 + 1]);
    }

    /** A pair of dyes that nothing in the world is using yet. */
    private ItemStack[] unusedPair() {
        int start = level.getRandom().nextInt(256);
        ItemStack[] pair = null;
        for (int i = 0; i < 256; i++) {
            int n = (start + i) % 256;
            pair = new ItemStack[]{new ItemStack(DyeItem.byColor(DyeColor.byId(n / 16))),
                    new ItemStack(DyeItem.byColor(DyeColor.byId(n % 16)))};
            if (!Create.REDSTONE_LINK_NETWORK_HANDLER.networksIn(level)
                    .containsKey(Couple.create(Frequency.of(pair[0]), Frequency.of(pair[1]))))
                break;
        }
        return pair;
    }

    /** The dashboard or throttle box a receiver was linked from, if any. */
    public static LinkedBlockEntity sourceOf(Level level, BlockPos receiverPos) {
        BlockEntity receiver = level.getBlockEntity(receiverPos);
        if (receiver == null)
            return null;
        int[] back = receiver.getPersistentData().getIntArray(SOURCE_KEY);
        if (back.length != 3)
            return null;
        return level.getBlockEntity(receiverPos.offset(back[0], back[1], back[2])) instanceof LinkedBlockEntity source
                ? source : null;
    }

    /** Clears a receiver's frequencies and forgets it. */
    public static void blank(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof HydraulicBlockEntity hydraulic) {
            hydraulic.clearLinks();
            hydraulic.getPersistentData().remove(SOURCE_KEY);
            return;
        }
        LinkBehaviour behaviour = BlockEntityBehaviour.get(level, pos, LinkBehaviour.TYPE);
        if (behaviour == null)
            return;
        behaviour.setFrequency(true, ItemStack.EMPTY);
        behaviour.setFrequency(false, ItemStack.EMPTY);
        BlockEntity receiver = level.getBlockEntity(pos);
        receiver.getPersistentData().remove(SOURCE_KEY);
        receiver.setChanged();
    }

    public void cut(BlockPos pos) {
        blank(level, pos);
        forget(pos.subtract(worldPosition));
    }

    public int cutAll() {
        int count = targets.size();
        for (Target target : List.copyOf(targets))
            cut(worldPosition.offset(target.offset()));
        return count;
    }

    private void forget(BlockPos offset) {
        for (Target target : List.copyOf(targets)) {
            if (!target.offset().equals(offset))
                continue;
            targets.remove(target);
            int id = target.channel();
            if ((autoChannels & (1 << id)) != 0 && targets.stream().noneMatch(t -> t.channel() == id)) {
                setFrequency(id * 2, ItemStack.EMPTY);
                setFrequency(id * 2 + 1, ItemStack.EMPTY);
            }
        }
        setChanged();
        sync();
    }

    /** Drops receivers that have been broken. */
    protected void pruneTargets() {
        if (level.getGameTime() % 40 != 0)
            return;
        for (Target target : List.copyOf(targets)) {
            BlockPos pos = worldPosition.offset(target.offset());
            if (level.isLoaded(pos) && !isReceiverBlock(level.getBlockState(pos)))
                forget(target.offset());
        }
    }

    private void disconnectAll() {
        for (Link link : links)
            link.disconnect();
    }

    @Override
    public void setRemoved() {
        disconnectAll();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        disconnectAll();
        super.onChunkUnloaded();
    }

    // ---------------------------------------------------------------- saving and syncing

    protected void sync() {
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (int i = 0; i < frequencies.length; i++)
            if (!frequencies[i].isEmpty())
                tag.put("Frequency" + i, frequencies[i].save(registries));
        ListTag list = new ListTag();
        for (Target target : targets) {
            CompoundTag entry = new CompoundTag();
            entry.putIntArray("At", new int[]{target.offset().getX(), target.offset().getY(), target.offset().getZ()});
            entry.putInt("Channel", target.channel());
            list.add(entry);
        }
        tag.put("Targets", list);
        tag.putInt("AutoChannels", autoChannels);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (int i = 0; i < frequencies.length; i++)
            frequencies[i] = ItemStack.parseOptional(registries, tag.getCompound("Frequency" + i));
        targets.clear();
        for (Tag raw : tag.getList("Targets", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) raw;
            int[] at = entry.getIntArray("At");
            if (at.length == 3)
                targets.add(new Target(new BlockPos(at[0], at[1], at[2]), entry.getInt("Channel")));
        }
        autoChannels = tag.getInt("AutoChannels");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ---------------------------------------------------------------- redstone link

    private class Link implements IRedstoneLinkable {
        private final Channel channel;
        private boolean connected;
        private int strength;

        private Link(Channel channel) {
            this.channel = channel;
        }

        private void update(int newStrength) {
            boolean hasFrequency = !frequencies[channel.ordinal() * 2].isEmpty()
                    || !frequencies[channel.ordinal() * 2 + 1].isEmpty();
            if (!hasFrequency)
                return;
            if (!connected) {
                strength = newStrength;
                connected = true;
                Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, this);
            } else if (strength != newStrength) {
                strength = newStrength;
                Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(level, this);
            }
        }

        private void disconnect() {
            if (!connected || level == null || level.isClientSide)
                return;
            connected = false;
            strength = 0;
            Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, this);
        }

        @Override
        public int getTransmittedStrength() {
            return strength;
        }

        @Override
        public void setReceivedStrength(int power) {
        }

        @Override
        public boolean isListening() {
            return false;
        }

        @Override
        public boolean isAlive() {
            return connected && !isRemoved();
        }

        @Override
        public Couple<Frequency> getNetworkKey() {
            return Couple.create(Frequency.of(frequencies[channel.ordinal() * 2]),
                    Frequency.of(frequencies[channel.ordinal() * 2 + 1]));
        }

        @Override
        public BlockPos getLocation() {
            return worldPosition;
        }
    }
}
