package com.akashiic.bellow.selftest;

import java.util.UUID;

import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.init.Blocks;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.SpawnerAnimals;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;

import com.akashiic.bellow.api.BellowAPI;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;

/**
 * Mobs below 0: the natural spawner picks heights there (whichever mod rewrote it), and mobs follow the paths they
 * find. Each check has the same run above 0 as control.
 */
public final class MobProbe {

    private static final int SPAWN_CX = 5200, WALK_CX = 5600;
    /** Chunks around the player with rooms to spawn in; the spawner itself looks at 8 on each side. */
    private static final int ROOMS = 4;

    private MobProbe() {}

    public static void run(WorldServer world, int minY, BukkitProbe.Check check) {
        spawner(world, minY, check);
        String control = walk(world, 100, 0);
        check.check("a mob follows its path (control, Y 100)", control.startsWith(ARRIVED), control);
        String deep = walk(world, minY + 20, 1);
        check.check("a mob follows its path below 0 (Y " + (minY + 20) + ")", deep.startsWith(ARRIVED), deep);
        bat(world, minY, check);
    }

    // ------------------------------------------------------------------ spawner

    /** Counts the positions the spawner proposes, and refuses them all. */
    public static final class Recorder {

        private final WorldServer world;
        int below, above, lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE, atFloor;

        Recorder(WorldServer world) {
            this.world = world;
        }

        @SubscribeEvent
        public void onCheckSpawn(LivingSpawnEvent.CheckSpawn event) {
            if (event.world != this.world) return;
            event.setResult(Event.Result.DENY);
            // groups wander a few blocks: chunks around the rooms keep their own terrain
            if (Math.abs(event.x - (SPAWN_CX << 4) - 8) > ROOMS << 4
                || Math.abs(event.z - (SPAWN_CX << 4) - 8) > ROOMS << 4) return;
            int y = (int) Math.floor(event.y);
            if (y < 0) this.below++;
            else this.above++;
            if (y == BellowAPI.getMinY(this.world)) this.atFloor++;
            this.lowest = Math.min(this.lowest, y);
            this.highest = Math.max(this.highest, y);
        }
    }

    /**
     * Columns of stone up to Y 63 with one room of air from the floor to Y -1 and another from Y 1 to 62: a uniform
     * pick over [floor, surface] proposes about as many heights below 0 as above.
     */
    @SuppressWarnings("unchecked")
    private static void spawner(WorldServer world, int minY, BukkitProbe.Check check) {
        for (int cx = SPAWN_CX - 8; cx <= SPAWN_CX + 8; cx++)
            for (int cz = SPAWN_CX - 8; cz <= SPAWN_CX + 8; cz++) world.getChunkProvider()
                .loadChunk(cx, cz);
        for (int cx = SPAWN_CX - ROOMS; cx <= SPAWN_CX + ROOMS; cx++)
            for (int cz = SPAWN_CX - ROOMS; cz <= SPAWN_CX + ROOMS; cz++)
                hollow(world.getChunkFromChunkCoords(cx, cz), minY);
        FakePlayer player = new FakePlayer(
            world,
            new GameProfile(UUID.nameUUIDFromBytes("bellow-spawn".getBytes()), "[BellowSpawn]"));
        player.setPosition((SPAWN_CX << 4) + 8, 250, (SPAWN_CX << 4) + 8);
        Recorder recorder = new Recorder(world);
        world.playerEntities.add(player);
        MinecraftForge.EVENT_BUS.register(recorder);
        try {
            SpawnerAnimals spawner = new SpawnerAnimals();
            for (int i = 0; i < 300; i++) spawner.findChunksForSpawning(world, true, false, false);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(recorder);
            world.playerEntities.remove(player);
        }
        int total = recorder.below + recorder.above;
        String detail = recorder.below + " positions below 0 and "
            + recorder.above
            + " above, Y "
            + recorder.lowest
            + ".."
            + recorder.highest;
        check.check("the natural spawner proposes positions below 0", recorder.below > 0, detail);
        double share = total == 0 ? 0 : recorder.below / (double) total;
        double expected = -minY / (double) (-minY + 63);
        check.check(
            "spawn heights are uniform from the floor to the surface of the column",
            total > 200 && Math.abs(share - expected) < 0.12 && recorder.highest <= 64 && recorder.atFloor == 0,
            String.format(
                "%.2f below 0, expected about %.2f; %d at the floor itself",
                share,
                expected,
                recorder.atFloor));
    }

