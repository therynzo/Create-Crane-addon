package com.createcrane.client;

import com.createcrane.HydraulicBlock;
import com.createcrane.HydraulicBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Spinning pump gears on both ends of the Hydraulic Drive. */
public class HydraulicRenderer implements BlockEntityRenderer<HydraulicBlockEntity> {
    private final BlockEntityRendererProvider.Context context;

    public HydraulicRenderer(BlockEntityRendererProvider.Context context) {
        this.context = context;
    }

    @Override
    public void render(HydraulicBlockEntity box, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        BlockState state = box.getBlockState();
        Direction.Axis axis = state.getValue(HydraulicBlock.AXIS);
        Direction low = axis == Direction.Axis.X ? Direction.EAST
                : axis == Direction.Axis.Y ? Direction.DOWN : Direction.NORTH;
        float time = AnimationTickHolder.getRenderTime(box.getLevel());
        float speed = box.getSpeed();
        boolean lowIsInput = box.hasSource() && box.getSourceFacing() == low;
        float sign = axis == Direction.Axis.X ? -1 : 1;
        float input = sign * speed, output = sign * speed * box.ratio();

        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        if (axis == Direction.Axis.X)
            pose.mulPose(Axis.YP.rotationDegrees(-90));
        else if (axis == Direction.Axis.Y)
            pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.translate(-0.5, -0.5, -0.5);
        spin(CraneClient.GEAR_LOW, state, pose, buffers, light, overlay, time, lowIsInput ? input : output);
        spin(CraneClient.GEAR_HIGH, state, pose, buffers, light, overlay, time, lowIsInput ? output : input);
        pose.popPose();
    }
    private void spin(ModelResourceLocation model, BlockState state, PoseStack pose, MultiBufferSource buffers,
                      int light, int overlay, float time, float speed) {
        pose.pushPose();
        pose.translate(0.5, 0.5, 0);
        pose.mulPose(Axis.ZP.rotationDegrees((time * speed * 0.3f) % 360));
        pose.translate(-0.5, -0.5, 0);
        draw(model, state, pose, buffers, light, overlay);
        pose.popPose();
    }

    private void draw(ModelResourceLocation location, BlockState state, PoseStack pose, MultiBufferSource buffers,
                      int light, int overlay) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(location);
        context.getBlockRenderDispatcher().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(RenderType.cutout()), state, model, 1, 1, 1, light, overlay,
                ModelData.EMPTY, RenderType.cutout());
    }
}
