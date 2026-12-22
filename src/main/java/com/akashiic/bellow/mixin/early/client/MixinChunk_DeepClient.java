package com.akashiic.bellow.mixin.early.client;

import net.minecraft.world.chunk.Chunk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.akashiic.bellow.world.SkyHeights;

/**
 * The client computes the heights of a received chunk itself ({@code fillChunk}); ChunkAPI has read the sections
 * outside Y 0..255 by then.
 */
@Mixin(value = Chunk.class, priority = 1100)
public abstract class MixinChunk_DeepClient {

    @Inject(method = "generateHeightMap()V", at = @At("HEAD"), cancellable = true, require = 1)
    private void bellow$generateHeights(CallbackInfo ci) {
        Chunk self = (Chunk) (Object) this;
        if (!SkyHeights.applies(self.worldObj)) return;
        SkyHeights.generate(self);
        ci.cancel();
    }
}
