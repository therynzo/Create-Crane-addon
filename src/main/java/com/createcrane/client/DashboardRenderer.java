package com.createcrane.client;

import com.createcrane.DashboardBlock;
import com.createcrane.DashboardBlockEntity;
import com.createcrane.TopPart;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.Locale;

public class DashboardRenderer implements BlockEntityRenderer<DashboardBlockEntity> {
    private final BlockEntityRendererProvider.Context context;

    public DashboardRenderer(BlockEntityRendererProvider.Context context) {
        this.context = context;
    }

    @Override
    public void render(DashboardBlockEntity dashboard, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        // Guide scenes draw dashboards too: no outlines or readouts there.
        boolean real = dashboard.getLevel() == Minecraft.getInstance().level;
        if (real)
            LinkOverlay.render(dashboard, pose, buffers, context.getFont());
        BlockState state = dashboard.getBlockState();
        float facing = 180 - state.getValue(DashboardBlock.FACING).toYRot();
        TopPart top = state.getValue(DashboardBlock.TOP);

        // From here on, coordinates match the north-facing block models.
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(facing));
        pose.translate(-0.5, 0, -0.5);

        if (top == TopPart.WHEEL) {
            pose.pushPose();
            pose.translate(0.5, 17.5 / 16, 5.0 / 16);
            pose.mulPose(Axis.XP.rotationDegrees(40));
            pose.mulPose(Axis.ZP.rotationDegrees(dashboard.getRenderSteer(partialTick) * 6));
            pose.scale(0.75f, 0.75f, 0.75f);
            pose.translate(-0.5, -0.5, -0.5);
            draw(CraneClient.WHEEL_MODEL, state, pose, buffers, light, overlay);
            pose.popPose();
        } else if (top == TopPart.THROTTLE) {
            pose.pushPose();
            pose.translate(0.5, 14.0 / 16, 9.0 / 16);
            pose.mulPose(Axis.XP.rotationDegrees(-35 + dashboard.getRenderThrottle(partialTick) * 70 / 15));
            pose.translate(-0.5, -14.0 / 16, -9.0 / 16);
            draw(CraneClient.LEVER_MODEL, state, pose, buffers, light, overlay);
            pose.popPose();
        }

        for (int i = 0; i < state.getValue(DashboardBlock.BUTTONS); i++) {
            boolean on = dashboard.isButtonOn(i);
            pose.pushPose();
            pose.translate((DashboardBlock.BUTTON_X[i] - 8) / 16, 0, 0);
            int style = dashboard.getButtonStyle(i).ordinal();
            draw(CraneClient.BUTTON_MODELS[style][i][on ? 1 : 0], state, pose, buffers,
                    on ? LightTexture.FULL_BRIGHT : light, overlay);
            draw(on ? CraneClient.LED_ON : CraneClient.LED_OFF, state, pose, buffers,
                    on ? LightTexture.FULL_BRIGHT : light, overlay);
            pose.popPose();
        }
        if (real)
            PlaceHighlight.part(dashboard.getBlockPos(), state, pose, buffers);
        pose.popPose();

        Minecraft mc = Minecraft.getInstance();
        boolean hovered = mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && hit.getBlockPos().equals(dashboard.getBlockPos());
        if (real && (hovered || DriveController.isDriving(dashboard.getBlockPos())))
            renderHologram(dashboard, pose, buffers);
    }

    private void draw(ModelResourceLocation location, BlockState state, PoseStack pose, MultiBufferSource buffers,
                      int light, int overlay) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(location);
        context.getBlockRenderDispatcher().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(RenderType.cutout()), state, model, 1, 1, 1, light, overlay,
                ModelData.EMPTY, RenderType.cutout());
    }

    /** The wheel, lever and hologram reach outside the block. */
    @Override
    public AABB getRenderBoundingBox(DashboardBlockEntity dashboard) {
        return new AABB(dashboard.getBlockPos()).inflate(48); // link outlines can reach far
    }

    private void renderHologram(DashboardBlockEntity dashboard, PoseStack pose, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        double speed = dashboard.getSpeed();
        Component top = Component.translatable("hologram.createcrane.speed",
                String.format(Locale.ROOT, "%.1f", speed * 3.6));
        Component bottom = Component.literal(String.format(Locale.ROOT, "%.1f blocks/s", speed));

        pose.pushPose();
        pose.translate(0.5, 1.85, 0.5);
        // On a tilted or turning vehicle, undo its rotation so the text still faces the camera.
        if (SableCompanion.INSTANCE.getContaining(dashboard) instanceof ClientSubLevelAccess vehicle)
            pose.mulPose(new Quaternionf(vehicle.renderPose().orientation()).conjugate());
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(0.018f, -0.018f, 0.018f);

        Component lever = null;
        for (DashboardBlockEntity section : dashboard.row())
            if (section.getBlockState().getValue(DashboardBlock.TOP) == TopPart.THROTTLE) {
                lever = Component.translatable("hologram.createcrane.throttle", section.getThrottle());
                break;
            }

        Font font = context.getFont();
        Matrix4f matrix = pose.last().pose();
        int background = 0x90000000;
        font.drawInBatch(top, -font.width(top) / 2f, -10, 0xFFFFC845, false, matrix, buffers,
                Font.DisplayMode.NORMAL, background, LightTexture.FULL_BRIGHT);
        font.drawInBatch(bottom, -font.width(bottom) / 2f, 0, 0xFFFFFFFF, false, matrix, buffers,
                Font.DisplayMode.NORMAL, background, LightTexture.FULL_BRIGHT);
        if (lever != null)
            font.drawInBatch(lever, -font.width(lever) / 2f, 10, 0xFFFF6A5A, false, matrix, buffers,
                    Font.DisplayMode.NORMAL, background, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
}
