package com.createcrane;

import com.simibubi.create.Create;
import com.simibubi.create.content.kinetics.transmission.SplitShaftBlockEntity;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import net.createmod.catnip.data.Couple;
import net.minecraft.world.item.ItemStack;
import java.util.Arrays;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class HydraulicBlockEntity extends SplitShaftBlockEntity {
    /** Extend signal minus retract signal, -15 to 15. */
    private int net;
    private boolean reattach;

    /** Slot 0 extends, slot 1 retracts. Each holds a Redstone Link frequency pair. */
    private final ItemStack[] frequencies = new ItemStack[4];
    /** The desk channel each slot listens to, or -1. */
    private final int[] linked = {-1, -1};
    private final int[] received = new int[2];
    private final Receiver[] receivers = {new Receiver(0), new Receiver(1)};

    public HydraulicBlockEntity(BlockPos pos, BlockState state) {
        super(CreateCrane.HYDRAULIC_BE.get(), pos, state);
        Arrays.fill(frequencies, ItemStack.EMPTY);
    }

    // ---------------------------------------------------------------- remote linking

    /** Called by a desk's link: the first channel linked extends, the second retracts. */
    public void attach(LinkedBlockEntity source, int channel) {
        int slot = linked[0] == channel ? 0 : linked[1] == channel ? 1 : linked[0] == -1 ? 0 : 1;
        linked[slot] = channel;
        retune(source, channel);
    }

    /** Copies the desk's current frequencies for a channel into every slot that listens to it. */
    public void retune(LinkedBlockEntity source, int channel) {
        for (int slot = 0; slot < 2; slot++) {
            if (linked[slot] != channel)
                continue;
            unregister(slot);
            frequencies[slot * 2] = source.getFrequency(channel * 2).copy();
            frequencies[slot * 2 + 1] = source.getFrequency(channel * 2 + 1).copy();
            register(slot);
        }
        setChanged();
        sendData();
    }

    public void clearLinks() {
        for (int slot = 0; slot < 2; slot++) {
            unregister(slot);
            linked[slot] = -1;
            received[slot] = 0;
            frequencies[slot * 2] = ItemStack.EMPTY;
            frequencies[slot * 2 + 1] = ItemStack.EMPTY;
        }
        setChanged();
        sendData();
    }

    public int linkedChannel(int slot) {
        return linked[slot];
    }

    private void register(int slot) {
        if (level == null || level.isClientSide || receivers[slot].registered || linked[slot] < 0
                || (frequencies[slot * 2].isEmpty() && frequencies[slot * 2 + 1].isEmpty()))
            return;
        receivers[slot].registered = true;
        Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, receivers[slot]);
    }

    private void unregister(int slot) {
        if (!receivers[slot].registered || level == null || level.isClientSide)
            return;
        receivers[slot].registered = false;
        Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, receivers[slot]);
    }

    @Override
    public void initialize() {
        super.initialize();
        register(0);
        register(1);
    }

    @Override
    public void setRemoved() {
        unregister(0);
        unregister(1);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        unregister(0);
        unregister(1);
        super.onChunkUnloaded();
    }

    private class Receiver implements IRedstoneLinkable {
        private final int slot;
        private boolean registered;

        private Receiver(int slot) {
            this.slot = slot;
        }

        @Override
        public int getTransmittedStrength() {
            return 0;
        }

        @Override
        public void setReceivedStrength(int power) {
            received[slot] = power;
        }

        @Override
        public boolean isListening() {
            return true;
        }

        @Override
        public boolean isAlive() {
            return registered && !isRemoved();
        }

        @Override
        public Couple<Frequency> getNetworkKey() {
            return Couple.create(Frequency.of(frequencies[slot * 2]), Frequency.of(frequencies[slot * 2 + 1]));
        }

        @Override
        public BlockPos getLocation() {
            return worldPosition;
        }
    }

    public int getNet() {
        return net;
    }

    /** Output speed divided by input speed. */
    public float ratio() {
        float ratio = net / 15f;
        float input = Math.abs(getTheoreticalSpeed());
        if (input == 0)
            return ratio;
        float limit = AllConfigs.server().kinetics.maxRotationSpeed.get() / input;
        return Math.copySign(Math.min(Math.abs(ratio), limit), ratio);
    }

    private int readNet() {
        Direction.Axis axis = getBlockState().getValue(HydraulicBlock.AXIS);
        Direction extend = axis == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
        Direction retract = extend.getOpposite();
        return Math.max(received[0], level.getSignal(worldPosition.relative(extend), extend))
                - Math.max(received[1], level.getSignal(worldPosition.relative(retract), retract));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean stats = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(Component.literal("    ").append(Component.translatable("block.createcrane.hydraulic_drive")));
        tooltip.add(Component.literal("    ").append(Component.translatable(
                net == 0 ? "hologram.createcrane.hydraulic_locked"
                        : net > 0 ? "hologram.createcrane.hydraulic_extend" : "hologram.createcrane.hydraulic_retract",
                Math.abs(net) * 100 / 15)).withStyle(net == 0 ? ChatFormatting.RED : ChatFormatting.GOLD));
        for (int slot = 0; slot < 2; slot++)
            tooltip.add(Component.literal("    ").append(Component.translatable(
                    slot == 0 ? "hologram.createcrane.hydraulic_ext_link" : "hologram.createcrane.hydraulic_ret_link",
                    linked[slot] < 0 ? Component.translatable("hologram.createcrane.hydraulic_none")
                            : Component.translatable("channel.createcrane."
                                    + Channel.values()[linked[slot]].name().toLowerCase(java.util.Locale.ROOT))))
                    .withStyle(ChatFormatting.GRAY));
        return true;
    }

    @Override
    public float getRotationSpeedModifier(Direction face) {
        return hasSource() && face != getSourceFacing() ? ratio() : 1f;
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;
        if (reattach) {
            reattach = false;
            attachKinetics();
        }
        int next = readNet();
        if (next == net)
            return;
        // Take the shaft apart, change the ratio, and join it again on the next tick.
        detachKinetics();
        removeSource();
        net = next;
        reattach = true;
        setChanged();
        sendData();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Net", net);
        for (int i = 0; i < 4; i++)
            tag.put("Freq" + i, frequencies[i].saveOptional(registries));
        tag.putIntArray("Linked", linked);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        net = tag.getInt("Net");
        for (int i = 0; i < 4; i++)
            frequencies[i] = ItemStack.parseOptional(registries, tag.getCompound("Freq" + i));
        int[] saved = tag.getIntArray("Linked");
        if (saved.length == 2)
            System.arraycopy(saved, 0, linked, 0, 2);
    }
}
