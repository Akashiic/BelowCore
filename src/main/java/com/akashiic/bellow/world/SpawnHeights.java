package com.akashiic.bellow.world;

import java.util.Random;

import net.minecraft.world.World;

import com.akashiic.bellow.BellowConfig;
import com.akashiic.bellow.api.BellowAPI;

/** Height of a natural spawn attempt, by the modern rule. */
public final class SpawnHeights {

    private SpawnHeights() {}

    /**
     * Uniform from the floor to the first free Y above the surface of the column, both included; an attempt at the
     * floor itself is dropped (NaturalSpawner.getRandomPosWithin and spawnCategoryForChunk in 1.18+). Vanilla 1.7.10
     * picks below the top of the chunk's highest section instead, which stays in worlds without deep layers.
     *
     * @param vanillaBound what vanilla would pass to {@code nextInt}
     */
    public static int pick(Random random, int vanillaBound, World world, int x, int z) {
        int floor = BellowAPI.getMinY(world);
        if (floor >= 0 || !BellowConfig.spawnMobsInDeep) return random.nextInt(vanillaBound);
        int surface = Math.max(world.getHeightValue(x, z), floor);
        int y = floor + random.nextInt(surface - floor + 1);
        // a height under the world has air and nothing solid below: every creature type refuses it
        return y == floor ? floor - 1 : y;
    }
}
