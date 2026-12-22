package com.akashiic.bellow.mixin.early.common;

import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenHugeTrees;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.world.LegacyGeneration;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/** The space check of the 2x2 trees; see {@link MixinWorldGenTrees_Deep}. */
@Mixin(value = WorldGenHugeTrees.class, priority = 1100)
public abstract class MixinWorldGenHugeTrees_Deep {

    @Expression("256")
    @ModifyExpressionValue(method = "func_150536_b", at = @At("MIXINEXTRAS:EXPRESSION"), require = 0)
    private int bellow$ceiling(int height, @Local(argsOnly = true) World world) {
        return LegacyGeneration.active() ? height : BellowAPI.getMaxY(world);
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y >= 1")
    @ModifyExpressionValue(method = "func_150536_b", at = @At("MIXINEXTRAS:EXPRESSION"), require = 0)
    private boolean bellow$aboveFloor(boolean original, @Local(argsOnly = true) World world,
        @Local(argsOnly = true, ordinal = 1) int y) {
        return original || !LegacyGeneration.active() && y >= BellowAPI.getMinY(world) + 1;
    }

    // the free space check of each layer: if (layer >= 0 && layer < 256); layers start at y
    @Expression("? >= 0")
    @ModifyExpressionValue(
        method = "func_150536_b",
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
