package com.akashiic.bellow.mixin.early.client;

import net.minecraft.entity.EntityLivingBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/** In a chunk the client does not have yet, entities sink slowly while above the bottom of the world, not Y 0. */
@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase_DeepClient {

    @Definition(id = "posY", field = "Lnet/minecraft/entity/EntityLivingBase;posY:D")
    @Expression("this.posY > @(0.0)")
    @ModifyExpressionValue(method = "moveEntityWithHeading", at = @At("MIXINEXTRAS:EXPRESSION"), require = 1, allow = 1)
    private double bellow$aboveFloor(double zero) {
        return BellowAPI.getMinY(((EntityLivingBase) (Object) this).worldObj);
    }
}
