package com.akashiic.bellow.mixin.early.common;

import net.minecraft.command.CommandSetSpawnpoint;
import net.minecraft.command.ICommandSender;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.akashiic.bellow.api.BellowAPI;
import com.llamalad7.mixinextras.sugar.Local;

/** {@code /spawnpoint} takes Y 0..256: take the heights of the world. */
@Mixin(value = CommandSetSpawnpoint.class, priority = 1100)
public abstract class MixinCommandSetSpawnpoint_Deep {

    @ModifyArg(
        method = "processCommand(Lnet/minecraft/command/ICommandSender;[Ljava/lang/String;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/command/CommandSetSpawnpoint;parseIntBounded(Lnet/minecraft/command/ICommandSender;Ljava/lang/String;II)I"),
        index = 2,
        require = 0)
    private int bellow$fromFloor(int min, @Local(argsOnly = true) ICommandSender sender) {
        return Math.min(min, BellowAPI.getMinY(sender.getEntityWorld()));
    }

    @ModifyArg(
        method = "processCommand(Lnet/minecraft/command/ICommandSender;[Ljava/lang/String;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/command/CommandSetSpawnpoint;parseIntBounded(Lnet/minecraft/command/ICommandSender;Ljava/lang/String;II)I"),
        index = 3,
        require = 0)
    private int bellow$toCeiling(int max, @Local(argsOnly = true) ICommandSender sender) {
        return Math.max(max, BellowAPI.getMaxY(sender.getEntityWorld()));
    }
}
