package com.createcrane;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.Create;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.ContraptionCollider;
import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.simibubi.create.foundation.utility.ServerSpeedProvider;
import net.createmod.catnip.data.Couple;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The hydraulic cylinder. It is a linear actuator: the rod runs out and back along the way the block faces,
 * carrying everything glued to the linked anchor. How fast and which way is set by the joystick channels linked
 * to it (extend and retract), and by the Create rotation it is given.
 */
public class HydraulicBlockEntity extends LinearActuatorBlockEntity {
    private static final int DEFAULT_MAX = 8;

    /** Extend signal minus retract signal, -15 to 15. */
    private int net;
    /** Where the anchor sits when the rod is fully in, or null while nothing is linked. */
    @Nullable
    private BlockPos anchorBase;
    /** How many blocks the anchor is out from {@link #anchorBase} while at rest. */
    private int extended;
    private int startExtension;
    private ScrollValueBehaviour maxHeight;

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

    // ---------------------------------------------------------------- settings

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        maxHeight = new ScrollValueBehaviour(Component.translatable("hologram.createcrane.max_height"), this,
                new CenteredSideValueBoxTransform((state, side) -> side.getAxis() != facing(state).getAxis()
                        && side.get3DDataValue() % 2 == 0));
        maxHeight.between(1, 64);
        maxHeight.setValue(DEFAULT_MAX);
        behaviours.add(maxHeight);
    }

    private static Direction facing(BlockState state) {
        return state.getValue(HydraulicBlock.FACING);
    }

    private Direction facing() {
        return facing(getBlockState());
    }

    public int getMaxHeight() {
        return maxHeight == null ? DEFAULT_MAX : maxHeight.getValue();
    }

    public int getExtended() {
        return extended;
    }

    public boolean hasAnchor() {
        return anchorBase != null;
    }

    public Component describeLink(int slot) {
        return linked[slot] < 0 ? Component.translatable("hologram.createcrane.hydraulic_none")
                : Component.translatable("channel.createcrane."
                + Channel.values()[linked[slot]].name().toLowerCase(Locale.ROOT));
    }

    // ---------------------------------------------------------------- anchor

    /** The anchor has to be in a straight line in front of the cylinder, at least one block away. */
    public boolean canLinkAnchor(BlockPos pos) {
        if (running)
            return false;
        BlockPos rel = pos.subtract(worldPosition);
        Direction facing = facing();
        int along = rel.getX() * facing.getStepX() + rel.getY() * facing.getStepY() + rel.getZ() * facing.getStepZ();
        return along >= 1 && rel.equals(BlockPos.ZERO.relative(facing, along));
    }

    public void linkAnchor(BlockPos pos) {
        anchorBase = pos;
        extended = 0;
        setChanged();
        sendData();
    }

    private BlockPos anchorNow() {
        return anchorBase.relative(facing(), extended);
    }

    /** Gap in blocks between the cylinder's front face and the anchor plate. */
    public float visualGap(float partialTicks) {
        if (anchorBase == null)
            return 0;
        Direction facing = facing();
        BlockPos rel = anchorBase.subtract(worldPosition);
        int baseDistance = rel.getX() * facing.getStepX() + rel.getY() * facing.getStepY()
                + rel.getZ() * facing.getStepZ();
        float out = running ? getInterpolatedOffset(partialTicks) : extended;
        return Math.max(0, baseDistance + out - 1);
    }

    // ---------------------------------------------------------------- control

    private int readNet() {
        Direction.Axis axis = facing().getAxis();
        Direction extend = axis == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
        Direction retract = extend.getOpposite();
        return Math.max(received[0], level.getSignal(worldPosition.relative(extend), extend))
                - Math.max(received[1], level.getSignal(worldPosition.relative(retract), retract));
    }

    @Override
    public void tick() {
        if (!level.isClientSide)
            serverControl();
        super.tick();
    }

    private void serverControl() {
        int next = readNet();
        if (next != net) {
            net = next;
            setChanged();
            sendData();
        }
        if (running || anchorBase == null)
            return;
        long time = level.getGameTime();
        if (time % 20 == 0 && level.isLoaded(anchorNow()) && !level.getBlockState(anchorNow()).is(CreateCrane.ANCHOR.get())) {
            anchorBase = null;
            extended = 0;
            sendData();
            return;
        }
        if (!waitingForSpeedChange && !assembleNextTick && net != 0 && getSpeed() != 0 && time % 5 == 0) {
            float result = extended + Math.signum(net) * .5f;
            if (result > 0 && result < getExtensionRange())
                assembleNextTick = true;
        }
    }

    @Override
    public float getMovementSpeed() {
        float speed = Mth.clamp(convertToLinear(Math.abs(getSpeed())), 0, .49f) * (net / 15f);
        if (level.isClientSide)
            speed *= ServerSpeedProvider.get();
        speed += clientOffsetDiff / 2f;
        speed = Mth.clamp(speed, 0 - offset, getExtensionRange() - offset);
        if (sequencedOffsetLimit >= 0)
            speed = (float) Mth.clamp(speed, -sequencedOffsetLimit, sequencedOffsetLimit);
        return speed;
    }

    @Override
    protected int getExtensionRange() {
        return getMaxHeight();
    }

    @Override
    protected int getInitialOffset() {
        return startExtension;
    }

    @Override
    protected Vec3 toMotionVector(float speed) {
        return Vec3.atLowerCornerOf(facing().getNormal()).scale(speed);
    }

    @Override
    protected Vec3 toPosition(float offset) {
        Vec3 position = Vec3.atLowerCornerOf(facing().getNormal()).scale(offset);
        return position.add(Vec3.atLowerCornerOf(movedContraption.getContraption().anchor));
    }

    @Override
    protected ValueBoxTransform getMovementModeSlot() {
        return new CenteredSideValueBoxTransform((state, side) -> side.getAxis() != facing(state).getAxis()
                && side.get3DDataValue() % 2 == 1);
    }

    @Override
    protected void assemble() throws AssemblyException {
        if (anchorBase == null)
            throw new AssemblyException(Component.translatable("message.createcrane.anchor_none"));
        Direction facing = facing();
        if (!level.getBlockState(anchorNow()).is(CreateCrane.ANCHOR.get()))
            throw new AssemblyException(Component.translatable("message.createcrane.anchor_none"));

        HydraulicContraption contraption = new HydraulicContraption(facing, worldPosition, extended);
        if (!contraption.assemble(level, anchorBase))
            return;

        Direction movement = net >= 0 ? facing : facing.getOpposite();
        BlockPos start = contraption.anchor.relative(facing, extended);
        if (ContraptionCollider.isCollidingWithWorld(level, contraption, start.relative(movement), movement))
            return;
        float result = extended + Math.signum(net) * .5f;
        if (result <= 0 || result >= getExtensionRange())
            return;

        running = true;
        startExtension = extended;
        offset = extended;
        sendData();
        clientOffsetDiff = 0;

        contraption.removeBlocksFromWorld(level, BlockPos.ZERO.relative(facing, extended));
        movedContraption = ControlledContraptionEntity.create(getLevel(), this, contraption);
        resetContraptionToOffset();
        forceMove = true;
        level.addFreshEntity(movedContraption);
        AllSoundEvents.CONTRAPTION_ASSEMBLE.playOnServer(level, worldPosition);
    }

    @Override
    public void disassemble() {
        if (!running && movedContraption == null)
            return;
        if (movedContraption != null) {
            offset = getGridOffset(offset);
            resetContraptionToOffset();
            extended = (int) offset;
            movedContraption.disassemble();
            AllSoundEvents.CONTRAPTION_DISASSEMBLE.playOnServer(level, worldPosition);
        }
        running = false;
        movedContraption = null;
        setChanged();
        sendData();
    }

    // ---------------------------------------------------------------- goggles

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean stats = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(Component.literal("    ").append(Component.translatable("hologram.createcrane.hydraulic_height",
                extended, getMaxHeight())).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("    ").append(Component.translatable("hologram.createcrane.hydraulic_ext_link",
                describeLink(0))).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("    ").append(Component.translatable("hologram.createcrane.hydraulic_ret_link",
                describeLink(1))).withStyle(ChatFormatting.GRAY));
        return true;
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Net", net);
        tag.putInt("Extended", extended);
        tag.putInt("StartExtension", startExtension);
        if (anchorBase != null)
            tag.putLong("AnchorBase", anchorBase.asLong());
        for (int i = 0; i < 4; i++)
            tag.put("Freq" + i, frequencies[i].saveOptional(registries));
        tag.putIntArray("Linked", linked);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        net = tag.getInt("Net");
        extended = tag.getInt("Extended");
        startExtension = tag.getInt("StartExtension");
        anchorBase = tag.contains("AnchorBase") ? BlockPos.of(tag.getLong("AnchorBase")) : null;
        for (int i = 0; i < 4; i++)
            frequencies[i] = ItemStack.parseOptional(registries, tag.getCompound("Freq" + i));
        int[] saved = tag.getIntArray("Linked");
        if (saved.length == 2)
            System.arraycopy(saved, 0, linked, 0, 2);
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        Direction facing = facing();
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(1)
                .expandTowards(Vec3.atLowerCornerOf(facing.getNormal()).scale(getMaxHeight() + 70));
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
    public void remove() {
        unregister(0);
        unregister(1);
        super.remove();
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
}
