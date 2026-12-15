package com.createcrane;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Arrays;

/** Ghost slots: items are only copied as a frequency, never taken from the player. */
public class LinkMenu extends AbstractContainerMenu {
    /** Row layout shared with the screen. */
    public static final int HEADER = 18, ROW = 20, FOOTER = 4;
    public static final int WIDTH = 200, INVENTORY_X = 12;

    @Nullable
    private final LinkedBlockEntity dashboard;
    /** The channels of the parts mounted on this section, one menu row each. */
    private final int[] channels;
    private final int ghostCount;
    private final SimpleContainer ghosts;

    /** Client side. */
    public LinkMenu(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        this(id, inventory, (LinkedBlockEntity) null, readChannels(data));
    }

    private static int[] readChannels(RegistryFriendlyByteBuf data) {
        data.readBlockPos();
        return data.readVarIntArray();
    }

    public LinkMenu(int id, Inventory inventory, @Nullable LinkedBlockEntity dashboard, int[] channels) {
        super(CreateCrane.LINK_MENU.get(), id);
        this.dashboard = dashboard;
        this.channels = channels;
        this.ghostCount = channels.length * 2;
        this.ghosts = new SimpleContainer(ghostCount);
        for (int i = 0; i < ghostCount; i++) {
            if (dashboard != null)
                ghosts.setItem(i, dashboard.getFrequency(frequencySlot(i)).copy());
            addSlot(new Slot(ghosts, i, 107 + (i % 2) * 20, HEADER + 2 + (i / 2) * ROW));
        }
        int top = HEADER + channels.length * ROW + FOOTER + 14;
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(inventory, col + row * 9 + 9, INVENTORY_X + 8 + col * 18, top + row * 18));
        for (int col = 0; col < 9; col++)
            addSlot(new Slot(inventory, col, INVENTORY_X + 8 + col * 18, top + 58));
    }

    public int[] channels() {
        return channels;
    }

    private int frequencySlot(int ghost) {
        return channels[ghost / 2] * 2 + ghost % 2;
    }

    private void setGhost(int slot, ItemStack stack) {
        ItemStack copy = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        ghosts.setItem(slot, copy);
        if (dashboard != null)
            dashboard.setFrequency(frequencySlot(slot), copy);
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (slotId >= 0 && slotId < ghostCount) {
            if (type == ClickType.PICKUP)
                setGhost(slotId, getCarried());
            else if (type == ClickType.QUICK_MOVE || type == ClickType.THROW)
                setGhost(slotId, ItemStack.EMPTY);
            return;
        }
        super.clicked(slotId, button, type, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != 0)
            return false;
        for (int i = 0; i < ghostCount; i++)
            setGhost(i, ItemStack.EMPTY);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // Shift-clicking an inventory item fills the first empty frequency slot.
        if (index >= ghostCount) {
            ItemStack stack = slots.get(index).getItem();
            for (int i = 0; i < ghostCount && !stack.isEmpty(); i++)
                if (ghosts.getItem(i).isEmpty()) {
                    setGhost(i, stack);
                    break;
                }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.index >= ghostCount;
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return slot.index >= ghostCount;
    }

    @Override
    public boolean stillValid(Player player) {
        return dashboard == null || (!dashboard.isRemoved() && dashboard.isInReach(player)
                && Arrays.equals(channels, dashboard.activeChannels()));
    }
}
