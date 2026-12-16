package com.createcrane;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The linking item. Right-click a Hydraulic Cylinder with it, then place it on the part you want to move:
 * it lines itself up with the cylinder and the rod reaches out to it.
 */
public class HydraulicAnchorItem extends BlockItem {
    public HydraulicAnchorItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof HydraulicBlockEntity))
            return InteractionResult.PASS;
        if (!level.isClientSide) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong("Cylinder", pos.asLong()));
            if (context.getPlayer() != null)
                context.getPlayer().displayClientMessage(Component.translatable("message.createcrane.anchor_bound"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Level level = context.getLevel();
        CompoundTag tag = context.getItemInHand().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!tag.contains("Cylinder")) {
            if (!level.isClientSide && context.getPlayer() != null)
                context.getPlayer().displayClientMessage(Component.translatable("message.createcrane.anchor_unbound"), true);
            return InteractionResult.FAIL;
        }
        BlockPos cylinderPos = BlockPos.of(tag.getLong("Cylinder"));
        BlockPos target = context.getClickedPos();
        if (!(level.getBlockEntity(cylinderPos) instanceof HydraulicBlockEntity cylinder)
                || !cylinder.canLinkAnchor(target)) {
            if (!level.isClientSide && context.getPlayer() != null)
                context.getPlayer().displayClientMessage(Component.translatable("message.createcrane.anchor_misaligned"), true);
            return InteractionResult.FAIL;
        }
        InteractionResult result = super.place(context);
        if (result.consumesAction() && !level.isClientSide) {
            Direction facing = cylinder.getBlockState().getValue(HydraulicBlock.FACING);
            BlockState placed = level.getBlockState(target);
            if (placed.getBlock() instanceof HydraulicAnchorBlock)
                level.setBlock(target, placed.setValue(HydraulicAnchorBlock.FACING, facing), Block.UPDATE_ALL);
            cylinder.linkAnchor(target);
            if (context.getPlayer() != null)
                context.getPlayer().displayClientMessage(Component.translatable("message.createcrane.anchor_linked"), true);
        }
        return result;
    }
}
