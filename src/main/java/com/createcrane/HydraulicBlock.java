package com.createcrane;

import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Hydraulic Drive: a shaft goes in one end and comes out the other. Redstone on the top face
 * extends (turns the output forward), redstone on the bottom face retracts (turns it backward).
 * The stronger the signal, the faster it moves. No signal locks the output.
 */
public class HydraulicBlock extends RotatedPillarKineticBlock implements IBE<HydraulicBlockEntity> {
    public HydraulicBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == state.getValue(AXIS);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(AXIS);
    }

    @Override
    public Class<HydraulicBlockEntity> getBlockEntityClass() {
        return HydraulicBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends HydraulicBlockEntity> getBlockEntityType() {
        return CreateCrane.HYDRAULIC_BE.get();
    }

    /** Shift + right-click shows what this drive is linked to. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.isShiftKeyDown())
            return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof HydraulicBlockEntity drive) {
            Component ext = describe(drive.linkedChannel(0));
            Component ret = describe(drive.linkedChannel(1));
            player.displayClientMessage(Component.translatable("message.createcrane.hydraulic_links", ext, ret), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static Component describe(int channel) {
        return channel < 0 ? Component.translatable("hologram.createcrane.hydraulic_none")
                : Component.translatable("channel.createcrane."
                + Channel.values()[channel].name().toLowerCase(java.util.Locale.ROOT));
    }
}
