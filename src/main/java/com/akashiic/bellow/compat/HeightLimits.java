package com.akashiic.bellow.compat;

import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.world.IWorldHolder;

/**
 * Called from the code of other mods, where {@link com.akashiic.bellow.core.limits.HeightLimitTransformer} replaced a
 * hardcoded world limit. Both answers are 0 for a world without extra layers, and for anything whose world is unknown.
 */
public final class HeightLimits {

    private HeightLimits() {}

    /** Lowest block layer of the world the object belongs to: 0, or negative. */
    public static int floor(Object of) {
        return BellowAPI.getMinY(world(of));
    }

    /** How many layers the world has above Y 255: 0, or positive. */
    public static int aboveVanilla(Object of) {
        return BellowAPI.getMaxY(world(of)) - 256;
    }

    /** How many layers the world has besides the 256 vanilla ones. */
    public static int extraLayers(Object of) {
        return aboveVanilla(of) + belowZero(of);
    }

    /** How far below 0 the world goes: 0, or positive. */
    public static int belowZero(Object of) {
        return -BellowAPI.getMinY(world(of));
    }

    private static World world(Object of) {
        if (of instanceof World) return (World) of;
        if (of instanceof TileEntity) return ((TileEntity) of).getWorldObj();
        if (of instanceof Entity) return ((Entity) of).worldObj;
        if (of instanceof ChunkCache) return ((IWorldHolder) of).bellow$getWorld();
        if (of instanceof Chunk) return ((Chunk) of).worldObj;
        return null;
    }
}
