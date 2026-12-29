package com.deadhorizon;

import net.minecraft.world.level.block.state.BlockState;

/** A block with its own health, stored in {@link WorldData}. */
public interface Sturdy {
    int maxHp();

    /** Lowest zombie tier that can damage it. */
    int requiredTier();

    /** The state to show when this share of health is gone (0..1). */
    default BlockState cracked(BlockState state, float lost) {
        return state;
    }
}
