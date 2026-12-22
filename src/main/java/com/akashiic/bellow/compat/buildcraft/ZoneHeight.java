package com.akashiic.bellow.compat.buildcraft;

import net.minecraft.world.World;

import com.akashiic.bellow.compat.HeightLimits;

/** The world a BuildCraft robot is searching on this thread: a BuildCraft zone does not know its world. */
public final class ZoneHeight {

    public static final ThreadLocal<World> SEARCHED = new ThreadLocal<>();

    private ZoneHeight() {}

    public static int floor() {
        return HeightLimits.floor(SEARCHED.get());
    }

    public static int extraLayers() {
        return HeightLimits.extraLayers(SEARCHED.get());
    }
}
