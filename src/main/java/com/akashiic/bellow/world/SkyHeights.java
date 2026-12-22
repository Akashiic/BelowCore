package com.akashiic.bellow.world;

import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.api.DeepConstants;
import com.akashiic.bellow.api.IDeepWorld;
import com.akashiic.bellow.compat.archaic.DeepColumnLight;
import com.akashiic.bellow.compat.dragonapi.RainEvent;
import com.akashiic.bellow.core.Compat;
import com.akashiic.bellow.storage.IDeepChunkInternal;

/**
 * Column heights of worlds with layers outside Y 0..255, as modern Minecraft keeps them: the first Y that sees the
 * sky, anywhere from the floor (a column open to the bottom of the world) to the ceiling. Sun light follows from it.
 * <p>
 * The public {@code Chunk.heightMap} holds the same heights clamped to 0..256: vanilla, ArchaicFix and other mods use
 * its values as {@code storageArrays[height >> 4]}. The two are written together, only here. The true heights are not
 * saved: they follow from the blocks ({@link #scan}).
 * <p>
 * Everything is a no-op question for other worlds: callers ask {@link #applies} first and keep the vanilla code.
 */
public final class SkyHeights {

    private static final int[] DX = { -1, 1, 0, 0 };
    private static final int[] DZ = { 0, 0, -1, 1 };
    /** Vanilla's "not computed" in {@code precipitationHeightMap}; below any floor. */
    private static final int UNKNOWN = -999;

    private SkyHeights() {}

    public static boolean applies(World world) {
        return ((IDeepWorld) world).bellow$getMinY() < 0 || ((IDeepWorld) world).bellow$getMaxY() > 256;
    }

    // ------------------------------------------------------------------ heights

    public static int get(Chunk chunk, int x, int z) {
        int[] heights = ((IDeepChunkInternal) chunk).bellow$peekHeights();
        return (heights == null ? compute(chunk) : heights)[z << 4 | x];
    }

    /** Forgets the heights after sections were written directly; the next question computes them again. */
    public static void invalidate(Chunk chunk) {
        ((IDeepChunkInternal) chunk).bellow$setHeights(null);
    }

