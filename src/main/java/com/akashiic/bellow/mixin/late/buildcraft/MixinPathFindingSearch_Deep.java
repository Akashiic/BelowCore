package com.akashiic.bellow.mixin.late.buildcraft;

import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.akashiic.bellow.compat.buildcraft.ZoneHeight;

/** Tells {@link MixinZoneChunk_Deep} which world the robot is searching. Searches run on a thread of their own. */
@Pseudo
@Mixin(targets = "buildcraft.core.lib.utils.PathFindingSearch", remap = false)
public abstract class MixinPathFindingSearch_Deep {

    @Shadow
    @Final
    private World world;

    @Inject(method = "iterateSearch", at = @At("HEAD"), require = 1)
    private void bellow$enter(int iterations, CallbackInfo ci) {
        ZoneHeight.SEARCHED.set(this.world);
    }

    @Inject(method = "iterateSearch", at = @At("RETURN"), require = 1)
    private void bellow$leave(int iterations, CallbackInfo ci) {
        ZoneHeight.SEARCHED.remove();
    }
}
