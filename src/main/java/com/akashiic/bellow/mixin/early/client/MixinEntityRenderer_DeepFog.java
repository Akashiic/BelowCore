package com.akashiic.bellow.mixin.early.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/**
 * Near the bottom of the world the fog colour fades to black: measured from the floor instead of from Y 0. The void fog
 * of 1.7.10 is left out of worlds with deep layers, as in modern versions.
 */
@Mixin(value = EntityRenderer.class, priority = 1100)
public abstract class MixinEntityRenderer_DeepFog {

    @Shadow
    @Final
    private Minecraft mc;

    // double d0 = interpolatedY * provider.getVoidFogYFactor(); (first double local of the method)
    @ModifyVariable(
        method = "updateFogColor(F)V",
        at = @At(value = "STORE", ordinal = 0),
        ordinal = 0,
        require = 1,
        allow = 1)
    private double bellow$voidFromFloor(double d0) {
        if (this.mc.theWorld == null) return d0;
        int floor = BellowAPI.getMinY(this.mc.theWorld);
        return floor == 0 ? d0 : d0 - floor * this.mc.theWorld.provider.getVoidFogYFactor();
    }

    // the fog that closes in near the bottom of the world does not exist in 1.8+
    @ModifyExpressionValue(
        method = "setupFog(IF)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldProvider;getWorldHasVoidParticles()Z"),
        require = 1,
        allow = 1)
    private boolean bellow$noVoidFog(boolean original) {
        return original && !BellowAPI.isExtended(this.mc.theWorld);
    }
}
