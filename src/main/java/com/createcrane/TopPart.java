package com.createcrane;

import net.minecraft.util.StringRepresentable;

/** The large part mounted on top of a dashboard section. Buttons are counted separately. */
public enum TopPart implements StringRepresentable {
    NONE, WHEEL, THROTTLE;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
