package com.createcrane.client;

import com.createcrane.CreateCrane;
import com.createcrane.net.Network;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Shift + scroll picks the control on the Link Remote; plain scroll still changes hotbar slot. */
@EventBusSubscriber(modid = CreateCrane.ID, value = Dist.CLIENT)
public final class RemoteScroll {
    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !mc.player.isShiftKeyDown()
                || !mc.player.getMainHandItem().is(CreateCrane.LINK_REMOTE.get()) || event.getScrollDeltaY() == 0)
            return;
        event.setCanceled(true);
        PacketDistributor.sendToServer(new Network.CycleChannel(event.getScrollDeltaY() > 0 ? -1 : 1));
    }
}
