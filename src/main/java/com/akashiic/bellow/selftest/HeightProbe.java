package com.akashiic.bellow.selftest;

import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBeacon;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.api.IDeepChunk;
import com.akashiic.bellow.gen.DeepGen;
import com.akashiic.bellow.gen.DeepStages;
import com.akashiic.bellow.storage.DeepDataManager;
import com.akashiic.bellow.storage.IDeepChunkInternal;
import com.akashiic.bellow.world.LegacyGeneration;
import com.akashiic.bellow.world.SkyHeights;

/**
 * Self test of the full height of the world: blocks up to Y 319, column heights from the floor to the ceiling, and sun
 * light in both. Light is compared with an independent flood fill over the 5x5 chunks around, not with chosen values
 * only.
 */
public final class HeightProbe {

    /** Blocks along the side of the 5x5 chunks a flood fill covers; the light of the middle 3x3 is exact. */
    private static final int SIZE = 80;
    private static final int CX = 6000, CZ = 6000, OLD_CX = 6020, MARK_CX = 6040;

    private final WorldServer world;
    private final int minY, maxY;
    private final BukkitProbe.Check check;
    private final int x = (CX << 4) + 8, z = (CZ << 4) + 8;

    private HeightProbe(WorldServer world, int minY, BukkitProbe.Check check) {
        this.world = world;
        this.minY = minY;
        this.maxY = BellowAPI.getMaxY(world);
        this.check = check;
    }

    public static void run(WorldServer world, int minY, BukkitProbe.Check check) {
        HeightProbe probe = new HeightProbe(world, minY, check);
        check.check("the world is as tall as in 1.18+", probe.maxY == 320, "Y " + minY + ".." + (probe.maxY - 1));
        if (probe.maxY <= 256) return;
        load(world, CX, CZ, 2);
        DeepStages.drain(world);
        probe.settle();
        probe.bounds();
        probe.roof();
        probe.shaft();
        probe.storage();
        probe.oldChunk();
        probe.mechanics();
        probe.markers();
    }

    private static void load(WorldServer world, int cx, int cz, int radius) {
        for (int dz = -radius; dz <= radius; dz++) for (int dx = -radius; dx <= radius; dx++) world.getChunkProvider()
            .loadChunk(cx + dx, cz + dz);
    }

    private int sky(int bx, int by, int bz) {
        return this.world.getSavedLightValue(EnumSkyBlock.Sky, bx, by, bz);
    }

    private void bounds() {
        WorldServer w = this.world;
        int top = this.maxY - 1;
        boolean placed = w.setBlock(this.x, top, this.z, Blocks.wool, 5, 3);
        boolean read = w.getBlock(this.x, top, this.z) == Blocks.wool && w.getBlockMetadata(this.x, top, this.z) == 5;
        boolean above = w.setBlock(this.x, this.maxY, this.z, Blocks.stone, 0, 3);
        int height = w.getHeightValue(this.x, this.z);
        int vanilla = w.getChunkFromBlockCoords(this.x, this.z).heightMap[8 << 4 | 8];
        this.check.check(
            "blocks go up to Y 319 and not above",
            placed && read && !above && w.isAirBlock(this.x, this.maxY, this.z),
            "placed " + placed + ", read " + read + ", at Y " + this.maxY + " " + above);
        this.check.check(
            "the height of a column reaches the ceiling; the public map stays within 0..256",
            height == this.maxY && vanilla == 256
                && w.getPrecipitationHeight(this.x, this.z) == this.maxY
                && w.getTopSolidOrLiquidBlock(this.x, this.z) == this.maxY,
            "height " + height
                + ", heightMap "
                + vanilla
                + ", rain "
                + w.getPrecipitationHeight(this.x, this.z)
                + ", ground "
                + w.getTopSolidOrLiquidBlock(this.x, this.z));
        w.setBlockToAir(this.x, top, this.z);
        this.check.check(
            "removing it gives the height of the terrain back",
            w.getHeightValue(this.x, this.z) < 256,
            "height " + w.getHeightValue(this.x, this.z));
        LegacyGeneration.enter();
        boolean legacy;
        try {
            legacy = w.setBlock(this.x, 300, this.z, Blocks.stone, 0, 2);
        } finally {
            LegacyGeneration.exit();
        }
        this.check.check("legacy population writes nothing above Y 255", !legacy, "accepted: " + legacy);
        w.setBlock(this.x + 1, 300, this.z, Blocks.glowstone, 0, 3);
        int near = w.getSavedLightValue(EnumSkyBlock.Block, this.x + 1, 303, this.z);
        w.setBlockToAir(this.x + 1, 300, this.z);
        int after = w.getSavedLightValue(EnumSkyBlock.Block, this.x + 1, 303, this.z);
        this.check
            .check("block light above Y 255", near == 12 && after == 0, "3 blocks away " + near + ", removed " + after);
    }

