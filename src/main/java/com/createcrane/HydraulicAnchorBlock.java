package com.createcrane;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The plate on the end of a hydraulic rod. It faces the same way as its cylinder. */
public class HydraulicAnchorBlock extends DirectionalBlock {
    public static final MapCodec<HydraulicAnchorBlock> CODEC = simpleCodec(HydraulicAnchorBlock::new);

    public HydraulicAnchorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
    }

    @Override
    protected MapCodec<? extends DirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // A thick plate on the side that faces the cylinder.
        Direction back = state.getValue(FACING).getOpposite();
        double thick = 10 / 16.0;
        double min = 1 / 16.0, max = 15 / 16.0;
        double[] lo = {min, min, min}, hi = {max, max, max};
        int axis = back.getAxis().ordinal();
        if (back.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
            lo[axis] = 1 - thick;
            hi[axis] = 1;
        } else {
            lo[axis] = 0;
            hi[axis] = thick;
        }
        return Shapes.box(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]);
    }
}
