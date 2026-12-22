package com.akashiic.bellow.mixin.late.dragonapi;

import net.minecraft.world.chunk.Chunk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.akashiic.bellow.world.SkyHeights;

/**
 * DragonAPI replaces the body of {@code Chunk.canBlockSeeTheSky} with this event (ChromatiCraft listens to it). When no
 * listener decides, the answer came from {@code heightMap}, which BelowCore keeps within 0..256: an open shaft below 0
 * and any block above 256 got the wrong one.
 */
@Pseudo
@Mixin(targets = "Reika.DragonAPI.Instantiable.Event.CanSeeSkyEvent", remap = false)
public abstract class MixinCanSeeSkyEvent_Deep {

    @Inject(method = "defaultResult", at = @At("HEAD"), cancellable = true, require = 1)
    private static void bellow$trueHeight(Chunk chunk, int x, int y, int z, CallbackInfoReturnable<Boolean> cir) {
        if (SkyHeights.applies(chunk.worldObj)) cir.setReturnValue(y >= SkyHeights.get(chunk, x, z));
    }
}