    /** A roof across the border of the old world, over chunk borders. */
    private void roof() {
        int r = 9;
        this.canopy(Blocks.leaves);
        this.compare("light in a canopy at Y 240");
        for (int dz = -r; dz <= r; dz++)
            for (int dx = -r; dx <= r; dx++) this.world.setBlock(this.x + dx, 300, this.z + dz, Blocks.stone, 0, 3);
        int under = this.sky(this.x, 299, this.z), over = this.sky(this.x, 301, this.z);
        boolean sees = this.world.canBlockSeeTheSky(this.x, 299, this.z);
        this.check.check(
            "a roof at Y 300 keeps the sun out",
            under == 15 - r - 1 && over == 15 && !sees,
            "light under it " + under + " (expected " + (15 - r - 1) + "), over it " + over + ", sees the sky " + sees);
        this.compare("light around a roof at Y 300");
        for (int dz = -r; dz <= r; dz++)
            for (int dx = -r; dx <= r; dx++) this.world.setBlockToAir(this.x + dx, 300, this.z + dz);
        this.check.check(
            "removing the roof lets the sun in",
            this.sky(this.x, 299, this.z) == 15 && this.sky(this.x, 200, this.z) == 15,
            "Y 299: " + this.sky(this.x, 299, this.z) + ", Y 200: " + this.sky(this.x, 200, this.z));
        this.compare("light after the roof");
        this.canopy(Blocks.air);
        this.compare("light after the canopy");
    }

