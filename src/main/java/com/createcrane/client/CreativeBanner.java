package com.createcrane.client;

import com.createcrane.BannerTab;
import com.createcrane.CreateCrane;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;

/** Paints the "Steering Wheel" banner across the empty first row of our creative tab. */
@EventBusSubscriber(modid = CreateCrane.ID, value = Dist.CLIENT)
public final class CreativeBanner {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCrane.ID, "textures/gui/banner.png");

    @SubscribeEvent
    public static void draw(ContainerScreenEvent.Render.Foreground event) {
        if (!(event.getContainerScreen() instanceof CreativeModeInventoryScreen screen) || !isOurTab(screen))
            return;
        GuiGraphics graphics = event.getGuiGraphics();
        // Coordinates are relative to the screen; the first slot row starts at (8, 17).
        graphics.blit(TEXTURE, 8, 17, 162, 18, 0, 0, 648, 72, 648, 72);
        graphics.drawString(Minecraft.getInstance().font, Component.translatable("banner.createcrane"),
                14, 22, 0xFFFFE9B0, true);
    }

    /** Only our tab has an empty first row followed by the dashboard. */
    private static boolean isOurTab(CreativeModeInventoryScreen screen) {
        NonNullList<ItemStack> items = screen.getMenu().items;
        if (items.size() <= BannerTab.ROW || !items.get(BannerTab.ROW).is(CreateCrane.DASHBOARD_ITEM.get()))
            return false;
        for (int i = 0; i < BannerTab.ROW; i++)
            if (!items.get(i).isEmpty())
                return false;
        return true;
    }
}
