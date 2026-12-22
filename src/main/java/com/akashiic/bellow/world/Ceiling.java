package com.akashiic.bellow.world;

import net.minecraft.world.World;

import com.akashiic.bellow.api.BellowAPI;

/**
 * The top of the world for vanilla code that asks {@code World.getHeight()}. That method keeps answering 256: mods use
 * it to loop over {@code getBlockStorageArray()}. The vanilla callers that mean "the top" are raised one by one.
 */
public final class Ceiling {

    private Ceiling() {}

    /** First Y above the world, where vanilla used {@code height}; lower limits (the Nether's 128) stay. */
    public static int raise(World world, int height) {
        return height < 256 ? height : Math.max(height, BellowAPI.getMaxY(world));
    }
}
