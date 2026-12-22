package com.akashiic.bellow.world;

import net.minecraft.world.World;

/** A view of a world that keeps its world to itself in vanilla ({@link net.minecraft.world.ChunkCache}). */
public interface IWorldHolder {

    World bellow$getWorld();
}
