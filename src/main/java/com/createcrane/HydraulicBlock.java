package com.createcrane;

import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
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
}
