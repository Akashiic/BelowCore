package com.akashiic.bellow.mixin.early.common;

import java.util.Random;

import net.minecraft.world.SpawnerAnimals;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.akashiic.bellow.world.SpawnHeights;
import com.llamalad7.mixinextras.sugar.Local;

/**
 * Hodgepodge's {@code optimizeMobSpawning} (on by default) overwrites {@code findChunksForSpawning} and picks the
 * height in a method of its own, starting at 0: {@code func_151350_a} is never called and nothing spawned below 0.
 * Only applied together with Hodgepodge's mixin; the priority puts it after that one (900).
 */
@Mixin(value = SpawnerAnimals.class, priority = 1100)
public abstract class MixinSpawnerAnimals_DeepHodgepodge {

    @Dynamic("Added by Hodgepodge's MixinSpawnerAnimals_optimizeSpawning")
    @Redirect(
        method = "hodgepodge$getRandomPosInChunk",
        at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I", ordinal = 2),
        remap = false,
        require = 1)
    private int bellow$spawnHeight(Random random, int bound, World world, int chunkX, int chunkZ,
        @Local(ordinal = 2) int x, @Local(ordinal = 3) int z) {
        return SpawnHeights.pick(random, bound, world, x, z);
    }
}
