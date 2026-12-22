package com.akashiic.bellow.mixin.late.buildcraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;

import com.akashiic.bellow.compat.buildcraft.ZoneHeight;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/**
 * A robot with a work zone tries random blocks of it, {@code y = rand.nextInt(255)}: never one below 0. The Y is drawn
 * from the layers of the world being searched instead.
 */
@Pseudo
@Mixin(targets = "buildcraft.robotics.ZoneChunk", remap = false)
public abstract class MixinZoneChunk_Deep {

    @ModifyConstant(method = "getRandomBlockIndex", constant = @Constant(intValue = 255), require = 1, allow = 1)
    private int bellow$layers(int layers) {
        return layers + ZoneHeight.extraLayers();
    }

    @ModifyExpressionValue(
        method = "getRandomBlockIndex",
        at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I", ordinal = 0, remap = false),
        slice = @Slice(from = @At(value = "CONSTANT", args = "intValue=255")),
        require = 1,
        allow = 1)
    private int bellow$fromFloor(int y) {
        return y + ZoneHeight.floor();
    }
}
