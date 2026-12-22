package com.kuronami.molta.registry.block;

import net.minecraft.util.StringRepresentable;

/** Visual topology of a pipe block so straight runs render as one seamless tube. */
public enum PipeVisual implements StringRepresentable {
    JOINT("joint"),
    STRAIGHT_X("straight_x"),
    STRAIGHT_Y("straight_y"),
    STRAIGHT_Z("straight_z");

    private final String serializedName;

    PipeVisual(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }
}
