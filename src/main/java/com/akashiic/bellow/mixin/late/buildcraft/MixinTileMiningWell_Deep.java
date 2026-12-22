package com.akashiic.bellow.mixin.late.buildcraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.compat.HeightLimits;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/**
 * {@code general.miningDepth} goes up to 256, which is also the default and means "the whole world". A lower value was
 * chosen by the server owner and stays as it is.
 */
@Pseudo
@Mixin(targets = "buildcraft.factory.TileMiningWell", remap = false)
public abstract class MixinTileMiningWell_Deep {

    @ModifyExpressionValue(
        method = { "updateEntity", "func_145845_h" },
        at = @At(value = "FIELD", target = "Lbuildcraft/BuildCraftFactory;miningDepth:I", remap = false),
        require = 1)
    private int bellow$miningDepth(int depth) {
        return depth < 256 ? depth : depth + HeightLimits.extraLayers(this);
    }
}
