package com.akashiic.bellow.compat.archaic;

import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import org.embeddedt.archaicfix.lighting.world.lighting.LightingHooks;

import com.akashiic.bellow.api.BellowAPI;

/**
 * A column whose height changed, with ArchaicFix's Phosphor lighting: its own hook takes the part within Y 0..255 (it
 * also keeps the notes for neighbours that are not loaded), the rest is scheduled here by the same rules. Loaded only
 * when that lighting is on.
 */
public final class DeepColumnLight {

    private static final int[] DX = { -1, 1, 0, 0 };
    private static final int[] DZ = { 0, 0, -1, 1 };

    private DeepColumnLight() {}

    public static void relight(World world, Chunk chunk, int x, int z, int old, int height) {
        int a = clamp(old), b = clamp(height);
        if (a != b) LightingHooks.relightSkylightColumn(world, chunk, x, z, a, b);
        int low = Math.min(old, height), high = Math.max(old, height);
        int wx = (chunk.xPosition << 4) + x, wz = (chunk.zPosition << 4) + z;
        outside(world, chunk, wx, wz, low, Math.min(high, 0));
        outside(world, chunk, wx, wz, Math.max(low, 256), high);
    }

    private static int clamp(int height) {
        return Math.max(0, Math.min(height, 256));
    }

    private static void outside(World world, Chunk chunk, int x, int z, int from, int to) {
        if (from >= to) return;
        // the block under the lowest changed one is not told by its neighbour when that one's section is missing
        world.updateLightByType(EnumSkyBlock.Sky, x, from - 1, z);
        for (int y = from; y < to; y++) {
            world.updateLightByType(EnumSkyBlock.Sky, x, y, z);
            // light of a missing section is not stored, so its change would not reach the columns around
            if (BellowAPI.getOuterSection(chunk, y >> 4) != null) continue;
            for (int side = 0; side < 4; side++) {
                int nx = x + DX[side], nz = z + DZ[side];
                if (world.getChunkProvider()
                    .chunkExists(nx >> 4, nz >> 4)) world.updateLightByType(EnumSkyBlock.Sky, nx, y, nz);
            }
        }
    }
}
