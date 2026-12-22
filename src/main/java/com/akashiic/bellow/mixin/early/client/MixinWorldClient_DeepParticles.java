package com.akashiic.bellow.mixin.early.client;

import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/**
 * "depthsuspend" particles appear at {@code rand(8) > y}, which would fill every deep cave. Modern versions have none:
 * worlds with deep layers neither.
 */
@Mixin(value = WorldClient.class, priority = 1100)
public abstract class MixinWorldClient_DeepParticles {

    @ModifyExpressionValue(
        method = "doVoidFogParticles(III)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldProvider;getWorldHasVoidParticles()Z"),
        require = 1,
        allow = 1)
    private boolean bellow$noVoidParticles(boolean original) {
        return original && !BellowAPI.isExtended((World) (Object) this);
    }
}
