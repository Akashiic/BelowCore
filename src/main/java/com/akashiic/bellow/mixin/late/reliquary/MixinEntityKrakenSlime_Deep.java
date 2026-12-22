package com.akashiic.bellow.mixin.late.reliquary;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.akashiic.bellow.api.BellowAPI;

/** The kraken slime projectile died at Y 0 and above {@code getHeight()} (256): outside the world instead. */
@Pseudo
@Mixin(targets = "xreliquary.entities.EntityKrakenSlime", remap = false)
public abstract class MixinEntityKrakenSlime_Deep extends Entity {

    private MixinEntityKrakenSlime_Deep(World world) {
        super(world);
    }

    /** The first two zeros compare the motion; the third is {@code posY <= 0}. */
    @ModifyConstant(
        method = { "onUpdate()V", "func_70071_h_()V" },
        constant = @Constant(doubleValue = 0.0D, ordinal = 2),
        require = 1)
    private double bellow$floor(double original) {
        return BellowAPI.getMinY(this.worldObj);
    }

    @Redirect(
        method = { "onUpdate()V", "func_70071_h_()V" },
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getHeight()I", remap = true),
        require = 1)
    private int bellow$ceiling(World world) {
        return BellowAPI.getMaxY(world);
    }
}
