package com.akashiic.bellow.mixin.early.common;

import java.util.Random;

import net.minecraft.world.SpawnerAnimals;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.akashiic.bellow.world.SpawnHeights;
import com.llamalad7.mixinextras.sugar.Local;

/**
 * Spawn attempts pick {@code y = rand(topFilledSegment + 15)}; the modern rule reaches down to the floor. Hodgepodge
 * replaces the caller of this method: see {@link MixinSpawnerAnimals_DeepHodgepodge}.
 */
@Mixin(value = SpawnerAnimals.class, priority = 1100)
public abstract class MixinSpawnerAnimals_Deep {

    @Redirect(
        method = "func_151350_a(Lnet/minecraft/world/World;II)Lnet/minecraft/world/ChunkPosition;",
        at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I", ordinal = 2),
        require = 1)
    private static int bellow$spawnHeight(Random random, int bound, World world, int chunkX, int chunkZ,
        @Local(ordinal = 2) int x, @Local(ordinal = 3) int z) {
        return SpawnHeights.pick(random, bound, world, x, z);
    }
}
