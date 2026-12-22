package com.akashiic.bellow.mixin.early.common;

import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenBigMushroom;
import net.minecraft.world.gen.feature.WorldGenCanopyTree;
import net.minecraft.world.gen.feature.WorldGenForest;
import net.minecraft.world.gen.feature.WorldGenSavannaTree;
import net.minecraft.world.gen.feature.WorldGenSwamp;
import net.minecraft.world.gen.feature.WorldGenTaiga1;
import net.minecraft.world.gen.feature.WorldGenTaiga2;
import net.minecraft.world.gen.feature.WorldGenTrees;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.world.LegacyGeneration;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/**
 * Saplings: trees grow from one block above the floor of the world to its top. The generators keep the limits of the
 * old
 * world while they run in the legacy population, where nothing is written outside Y 0..255.
 */
@Mixin(
    value = { WorldGenTrees.class, WorldGenForest.class, WorldGenSwamp.class, WorldGenTaiga1.class,
        WorldGenTaiga2.class, WorldGenSavannaTree.class, WorldGenCanopyTree.class, WorldGenBigMushroom.class },
    priority = 1100)
public abstract class MixinWorldGenTrees_Deep {

    @Expression("256")
    @ModifyExpressionValue(
        method = "generate(Lnet/minecraft/world/World;Ljava/util/Random;III)Z",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 0)
    private int bellow$ceiling(int height, @Local(argsOnly = true) World world) {
        return LegacyGeneration.active() ? height : BellowAPI.getMaxY(world);
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y >= 1")
    @ModifyExpressionValue(
        method = "generate(Lnet/minecraft/world/World;Ljava/util/Random;III)Z",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 0)
    private boolean bellow$aboveFloor(boolean original, @Local(argsOnly = true) World world,
        @Local(argsOnly = true, ordinal = 1) int y) {
        return original || !LegacyGeneration.active() && y >= BellowAPI.getMinY(world) + 1;
    }

    // the free space check of each layer: if (layer >= 0 && layer < 256); layers start at y
    @Expression("? >= 0")
    @ModifyExpressionValue(
        method = "generate(Lnet/minecraft/world/World;Ljava/util/Random;III)Z",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        slice = @Slice(
            from = @At(value = "CONSTANT", args = "intValue=256", ordinal = 0),
            to = @At(value = "CONSTANT", args = "intValue=256", ordinal = 1)),
        require = 0)
    private boolean bellow$layerInWorld(boolean original, @Local(argsOnly = true) World world,
        @Local(argsOnly = true, ordinal = 1) int y) {
        return original || !LegacyGeneration.active() && y > BellowAPI.getMinY(world);
    }
}
