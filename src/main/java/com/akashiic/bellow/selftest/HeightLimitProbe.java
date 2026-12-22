package com.akashiic.bellow.selftest;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.core.limits.HeightLimitTransformer;

/**
 * The limits of {@code height_limits.txt} in the running game: every class of the list that is installed must load,
 * pass the JVM's verifier with its changes and match the list. Then one mod with code of its own is exercised, the
 * IC2 explosion, which keeps an array indexed by Y.
 */
public final class HeightLimitProbe {

    private HeightLimitProbe() {}

    public static void run(WorldServer world, BukkitProbe.Check check) {
        List<String> broken = new ArrayList<>();
        List<String> clientOnly = new ArrayList<>();
        int loaded = 0, absent = 0;
        ClassLoader loader = HeightLimitProbe.class.getClassLoader();
        for (String name : new TreeSet<>(HeightLimitTransformer.classes())) {
            try {
                // getDeclaredMethods links the class, which runs the verifier, but does not initialize it
                Class.forName(name, false, loader)
                    .getDeclaredMethods();
                loaded++;
            } catch (ClassNotFoundException e) {
                absent++;
            } catch (NoClassDefFoundError e) {
                clientOnly.add(name); // refers to a class this side or this pack does not have
            } catch (Throwable e) {
                broken.add(name + ": " + e);
            }
        }
        check.check(
            "mods' own height limits: every class of the list loads and verifies",
            broken.isEmpty(),
            loaded + " loaded, "
                + absent
                + " not installed, not loadable on this side: "
                + clientOnly
                + ", broken: "
                + broken);
        check.check(
            "mods' own height limits: every line of the list fits the installed mod",
            HeightLimitTransformer.PROBLEMS.isEmpty(),
            HeightLimitTransformer.PROBLEMS.toString());
        if (cpw.mods.fml.common.Loader.isModLoaded("IC2")) {
            explosion(world, -40, check);
            explosion(world, BellowAPI.getMinY(world) + 3, check);
        }
    }

    private static void explosion(WorldServer world, int y, BukkitProbe.Check check) {
        int x = (3120 << 4) + 8, z = (3120 << 4) + 8;
        for (int cx = 3119; cx <= 3121; cx++) for (int cz = 3119; cz <= 3121; cz++) world.getChunkProvider()
            .loadChunk(cx, cz);
        int minY = BellowAPI.getMinY(world);
        for (int dx = -3; dx <= 3; dx++) for (int dy = -3; dy <= 3; dy++)
            for (int dz = -3; dz <= 3; dz++) if (y + dy > minY) world.setBlock(x + dx, y + dy, z + dz, Blocks.dirt, 0, 2);
        String error = null;
        try {
            Class<?> type = Class.forName("ic2.core.ExplosionIC2");
            Object explosion = type
                .getConstructor(
                    World.class,
                    Entity.class,
                    double.class,
                    double.class,
                    double.class,
                    float.class,
                    float.class)
                .newInstance(world, null, x + 0.5, y + 0.5, z + 0.5, 4.0F, 0.0F);
            type.getMethod("doExplosion")
                .invoke(explosion);
        } catch (ReflectiveOperationException | LinkageError e) {
            error = String.valueOf(e.getCause() != null ? e.getCause() : e);
        }
        int gone = 0;
        for (int dx = -3; dx <= 3; dx++) for (int dy = -3; dy <= 3; dy++) for (int dz = -3; dz <= 3; dz++)
            if (y + dy > minY && world.isAirBlock(x + dx, y + dy, z + dz)) gone++;
        check.check(
            "IC2 explosion destroys blocks at Y " + y,
            error == null && gone > 20,
            gone + " blocks gone, exception " + error);
    }
}
