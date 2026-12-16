package com.createcrane.client;

import com.createcrane.CreateCrane;
import com.createcrane.HydraulicBlock;
import com.createcrane.HydraulicBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the round parts of the cylinder: the barrel, a wide outer tube and a thinner rod that slides out of it.
 * The tube takes the first half of the stroke and the rod the rest, like a real telescopic ram.
 */
public class HydraulicRenderer implements BlockEntityRenderer<HydraulicBlockEntity> {
    private static final ResourceLocation PAINT = tex("hyd_paint"), PLATE = tex("hyd_plate"), ROD = tex("hyd_rod");
    private static final int SIDES = 20;

    public HydraulicRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(CreateCrane.ID, "block/" + name);
    }

    private static TextureAtlasSprite sprite(ResourceLocation location) {
        return Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(location);
    }

    @Override
    public void render(HydraulicBlockEntity cylinder, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        Direction facing = cylinder.getBlockState().getValue(HydraulicBlock.FACING);
        float gap = cylinder.visualGap(partialTick);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        TextureAtlasSprite paint = sprite(PAINT), plate = sprite(PLATE), rod = sprite(ROD);

        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(facing.getRotation());
        // Local +Y points the way the rod comes out; y = 0.5 is the block's front face.
        prism(vc, pose, paint, 0.40f, -0.25f, 0.42f, light, overlay);
        prism(vc, pose, plate, 0.45f, 0.30f, 0.50f, light, overlay);
        cap(vc, pose, plate, 0.45f, 0.50f, light, overlay);
        float tube = gap * 0.5f;
        if (gap > 0.001f) {
            prism(vc, pose, plate, 0.34f, 0.5f, 0.5f + tube, light, overlay);
            prism(vc, pose, paint, 0.30f, 0.5f, 0.5f + tube, light, overlay);
            prism(vc, pose, plate, 0.35f, 0.5f + tube - 0.12f, 0.5f + tube, light, overlay);
            cap(vc, pose, plate, 0.35f, 0.5f + tube, light, overlay);
            prism(vc, pose, rod, 0.17f, 0.5f + tube - 0.4f, 0.5f + gap, light, overlay);
            cap(vc, pose, rod, 0.17f, 0.5f + gap, light, overlay);
        } else {
            prism(vc, pose, rod, 0.17f, 0.5f, 0.52f, light, overlay);
        }
        pose.popPose();
    }

    /** A round tube along local +Y from y0 to y1, split into block-sized pieces so the texture tiles. */
    private static void prism(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float r, float y0, float y1,
                              int light, int overlay) {
        PoseStack.Pose p = pose.last();
        float du = s.getU1() - s.getU0(), dv = s.getV1() - s.getV0();
        for (float a = y0; a < y1 - 1e-4f; a += 1f) {
            float b = Math.min(y1, a + 1f);
            float vTop = s.getV0() + dv * (1 - (b - a)), vBottom = s.getV1();
            for (int i = 0; i < SIDES; i++) {
                double a0 = Math.PI * 2 * i / SIDES, a1 = Math.PI * 2 * (i + 1) / SIDES, mid = (a0 + a1) / 2;
                float x0 = (float) (r * Math.cos(a0)), z0 = (float) (r * Math.sin(a0));
                float x1 = (float) (r * Math.cos(a1)), z1 = (float) (r * Math.sin(a1));
                float nx = (float) Math.cos(mid), nz = (float) Math.sin(mid);
                float u0 = s.getU0() + du * ((i % 4) / 4f), u1 = s.getU0() + du * ((i % 4 + 1) / 4f);
                vertex(vc, p, x0, a, z0, u0, vBottom, light, overlay, nx, 0, nz);
                vertex(vc, p, x1, a, z1, u1, vBottom, light, overlay, nx, 0, nz);
                vertex(vc, p, x1, b, z1, u1, vTop, light, overlay, nx, 0, nz);
                vertex(vc, p, x0, b, z0, u0, vTop, light, overlay, nx, 0, nz);
            }
        }
    }

    /** A flat disc facing along +Y at height y. */
    private static void cap(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float r, float y, int light,
                            int overlay) {
        PoseStack.Pose p = pose.last();
        float uc = (s.getU0() + s.getU1()) / 2, vc0 = (s.getV0() + s.getV1()) / 2;
        for (int i = 0; i < SIDES; i++) {
            double a0 = Math.PI * 2 * i / SIDES, a1 = Math.PI * 2 * (i + 1) / SIDES;
            float x0 = (float) (r * Math.cos(a0)), z0 = (float) (r * Math.sin(a0));
            float x1 = (float) (r * Math.cos(a1)), z1 = (float) (r * Math.sin(a1));
            vertex(vc, p, 0, y, 0, uc, vc0, light, overlay, 0, 1, 0);
            vertex(vc, p, x0, y, z0, uc, vc0, light, overlay, 0, 1, 0);
            vertex(vc, p, x1, y, z1, uc, vc0, light, overlay, 0, 1, 0);
            vertex(vc, p, x1, y, z1, uc, vc0, light, overlay, 0, 1, 0);
        }
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float v,
                               int light, int overlay, float nx, float ny, float nz) {
        vc.addVertex(p, x, y, z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(overlay).setLight(light)
                .setNormal(p, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(HydraulicBlockEntity cylinder) {
        return cylinder.getRenderBoundingBox();
    }
}
