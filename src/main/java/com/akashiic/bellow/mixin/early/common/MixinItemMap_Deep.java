package com.akashiic.bellow.mixin.early.common;

import net.minecraft.item.ItemMap;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/** A map looks for the first block with a colour below the surface, down to the floor of the world in open shafts. */
@Mixin(value = ItemMap.class, priority = 1100)
public abstract class MixinItemMap_Deep {

    // l4 = chunk.getHeightValue(..) + 1; if (l4 > 1) { do { --l4; .. } while (no colour && l4 > 0); if (l4 > 0 && ..
    @Definition(id = "l4", local = @Local(type = int.class, ordinal = 19))
    @Expression("l4 > 1")
    @ModifyExpressionValue(
        method = "updateMapData(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;Lnet/minecraft/world/storage/MapData;)V",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 0)
    private boolean bellow$hasGround(boolean original, @Local(argsOnly = true) World world,
        @Local(type = int.class, ordinal = 19) int l4) {
        return l4 > BellowAPI.getMinY(world) + 1;
    }

    @Definition(id = "l4", local = @Local(type = int.class, ordinal = 19))
    @Expression("l4 > 0")
    @ModifyExpressionValue(
        method = "updateMapData(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;Lnet/minecraft/world/storage/MapData;)V",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 0)
    private boolean bellow$aboveFloor(boolean original, @Local(argsOnly = true) World world,
        @Local(type = int.class, ordinal = 19) int l4) {
        return l4 > BellowAPI.getMinY(world);
    }
}
