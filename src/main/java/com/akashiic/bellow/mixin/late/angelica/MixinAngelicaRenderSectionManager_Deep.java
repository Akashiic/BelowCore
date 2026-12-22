package com.akashiic.bellow.mixin.late.angelica;

import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.compat.angelica.AngelicaFloor;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/**
 * Celeritas allocates render sections for {@code [minSection, maxSection)} of every column. Use the bounds of
 * the world, and report outer sections as empty or not from their storage (vanilla code would read
 * {@code storageArrays}).
 */
@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.rendering.celeritas.AngelicaRenderSectionManager", remap = false)
public abstract class MixinAngelicaRenderSectionManager_Deep {

    @ModifyArg(
        method = "create",
        at = @At(
            value = "INVOKE",
            target = "Lcom/gtnewhorizons/angelica/rendering/celeritas/AngelicaRenderSectionManager;<init>"),
        index = 4,
        require = 1,
        allow = 1)
    private static int bellow$minSection(int minSection, @Local(argsOnly = true) WorldClient world) {
        int floor = BellowAPI.getMinY(world);
        return floor < 0 ? Math.min(minSection, floor >> 4) : minSection;
    }

    @ModifyArg(
        method = "create",
        at = @At(
            value = "INVOKE",
            target = "Lcom/gtnewhorizons/angelica/rendering/celeritas/AngelicaRenderSectionManager;<init>"),
        index = 5,
        require = 1,
        allow = 1)
    private static int bellow$maxSection(int maxSection, @Local(argsOnly = true) WorldClient world) {
        return Math.max(maxSection, BellowAPI.getMaxY(world) >> 4);
    }

    // flushBiomeRebuilds: for (int cy = 0; cy < world.getHeight() >> 4; cy++)
    @ModifyExpressionValue(
        method = "flushBiomeRebuilds",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/WorldClient;getHeight()I", remap = true),
        require = 1,
        allow = 1)
    private int bellow$biomesToCeiling(int height) {
        return Math.max(height, AngelicaFloor.ceiling());
    }

    @Definition(id = "cy", local = @Local(type = int.class, ordinal = 3))
    @Expression("cy = @(0)")
    @ModifyExpressionValue(method = "flushBiomeRebuilds", at = @At("MIXINEXTRAS:EXPRESSION"), require = 1, allow = 1)
    private int bellow$biomesFromFloor(int zero) {
        return Math.min(zero, AngelicaFloor.current() >> 4);
    }

    @Inject(method = "isSectionVisuallyEmpty(III)Z", at = @At("HEAD"), cancellable = true, require = 1)
    private void bellow$deepEmpty(int x, int y, int z, CallbackInfoReturnable<Boolean> cir) {
        if ((y & ~15) == 0) return;
        WorldClient world = net.minecraft.client.Minecraft.getMinecraft().theWorld;
        if (world == null) {
            cir.setReturnValue(true);
            return;
        }
        Chunk chunk = world.getChunkFromChunkCoords(x, z);
        ExtendedBlockStorage ebs = chunk.isEmpty() ? null : BellowAPI.getOuterSection(chunk, y);
        cir.setReturnValue(ebs == null || ebs.isEmpty());
    }
}
