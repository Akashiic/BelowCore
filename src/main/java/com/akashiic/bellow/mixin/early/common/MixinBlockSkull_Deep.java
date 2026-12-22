package com.akashiic.bellow.mixin.early.common;

import net.minecraft.block.BlockSkull;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/** A wither is built from two blocks above the floor of the world ({@code y >= 2}). */
@Mixin(value = BlockSkull.class, priority = 1100)
public abstract class MixinBlockSkull_Deep {

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y >= 2")
    @ModifyExpressionValue(method = "func_149965_a", at = @At("MIXINEXTRAS:EXPRESSION"), require = 0)
    private boolean bellow$witherHeight(boolean original, @Local(argsOnly = true) World world,
        @Local(argsOnly = true, ordinal = 1) int y) {
        return y >= BellowAPI.getMinY(world) + 2;
    }
}
