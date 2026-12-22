package com.akashiic.bellow.mixin.late.aether;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import com.akashiic.bellow.api.BellowAPI;

/** The parachute vanished below Y 0, dropping its player. */
@Pseudo
@Mixin(targets = "com.gildedgames.the_aether.entities.passive.mountable.EntityParachute", remap = false)
public abstract class MixinEntityParachute_Deep extends Entity {

    private MixinEntityParachute_Deep(World world) {
        super(world);
    }

    @ModifyConstant(
        method = { "onUpdate()V", "func_70071_h_()V" },
        constant = @Constant(doubleValue = 0.0D, ordinal = 0),
        require = 1)
    private double bellow$floor(double original) {
        return BellowAPI.getMinY(this.worldObj);
    }
}