    /** Heights of a chunk whose vanilla {@code heightMap} is right for Y 1..255 (generated, or read from disk). */
    private static int[] compute(Chunk chunk) {
        World world = chunk.worldObj;
        int floor = BellowAPI.getMinY(world);
        int top = topOf(chunk);
        int[] heights = new int[256];
        int lowest = Integer.MAX_VALUE;
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int i = z << 4 | x;
            int vanilla = chunk.heightMap[i];
            int h = top > 256 ? scan(chunk, x, z, top, 256) : 256;
            if (h <= 256) {
                // near 0 it may be unknown, a masked 256, or legacy bedrock that a generator replaced: look
                h = vanilla > 16 && vanilla <= 256 ? vanilla : scan(chunk, x, z, 256, floor);
            }
            heights[i] = h;
            chunk.heightMap[i] = clamp(h);
            lowest = Math.min(lowest, h);
        }
        chunk.heightMapMinimum = lowest;
        ((IDeepChunkInternal) chunk).bellow$setHeights(heights);
        return heights;
    }

    /** {@code generateHeightMap}: all heights from the blocks. */
    public static int[] generate(Chunk chunk) {
        int floor = BellowAPI.getMinY(chunk.worldObj);
        int top = topOf(chunk);
        int[] heights = new int[256];
        int lowest = Integer.MAX_VALUE;
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int i = z << 4 | x;
            int h = heights[i] = scan(chunk, x, z, top, floor);
            chunk.heightMap[i] = clamp(h);
            lowest = Math.min(lowest, h);
        }
        Arrays.fill(chunk.precipitationHeightMap, UNKNOWN);
        chunk.heightMapMinimum = lowest;
        chunk.isModified = true;
        ((IDeepChunkInternal) chunk).bellow$setHeights(heights);
        return heights;
    }

    /** First Y below {@code from} (exclusive) that has a light-blocking block under it, or {@code floor}. */
    private static int scan(Chunk chunk, int x, int z, int from, int floor) {
        int y = from;
        while (y > floor) {
            // skip missing sections whole
            if ((y & 15) == 0 && section(chunk, y - 1 >> 4) == null) {
                y -= 16;
                continue;
            }
            if (chunk.func_150808_b(x, y - 1, z) != 0) return y;
            y--;
        }
        return floor;
    }

    /** One above the highest section with blocks, at least 0. */
    private static int topOf(Chunk chunk) {
        for (int sy = (BellowAPI.getMaxY(chunk.worldObj) >> 4) - 1; sy >= 0; sy--) {
            ExtendedBlockStorage ebs = section(chunk, sy);
            if (ebs != null && !ebs.isEmpty()) return sy + 1 << 4;
        }
        return 0;
    }

    private static int clamp(int height) {
        return Math.max(0, Math.min(height, 256));
    }

    static ExtendedBlockStorage section(Chunk chunk, int sectionY) {
        return (sectionY & ~15) == 0 ? chunk.getBlockStorageArray()[sectionY]
            : BellowAPI.getOuterSection(chunk, sectionY);
    }

    // ------------------------------------------------------------------ sun light

    /** A section created for a write: full sky light where the column sees the sky. */
    public static void lightNewSection(Chunk chunk, ExtendedBlockStorage ebs) {
        if (chunk.worldObj.provider.hasNoSky || !applies(chunk.worldObj)) return;
        int base = ebs.getYLocation();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            for (int y = Math.max(get(chunk, x, z), base); y < base + 16; y++)
                ebs.setExtSkylightValue(x, y & 15, z, 15);
        }
    }

    /** {@code generateSkylightMap}: heights, and the light that falls straight down each column. */
    public static void generateSkylight(Chunk chunk) {
        World world = chunk.worldObj;
        int[] heights = generate(chunk);
        if (world.provider.hasNoSky) return;
        int floor = BellowAPI.getMinY(world);
        int top = topOf(chunk);
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int light = 15;
            for (int y = Math.max(top, heights[z << 4 | x]) - 1; y >= floor && light > 0; y--) {
                int opacity = chunk.func_150808_b(x, y, z);
                if (opacity == 0 && light != 15) opacity = 1;
                light -= opacity;
                if (light <= 0) break;
                ExtendedBlockStorage ebs = section(chunk, y >> 4);
                if (ebs == null) continue;
                // light that came in sideways stays
                if ((y & ~255) != 0 && ebs.getExtSkylightValue(x, y & 15, z) >= light) continue;
                ebs.setExtSkylightValue(x, y & 15, z, light);
                world.func_147479_m((chunk.xPosition << 4) + x, y, (chunk.zPosition << 4) + z);
            }
        }
    }

    /**
     * {@code relightBlock}: a change at {@code y - 1} (or the removal of the top block) may have moved the height of
     * the column.
     */
    public static void relight(Chunk chunk, int x, int y, int z) {
        World world = chunk.worldObj;
        int old = get(chunk, x, z);
        int height = scan(chunk, x, z, Math.max(y, old), BellowAPI.getMinY(world));
        if (height == old) return;
        int i = z << 4 | x;
        ((IDeepChunkInternal) chunk).bellow$peekHeights()[i] = height;
        chunk.heightMap[i] = clamp(height);
        if (height < chunk.heightMapMinimum) chunk.heightMapMinimum = height;
        chunk.isModified = true;
        if (world.provider.hasNoSky) {
            if (!Compat.phosphor) markForRender(chunk, x, z, old, height);
            return;
        }
        if (Compat.phosphor) DeepColumnLight.relight(world, chunk, x, z, old, height);
        else relightVanilla(world, chunk, x, z, old, height);
        // sun light outside Y 0..255 that a neighbour not loaded now should have received: when it loads
        if ((Math.min(old, height) < 0 || Math.max(old, height) > 256) && !neighboursLoaded(world, chunk)) {
            ((IDeepChunkInternal) chunk).bellow$setSkyPending(true);
        }
    }

    /**
     * A block outside Y 0..255 was written straight into its section (deep decoration): keeps the height of the column
     * right and, where that column is open that far, leaves its sun light due.
     */
    public static void wroteOutside(Chunk chunk, int x, int y, int z) {
        World world = chunk.worldObj;
        if (!applies(world)) return;
        int height = get(chunk, x, z);
        if (y < height - 1 || y == height - 1 && chunk.func_150808_b(x, y, z) != 0) return;
        int now = chunk.func_150808_b(x, y, z) != 0 ? y + 1 : scan(chunk, x, z, height, BellowAPI.getMinY(world));
        int i = z << 4 | x;
        ((IDeepChunkInternal) chunk).bellow$peekHeights()[i] = now;
        chunk.heightMap[i] = clamp(now);
        chunk.heightMapMinimum = Math.min(chunk.heightMapMinimum, now);
        chunk.precipitationHeightMap[i] = UNKNOWN;
        if (!world.provider.hasNoSky) ((IDeepChunkInternal) chunk).bellow$setSkyPending(true);
    }

    private static void markForRender(Chunk chunk, int x, int z, int a, int b) {
        int wx = (chunk.xPosition << 4) + x, wz = (chunk.zPosition << 4) + z;
        chunk.worldObj.markBlockRangeForRenderUpdate(wx, Math.min(a, b), wz, wx, Math.max(a, b), wz);
    }

    /** Without another light engine: the light of the part of a column that opened or closed. */
    private static void relightVanilla(World world, Chunk chunk, int x, int z, int old, int height) {
        int wx = (chunk.xPosition << 4) + x, wz = (chunk.zPosition << 4) + z;
        int low = Math.min(old, height), high = Math.max(old, height);
        if (world.doChunksNearChunkExist(wx, 0, wz, SunFlood.REACH)) {
            // not markBlocksDirtyVertical: before marking, it runs updateLightByType on every block of the range
            SunFlood.column(world, wx, wz, low, high, height < old);
            return;
        }
        world.markBlocksDirtyVertical(wx, wz, low, high);
        // light does not cross into chunks that are not loaded: only what falls straight down is known
        int direct = height < old ? 15 : 0;
        for (int y = low; y < high; y++) {
            ExtendedBlockStorage ebs = section(chunk, y >> 4);
            if (ebs == null) continue;
            ebs.setExtSkylightValue(x, y & 15, z, direct);
            world.func_147479_m(wx, y, wz);
        }
        int light = 15;
        int floor = BellowAPI.getMinY(world);
        for (int y = height - 1; y >= floor && light > 0; y--) {
            light = Math.max(0, light - Math.max(1, chunk.func_150808_b(x, y, z)));
            ExtendedBlockStorage ebs = section(chunk, y >> 4);
            if (ebs != null) ebs.setExtSkylightValue(x, y & 15, z, light);
        }
        for (int side = 0; side < 4; side++) check(world, wx + DX[side], wz + DZ[side], low, high);
        check(world, wx, wz, low, high);
    }

    private static void check(World world, int x, int z, int low, int high) {
        if (!world.doChunksNearChunkExist(x, 0, z, 16)) return;
        for (int y = low; y < high; y++) world.updateLightByType(EnumSkyBlock.Sky, x, y, z);
    }

    private static boolean neighboursLoaded(World world, Chunk chunk) {
        return world.doChunksNearChunkExist((chunk.xPosition << 4) + 8, 0, (chunk.zPosition << 4) + 8, 16);
    }

    // ------------------------------------------------------------------ sun light that came late

    /**
     * Whether some column has sun light to give outside Y 0..255: heights below 0, or sections above 255 (which only
     * a world edited by a tool can have here).
     */
    public static boolean reachesOutside(Chunk chunk) {
        if (chunk.worldObj.provider.hasNoSky) return false;
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) if (get(chunk, x, z) < 0) return true;
        return topOf(chunk) > 256;
    }

    /**
     * Gives the open columns of a chunk their sun light outside Y 0..255 and lets the light engine spread it, now that
     * the 3x3 around is loaded: blocks written straight into the sections (deep generators), chunks saved by versions
     * where sun light stopped at Y 0, and changes made while a neighbour was not loaded.
     *
     * @return the sections whose light may have changed, in this chunk and its neighbours
     */
    public static long spread(World world, Chunk chunk) {
        int[] heights = compute(chunk);
        int floor = BellowAPI.getMinY(world);
        int top = Math.max(256, topOf(chunk));
        int wx0 = chunk.xPosition << 4, wz0 = chunk.zPosition << 4;
        long touched = 0;
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int height = heights[z << 4 | x];
            int n0 = heightAt(world, wx0 + x - 1, wz0 + z), n1 = heightAt(world, wx0 + x + 1, wz0 + z);
            int n2 = heightAt(world, wx0 + x, wz0 + z - 1), n3 = heightAt(world, wx0 + x, wz0 + z + 1);
            int end = Math.max(top, Math.max(Math.max(n0, n1), Math.max(n2, n3)));
            for (int y = height; y < end; y++) {
                if (y >= 0 && y < 256) { // vanilla sections have their light
                    y = 255;
                    continue;
                }
                ExtendedBlockStorage ebs = section(chunk, y >> 4);
                if (ebs != null && ebs.getExtSkylightValue(x, y & 15, z) != 15) {
                    ebs.setExtSkylightValue(x, y & 15, z, 15);
                    touched |= around(y);
                }
                if (y < n0) touched |= schedule(world, wx0 + x - 1, y, wz0 + z);
                if (y < n1) touched |= schedule(world, wx0 + x + 1, y, wz0 + z);
                if (y < n2) touched |= schedule(world, wx0 + x, y, wz0 + z - 1);
                if (y < n3) touched |= schedule(world, wx0 + x, y, wz0 + z + 1);
            }
            if (height <= 0 && height > floor || height > 256) touched |= schedule(world, wx0 + x, height - 1, wz0 + z);
        }
        // deferred with ArchaicFix: any read of the light runs what was scheduled
        world.getSavedLightValue(EnumSkyBlock.Sky, wx0, 0, wz0);
        if (touched != 0) chunk.isModified = true;
        return touched;
    }

    private static int heightAt(World world, int x, int z) {
        return get(world.getChunkFromChunkCoords(x >> 4, z >> 4), x & 15, z & 15);
    }

    private static long schedule(World world, int x, int y, int z) {
        world.updateLightByType(EnumSkyBlock.Sky, x, y, z);
        return around(y);
    }

    /** The section of {@code y} and the ones its light can reach. */
    private static long around(int y) {
        int sy = y >> 4;
        return DeepConstants.outerBit(sy - 1) | DeepConstants.outerBit(sy) | DeepConstants.outerBit(sy + 1);
    }

    // ------------------------------------------------------------------ rain and ground

    /**
     * {@code getPrecipitationHeight}: one above the highest block that stops rain, or the floor of the world. The
     * legacy decorators read it too, and get a height of the old world.
     */
    public static int rain(Chunk chunk, int x, int z) {
        int i = x | z << 4;
        int height = chunk.precipitationHeightMap[i];
        if (height == UNKNOWN) {
            int floor = BellowAPI.getMinY(chunk.worldObj);
            for (height = topOf(chunk); height > floor; height--) {
                if (stopsRain(chunk, chunk.getBlock(x, height - 1, z), x, height - 1, z)) break;
            }
            chunk.precipitationHeightMap[i] = height;
        }
        if (!LegacyGeneration.active()) return height;
        return height <= 0 ? -1 : Math.min(height, 256);
    }

    private static boolean stopsRain(Chunk chunk, Block block, int x, int y, int z) {
        if (Compat.dragonApi) return RainEvent.stops(chunk, block, x, y, z);
        Material material = block.getMaterial();
        return material.blocksMovement() || material.isLiquid();
    }

    /** {@code World.getTopSolidOrLiquidBlock} over the whole world: one above the ground, or the floor. */
    public static int topSolidOrLiquid(World world, int x, int z) {
        Chunk chunk = world.getChunkFromBlockCoords(x, z);
        int floor = BellowAPI.getMinY(world);
        for (int y = topOf(chunk) - 1; y >= floor; y--) {
            Block block = chunk.getBlock(x & 15, y, z & 15);
            Material material = block.getMaterial();
            if (material.blocksMovement() && material != Material.leaves && !block.isFoliage(world, x, y, z))
                return y + 1;
        }
        return floor;
    }

}