    /** Crowns with holes under the roof: light that comes in from many sides, which one update per block got wrong. */
    private void canopy(Block block) {
        java.util.Random random = new java.util.Random(7);
        for (int crown = 0; crown < 40; crown++) {
            int cx = random.nextInt(25) - 12, cy = 236 + random.nextInt(14), cz = random.nextInt(25) - 12;
            int r = 2 + random.nextInt(3);
            for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++) {
                boolean hole = random.nextInt(8) == 0;
                if (hole || dx * dx + dy * dy + dz * dz > r * r || cx + dx == 0 && cz + dz == 0) continue;
                // meta 4: placed by a player, does not decay
                this.world.setBlock(this.x + cx + dx, cy + dy, this.z + cz + dz, block, block == Blocks.air ? 0 : 4, 2);
            }
        }
    }

    /** A shaft from the surface to the floor of the world, with a chamber at its side. */
    private void shaft() {
        WorldServer w = this.world;
        int top = w.getHeightValue(this.x, this.z);
        int bottom = this.minY + 1;
        for (int dy = 0; dy < 3; dy++)
            for (int d = 1; d <= 6; d++) w.setBlock(this.x + d, bottom + 4 + dy, this.z, Blocks.air, 0, 3);
        for (int y = top + 1; y >= bottom; y--) w.setBlock(this.x, y, this.z, Blocks.air, 0, 3);
        int height = w.getHeightValue(this.x, this.z);
        int atBottom = this.sky(this.x, bottom, this.z), side = this.sky(this.x + 1, bottom + 4, this.z);
        this.check.check(
            "the sun reaches the bottom of an open shaft",
            height == bottom && atBottom == 15 && side == 14 && w.canBlockSeeTheSky(this.x, bottom, this.z),
            "height " + height + ", light at Y " + bottom + ": " + atBottom + ", beside it " + side);
        this.check.check(
            "rain falls to the bottom of an open shaft",
            w.getPrecipitationHeight(this.x, this.z) == bottom && w.getTopSolidOrLiquidBlock(this.x, this.z) == bottom,
            "rain " + w.getPrecipitationHeight(this.x, this.z)
                + ", ground "
                + w.getTopSolidOrLiquidBlock(this.x, this.z));
        this.compare("light of an open shaft");
        w.setBlock(this.x, -20, this.z, Blocks.glass, 0, 3);
        this.check.check(
            "glass lets the sun through",
            w.getHeightValue(this.x, this.z) == bottom && this.sky(this.x, -21, this.z) == 15,
            "light under it " + this.sky(this.x, -21, this.z));
        w.setBlock(this.x, -20, this.z, Blocks.stone, 0, 3);
        this.check.check(
            "a block below 0 covers the shaft",
            w.getHeightValue(this.x, this.z) == -19 && this.sky(this.x, -21, this.z) == 0
                && this.sky(this.x + 1, bottom + 4, this.z) == 0
                && this.sky(this.x, -19, this.z) == 15,
            "height " + w.getHeightValue(this.x, this.z)
                + ", under it "
                + this.sky(this.x, -21, this.z)
                + ", over it "
                + this.sky(this.x, -19, this.z));
        w.setBlockToAir(this.x, -20, this.z);
        w.setBlock(this.x, 290, this.z, Blocks.stone, 0, 3);
        int covered = this.sky(this.x, bottom, this.z);
        this.compare("light of a shaft under a block at Y 290");
        w.setBlockToAir(this.x, 290, this.z);
        this.check.check(
            "a block at Y 290 shades the bottom of the shaft until it is removed",
            covered < 15 && this.sky(this.x, bottom, this.z) == 15,
            "covered " + covered + ", open " + this.sky(this.x, bottom, this.z));
        this.compare("light of the shaft opened again");
        Chunk c = w.getChunkFromBlockCoords(this.x, this.z);
        int[] kept = ((IDeepChunkInternal) c).bellow$peekHeights()
            .clone();
        SkyHeights.invalidate(c);
        SkyHeights.get(c, 0, 0);
        boolean same = Arrays.equals(kept, ((IDeepChunkInternal) c).bellow$peekHeights());
        boolean blocks = Arrays.equals(kept, SkyHeights.generate(c));
        this.check.check(
            "heights kept by changes equal heights computed from the blocks",
            same && blocks,
            "from the saved map " + same + ", from the blocks " + blocks);
    }

    /** The sky light the blocks call for: a flood fill over the 5x5 chunks around the probe. */
    private byte[] flood() {
        int size = SIZE, height = this.maxY - this.minY;
        int x0 = (CX - 2) << 4, z0 = (CZ - 2) << 4;
        byte[] light = new byte[size * size * height];
        byte[] opacity = new byte[light.length];
        int[] queue = new int[light.length * 2];
        int tail = 0;
        for (int lz = 0; lz < size; lz++) for (int lx = 0; lx < size; lx++) {
            boolean open = true;
            for (int ly = height - 1; ly >= 0; ly--) {
                int i = (ly * size + lz) * size + lx;
                int o = this.world.getBlock(x0 + lx, this.minY + ly, z0 + lz)
                    .getLightOpacity(this.world, x0 + lx, this.minY + ly, z0 + lz);
                opacity[i] = (byte) Math.min(15, Math.max(1, o));
                open &= o == 0;
                if (open) {
                    light[i] = 15;
                    queue[tail++] = i;
                }
            }
        }
        int[] steps = { 1, -1, size, -size, size * size, -size * size };
        for (int head = 0; head < tail; head++) {
            int i = queue[head], lx = i % size, lz = i / size % size;
            for (int s = 0; s < 6; s++) {
                if (s == 0 && lx == size - 1 || s == 1 && lx == 0 || s == 2 && lz == size - 1 || s == 3 && lz == 0)
                    continue;
                int n = i + steps[s];
                if (n < 0 || n >= light.length) continue;
                int v = light[i] - opacity[n];
                if (v > light[n]) {
                    light[n] = (byte) v;
                    if (tail == queue.length) queue = Arrays.copyOf(queue, tail * 2);
                    queue[tail++] = n;
                }
            }
        }
        return light;
    }

    /**
     * Generators of other mods may write blocks without relighting them (DragonAPI's skipLighting), and the vanilla
     * engine takes such light for a source. Reported, and put right before the probe, so that it is not taken for an
     * error of the light that the probe causes. Outside Y 0..255 nothing may be wrong.
     */
    private void settle() {
        byte[] light = this.flood();
        int x0 = (CX - 2) << 4, z0 = (CZ - 2) << 4;
        int outside = 0, inside = 0;
        for (int i = 0; i < light.length; i++) {
            int lx = i % SIZE, lz = i / SIZE % SIZE, y = this.minY + i / (SIZE * SIZE);
            if (lx < 16 || lx >= 64 || lz < 16 || lz >= 64 || this.sky(x0 + lx, y, z0 + lz) == light[i]) continue;
            if (y < 0 || y > 255) outside++;
            else inside++;
            this.world.setLightValue(EnumSkyBlock.Sky, x0 + lx, y, z0 + lz, light[i]);
        }
        this.check.check(
            "light of the terrain as generated is right outside Y 0..255",
            outside == 0,
            outside + " different outside, " + inside + " inside (left by the generators of Y 0..255, corrected)");
    }

    /** Sky light of the centre chunk against {@link #flood()}. */
    private void compare(String what) {
        byte[] light = this.flood();
        int size = SIZE, height = this.maxY - this.minY;
        int x0 = (CX - 2) << 4, z0 = (CZ - 2) << 4;
        int outside = 0, inside = 0;
        StringBuilder first = new StringBuilder();
        for (int ly = 0; ly < height; ly++) for (int lz = 32; lz < 48; lz++) for (int lx = 32; lx < 48; lx++) {
            int y = this.minY + ly;
            int is = this.sky(x0 + lx, y, z0 + lz), should = light[(ly * size + lz) * size + lx];
            if (is == should) continue;
            if (y < 0 || y > 255) outside++;
            else inside++;
            if (outside + inside > 5) continue;
            first.append("; ")
                .append(x0 + lx)
                .append(' ')
                .append(y)
                .append(' ')
                .append(z0 + lz)
                .append(": ")
                .append(is)
                .append(" for ")
                .append(should);
            for (int[] d : new int[][] { { 0, 0, 0 }, { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 },
                { 0, 0, -1 } }) {
                int bx = x0 + lx + d[0], by = y + d[1], bz = z0 + lz + d[2];
                first.append(d[0] == 0 && d[1] == 0 && d[2] == 0 ? " in " : ", ")
                    .append(
                        this.world.getBlock(bx, by, bz)
                            .getUnlocalizedName())
                    .append(' ')
                    .append(this.sky(bx, by, bz));
            }
        }
        this.check.check(
            what + " equals a flood fill",
            outside == 0 && inside == 0,
            outside + " different outside Y 0..255, " + inside + " inside" + first);
    }

    // ------------------------------------------------------------------ storage

    private void storage() {
        WorldServer w = this.world;
        w.setBlock(this.x, 310, this.z, Blocks.wool, 9, 3);
        Chunk c = w.getChunkFromBlockCoords(this.x, this.z);
        DeepDataManager manager = new DeepDataManager();
        net.minecraft.nbt.NBTTagCompound nbt = new net.minecraft.nbt.NBTTagCompound();
        manager.writeChunkToNBT(c, nbt);
        Chunk back = new Chunk(w, CX, CZ);
        manager.readChunkFromNBT(back, nbt);
        java.nio.ByteBuffer buffer = java.nio.ByteBuffer.allocate(manager.maxPacketSize())
            .order(java.nio.ByteOrder.BIG_ENDIAN);
        manager.writeToBuffer(c, 0xFFFF, true, buffer);
        buffer.flip();
        int size = buffer.remaining();
        Chunk received = new Chunk(w, CX, CZ);
        manager.readFromBuffer(received, 0xFFFF, true, buffer);
        String disk = differences(c, back), packet = differences(c, received);
        this.check.check(
            "sections above Y 255 and below 0 survive the disk and the network",
            disk.isEmpty() && packet.isEmpty() && nbt.getByte("V") == 2 && buffer.remaining() == 0,
            "format " + nbt.getByte("V") + ", packet " + size + " bytes; disk [" + disk + "] packet [" + packet + "]");
        w.setBlockToAir(this.x, 310, this.z);
    }

    private static String differences(Chunk a, Chunk b) {
        ExtendedBlockStorage[] left = ((IDeepChunk) a).bellow$peekDeepSections();
        ExtendedBlockStorage[] right = ((IDeepChunk) b).bellow$peekDeepSections();
        if (left == null || right == null) return "no sections";
        int blocks = 0, light = 0;
        for (int slot = 0; slot < left.length; slot++) {
            if (left[slot] == null) continue;
            if (right[slot] == null) return "section in slot " + slot + " lost";
            for (int i = 0; i < 4096; i++) {
                int bx = i & 15, by = i >> 8, bz = i >> 4 & 15;
                if (left[slot].getBlockByExtId(bx, by, bz) != right[slot].getBlockByExtId(bx, by, bz)
                    || left[slot].getExtBlockMetadata(bx, by, bz) != right[slot].getExtBlockMetadata(bx, by, bz))
                    blocks++;
                if (left[slot].getExtSkylightValue(bx, by, bz) != right[slot].getExtSkylightValue(bx, by, bz)
                    || left[slot].getExtBlocklightValue(bx, by, bz) != right[slot].getExtBlocklightValue(bx, by, bz))
                    light++;
            }
        }
        return blocks + light == 0 ? "" : blocks + " blocks, " + light + " light values";
    }

    /** A chunk saved before sun light went below 0: an open shaft that is dark there. */
    private void oldChunk() {
        load(this.world, OLD_CX, CZ, 4); // decorated in the 5x5 around both chunks
        DeepStages.drain(this.world);
        int sx = OLD_CX << 4, bottom = this.minY + 1; // at the border of the chunk
        this.world.setBlock(sx - 1, bottom + 2, this.z, Blocks.air, 0, 3);
        for (int y = this.world.getHeightValue(sx, this.z); y >= bottom; y--)
            this.world.setBlock(sx, y, this.z, Blocks.air, 0, 3);
        this.sky(sx, bottom, this.z);
        for (int dx = -1; dx <= 0; dx++) {
            Chunk c = this.world.getChunkFromChunkCoords(OLD_CX + dx, CZ);
            for (ExtendedBlockStorage ebs : ((IDeepChunk) c).bellow$peekDeepSections()) {
                if (ebs == null) continue;
                for (int i = 0; i < 4096; i++) ebs.setExtSkylightValue(i & 15, i >> 8, i >> 4 & 15, 0);
            }
            ((IDeepChunkInternal) c).bellow$setSkyChecked(false);
            c.heightMap[8 << 4] = dx == 0 ? 0 : c.heightMap[8 << 4];
            SkyHeights.invalidate(c);
        }
        int before = this.sky(sx, bottom, this.z);
        DeepGen.afterChunkLoad(this.world.getChunkFromChunkCoords(OLD_CX, CZ));
        boolean due = ((IDeepChunkInternal) this.world.getChunkFromChunkCoords(OLD_CX, CZ)).bellow$isSkyPending();
        DeepStages.drain(this.world);
        int after = this.sky(sx, bottom, this.z), across = this.sky(sx - 1, bottom + 2, this.z);
        this.check.check(
            "an open shaft of an older world receives its sun light",
            before == 0 && due
                && after == 15
                && across == 14
                && !((IDeepChunkInternal) this.world.getChunkFromChunkCoords(OLD_CX, CZ)).bellow$isSkyPending(),
            "before " + before + ", due " + due + ", after " + after + ", in the next chunk " + across);
    }

    // ------------------------------------------------------------------ blocks and commands

    private void mechanics() {
        WorldServer w = this.world;
        int bx = this.x + 3, bz = this.z + 3;
        // a sapling over the old ceiling and one below 0
        String trees = "";
        boolean grown = true;
        for (int y : new int[] { 254, 300, this.minY + 6 }) {
            for (int dy = 0; dy <= 9; dy++) for (int dz = -3; dz <= 3; dz++)
                for (int dx = -3; dx <= 3; dx++) w.setBlock(bx + dx, y + dy, bz + dz, Blocks.air, 0, 2);
            w.setBlock(bx, y - 1, bz, Blocks.dirt, 0, 2);
            boolean ok = new net.minecraft.world.gen.feature.WorldGenTrees(true)
                .generate(w, new java.util.Random(3), bx, y, bz);
            Block leaf = w.getBlock(bx, y + 4, bz);
            trees += " Y " + y + ": " + ok + " " + Block.blockRegistry.getNameForObject(leaf);
            grown &= ok && leaf != Blocks.air;
            for (int dy = -1; dy <= 9; dy++) for (int dz = -3; dz <= 3; dz++)
                for (int dx = -3; dx <= 3; dx++) w.setBlock(bx + dx, y + dy, bz + dz, Blocks.air, 0, 2);
        }
        boolean tooHigh = new net.minecraft.world.gen.feature.WorldGenTrees(true)
            .generate(w, new java.util.Random(3), bx, this.maxY - 3, bz);
        this.check.check(
            "trees grow at any height of the world",
            grown && !tooHigh,
            trees.trim() + "; at the ceiling " + tooHigh);

        // door: two blocks
        w.setBlock(bx, 299, bz, Blocks.stone, 0, 2);
        w.setBlock(bx, this.maxY - 2, bz, Blocks.stone, 0, 2);
        boolean door = Blocks.wooden_door.canPlaceBlockAt(w, bx, 300, bz);
        boolean doorTop = Blocks.wooden_door.canPlaceBlockAt(w, bx, this.maxY - 1, bz);
        w.setBlockToAir(bx, 299, bz);
        w.setBlockToAir(bx, this.maxY - 2, bz);
        this.check
            .check("a door fits below the ceiling only", door && !doorTop, "Y 300 " + door + ", Y 319 " + doorTop);

        // pistons: along the lowest layer, over Y 255, out of the world
        String pistons = this.piston(bx, this.minY, bz, 5) + this.piston(bx, 280, bz, 1) + this.piston(bx, 255, bz, 1);
        String out = this.piston(bx, this.minY, bz, 0) + this.piston(bx, this.maxY - 1, bz, 1);
        this.check.check(
            "pistons push along the lowest layer and above Y 255, not out of the world",
            pistons.equals("+++") && out.equals("--"),
            "inside " + pistons + ", outwards " + out);

        // beacon with its base at the floor
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
            w.setBlock(this.x + dx, this.minY, this.z + dz, Blocks.iron_block, 0, 2);
        }
        w.setBlock(this.x, this.minY + 1, this.z, Blocks.beacon, 0, 3);
        TileEntity te = w.getTileEntity(this.x, this.minY + 1, this.z);
        int levels = -1;
        if (te instanceof TileEntityBeacon) {
            try {
                java.lang.reflect.Method scan = cpw.mods.fml.relauncher.ReflectionHelper
                    .findMethod(TileEntityBeacon.class, (TileEntityBeacon) te, new String[] { "func_146003_y" });
                scan.invoke(te);
                levels = ((TileEntityBeacon) te).getLevels();
            } catch (ReflectiveOperationException e) {
                levels = -2;
            }
        }
        w.setBlockToAir(this.x, this.minY + 1, this.z);
        this.check.check("a beacon works at the bottom of a shaft", levels == 1, "levels " + levels);

        this.commands();
    }

    private String piston(int bx, int y, int bz, int side) {
        int nx = bx + net.minecraft.util.Facing.offsetsXForSide[side];
        int ny = y + net.minecraft.util.Facing.offsetsYForSide[side];
        int nz = bz + net.minecraft.util.Facing.offsetsZForSide[side];
        int fx = nx + net.minecraft.util.Facing.offsetsXForSide[side];
        int fy = ny + net.minecraft.util.Facing.offsetsYForSide[side];
        int fz = nz + net.minecraft.util.Facing.offsetsZForSide[side];
        WorldServer w = this.world;
        Block[] before = { w.getBlock(bx, y, bz), w.getBlock(nx, ny, nz), w.getBlock(fx, fy, fz) };
        w.setBlock(fx, fy, fz, Blocks.air, 0, 2);
        w.setBlock(nx, ny, nz, Blocks.stone, 0, 2);
        w.setBlock(bx, y, bz, Blocks.piston, side, 2);
        int px = 2 * bx - nx, py = 2 * y - ny, pz = 2 * bz - nz; // power behind it
        Block behind = w.getBlock(px, py, pz);
        w.setBlock(px, py, pz, Blocks.redstone_block, 0, 2);
        Blocks.piston.onNeighborBlockChange(w, bx, y, bz, Blocks.redstone_block); // queues the push, if it can
        try {
            cpw.mods.fml.relauncher.ReflectionHelper.findMethod(WorldServer.class, w, new String[] { "func_147488_Z" })
                .invoke(w);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        // the block that was in front is being moved: it is a piston extension one further
        boolean moved = w.getBlock(fx, fy, fz) != Blocks.air || w.getBlock(nx, ny, nz) != Blocks.stone;
        if (ny < this.minY || ny >= this.maxY) moved = w.getBlockMetadata(bx, y, bz) != side;
        w.setBlock(fx, fy, fz, before[2], 0, 2);
        w.setBlock(nx, ny, nz, before[1], 0, 2);
        w.setBlock(bx, y, bz, before[0], 0, 2);
        w.setBlock(px, py, pz, behind, 0, 2);
        return moved ? "+" : "-";
    }

    private void commands() {
        ChunkCoordinates spawn = this.world.getSpawnPoint();
        ChunkCoordinates kept = new ChunkCoordinates(spawn.posX, spawn.posY, spawn.posZ);
        String result = "";
        boolean ok = true;
        for (int y : new int[] { this.minY + 5, 310 }) {
            try {
                new net.minecraft.command.server.CommandSetDefaultSpawnpoint().processCommand(
                    net.minecraft.server.MinecraftServer.getServer(),
                    new String[] { Integer.toString(kept.posX), Integer.toString(y), Integer.toString(kept.posZ) });
            } catch (RuntimeException e) {
                result += " " + e;
            }
            int now = this.world.getSpawnPoint().posY;
            result += " " + y + ": " + now;
            ok &= now == y;
        }
        this.world.setSpawnLocation(kept.posX, kept.posY, kept.posZ);
        this.check.check("/setworldspawn takes the heights of the world", ok, result.trim());
    }

    // ------------------------------------------------------------------ reload

    private void markers() {
        load(this.world, MARK_CX, CZ, 1);
        int mx = (MARK_CX << 4) + 4;
        this.world.setBlock(mx, 280, this.z, Blocks.chest, 0, 3);
        TileEntity te = this.world.getTileEntity(mx, 280, this.z);
        if (te instanceof TileEntityChest)
            ((TileEntityChest) te).setInventorySlotContents(0, new ItemStack(Blocks.dirt, 9));
        this.world.setBlock(mx, 319, this.z, Blocks.wool, 3, 3);
        for (int y = this.world.getHeightValue(mx + 2, this.z); y > this.minY; y--)
            this.world.setBlock(mx + 2, y, this.z, Blocks.air, 0, 3);
        this.sky(mx, 300, this.z);
        this.check.check("height markers written", te instanceof TileEntityChest, String.valueOf(te));
    }

    /** In a new process: what {@link #markers} left. */
    public static void verify(WorldServer world, int minY, BukkitProbe.Check check) {
        if (BellowAPI.getMaxY(world) <= 256) return;
        load(world, MARK_CX, CZ, 1);
        int mx = (MARK_CX << 4) + 4, mz = (CZ << 4) + 8;
        TileEntity te = world.getTileEntity(mx, 280, mz);
        ItemStack stack = te instanceof TileEntityChest ? ((TileEntityChest) te).getStackInSlot(0) : null;
        boolean wool = world.getBlock(mx, 319, mz) == Blocks.wool && world.getBlockMetadata(mx, 319, mz) == 3;
        check.check(
            "blocks and tile entities above Y 255 persisted",
            wool && stack != null && stack.stackSize == 9,
            "wool " + wool + ", chest " + te + " " + stack);
        int height = world.getHeightValue(mx + 2, mz), top = world.getHeightValue(mx, mz);
        int light = world.getSavedLightValue(EnumSkyBlock.Sky, mx + 2, minY + 1, mz);
        int shade = world.getSavedLightValue(EnumSkyBlock.Sky, mx, 318, mz);
        check.check(
            "heights and sun light outside Y 0..255 persisted",
            height == minY + 1 && top == 320 && light == 15 && shade == 14,
            "shaft height " + height
                + ", light at its bottom "
                + light
                + "; column height "
                + top
                + ", under it "
                + shade);
    }
}
