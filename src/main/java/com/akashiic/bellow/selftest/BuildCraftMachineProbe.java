package com.akashiic.bellow.selftest;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidHandler;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.compat.buildcraft.ZoneHeight;

/**
 * BuildCraft machines working through Y 0 down to the floor of the world. The machines are the real blocks, with a
 * full battery, updated here in a loop. By reflection: BuildCraft is not a dependency.
 */
public final class BuildCraftMachineProbe {

    private interface Probe {

        void run() throws ReflectiveOperationException;
    }

    private final WorldServer world;
    private final BukkitProbe.Check check;
    private final int minY;

    private BuildCraftMachineProbe(WorldServer world, BukkitProbe.Check check) {
        this.world = world;
        this.check = check;
        this.minY = BellowAPI.getMinY(world);
    }

    public static void run(WorldServer world, BukkitProbe.Check check) {
        BuildCraftMachineProbe p = new BuildCraftMachineProbe(world, check);
        for (int cx = 3107; cx <= 3114; cx++) for (int cz = 3107; cz <= 3113; cz++) world.getChunkProvider()
            .loadChunk(cx, cz);
        // BuildCraft's block cache follows World.markBlockForUpdate, which setBlock calls only in chunks that are
        // populated, lit and ticked, as a player's chunks are
        int ready = 0;
        for (int cx = 3109; cx <= 3112; cx++) for (int cz = 3109; cz <= 3111; cz++) {
            Chunk chunk = world.getChunkFromChunkCoords(cx, cz);
            chunk.func_150804_b(false);
            if (chunk.func_150802_k()) ready++;
        }
        check.check("BuildCraft test chunks are ready", ready == 12, ready + " of 12");
        long time = world.getTotalWorldTime();
        p.guard("mining well", p::miningWell);
        p.guard("quarry", p::quarryOrder);
        p.guard("quarry at work", p::quarryAtWork);
        p.guard("pump", p::pump);
        p.guard("flood gate", p::floodGate);
        p.guard("robot path", p::robotPath);
        p.guard("robot zone", p::robotZone);
        p.guard("filler patterns", p::fillerPatterns);
        world.getWorldInfo()
            .incrementTotalWorldTime(time);
    }

    private void guard(String name, Probe probe) {
        try {
            probe.run();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            StringBuilder where = new StringBuilder();
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            for (int i = 0; i < Math.min(4, cause.getStackTrace().length); i++) where.append(" <- ")
                .append(cause.getStackTrace()[i]);
            this.check.check("BuildCraft " + name, false, cause + where.toString());
        }
    }

    // ------------------------------------------------------------------ machines

    /** Digs one column from Y 3 to the bedrock and leaves its pipe there; the pipe goes when the well does. */
    private void miningWell() throws ReflectiveOperationException {
        int x = (3110 << 4) + 3, z = (3110 << 4) + 3;
        this.fill(x, this.minY + 1, z, x, 2, z, Blocks.stone);
        this.world.setBlock(x, this.minY, z, Blocks.bedrock, 0, 2);
        TileEntity well = this.place(block("buildcraft.BuildCraftFactory", "miningWellBlock"), x, 3, z, 0);
        Block pipe = block("buildcraft.BuildCraftFactory", "plainPipeBlock");
        for (int i = 0; i < 40000 && this.world.getBlock(x, this.minY + 1, z) != pipe; i++) this.power(well);
        int deepest = 3;
        while (this.world.getBlock(x, deepest - 1, z) == pipe) deepest--;
        this.world.setBlockToAir(x, 3, z);
        int left = 0;
        for (int y = this.minY; y < 3; y++) if (this.world.getBlock(x, y, z) == pipe) left++;
        this.check.check(
            "BuildCraft mining well digs to the floor and takes its pipe back",
            deepest == this.minY + 1 && left == 0,
            "deepest pipe at Y " + deepest + ", pipes left after removal: " + left);
    }

