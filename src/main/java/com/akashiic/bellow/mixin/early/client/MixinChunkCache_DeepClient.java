package com.akashiic.bellow.mixin.early.client;

import net.minecraft.world.ChunkCache;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/**
 * Light lookups of the vanilla chunk mesher. Both methods start with
 * {@code if (y < 0) y = 0; if (y >= 256) y = 255; if (y >= 0 && y < 256 && ...)}. Both tests compile to the same
 * {@code iflt} jump, so the expression {@code y < 0} matches twice per method; the clamp value is the third target.
 */
@Mixin(value = ChunkCache.class, priority = 1100)
public abstract class MixinChunkCache_DeepClient {

    @Shadow
    protected World worldObj;

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y < 0")
    @ModifyExpressionValue(
        method = { "getSkyBlockTypeBrightness(Lnet/minecraft/world/EnumSkyBlock;III)I",
            "getSpecialBlockBrightness(Lnet/minecraft/world/EnumSkyBlock;III)I" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 4,
        allow = 4)
    private boolean bellow$below(boolean original, @Local(argsOnly = true, ordinal = 1) int y) {
        return y < BellowAPI.getMinY(this.worldObj);
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y = @(0)")
    @ModifyExpressionValue(
        method = { "getSkyBlockTypeBrightness(Lnet/minecraft/world/EnumSkyBlock;III)I",
            "getSpecialBlockBrightness(Lnet/minecraft/world/EnumSkyBlock;III)I" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 2,
        allow = 2)
    private int bellow$clamp(int zero) {
        return BellowAPI.getMinY(this.worldObj);
    }

    // y >= 256 and y < 256
    @Expression("256")
    @ModifyExpressionValue(
        method = { "getSkyBlockTypeBrightness(Lnet/minecraft/world/EnumSkyBlock;III)I",
            "getSpecialBlockBrightness(Lnet/minecraft/world/EnumSkyBlock;III)I" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 4,
        allow = 4)
    private int bellow$ceiling(int height) {
        return BellowAPI.getMaxY(this.worldObj);
    }

    @Expression("255")
    @ModifyExpressionValue(
        method = { "getSkyBlockTypeBrightness(Lnet/minecraft/world/EnumSkyBlock;III)I",
            "getSpecialBlockBrightness(Lnet/minecraft/world/EnumSkyBlock;III)I" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 2,
        allow = 2)
    private int bellow$clampTop(int top) {
        return BellowAPI.getMaxY(this.worldObj) - 1;
    }
}
