package com.kuronami.molta.registry.block;

import net.minecraft.util.StringRepresentable;

public enum PipeConnection implements StringRepresentable {
    NONE("none"),
    NORMAL("normal"),
    EXTRACT("extract");

    private final String name;

    PipeConnection(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public PipeConnection toggled() {
        return this == EXTRACT ? NORMAL : EXTRACT;
    }
}
