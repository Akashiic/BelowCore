package com.akashiic.bellow.world;

import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;

import com.akashiic.bellow.api.BellowAPI;

/**
 * Sun light after a stretch of a column opens to the sky or is covered: one removal and one spreading pass over all of
 * it, as in modern Minecraft.
 * <p>
 * The 1.7.10 way ({@code World.updateLightByType} on every block of the stretch and of the four columns beside it) can
 * leave light one or more levels off: each update stops 17 blocks away from where it began, also for light that enters
 * from another column of the same change, and that column's own update then finds itself right and spreads nothing.
 */
final class SunFlood {

    private static final int[] DX = { -1, 1, 0, 0, 0, 0 };
    private static final int[] DY = { 0, 0, 0, 0, -1, 1 };
    private static final int[] DZ = { 0, 0, -1, 1, 0, 0 };
    /** Sun light ends 15 blocks away, plus the blocks around it. */
    static final int REACH = 17;

    private static final ThreadLocal<SunFlood> LOCAL = ThreadLocal.withInitial(SunFlood::new);

    private final Queue removed = new Queue();
    private final Queue lit = new Queue();
    private World world;
    private int x, z, minY, maxY;

    private SunFlood() {}

    /**
     * The blocks {@code low..high-1} of a column now see the sky, or no longer do; its height is already the new one.
     * Every chunk within {@link #REACH} blocks must be loaded.
     */
    static void column(World world, int x, int z, int low, int high, boolean open) {
        SunFlood flood = LOCAL.get();
        flood.world = world;
        flood.x = x;
        flood.z = z;
        flood.minY = BellowAPI.getMinY(world);
        flood.maxY = BellowAPI.getMaxY(world);
        flood.removed.clear();
        flood.lit.clear();
        try {
            for (int y = low; y < high; y++) {
                world.setLightValue(EnumSkyBlock.Sky, x, y, z, open ? 15 : 0);
                (open ? flood.lit : flood.removed).add(0, y, 0, 15);
            }
            flood.remove();
            flood.spread();
        } finally {
            flood.world = null;
        }
    }

    /** Clears the light that may have come from the removed one; brighter blocks around it are lit from elsewhere. */
    private void remove() {
        Queue queue = this.removed;
        while (queue.next()) {
            for (int side = 0; side < 6; side++) {
                int dx = queue.dx + DX[side], y = queue.y + DY[side], dz = queue.dz + DZ[side];
                if (y < this.minY || y >= this.maxY) continue;
                int light = this.world.getSavedLightValue(EnumSkyBlock.Sky, this.x + dx, y, this.z + dz);
                if (light == 0) continue;
                if (light < queue.level) {
                    this.world.setLightValue(EnumSkyBlock.Sky, this.x + dx, y, this.z + dz, 0);
                    queue.add(dx, y, dz, light);
                } else this.lit.add(dx, y, dz, light);
            }
        }
    }

    private void spread() {
        Queue queue = this.lit;
        while (queue.next()) {
            int bx = this.x + queue.dx, bz = this.z + queue.dz;
            // removed or lit better since it was queued
            if (this.world.getSavedLightValue(EnumSkyBlock.Sky, bx, queue.y, bz) != queue.level) continue;
            for (int side = 0; side < 6; side++) {
                int dx = queue.dx + DX[side], y = queue.y + DY[side], dz = queue.dz + DZ[side];
                if (y < this.minY || y >= this.maxY) continue;
                int wx = this.x + dx, wz = this.z + dz;
                // most blocks around already have more: asked first, the opacity costs a block lookup
                int light = this.world.getSavedLightValue(EnumSkyBlock.Sky, wx, y, wz);
                if (light >= queue.level - 1) continue;
                int level = queue.level - this.opacity(wx, y, wz);
                if (level <= light) continue;
                this.world.setLightValue(EnumSkyBlock.Sky, wx, y, wz, level);
                queue.add(dx, y, dz, level);
            }
        }
    }

    /** As in {@code World.computeLightValue}: at least 1, and light passes through opaque blocks that emit light. */
    private int opacity(int wx, int y, int wz) {
        Block block = this.world.getBlock(wx, y, wz);
        int opacity = block.getLightOpacity(this.world, wx, y, wz);
        if (opacity >= 15 && block.getLightValue(this.world, wx, y, wz) > 0) return 1;
        return Math.max(1, opacity);
    }

    /** First in, first out; an entry is {@code level << 24 | (y + 2048) << 12 | (dx + 32) << 6 | dz + 32}. */
    private static final class Queue {

        private static final int KEPT = 1 << 14;

        private int[] entries = new int[1024];
        private int head, tail;
        /** The entry taken by {@link #next}. */
        int dx, y, dz, level;

        void clear() {
            this.head = this.tail = 0;
            if (this.entries.length > KEPT) this.entries = new int[KEPT];
        }

        void add(int dx, int y, int dz, int level) {
            if (this.tail == this.entries.length) this.entries = Arrays.copyOf(this.entries, this.tail << 1);
            this.entries[this.tail++] = level << 24 | y + 2048 << 12 | dx + 32 << 6 | dz + 32;
        }

        boolean next() {
            if (this.head == this.tail) return false;
            int entry = this.entries[this.head++];
            this.level = entry >> 24;
            this.y = (entry >> 12 & 4095) - 2048;
            this.dx = (entry >> 6 & 63) - 32;
            this.dz = (entry & 63) - 32;
            return true;
        }
    }
}
