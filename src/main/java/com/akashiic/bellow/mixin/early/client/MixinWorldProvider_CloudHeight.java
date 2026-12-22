package com.akashiic.bellow.mixin.early.client;

import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.BellowConfig;
import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * Clouds of worlds that go above Y 256 are at Y 192, as in 1.18+. Only the default height changes: a provider with its
 * own
 * height keeps it, and Angelica's slider still moves it.
 */
@Mixin(value = WorldProvider.class, priority = 1100)
public abstract class MixinWorldProvider_CloudHeight {

    @Shadow
    public World worldObj;

    @ModifyReturnValue(method = "getCloudHeight()F", at = @At("RETURN"), require = 0)
    private float bellow$highClouds(float height) {
        return height == 128.0F && BellowConfig.highClouds
            && this.worldObj != null
            && BellowAPI.getMaxY(this.worldObj) > 256 ? 192.0F : height;
    }
}
