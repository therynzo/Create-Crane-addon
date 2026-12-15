package com.createcrane.client;

import com.createcrane.CreateCrane;
import com.createcrane.DashboardBlockEntity;
import com.createcrane.net.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;

@EventBusSubscriber(modid = CreateCrane.ID, value = Dist.CLIENT)
public final class DriveController {
    @Nullable
    private static BlockPos driving;
    private static int lastKeys, ticks;
    /** Keeps the unlink shift press from also getting you off your seat. */
    private static boolean swallowShift;

    public static boolean isDriving(BlockPos pos) {
        return pos.equals(driving);
    }

    public static void handle(BlockPos pos, boolean start) {
        Minecraft mc = Minecraft.getInstance();
        if (start) {
            driving = pos;
            lastKeys = 0;
            ticks = 0;
            if (mc.player != null)
                mc.player.displayClientMessage(Component.translatable("message.createcrane.driving"), true);
        } else if (pos.equals(driving)) {
            driving = null;
            if (mc.player != null)
                mc.player.displayClientMessage(Component.translatable("message.createcrane.stopped"), true);
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (swallowShift && !mc.options.keyShift.isDown())
            swallowShift = false;
        if (driving == null || mc.player == null || mc.level == null)
            return;

        boolean inScreen = mc.screen != null;
        boolean stop = (!inScreen && mc.options.keyShift.isDown())
                || !(mc.level.getBlockEntity(driving) instanceof DashboardBlockEntity);
        int keys = 0;
        if (!inScreen && !stop) {
            if (mc.options.keyUp.isDown()) keys |= DashboardBlockEntity.KEY_FORWARD;
            if (mc.options.keyDown.isDown()) keys |= DashboardBlockEntity.KEY_BACKWARD;
            if (mc.options.keyLeft.isDown()) keys |= DashboardBlockEntity.KEY_LEFT;
            if (mc.options.keyRight.isDown()) keys |= DashboardBlockEntity.KEY_RIGHT;
            if (mc.options.keyJump.isDown()) keys |= DashboardBlockEntity.KEY_THROTTLE_UP;
            if (mc.options.keySprint.isDown()) keys |= DashboardBlockEntity.KEY_THROTTLE_DOWN;
        }

        // Send on change, plus a keep-alive so the server can release stuck controls.
        if (stop || keys != lastKeys || ++ticks >= 5) {
            PacketDistributor.sendToServer(new Network.Input(driving, keys, stop));
            lastKeys = keys;
            ticks = 0;
        }
        if (stop) {
            swallowShift = mc.options.keyShift.isDown();
            driving = null;
            mc.player.displayClientMessage(Component.translatable("message.createcrane.stopped"), true);
        }
    }

    /** While driving, WASD goes to the vehicle instead of walking the player. */
    @SubscribeEvent
    public static void blockMovement(MovementInputUpdateEvent event) {
        Input input = event.getInput();
        if (swallowShift)
            input.shiftKeyDown = false;
        if (driving == null)
            return;
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        driving = null;
        swallowShift = false;
    }
}
