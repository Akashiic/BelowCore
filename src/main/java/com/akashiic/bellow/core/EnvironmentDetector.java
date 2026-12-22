package com.akashiic.bellow.core;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import net.minecraft.launchwrapper.Launch;

/** Early (coremod-time) detection of mods whose mixins change the shape of our targets. */
public final class EnvironmentDetector {

    private static final String ARCHAIC_ENGINE = "org.embeddedt.archaicfix.lighting.world.lighting.LightingEngine";

    /** The second name since Hodgepodge 2.8 (the TEOF server has 2.8.10). */
    private static final String[] HODGEPODGE_SPAWNER = {
        "com.mitchej123.hodgepodge.mixins.early.minecraft.MixinSpawnerAnimals_optimizeSpawning",
        "com.mitchej123.hodgepodge.mixins.early.minecraft.world.MixinSpawnerAnimals_optimizeSpawning" };

    /** Present on Crucible (and Thermos/Cauldron) servers. */
    public static final String CRAFTBUKKIT_SERVER = "org.bukkit.craftbukkit.v1_7_R4.CraftServer";

    private EnvironmentDetector() {}

    public static boolean classExists(String name) {
        try {
            return Launch.classLoader.getClassBytes(name) != null;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * ArchaicFix applies its Phosphor mixins when {@code enablePhosphor} is true (default) and Supernova is absent.
     * Read the flag from its config file: ArchaicFix may not have loaded its config yet.
     */
    public static boolean isPhosphorActive(Set<String> loadedCoreMods) {
        if (!classExists(ARCHAIC_ENGINE)) return false;
        if (loadedCoreMods.contains("com.mitchej123.supernova.core.SupernovaCore")) return false;
        return readFlag("config/archaicfix.cfg", "enablePhosphor");
    }

    /**
     * Hodgepodge replaces the natural spawner when {@code optimizeMobSpawning} is true (default); versions without that
     * mixin keep vanilla's.
     */
    public static boolean isHodgepodgeSpawnerActive() {
        return (classExists(HODGEPODGE_SPAWNER[0]) || classExists(HODGEPODGE_SPAWNER[1]))
            && readFlag("config/hodgepodge.cfg", "optimizeMobSpawning");
    }

    /** A boolean of a Forge config file that defaults to true (also when the file or the entry do not exist yet). */
    private static boolean readFlag(String path, String name) {
        File cfg = new File(Launch.minecraftHome, path);
        if (!cfg.isFile()) return true;
        String prefix = "B:" + name + "=";
        try (BufferedReader in = new BufferedReader(
            new InputStreamReader(new FileInputStream(cfg), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                line = line.trim();
                if (line.startsWith(prefix)) return Boolean.parseBoolean(
                    line.substring(prefix.length())
                        .trim());
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + cfg, e);
        }
        return true;
    }
}
