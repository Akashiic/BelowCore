package com.akashiic.bellow.mixin.early.common;

import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.akashiic.bellow.api.BellowAPI;

/**
 * Outer section lookup for the vanilla {@code Chunk.getSavedLightValue}. Not applied when ArchaicFix's Phosphor
 * overwrites that method (see {@code common.MixinChunk_DeepLightPhosphor}).
 * <p>
 * A missing section answers what vanilla does: full sky light where its column sees the sky.
 */
@Mixin(value = Chunk.class, priority = 1100)
public abstract class MixinChunk_DeepLightVanilla {

    @Redirect(
        method = "getSavedLightValue(Lnet/minecraft/world/EnumSkyBlock;III)I",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/world/chunk/Chunk;storageArrays:[Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;",
            args = "array=get",
            ordinal = 0),
        require = 1)
    private ExtendedBlockStorage bellow$read(ExtendedBlockStorage[] array, int index) {
        return (index & ~15) == 0 ? array[index] : BellowAPI.getOuterSection((Chunk) (Object) this, index);
    }
}