    /** The blocks the quarry picks, all of them, in the order it picks them: the head must not jump across a layer. */
    private void quarryOrder() throws ReflectiveOperationException {
        int x = (3110 << 4) + 8, z = (3110 << 4) + 24;
        TileEntity quarry = this.quarry(x, 2, z);
        Object box = field(quarry, "box");
        int x0 = (Integer) field(box, "xMin") + 1, x1 = (Integer) field(box, "xMax") - 1;
        int z0 = (Integer) field(box, "zMin") + 1, z1 = (Integer) field(box, "zMax") - 1;
        this.fill(x0, this.minY + 1, z0, x1, 1, z1, Blocks.stone);
        this.fill(x0, this.minY, z0, x1, this.minY, z1, Blocks.bedrock);
        this.fill(x0, 2, z0, x1, 6, z1, Blocks.air);
        Method findTarget = quarry.getClass()
            .getMethod("findTarget", boolean.class);
        int expected = (x1 - x0 + 1) * (z1 - z0 + 1) * (1 - this.minY);
        int dug = 0, lowest = 2, jumps = 0, px = 0, py = 99, pz = 0;
        while (dug <= expected && (Boolean) findTarget.invoke(quarry, true)) {
            int tx = (Integer) field(quarry, "targetX"), ty = (Integer) field(quarry, "targetY") - 1,
                tz = (Integer) field(quarry, "targetZ");
            this.world.setBlock(tx, ty, tz, Blocks.air, 0, 2);
            if (ty == py && Math.abs(tx - px) + Math.abs(tz - pz) > 1) jumps++;
            px = tx;
            py = ty;
            pz = tz;
            lowest = Math.min(lowest, ty);
            dug++;
        }
        this.world.setBlockToAir(x, 2, z);
        this.check.check(
            "BuildCraft quarry digs every layer down to the floor without going back and forth",
            dug == expected && lowest == this.minY + 1 && jumps == 0,
            dug + " of " + expected + " blocks, lowest Y " + lowest + ", jumps inside a layer: " + jumps);
    }

    /** A quarry that really builds its frame, moves and digs, in a pit that leaves it only the last layers. */
    private void quarryAtWork() throws ReflectiveOperationException {
        int x = (3111 << 4) + 12, z = (3110 << 4) + 24, top = -6;
        for (int y = top - 1; y <= top + 5; y++) this.fill(x - 7, y, z - 13, x + 7, y, z + 1, Blocks.air);
        TileEntity quarry = this.quarry(x, top, z);
        Object box = field(quarry, "box");
        int x0 = (Integer) field(box, "xMin") + 1, x1 = (Integer) field(box, "xMax") - 1;
        int z0 = (Integer) field(box, "zMin") + 1, z1 = (Integer) field(box, "zMax") - 1;
        this.fill(x0, this.minY + 3, z0, x1, top - 1, z1, Blocks.air);
        this.fill(x0, this.minY + 1, z0, x1, this.minY + 2, z1, Blocks.stone);
        this.fill(x0, this.minY, z0, x1, this.minY, z1, Blocks.bedrock);
        Method hasWork = quarry.getClass()
            .getMethod("hasWork");
        int ticks = 0;
        while (ticks < 40000 && (Boolean) hasWork.invoke(quarry)) {
            this.power(quarry);
            ticks++;
        }
        int left = 0;
        for (int bx = x0; bx <= x1; bx++) for (int bz = z0; bz <= z1; bz++)
            for (int y = this.minY + 1; y <= this.minY + 2; y++) if (!this.world.isAirBlock(bx, y, bz)) left++;
        Object stage = field(quarry, "stage");
        this.world.setBlockToAir(x, top, z);
        this.check.check(
            "BuildCraft quarry at work below Y 0 finishes at the floor",
            left == 0 && stage.toString()
                .equals("DONE"),
            left + " blocks left after " + ticks + " ticks, stage " + stage);
    }

    /** Lowers its tube from Y 2 to a pool at the bottom of the world. */
    private void pump() throws ReflectiveOperationException {
        int x = (3109 << 4) + 6, z = (3109 << 4) + 6, pool = this.minY + 2;
        this.fill(x - 2, pool - 1, z - 2, x + 2, pool + 1, z + 2, Blocks.stone);
        this.fill(x - 1, pool, z - 1, x + 1, pool, z + 1, Blocks.lava);
        this.fill(x, pool + 1, z, x, 1, z, Blocks.air);
        TileEntity pump = this.place(block("buildcraft.BuildCraftFactory", "pumpBlock"), x, 2, z, 0);
        FluidStack got = null;
        int ticks = 0;
        for (; ticks < 60000 && (got == null || got.amount < 1000); ticks++) {
            this.power(pump);
            got = ((IFluidHandler) pump).drain(ForgeDirection.UP, 16000, false);
        }
        this.world.setBlockToAir(x, 2, z);
        this.check.check(
            "BuildCraft pump reaches a pool at the floor",
            got != null && got.amount >= 1000 && got.getFluid() == FluidRegistry.LAVA,
            (got == null ? "nothing"
                : got.amount + " mB of "
                    + got.getFluid()
                        .getName())
                + " after "
                + ticks
                + " ticks, pool at Y "
                + pool);
    }

