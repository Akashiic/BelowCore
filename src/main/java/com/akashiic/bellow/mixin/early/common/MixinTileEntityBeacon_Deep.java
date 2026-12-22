package com.akashiic.bellow.mixin.early.common;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBeacon;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.world.Ceiling;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/** The beacon looks for its base down to the floor of the world and gives its effect up to the top. */
@Mixin(value = TileEntityBeacon.class, priority = 1100)
public abstract class MixinTileEntityBeacon_Deep {

    // axisalignedbb.maxY = this.worldObj.getHeight();
    @ModifyExpressionValue(
        method = "func_146000_x()V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getHeight()I"),
        require = 0)
    private int bellow$ceiling(int height) {
        return Ceiling.raise(((TileEntity) (Object) this).getWorldObj(), height);
    }

    // int k = this.yCoord - j; if (k < 0) break;
    @Definition(id = "k", local = @Local(type = int.class, ordinal = 2))
    @Expression("k < 0")
    @ModifyExpressionValue(method = "func_146003_y()V", at = @At("MIXINEXTRAS:EXPRESSION"), require = 0)
    private boolean bellow$belowFloor(boolean original, @Local(type = int.class, ordinal = 2) int k) {
        return k < BellowAPI.getMinY(((TileEntity) (Object) this).getWorldObj());
    }
}
