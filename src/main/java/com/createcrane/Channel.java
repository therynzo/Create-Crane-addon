package com.createcrane;

public enum Channel {
    FORWARD, BACKWARD, BRAKE, LEFT, RIGHT, THROTTLE, IDLE, BUTTON_1, BUTTON_2, BUTTON_3, BUTTON_4,
    SPEED, REVERSE;

    public static final int COUNT = values().length;
}
