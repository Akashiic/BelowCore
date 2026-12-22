package com.akashiic.bellow.mixin.early.client;

import net.minecraft.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/** Client positions of entities below 0. */
@Mixin(Entity.class)
public abstract class MixinEntity_DeepClient {

    /**
     * A position from the server that touches blocks is pushed up to the highest top among them, searched from 0.0:
     * below 0 no top is higher, and items, TNT and falling blocks jumped to Y 0. (The first 0.0 of the method is an
     * argument of {@code contract}.)
     */
    @ModifyConstant(
        method = "setPositionAndRotation2",
        constant = @Constant(doubleValue = 0.0D, ordinal = 1),
        require = 1)
    private double bellow$highestTopFrom(double zero) {
        return ((Entity) (Object) this).boundingBox.minY < 0.0D ? Double.NEGATIVE_INFINITY : zero;
    }

    /** The first position of the player is raised out of blocks only while it is inside the world. */
    @Definition(id = "posY", field = "Lnet/minecraft/entity/Entity;posY:D")
    @Expression("this.posY > @(0.0)")
    @ModifyExpressionValue(method = "preparePlayerToSpawn", at = @At("MIXINEXTRAS:EXPRESSION"), require = 1, allow = 1)
    private double bellow$insideWorld(double zero) {
        return BellowAPI.getMinY(((Entity) (Object) this).worldObj);
    }
}