    /** The same room below 0 and at Y 100. */
    private void floodGate() throws ReflectiveOperationException {
        int below = this.flood(-12), control = this.flood(100);
        this.check.check(
            "BuildCraft flood gate fills a room below Y 0 as it does above",
            below == control && below > 9,
            below + " of 27 sources, " + control + " at Y 100");
    }

    private int flood(int y) throws ReflectiveOperationException {
        int x = (3109 << 4) + 6, z = (3111 << 4) + 6;
        this.fill(x - 2, y - 4, z - 2, x + 2, y + 1, z + 2, Blocks.stone);
        this.fill(x - 1, y - 3, z - 1, x + 1, y - 1, z + 1, Blocks.air);
        TileEntity gate = this.place(block("buildcraft.BuildCraftFactory", "floodGateBlock"), x, y, z, 0);
        int sources = 0;
        for (int i = 0; i < 20000 && sources < 27; i++) {
            ((IFluidHandler) gate).fill(ForgeDirection.UP, new FluidStack(FluidRegistry.LAVA, 2000), true);
            gate.updateEntity();
            if (i % 16 != 0) continue;
            sources = 0;
            for (int bx = x - 1; bx <= x + 1; bx++)
                for (int bz = z - 1; bz <= z + 1; bz++) for (int by = y - 3; by < y; by++) {
                    // block ticks do not run here: let the lava the gate placed settle, as its first tick would
                    if (this.world.getBlock(bx, by, bz) == Blocks.flowing_lava
                        && this.world.getBlockMetadata(bx, by, bz) == 0) {
                        this.world.setBlock(bx, by, bz, Blocks.lava, 0, 2);
                    }
                    if (this.world.getBlock(bx, by, bz) == Blocks.lava) sources++;
                }
        }
        this.world.setBlockToAir(x, y, z);
        this.fill(x - 1, y - 3, z - 1, x + 1, y - 1, z + 1, Blocks.stone);
        return sources;
    }

    // ------------------------------------------------------------------ robots, filler

    private void robotPath() throws ReflectiveOperationException {
        int x = (3111 << 4) + 4, z = (3109 << 4) + 4;
        this.fill(x - 1, -30, z - 1, x + 5, 3, z + 1, Blocks.stone);
        this.fill(x, -29, z, x + 4, -29, z, Blocks.air); // a corridor below 0 with a shaft up through Y 0
        this.fill(x + 4, -29, z, x + 4, 2, z, Blocks.air);
        Class<?> index = Class.forName("buildcraft.api.core.BlockIndex");
        Constructor<?> at = index.getConstructor(int.class, int.class, int.class);
        Class<?> type = Class.forName("buildcraft.core.lib.utils.PathFinding");
        Object path = type.getConstructor(World.class, index, index)
            .newInstance(this.world, at.newInstance(x + 4, 2, z), at.newInstance(x, -29, z));
        type.getMethod("iterate", int.class)
            .invoke(path, 20000);
        List<?> steps = (List<?>) type.getMethod("getResult")
            .invoke(path);
        this.check.check(
            "BuildCraft robot finds its way from Y 2 to Y -29",
            steps != null && steps.size() >= 31,
            steps == null ? "no path" : steps.size() + " steps");
    }

