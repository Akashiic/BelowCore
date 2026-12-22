package com.akashiic.bellow.compat.bukkit;

import java.lang.reflect.Method;

import net.minecraft.world.World;

import com.akashiic.bellow.AkashicBellow;
import com.akashiic.bellow.api.BellowAPI;

/**
 * Crucible only: publishes the limits of each server world as the system properties
 * {@code akashicbellow.floor.<Bukkit world name>} and {@code akashicbellow.ceiling.<Bukkit world name>}, read by
 * plugin-side patches (the WorldEdit agent) that cannot see mod classes from their own class loader. Absent means the
 * vanilla limit (floor 0, top block 255).
 */
public final class BukkitFloors {

    public static final String PREFIX = "akashicbellow.floor.";
    /** Highest block Y (inclusive), only for worlds that reach above 255. */
    public static final String TOP_PREFIX = "akashicbellow.ceiling.";
    private static final String CRAFT_WORLD = "org.bukkit.craftbukkit.v1_7_R4.CraftWorld";
    private static boolean warned;

    private BukkitFloors() {}

    public static void publish(World world) {
        String name = bukkitName(world);
        if (name == null) return;
        int minY = BellowAPI.getMinY(world);
        if (minY < 0) System.setProperty(PREFIX + name, Integer.toString(minY));
        else System.clearProperty(PREFIX + name);
        int maxY = BellowAPI.getMaxY(world);
        if (maxY > 256) System.setProperty(TOP_PREFIX + name, Integer.toString(maxY - 1));
        else System.clearProperty(TOP_PREFIX + name);
    }

    /** The CraftWorld name: CraftBukkit adds a no-argument accessor returning the CraftWorld to every World. */
    public static String bukkitName(World world) {
        try {
            for (Method m : world.getClass()
                .getMethods()) {
                if (m.getParameterTypes().length != 0 || !m.getReturnType()
                    .getName()
                    .equals(CRAFT_WORLD)) continue;
                Object craft = m.invoke(world);
                if (craft != null) return (String) craft.getClass()
                    .getMethod("getName")
                    .invoke(craft);
            }
            warn("no CraftWorld for " + world.provider.dimensionId, null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            warn("cannot read the Bukkit name of dimension " + world.provider.dimensionId, e);
        }
        return null;
    }

    private static void warn(String message, Throwable t) {
        if (warned) return;
        warned = true;
        AkashicBellow.LOG.warn("Bukkit floor not published ({}); WorldEdit keeps Y 0 as its floor", message, t);
    }
}
