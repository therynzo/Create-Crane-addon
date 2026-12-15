package com.createcrane.client;

import com.createcrane.Channel;
import com.createcrane.CreateCrane;
import com.createcrane.LinkRemoteItem;
import com.createcrane.LinkedBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

/** Glowing outlines, wires and name tags, shown only while the remote or cutter is in hand. */
public final class LinkOverlay {
    public static void render(LinkedBlockEntity source, PoseStack pose, MultiBufferSource buffers, Font font) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null)
            return;
        ItemStack remote = held(CreateCrane.LINK_REMOTE.get());
        boolean cutter = held(CreateCrane.LINK_CUTTER.get()) != null;

        LinkRemoteItem.Entry selected = null;
        boolean bound = false;
        if (remote != null) {
            selected = LinkRemoteItem.selected(source.getLevel(), remote);
            for (LinkRemoteItem.Entry entry : LinkRemoteItem.entries(source.getLevel(), LinkRemoteItem.boundPos(remote)))
                bound |= entry.source() == source;
        }
        if (!bound && !cutter)
            return;

        box(pose, buffers, BlockPos.ZERO, 0.2f, 0.9f, 1f);
        if (selected != null && selected.source() == source)
            label(source, pose, buffers, font, Component.literal("> ").append(LinkRemoteItem.name(selected.channel())),
                    0.5, 1.6, 0.5, 0xFF66FF88);

        for (LinkedBlockEntity.Target target : source.getTargets()) {
            Channel channel = Channel.values()[target.channel()];
            boolean active = selected != null && selected.source() == source && selected.channel() == channel;
            float r = cutter ? 1f : active ? 0.3f : 1f;
            float g = cutter ? 0.3f : active ? 1f : 0.8f;
            float b = cutter ? 0.25f : active ? 0.4f : 0.2f;
            BlockPos offset = target.offset();
            box(pose, buffers, offset, r, g, b);
            wire(pose, buffers, offset, r, g, b);
            label(source, pose, buffers, font, LinkRemoteItem.name(channel),
                    offset.getX() + 0.5, offset.getY() + 1.25, offset.getZ() + 0.5,
                    active ? 0xFF66FF88 : 0xFFFFD24A);
        }
    }

    private static ItemStack held(net.minecraft.world.item.Item item) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player.getMainHandItem().is(item))
            return mc.player.getMainHandItem();
        return mc.player.getOffhandItem().is(item) ? mc.player.getOffhandItem() : null;
    }

    private static void box(PoseStack pose, MultiBufferSource buffers, BlockPos at, float r, float g, float b) {
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()),
                at.getX() - 0.01, at.getY() - 0.01, at.getZ() - 0.01,
                at.getX() + 1.01, at.getY() + 1.01, at.getZ() + 1.01, r, g, b, 1f);
    }

    private static void wire(PoseStack pose, MultiBufferSource buffers, BlockPos to, float r, float g, float b) {
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        PoseStack.Pose last = pose.last();
        float length = (float) Math.sqrt(to.distSqr(BlockPos.ZERO));
        if (length == 0)
            return;
        float nx = to.getX() / length, ny = to.getY() / length, nz = to.getZ() / length;
        lines.addVertex(last, 0.5f, 0.5f, 0.5f).setColor(r, g, b, 1f).setNormal(last, nx, ny, nz);
        lines.addVertex(last, to.getX() + 0.5f, to.getY() + 0.5f, to.getZ() + 0.5f)
                .setColor(r, g, b, 1f).setNormal(last, nx, ny, nz);
    }

    private static void label(LinkedBlockEntity source, PoseStack pose, MultiBufferSource buffers, Font font,
                              Component text, double x, double y, double z, int color) {
        pose.pushPose();
        pose.translate(x, y, z);
        if (SableCompanion.INSTANCE.getContaining(source) instanceof ClientSubLevelAccess vehicle)
            pose.mulPose(new Quaternionf(vehicle.renderPose().orientation()).conjugate());
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        pose.scale(0.02f, -0.02f, 0.02f);
        font.drawInBatch(text, -font.width(text) / 2f, 0, color, false, pose.last().pose(), buffers,
                Font.DisplayMode.SEE_THROUGH, 0x90000000, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
}
