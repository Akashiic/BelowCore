package com.akashiic.bellow.mixin.early.common;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.world.Ceiling;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/**
 * The build limit is one number for the server ({@code max-build-height}, 256). Where a world is taller and the server
 * did not choose a lower limit, the limit is that of the world; the message shows the highest Y, as in 1.17+.
 */
@Mixin(value = NetHandlerPlayServer.class, priority = 1100)
public abstract class MixinNetHandlerPlayServer_BuildLimit {

    @Shadow
    public EntityPlayerMP playerEntity;

    @ModifyExpressionValue(
        method = { "processPlayerDigging(Lnet/minecraft/network/play/client/C07PacketPlayerDigging;)V",
            "processPlayerBlockPlacement(Lnet/minecraft/network/play/client/C08PacketPlayerBlockPlacement;)V" },
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getBuildLimit()I"),
        require = 4)
    private int bellow$worldLimit(int limit) {
        return Ceiling.raise(this.playerEntity.worldObj, limit);
    }

    @ModifyExpressionValue(
        method = "processPlayerBlockPlacement(Lnet/minecraft/network/play/client/C08PacketPlayerBlockPlacement;)V",
        at = @At(value = "INVOKE", target = "Ljava/lang/Integer;valueOf(I)Ljava/lang/Integer;", ordinal = 0),
        require = 0)
    private Integer bellow$highestY(Integer limit) {
        return limit > 256 ? limit - 1 : limit;
    }
}
