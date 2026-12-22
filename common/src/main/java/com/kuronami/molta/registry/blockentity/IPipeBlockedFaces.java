package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Direction;

/** Per-face hammer-blocked state kept outside the blockstate (6-bit mask). */
public interface IPipeBlockedFaces {
    boolean isFaceBlocked(Direction dir);

    void setFaceBlocked(Direction dir, boolean blocked);
}
