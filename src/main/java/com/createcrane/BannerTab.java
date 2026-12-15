package com.createcrane;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** A creative tab whose first row is left empty, so the client can paint a banner over it. */
public class BannerTab extends CreativeModeTab {
    public static final int ROW = 9;

    public BannerTab(CreativeModeTab.Builder builder) {
        super(builder);
    }

    @Override
    public Collection<ItemStack> getDisplayItems() {
        List<ItemStack> items = new ArrayList<>(Collections.nCopies(ROW, ItemStack.EMPTY));
        items.addAll(super.getDisplayItems());
        return items;
    }
}
