package com.createcrane;

import net.minecraft.world.item.Item;

/** The kinds of switch that fit a button slot. PUSH springs back; the others stay where they are put. */
public enum ButtonStyle {
    SQUARE, PUSH, TOGGLE, STOP;

    public Item item() {
        return switch (this) {
            case SQUARE -> CreateCrane.BUTTON.get();
            case PUSH -> CreateCrane.PUSH_BUTTON.get();
            case TOGGLE -> CreateCrane.TOGGLE_SWITCH.get();
            case STOP -> CreateCrane.STOP_BUTTON.get();
        };
    }

    /** The style an item mounts as, or null if it is not a button. */
    public static ButtonStyle of(Item item) {
        for (ButtonStyle style : values())
            if (style.item() == item)
                return style;
        return null;
    }
}
