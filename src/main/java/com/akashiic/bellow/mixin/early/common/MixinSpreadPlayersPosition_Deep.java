package com.akashiic.bellow.mixin.early.common;

import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/**
 * {@code /spreadplayers} looks for the ground from Y 256 down to 1 (257 for none): search the whole world. The second
 * method
 * tests the block at the top of the world.
 */
@Mixin(targets = "net.minecraft.command.CommandSpreadPlayers$Position", priority = 1100)
public abstract class MixinSpreadPlayersPosition_Deep {

    @Expression("256")
    @ModifyExpressionValue(
        method = { "func_111092_a", "func_111098_b" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 0)
    private int bellow$fromCeiling(int height, @Local(argsOnly = true) World world) {
        return BellowAPI.getMaxY(world);
    }

    @Expression("257")
    @ModifyExpressionValue(method = "func_111092_a", at = @At("MIXINEXTRAS:EXPRESSION"), require = 0)
    private int bellow$none(int none, @Local(argsOnly = true) World world) {
        return BellowAPI.getMaxY(world) + 1;
    }

    // for (int k = 256; k > 0; --k); k is the third int local
    @Definition(id = "k", local = @Local(type = int.class, ordinal = 2))
    @Expression("k > 0")
    @ModifyExpressionValue(method = "func_111092_a", at = @At("MIXINEXTRAS:EXPRESSION"), require = 0)
    private boolean bellow$toFloor(boolean original, @Local(argsOnly = true) World world,
        @Local(type = int.class, ordinal = 2) int k) {
        int floor = BellowAPI.getMinY(world);
        return floor < 0 ? k >= floor : original;
    }
}
