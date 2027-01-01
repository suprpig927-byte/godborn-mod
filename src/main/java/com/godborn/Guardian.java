package com.godborn;

import net.minecraft.core.BlockPos;

/** A monster that has taken over a town. Killing it saves the town. */
public interface Guardian {
    void guard(BlockPos center);
}