    private static void hollow(Chunk chunk, int minY) {
        for (int sy = minY >> 4; sy < 16; sy++) {
            ExtendedBlockStorage section = sy < 0 ? BellowAPI.getDeepSection(chunk, sy)
                : chunk.getBlockStorageArray()[sy];
            if (section == null) continue;
            for (int i = 0; i < 4096; i++) {
                int y = (sy << 4) + (i >> 8);
                // open at the floor itself too: a pick of the lowest Y is dropped, not used
                boolean stone = y == 0 || y == 63;
                section.func_150818_a(i & 15, i >> 8, i >> 4 & 15, stone ? Blocks.stone : Blocks.air);
                section.setExtBlockMetadata(i & 15, i >> 8, i >> 4 & 15, 0);
            }
            section.removeInvalidBlocks();
        }
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
            for (int y = 63; y >= 0; y -= 63) chunk.func_150807_a(x, y, z, Blocks.stone, 0);
        // floors for the mobs to stand on, one block thick every four
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
            for (int y = minY + 3; y < 62; y += 4) chunk.func_150807_a(x, y, z, Blocks.stone, 0);
        chunk.isTerrainPopulated = true;
        chunk.isLightPopulated = true; // Hodgepodge skips chunks that still wait for light
        chunk.generateSkylightMap();
    }

    // ------------------------------------------------------------------ paths

    private static final String ARRIVED = "arrived";

    /** A corridor of stone with a bend, walked by a zombie without AI of its own. */
    private static String walk(WorldServer world, int y0, int n) {
        for (int cx = WALK_CX - 3; cx <= WALK_CX + 3; cx++)
            for (int cz = WALK_CX - 3; cz <= WALK_CX + 3; cz++) world.getChunkProvider()
                .loadChunk(cx, cz);
        int x0 = (WALK_CX << 4) + 8, z0 = (WALK_CX << 4) + 8;
        for (int x = x0 - 2; x <= x0 + 12; x++) for (int z = z0 - 2; z <= z0 + 12; z++) {
            for (int y = y0 - 1; y <= y0 + 3; y++) {
                boolean lane = z >= z0 - 1 && z <= z0 + 1 && x < x0 + 12 && x > x0 - 2
                    || x >= x0 + 8 && x <= x0 + 10 && z < z0 + 12 && z > z0 - 2;
                world.setBlock(x, y, z, lane && y >= y0 && y <= y0 + 2 ? Blocks.air : Blocks.stone, 0, 2);
            }
        }
        EntityZombie zombie = new EntityZombie(world);
        zombie.tasks.taskEntries.clear();
        zombie.targetTasks.taskEntries.clear();
        zombie.setPosition(x0 + 0.5, y0, z0 + 0.5);
        zombie.onGround = true;
        zombie.setAIMoveSpeed(0.3F);
        boolean found = zombie.getNavigator()
            .tryMoveToXYZ(x0 + 9, y0, z0 + 10, 1.0D);
        int ticks = 0;
        double left = 99;
        for (; ticks < 400 && left > 2.0; ticks++) {
            zombie.onUpdate();
            zombie.setAir(300);
            left = zombie.getDistance(x0 + 9.5, y0, z0 + 10.5);
            if (zombie.isDead) break;
        }
        String detail = String.format(
            "%s after %d ticks, %.1f blocks from the goal, at Y %.2f (path found %s)",
            left <= 2.0 ? ARRIVED : "stopped",
            ticks,
            left,
            zombie.posY,
            found);
        zombie.setDead();
        return detail;
    }

    /** Bats drop flight targets under the world: below 0 that is the floor, not Y 1. */
    private static void bat(WorldServer world, int minY, BukkitProbe.Check check) {
        int x = (WALK_CX << 4) + 8, z = (WALK_CX << 4) + 8, y = minY + 40 < 0 ? minY + 40 : minY + 10;
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++)
            for (int dy = -4; dy <= 5; dy++) world.setBlock(x + dx, y + dy, z + dz, Blocks.air, 0, 2);
        EntityBat bat = new EntityBat(world);
        bat.setPosition(x + 0.5, y, z + 0.5);
        bat.setIsBatHanging(false);
        int kept = 0, ticks = 100;
        ChunkCoordinates last = null;
        for (int i = 0; i < ticks; i++) {
            bat.setPosition(x + 0.5, y, z + 0.5);
            bat.onUpdate();
            ChunkCoordinates target = ReflectionHelper
                .getPrivateValue(EntityBat.class, bat, "spawnPosition", "field_82237_a");
            if (target != null && target == last) kept++;
            last = target;
        }
        bat.setDead();
        check.check("bats keep their flight target below 0", kept > ticks / 2, kept + " of " + ticks + " ticks");
    }
}
