package com.akashiic.bellow.mixin.late.angelica;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.akashiic.bellow.compat.angelica.AngelicaFloor;

/** Light lookups clamp Y to 0..255: clamp to the bounds of the world instead. */
@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.compat.mojang.CompatMathHelper", remap = false)
public abstract class MixinCompatMathHelper_Deep {

    @Inject(method = "clampHeight(I)I", at = @At("HEAD"), cancellable = true, require = 1)
    private static void bellow$clamp(int y, CallbackInfoReturnable<Integer> cir) {
        if ((y & ~255) == 0) return;
        cir.setReturnValue(Math.max(AngelicaFloor.current(), Math.min(y, AngelicaFloor.ceiling() - 1)));
    }
}
