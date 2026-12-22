package com.akashiic.bellow.mixin.early.common;

import net.minecraft.block.BlockVine;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/** Vines climb to the top layer ({@code y < 255}) and hang down to the floor of the world ({@code y > 1}). */
@Mixin(value = BlockVine.class, priority = 1100)
public abstract class MixinBlockVine_Deep {

    @Expression("255")
    @ModifyExpressionValue(
        method = "updateTick(Lnet/minecraft/world/World;IIILjava/util/Random;)V",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 0)
    private int bellow$climb(int top, @Local(argsOnly = true) World world) {
        return BellowAPI.getMaxY(world) - 1;
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y > 1")
    @ModifyExpressionValue(
        method = "updateTick(Lnet/minecraft/world/World;IIILjava/util/Random;)V",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 0)
    private boolean bellow$hang(boolean original, @Local(argsOnly = true) World world,
        @Local(argsOnly = true, ordinal = 1) int y) {
        int floor = BellowAPI.getMinY(world);
        return floor < 0 ? y > floor : original;
    }
}
