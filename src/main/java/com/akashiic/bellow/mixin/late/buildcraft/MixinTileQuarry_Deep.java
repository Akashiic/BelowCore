package com.akashiic.bellow.mixin.late.buildcraft;

import net.minecraft.tileentity.TileEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * What the quarry needs besides its floor, which {@code height_limits.txt} lowers.
 */
@Pseudo
@Mixin(targets = "buildcraft.builders.TileQuarry", remap = false)
public abstract class MixinTileQuarry_Deep {

    /**
     * The head sweeps each layer in a zigzag chosen by {@code y % 2} and {@code x % 2 == y % 2}. For an odd Y below 0
     * the remainder is -1, no row matched and the head went back empty after every row.
     */
    @Expression("? % 2")
    @ModifyExpressionValue(
        method = "createColumnVisitList",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 3,
        allow = 3)
    private int bellow$parity(int remainder) {
        return Math.abs(remainder);
    }

    /** The range counted the distance from the frame down to Y 0: players next to a deep dig got no updates. */
    @ModifyReturnValue(method = "getNetworkUpdateRange", at = @At("RETURN"), require = 1)
    private int bellow$updateRange(int range) {
        return range - BellowAPI.getMinY(((TileEntity) (Object) this).getWorldObj());
    }
}
