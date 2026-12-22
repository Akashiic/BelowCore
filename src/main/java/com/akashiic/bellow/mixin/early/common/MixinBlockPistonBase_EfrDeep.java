package com.akashiic.bellow.mixin.early.common;

import net.minecraft.block.BlockPistonBase;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.world.Ceiling;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/**
 * Et Futurum Requiem replaces the pistons (slime blocks) and stops them only at {@code y == 0} and at the world
 * height, and only when there is a block to push: a piston at the lowest or highest layer put its head outside the
 * world, where Hodgepodge refuses the tile entity and the server crashes. More than 12 blocks means "cannot push".
 * {@code require = 0}: Et Futurum may be absent, or have its pistons turned off.
 */
@Mixin(value = BlockPistonBase.class, priority = 1100)
public abstract class MixinBlockPistonBase_EfrDeep {

    private static final int TOO_MANY = 13;

    @Dynamic("Et Futurum Requiem, betterPistons")
    @Inject(method = "etfuturum$getPushableBlocks", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void bellow$headOutsideWorld(CallbackInfoReturnable<Integer> cir, @Local(argsOnly = true) World world,
        @Local(argsOnly = true, ordinal = 1) int y) {
        if (y < BellowAPI.getMinY(world) || y >= BellowAPI.getMaxY(world)) cir.setReturnValue(TOO_MANY);
    }

    @Dynamic("Et Futurum Requiem, betterPistons")
    @Definition(id = "pushedY", local = @Local(type = int.class, ordinal = 10))
    @Expression("pushedY == 0")
    @ModifyExpressionValue(
        method = "etfuturum$getPushableBlocks",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        remap = false,
        require = 0)
    private boolean bellow$lowestLayer(boolean original, @Local(argsOnly = true) World world,
        @Local(type = int.class, ordinal = 10) int pushedY) {
        return pushedY == BellowAPI.getMinY(world);
    }

    @Dynamic("Et Futurum Requiem, betterPistons")
    @ModifyExpressionValue(
        method = "etfuturum$getPushableBlocks",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getHeight()I", remap = true),
        remap = false,
        require = 0)
    private int bellow$ceiling(int height, @Local(argsOnly = true) World world) {
        return Ceiling.raise(world, height);
    }
}
