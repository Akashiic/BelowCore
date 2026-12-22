package com.akashiic.bellow.mixin.early.common;

import net.minecraft.entity.passive.EntityBat;
import net.minecraft.util.ChunkCoordinates;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/** Bats drop flight targets below Y 1 as "under the world": below 0 they never kept one. Modern: above the floor. */
@Mixin(EntityBat.class)
public abstract class MixinEntityBat_Deep {

    @Shadow
    private ChunkCoordinates spawnPosition;

    @Definition(
        id = "spawnPosition",
        field = "Lnet/minecraft/entity/passive/EntityBat;spawnPosition:Lnet/minecraft/util/ChunkCoordinates;")
    @Definition(id = "posY", field = "Lnet/minecraft/util/ChunkCoordinates;posY:I")
    @Expression("this.spawnPosition.posY < 1")
    @ModifyExpressionValue(method = "updateAITasks", at = @At("MIXINEXTRAS:EXPRESSION"), require = 1, allow = 1)
    private boolean bellow$underTheWorld(boolean original) {
        return original && this.spawnPosition.posY <= BellowAPI.getMinY(((EntityBat) (Object) this).worldObj);
    }
}
