package com.createcrane.client;

import com.createcrane.ButtonStyle;
import com.createcrane.CreateCrane;
import com.createcrane.DashboardBlock;
import com.createcrane.TopPart;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;

/** A blue box showing where the thing in your hand will go. It turns red when the spot is taken. */
@EventBusSubscriber(modid = CreateCrane.ID, value = Dist.CLIENT)
public final class PlaceHighlight {
    /**
     * Parts: called by the dashboard renderer, with coordinates matching the north-facing models.
     */
    static void part(BlockPos pos, BlockState state, PoseStack pose, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos))
            return;
        for (InteractionHand hand : InteractionHand.values())
            if (slot(mc.player.getItemInHand(hand), state, pose, buffers))
                return;
    }

    private static boolean slot(ItemStack stack, BlockState state, PoseStack pose, MultiBufferSource buffers) {
        TopPart top = state.getValue(DashboardBlock.TOP);
        int buttons = state.getValue(DashboardBlock.BUTTONS);
        boolean topFree = top == TopPart.NONE && buttons == 0;

        if (stack.is(CreateCrane.STEERING_WHEEL.get()))
            draw(pose, buffers, pixels(2.5, 13, 2, 13.5, 22, 9), topFree);
        else if (stack.is(CreateCrane.THROTTLE.get()))
            draw(pose, buffers, pixels(4.5, 13, 5, 11.5, 18, 13), topFree);
        else if (stack.is(CreateCrane.PEDALS.get()))
            draw(pose, buffers, pixels(2, 0, 1, 14, 4, 13), !state.getValue(DashboardBlock.PEDALS));
        else if (ButtonStyle.of(stack.getItem()) != null) {
            if (buttons < 4) {
                double x = DashboardBlock.BUTTON_X[buttons];
                draw(pose, buffers, pixels(x - 1.5, 13, 6, x + 1.5, 15.5, 11.5), top == TopPart.NONE);
            } else {
                draw(pose, buffers, pixels(1, 13, 6, 15, 15.5, 11.5), false);
            }
        } else
            return false;
        return true;
    }

    private static AABB pixels(double x0, double y0, double z0, double x1, double y1, double z1) {
        return new AABB(x0 / 16, y0 / 16, z0 / 16, x1 / 16, y1 / 16, z1 / 16);
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, AABB box, boolean free) {
        float r = free ? 0.15f : 0.95f, g = free ? 0.55f : 0.2f, b = free ? 1f : 0.15f;
        // A slow pulse so the box is easy to spot.
        float alpha = 0.28f + 0.12f * (float) Math.sin(System.currentTimeMillis() / 220.0);
        DebugRenderer.renderFilledBox(pose, buffers, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ,
                r, g, b, alpha);
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), box, r, g, b, 1f);
    }

    /** Blocks: the dashboard, Throttle Box and Gear Box show where they are about to be placed. */
    @SubscribeEvent
    public static void blocks(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS)
            return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return;
        ItemStack stack = player.getMainHandItem();
        InteractionHand hand = InteractionHand.MAIN_HAND;
        if (!ours(stack)) {
            stack = player.getOffhandItem();
            hand = InteractionHand.OFF_HAND;
        }
        if (!ours(stack))
            return;
        // Clicking a board or Throttle Box without sneaking uses it instead of placing.
        BlockState clicked = mc.level.getBlockState(hit.getBlockPos());
        if (!player.isShiftKeyDown()
                && clicked.is(CreateCrane.DASHBOARD.get()))
            return;

        BlockPlaceContext context = new BlockPlaceContext(player, hand, stack, hit);
        if (!context.canPlace())
            return;
        BlockPos pos = context.getClickedPos();
        BlockState state = ((BlockItem) stack.getItem()).getBlock().getStateForPlacement(context);
        if (state == null)
            return;
        VoxelShape shape = state.getShape(mc.level, pos, CollisionContext.of(player));
        if (shape.isEmpty())
            return;
        boolean free = state.canSurvive(mc.level, pos)
                && mc.level.isUnobstructed(state, pos, CollisionContext.of(player));

        PoseStack pose = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        pose.pushPose();
        if (SableCompanion.INSTANCE.getContaining(mc.level, pos) instanceof ClientSubLevelAccess vehicle) {
            // The block is on a physics vehicle: follow the vehicle's position and tilt.
            var at = vehicle.renderPose().position();
            var pivot = vehicle.renderPose().rotationPoint();
            pose.translate(at.x() - camera.x, at.y() - camera.y, at.z() - camera.z);
            pose.mulPose(new Quaternionf(vehicle.renderPose().orientation()));
            pose.translate(pos.getX() - pivot.x(), pos.getY() - pivot.y(), pos.getZ() - pivot.z());
        } else {
            pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        }
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        draw(pose, buffers, shape.bounds(), free);
        buffers.endBatch(RenderType.debugFilledBox());
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    private static boolean ours(ItemStack stack) {
        return stack.is(CreateCrane.DASHBOARD_ITEM.get()) || stack.is(CreateCrane.HYDRAULIC_ITEM.get());
    }
}
