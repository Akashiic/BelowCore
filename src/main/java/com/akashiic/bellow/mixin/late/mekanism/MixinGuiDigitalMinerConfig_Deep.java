package com.akashiic.bellow.mixin.late.mekanism;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/**
 * Lets the player type a minus sign in the Digital Miner's Y fields; the limits themselves are in
 * {@code height_limits.txt}. The miner already works at any Y it is told to.
 */
@Pseudo
@Mixin(targets = "mekanism.client.gui.GuiDigitalMinerConfig", remap = false)
public abstract class MixinGuiDigitalMinerConfig_Deep {

    /** "-128" takes four characters; the Y fields took three. The radius field (two) stays. */
    @ModifyArg(
        method = { "initGui", "func_73866_w_" },
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiTextField;func_146203_f(I)V",
            remap = false),
        require = 0)
    private int bellow$roomForMinus(int length) {
        return length == 3 ? 4 : length;
    }

    @ModifyExpressionValue(
        method = { "keyTyped", "func_73869_a" },
        at = @At(value = "INVOKE", target = "Ljava/lang/Character;isDigit(C)Z", remap = false),
        require = 0)
    private boolean bellow$minus(boolean digit, @Local(argsOnly = true) char typed) {
        return digit || typed == '-';
    }

    /** With only digits allowed the text always was a number; a lone or misplaced minus is not, and counts as 0. */
    @Redirect(
        method = { "setRadius", "setMinY", "setMaxY" },
        at = @At(value = "INVOKE", target = "Ljava/lang/Integer;parseInt(Ljava/lang/String;)I", remap = false),
        require = 0)
    private int bellow$parse(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
