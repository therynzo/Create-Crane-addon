package com.createcrane;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A telescopic hydraulic cylinder. Create rotation goes in at the back; the joystick channels linked to it
 * decide whether the rod pushes out or pulls in. Whatever is glued to the linked Hydraulic Anchor moves with it.
 */
public class HydraulicBlock extends DirectionalKineticBlock implements IBE<HydraulicBlockEntity> {
    public HydraulicBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING).getOpposite();
    }

    @Override
    public Class<HydraulicBlockEntity> getBlockEntityClass() {
        return HydraulicBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends HydraulicBlockEntity> getBlockEntityType() {
        return CreateCrane.HYDRAULIC_BE.get();
    }

    /** Shift + right-click: everything about this cylinder in one line, and how to change it. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.isShiftKeyDown())
            return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof HydraulicBlockEntity cylinder) {
            player.displayClientMessage(Component.translatable("message.createcrane.hydraulic_info",
                    cylinder.describeLink(0), cylinder.describeLink(1), cylinder.getMaxHeight(),
                    cylinder.getExtended(), Component.translatable(cylinder.hasAnchor()
                            ? "message.createcrane.anchor_yes" : "message.createcrane.anchor_no")), false);
            player.displayClientMessage(Component.translatable("message.createcrane.hydraulic_help"), false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
