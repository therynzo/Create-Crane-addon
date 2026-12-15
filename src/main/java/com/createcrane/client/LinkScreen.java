package com.createcrane.client;

import com.createcrane.Channel;
import com.createcrane.CreateCrane;
import com.createcrane.LinkMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * One row per link: a name plate, a red and a blue frequency slot. Tick and bin sit beside the last row.
 * Grows with the number of parts on the section.
 */
public class LinkScreen extends AbstractContainerScreen<LinkMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCrane.ID, "textures/gui/links.png");
    private static final int INVENTORY_PANEL = 98;
    private static final int DONE_X = 153, CLEAR_X = 174;

    public LinkScreen(LinkMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        int rows = menu.channels().length * LinkMenu.ROW;
        imageWidth = LinkMenu.WIDTH;
        imageHeight = LinkMenu.HEADER + rows + LinkMenu.FOOTER + INVENTORY_PANEL;
        inventoryLabelX = LinkMenu.INVENTORY_X + 8;
        inventoryLabelY = LinkMenu.HEADER + rows + LinkMenu.FOOTER + 3;
    }

    private int lastRowY() {
        return LinkMenu.HEADER + (menu.channels().length - 1) * LinkMenu.ROW + 1;
    }

    @Override
    protected void init() {
        super.init();
        // Links apply as soon as they are set, so the tick only closes the menu.
        addRenderableWidget(Button.builder(Component.empty(), b -> onClose())
                .tooltip(Tooltip.create(Component.translatable("menu.createcrane.done")))
                .bounds(leftPos + DONE_X, topPos + lastRowY(), 18, 18).build());
        addRenderableWidget(Button.builder(Component.empty(),
                        b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0))
                .tooltip(Tooltip.create(Component.translatable("menu.createcrane.clear")))
                .bounds(leftPos + CLEAR_X, topPos + lastRowY(), 18, 18).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.blit(TEXTURE, leftPos + DONE_X + 1, topPos + lastRowY() + 1, 208, 0, 16, 16);
        graphics.blit(TEXTURE, leftPos + CLEAR_X + 1, topPos + lastRowY() + 1, 208, 16, 16, 16);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, LinkMenu.HEADER);
        int y = topPos + LinkMenu.HEADER;
        for (int i = 0; i < menu.channels().length; i++, y += LinkMenu.ROW)
            graphics.blit(TEXTURE, leftPos, y, 0, 18, imageWidth, LinkMenu.ROW);
        graphics.blit(TEXTURE, leftPos, y, 0, 38, imageWidth, LinkMenu.FOOTER);
        graphics.blit(TEXTURE, leftPos + LinkMenu.INVENTORY_X, y + LinkMenu.FOOTER, 0, 42, 176, INVENTORY_PANEL);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, (imageWidth - font.width(title)) / 2, 5, 0xFF4A2E12, false);
        Component mark = Component.translatable("screen.createcrane.watermark");
        graphics.drawString(font, mark, (imageWidth - font.width(mark)) / 2, imageHeight + 4, 0xFFD6AA58, true);
        int y = LinkMenu.HEADER + 6;
        for (int id : menu.channels()) {
            graphics.drawCenteredString(font, Component.translatable(
                    "channel.createcrane." + Channel.values()[id].name().toLowerCase(Locale.ROOT)), 52, y, 0xFFFFFFFF);
            y += LinkMenu.ROW;
        }
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF404040, false);
    }
}
