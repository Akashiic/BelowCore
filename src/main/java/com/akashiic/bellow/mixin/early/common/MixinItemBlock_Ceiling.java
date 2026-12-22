package com.akashiic.bellow.mixin.early.common;

import net.minecraft.item.ItemBlock;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/**
 * {@code if (y == 255 && material.isSolid()) return false;}: solid blocks may not be placed in the top layer. In a
 * taller
 * world Y 255 is a height like any other, and the top layer takes any block, as in 1.18+.
 */
@Mixin(value = ItemBlock.class, priority = 1100)
public abstract class MixinItemBlock_Ceiling {

    @Expression("255")
    @ModifyExpressionValue(
        method = "onItemUse(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;IIIIFFF)Z",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private int bellow$noSolidLimit(int top, @Local(argsOnly = true) World world) {
        return BellowAPI.getMaxY(world) > 256 ? Integer.MIN_VALUE : top;
    }
}
