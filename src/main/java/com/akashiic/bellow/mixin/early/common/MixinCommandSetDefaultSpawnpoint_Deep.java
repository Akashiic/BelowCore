package com.akashiic.bellow.mixin.early.common;

import net.minecraft.command.ICommandSender;
import net.minecraft.command.server.CommandSetDefaultSpawnpoint;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.sugar.Local;

/** {@code /setworldspawn} takes Y 0..256: take the heights of the world. */
@Mixin(value = CommandSetDefaultSpawnpoint.class, priority = 1100)
public abstract class MixinCommandSetDefaultSpawnpoint_Deep {

    @ModifyArg(
        method = "processCommand(Lnet/minecraft/command/ICommandSender;[Ljava/lang/String;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/command/server/CommandSetDefaultSpawnpoint;parseIntBounded(Lnet/minecraft/command/ICommandSender;Ljava/lang/String;II)I"),
        index = 2,
        require = 0)
    private int bellow$fromFloor(int min, @Local(argsOnly = true) ICommandSender sender) {
        return Math.min(min, BellowAPI.getMinY(sender.getEntityWorld()));
    }

    @ModifyArg(
        method = "processCommand(Lnet/minecraft/command/ICommandSender;[Ljava/lang/String;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/command/server/CommandSetDefaultSpawnpoint;parseIntBounded(Lnet/minecraft/command/ICommandSender;Ljava/lang/String;II)I"),
        index = 3,
        require = 0)
    private int bellow$toCeiling(int max, @Local(argsOnly = true) ICommandSender sender) {
        return Math.max(max, BellowAPI.getMaxY(sender.getEntityWorld()));
    }
}
