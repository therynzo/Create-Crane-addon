package com.createcrane;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

public class DashboardBlock extends Block implements EntityBlock {
    /** The side of the board that faces the driver. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<TopPart> TOP = EnumProperty.create("top", TopPart.class);
    public static final IntegerProperty BUTTONS = IntegerProperty.create("buttons", 0, 4);
    public static final BooleanProperty PEDALS = BooleanProperty.create("pedals");
    /** Joined to another dashboard on the driver's left or right. */
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");

    /** Button centres in pixels, ordered from the driver's left to right. */
    public static final double[] BUTTON_X = {13.5, 9.833, 6.167, 2.5};

    private static final TagKey<Item> WRENCHES =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));

    public DashboardBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TOP, TopPart.NONE)
                .setValue(BUTTONS, 0).setValue(PEDALS, false).setValue(LEFT, false).setValue(RIGHT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TOP, BUTTONS, PEDALS, LEFT, RIGHT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return state.setValue(LEFT, joins(state, level.getBlockState(pos.relative(leftOf(state)))))
                .setValue(RIGHT, joins(state, level.getBlockState(pos.relative(leftOf(state).getOpposite()))));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (direction == leftOf(state))
            return state.setValue(LEFT, joins(state, neighbor));
        if (direction == leftOf(state).getOpposite())
            return state.setValue(RIGHT, joins(state, neighbor));
        return state;
    }

    /** The driver looks opposite to FACING, so their left is FACING turned clockwise. */
    public static Direction leftOf(BlockState state) {
        return state.getValue(FACING).getClockWise();
    }

    private boolean joins(BlockState state, BlockState other) {
        return other.is(this) && other.getValue(FACING) == state.getValue(FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        VoxelShape shape = Shapes.or(part(facing, 0, 9, 3, 16, 13, 16), part(facing, 0, 13, 13, 16, 16, 16),
                part(facing, 0, 0, 14, 16, 9, 16));
        if (!state.getValue(LEFT))
            shape = Shapes.or(shape, part(facing, 14, 0, 4, 16, 9, 14));
        if (!state.getValue(RIGHT))
            shape = Shapes.or(shape, part(facing, 0, 0, 4, 2, 9, 14));
        if (state.getValue(PEDALS))
            shape = Shapes.or(shape, part(facing, 2, 0, 1, 14, 1, 14));
        for (int i = 0; i < state.getValue(BUTTONS); i++)
            shape = Shapes.or(shape, part(facing, BUTTON_X[i] - 1.5, 13, 6, BUTTON_X[i] + 1.5, 15, 11.5));
        if (state.getValue(TOP) == TopPart.THROTTLE)
            shape = Shapes.or(shape, part(facing, 4.5, 13, 5, 11.5, 18, 13));
        return shape;
    }

    /** A box given for a north-facing board, turned to the real facing. */
    private static VoxelShape part(Direction facing, double x0, double y0, double z0, double x1, double y1, double z1) {
        return switch (facing) {
            case SOUTH -> box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case EAST -> box(16 - z1, y0, x0, 16 - z0, y1, x1);
            case WEST -> box(z0, y0, 16 - x1, z1, y1, 16 - x0);
            default -> box(x0, y0, z0, x1, y1, z1);
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        TopPart top = state.getValue(TOP);
        int buttons = state.getValue(BUTTONS);
        boolean topFree = top == TopPart.NONE && buttons == 0;

        if (stack.is(CreateCrane.STEERING_WHEEL.get()) && topFree)
            return mount(stack, state.setValue(TOP, TopPart.WHEEL), level, pos, player);
        if (stack.is(CreateCrane.THROTTLE.get()) && topFree)
            return mount(stack, state.setValue(TOP, TopPart.THROTTLE), level, pos, player);
        ButtonStyle style = ButtonStyle.of(stack.getItem());
        if (style != null && top == TopPart.NONE && buttons < 4
                && level.getBlockEntity(pos) instanceof DashboardBlockEntity dashboard) {
            if (!level.isClientSide)
                dashboard.setButtonStyle(buttons, style);
            return mount(stack, state.setValue(BUTTONS, buttons + 1), level, pos, player);
        }
        if (stack.is(CreateCrane.PEDALS.get()) && !state.getValue(PEDALS))
            return mount(stack, state.setValue(PEDALS, true), level, pos, player);

        // Wrench takes off one part at a time: buttons, then the top part, then the pedals.
        if (stack.is(WRENCHES) && (!topFree || state.getValue(PEDALS))) {
            if (!level.isClientSide) {
                BlockState next;
                Item returned;
                if (buttons > 0) {
                    next = state.setValue(BUTTONS, buttons - 1);
                    returned = CreateCrane.BUTTON.get();
                    if (level.getBlockEntity(pos) instanceof DashboardBlockEntity dashboard) {
                        returned = dashboard.getButtonStyle(buttons - 1).item();
                        dashboard.clearButton(buttons - 1);
                    }
                } else if (top != TopPart.NONE) {
                    next = state.setValue(TOP, TopPart.NONE);
                    returned = top == TopPart.WHEEL ? CreateCrane.STEERING_WHEEL.get() : CreateCrane.THROTTLE.get();
                } else {
                    next = state.setValue(PEDALS, false);
                    returned = CreateCrane.PEDALS.get();
                }
                level.setBlock(pos, next, Block.UPDATE_ALL);
                player.getInventory().placeItemBackInInventory(new ItemStack(returned));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private ItemInteractionResult mount(ItemStack stack, BlockState newState, Level level, BlockPos pos, Player player) {
        if (!level.isClientSide) {
            level.setBlock(pos, newState, Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.3f, 1.6f);
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide)
            return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer)
                || !(level.getBlockEntity(pos) instanceof DashboardBlockEntity dashboard))
            return InteractionResult.PASS;

        if (player.isShiftKeyDown()) {
            dashboard.openLinkMenu(serverPlayer);
            return InteractionResult.CONSUME;
        }

        // Where on the board the click landed, in pixels, as if the board faced north.
        double x = (hit.getLocation().x - pos.getX()) * 16;
        double y = (hit.getLocation().y - pos.getY()) * 16;
        double z = (hit.getLocation().z - pos.getZ()) * 16;
        Direction facing = state.getValue(FACING);
        double localX = switch (facing) { case SOUTH -> 16 - x; case EAST -> z; case WEST -> 16 - z; default -> x; };
        double localZ = switch (facing) { case SOUTH -> 16 - z; case EAST -> 16 - x; case WEST -> x; default -> z; };

        if (y >= 12.9 && localZ >= 5.5 && localZ <= 12)
            for (int i = 0; i < state.getValue(BUTTONS); i++)
                if (Math.abs(localX - BUTTON_X[i]) <= 1.7) {
                    dashboard.toggleButton(i);
                    return InteractionResult.CONSUME;
                }
        if (state.getValue(TOP) == TopPart.THROTTLE && y >= 12.9 && localZ >= 5 && localZ <= 13
                && localX >= 4.5 && localX <= 11.5) {
            // Far half pushes the lever up, near half pulls it down.
            dashboard.moveThrottle(localZ > 9 ? 3 : -3);
            return InteractionResult.CONSUME;
        }
        dashboard.startDriving(serverPlayer);
        return InteractionResult.CONSUME;
    }

    /** The loot table covers the other parts; buttons drop here because their style lives in the block entity. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof DashboardBlockEntity dashboard)
            for (int i = 0; i < state.getValue(BUTTONS); i++)
                drops.add(new ItemStack(dashboard.getButtonStyle(i).item()));
        return drops;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DashboardBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != CreateCrane.DASHBOARD_BE.get())
            return null;
        BlockEntityTicker<DashboardBlockEntity> ticker = level.isClientSide
                ? (l, p, s, be) -> be.clientTick()
                : (l, p, s, be) -> be.serverTick();
        return (BlockEntityTicker<T>) ticker;
    }
}
