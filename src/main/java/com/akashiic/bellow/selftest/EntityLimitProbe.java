package com.akashiic.bellow.selftest;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.akashiic.bellow.api.BellowAPI;

/**
 * Entities and dropped items of mods that carry their own bottom or top of the world (found by a bytecode scan of the
 * pack: {@code posY} compared with 0, 255, 256 or -64). One tick below 0 and above 256 must not kill or move them
 * unless the same tick does so at Y 100. The general probe creates entities by name and misses most of these.
 */
final class EntityLimitProbe {

    private static final String[] ENTITIES = { "Reika.ChromatiCraft.Entity.EntityAurora",
        "Reika.ChromatiCraft.Entity.EntityLumaBurst",
        "Reika.ChromatiCraft.Items.Tools.ItemDataCrystal$EntityDataCrystal",
        "Reika.ReactorCraft.Entities.EntityNuclearWaste", "xreliquary.entities.EntityKrakenSlime",
        "com.gildedgames.the_aether.entities.passive.mountable.EntityParachute", "CoroUtil.entity.block.MovingBlock",
        "mekanism.common.entity.EntityBalloon" };
    private static final String ENDER_EYE = "Reika.ChromatiCraft.Items.ItemT2EnderEye";
    private static final int CONTROL_Y = 100;

    private EntityLimitProbe() {}

    /** Adds PASS/INFO/FINDING lines to {@code out}; returns the number of findings. */
    static int run(WorldServer world, int x, int z, List<String> out) {
        List<Integer> heights = new ArrayList<>();
        heights.add(BellowAPI.getMinY(world) + 4);
        heights.add(-20);
        if (BellowAPI.getMaxY(world) > 256) heights.add(BellowAPI.getMaxY(world) - 20);
        int findings = 0;
        for (String name : ENTITIES) findings += check(world, x, z, name, null, heights, out);
        for (Object o : Item.itemRegistry) {
            if (o.getClass()
                .getName()
                .equals(ENDER_EYE)) findings += check(world, x, z, ENDER_EYE, (Item) o, heights, out);
        }
        return findings;
    }

    private static int check(WorldServer world, int x, int z, String name, Item item, List<Integer> heights,
        List<String> out) {
        String control = tick(world, x, CONTROL_Y, z, name, item);
        if (control == null) return 0; // mod not installed
        int findings = 0;
        for (int y : heights) {
            String r = tick(world, x, y, z, name, item);
            if (r.equals(control)) {
                out.add((r.equals("stays") ? "PASS" : "INFO") + " entity limit " + name + " at Y " + y + ": " + r);
            } else {
                findings++;
                out.add("FINDING entity limit " + name + " at Y " + y + ": " + r + ", at Y 100: " + control);
            }
        }
        return findings;
    }

    /** What one update does to the entity: "stays", "dies", "moves" or an exception; null if its class is absent. */
    private static String tick(WorldServer world, int x, int y, int z, String name, Item item) {
        Class<?> c;
        try {
            c = Class.forName(name);
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 2; dy++)
            for (int dz = -1; dz <= 1; dz++) world.setBlock(x + dx, y + dy, z + dz, Blocks.air, 0, 2);
        try {
            Entity e = item != null ? new EntityItem(world, x + 0.5D, y, z + 0.5D, new ItemStack(item))
                : (Entity) c.getConstructor(World.class)
                    .newInstance(world);
            if (item == null && e instanceof EntityItem)
                ((EntityItem) e).setEntityItemStack(new ItemStack(Items.stick));
            e.setPosition(x + 0.5D, y + 0.25D, z + 0.5D);
            e.motionX = 0.05D;
            e.onUpdate();
            if (e.isDead) return "dies";
            return Math.abs(e.posY - y - 0.25D) > 0.75D || Math.abs(e.motionY) > 0.75D ? "moves" : "stays";
        } catch (Throwable t) {
            Throwable cause = t.getCause() == null ? t : t.getCause();
            return cause.getClass()
                .getName();
        }
    }
}
