package com.createcrane;

import com.simibubi.create.content.kinetics.transmission.SplitShaftBlockEntity;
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

    public HydraulicBlockEntity(BlockPos pos, BlockState state) {
        super(CreateCrane.HYDRAULIC_BE.get(), pos, state);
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
        return level.getSignal(worldPosition.relative(extend), extend)
                - level.getSignal(worldPosition.relative(retract), retract);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean stats = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(Component.literal("    ").append(Component.translatable("block.createcrane.hydraulic_drive")));
        tooltip.add(Component.literal("    ").append(Component.translatable(
                net == 0 ? "hologram.createcrane.hydraulic_locked"
                        : net > 0 ? "hologram.createcrane.hydraulic_extend" : "hologram.createcrane.hydraulic_retract",
                Math.abs(net) * 100 / 15)).withStyle(net == 0 ? ChatFormatting.RED : ChatFormatting.GOLD));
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
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        net = tag.getInt("Net");
    }
}
