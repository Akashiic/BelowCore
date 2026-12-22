package com.akashiic.bellow.mixin.early.common;

import net.minecraft.pathfinding.PathNavigate;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/**
 * PathNavigate casts heights to int, which rounds towards 0, while PathFinder uses floor: below 0 the mob's own height
 * never matched the height of its path points and it stood still. Rounding down first changes nothing above 0.
 */
@Mixin(PathNavigate.class)
public abstract class MixinPathNavigate_Deep {

    // getPathableYPos: feet in water (twice), feet on the ground; removeSunnyPath: the block at the feet
    @Expression("(int) @(?)")
    @ModifyExpressionValue(
        method = { "getPathableYPos", "removeSunnyPath" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 4,
        allow = 4)
    private double bellow$floorFeet(double y) {
        return Math.floor(y);
    }

    @Expression("(int) @(?)")
    @ModifyExpressionValue(
        method = { "getPathToXYZ", "tryMoveToXYZ" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 2,
        allow = 2)
    private double bellow$floorGoal(double y) {
        return Math.floor(y);
    }
}
