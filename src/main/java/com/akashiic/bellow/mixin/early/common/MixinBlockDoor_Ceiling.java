package com.akashiic.bellow.mixin.early.common;

import net.minecraft.block.BlockDoor;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.world.Ceiling;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/** A door needs two blocks: its lower half goes up to one below the top. */
@Mixin(value = BlockDoor.class, priority = 1100)
public abstract class MixinBlockDoor_Ceiling {

    @ModifyExpressionValue(
        method = "canPlaceBlockAt(Lnet/minecraft/world/World;III)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getHeight()I"),
        require = 0)
    private int bellow$ceiling(int height, @Local(argsOnly = true) World world) {
        return Ceiling.raise(world, height);
    }
}
