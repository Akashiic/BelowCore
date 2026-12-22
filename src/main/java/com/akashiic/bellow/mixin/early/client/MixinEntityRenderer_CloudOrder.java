package com.akashiic.bellow.mixin.early.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Clouds are drawn before or after the terrain depending on the side of Y 128 the camera is on: the height of the
 * clouds
 * instead. Not applied with Angelica, which does the same.
 */
@Mixin(value = EntityRenderer.class, priority = 1100)
public abstract class MixinEntityRenderer_CloudOrder {

    @Shadow
    private Minecraft mc;

    @ModifyConstant(method = "renderWorld(FJ)V", constant = @Constant(doubleValue = 128.0D), require = 0)
    private double bellow$cloudSide(double height) {
        return this.mc.theWorld == null ? height : this.mc.theWorld.provider.getCloudHeight();
    }
}