    private void robotZone() throws ReflectiveOperationException {
        Class<?> type = Class.forName("buildcraft.robotics.ZoneChunk");
        Object zone = type.getConstructor()
            .newInstance();
        Method set = type.getMethod("set", int.class, int.class, boolean.class);
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) set.invoke(zone, x, z, true);
        int[] outside = this.range(type, zone);
        ZoneHeight.SEARCHED.set(this.world);
        int[] inside;
        try {
            inside = this.range(type, zone);
        } finally {
            ZoneHeight.SEARCHED.remove();
        }
        this.check.check(
            "BuildCraft robot zone covers the layers of the world",
            inside[0] == this.minY && inside[1] == BellowAPI.getMaxY(this.world) - 2
                && outside[0] == 0
                && outside[1] == 254, // the original draws 0..254
            "Y " + inside[0] + ".." + inside[1] + ", with no world known " + outside[0] + ".." + outside[1]);
    }

    private int[] range(Class<?> type, Object zone) throws ReflectiveOperationException {
        Method random = type.getMethod("getRandomBlockIndex", Random.class);
        Random rand = new Random(1);
        int[] range = { Integer.MAX_VALUE, Integer.MIN_VALUE };
        for (int i = 0; i < 20000; i++) {
            int y = (Integer) field(random.invoke(zone, rand), "y");
            range[0] = Math.min(range[0], y);
            range[1] = Math.max(range[1], y);
        }
        return range;
    }

    /** "Flatten" and "horizon" start one block under the box: they took Y 0 for any box below it. */
    private void fillerPatterns() throws ReflectiveOperationException {
        Object registry = Class.forName("buildcraft.api.filler.FillerManager")
            .getField("registry")
            .get(null);
        Class<?> boxType = Class.forName("buildcraft.core.Box");
        Object box = boxType.getConstructor(int.class, int.class, int.class, int.class, int.class, int.class)
            .newInstance(0, -30, 0, 4, -26, 4);
        Class<?> parameter = Class.forName("buildcraft.api.statements.IStatementParameter");
        int[] size = new int[2];
        String[] names = { "flatten", "horizon" };
        for (int i = 0; i < 2; i++) {
            Object pattern = Class.forName("buildcraft.api.filler.IFillerRegistry")
                .getMethod("getPattern", String.class)
                .invoke(registry, "buildcraft:" + names[i]);
            Object template = pattern.getClass()
                .getMethod(
                    "getTemplate",
                    boxType,
                    World.class,
                    Array.newInstance(parameter, 0)
                        .getClass())
                .invoke(pattern, box, this.world, Array.newInstance(parameter, 0));
            size[i] = (Integer) field(template, "sizeY");
        }
        int top = BellowAPI.getMaxY(this.world);
        this.check.check(
            "BuildCraft filler patterns start below a box at Y -30",
            size[0] == 6 && size[1] == top + 31 + 1,
            "flatten " + size[0] + " layers, horizon " + size[1]);
    }

    // ------------------------------------------------------------------ helpers

    private TileEntity quarry(int x, int y, int z) throws ReflectiveOperationException {
        // facing south: the area lies to the north of the machine
        TileEntity quarry = this.place(block("buildcraft.BuildCraftBuilders", "quarryBlock"), x, y, z, 3);
        quarry.getClass()
            .getMethod("createUtilsIfNeeded")
            .invoke(quarry);
        return quarry;
    }

    private TileEntity place(Block block, int x, int y, int z, int meta) {
        this.world.setBlock(x, y, z, block, meta, 3);
        TileEntity tile = this.world.getTileEntity(x, y, z);
        if (tile == null) throw new IllegalStateException("no tile entity for " + block + " at Y " + y);
        return tile;
    }

    /** One tick of the machine, with a full battery. Its timers read the world's clock. */
    private void power(TileEntity machine) throws ReflectiveOperationException {
        this.world.getWorldInfo()
            .incrementTotalWorldTime(this.world.getTotalWorldTime() + 1);
        // from the superclass: the machine's own class may name an interface of a mod that is not installed
        Object battery = Class.forName("buildcraft.core.lib.block.TileBuildCraft")
            .getMethod("getBattery")
            .invoke(machine);
        battery.getClass()
            .getMethod("setEnergy", int.class)
            .invoke(
                battery,
                battery.getClass()
                    .getMethod("getMaxEnergyStored")
                    .invoke(battery));
        machine.updateEntity();
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) this.world.setBlock(x, y, z, block, 0, 2);
    }

    private static Block block(String owner, String name) throws ReflectiveOperationException {
        return (Block) Class.forName(owner)
            .getField(name)
            .get(null);
    }

    private static Object field(Object of, String name) throws ReflectiveOperationException {
        for (Class<?> c = of.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(of);
            } catch (NoSuchFieldException e) {
                // look in the superclass
            }
        }
        throw new NoSuchFieldException(of.getClass() + "." + name);
    }
}
