package com.akashiic.bellow.compat.dragonapi;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import net.minecraft.block.Block;
import net.minecraft.world.chunk.Chunk;

/**
 * DragonAPI asks {@code BlockStopsPrecipitationEvent} in {@code Chunk.getPrecipitationHeight} whether a block stops
 * rain
 * (ChromatiCraft listens to it). BelowCore answers that method itself, so it asks the same question. Load this class
 * only with DragonAPI present.
 */
public final class RainEvent {

    private static final MethodHandle FIRE;

    static {
        try {
            FIRE = MethodHandles.publicLookup()
                .findStatic(
                    Class.forName("Reika.DragonAPI.Instantiable.Event.BlockStopsPrecipitationEvent"),
                    "fire",
                    MethodType.methodType(boolean.class, Chunk.class, Block.class, int.class, int.class, int.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private RainEvent() {}

    /** @param x and {@code z} are inside the chunk, as DragonAPI passes them */
    public static boolean stops(Chunk chunk, Block block, int x, int y, int z) {
        try {
            return (boolean) FIRE.invokeExact(chunk, block, x, y, z);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }
}
