package com.akashiic.bellow.mixin.late.reactorcraft;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import com.akashiic.bellow.api.BellowAPI;

/** Dropped nuclear waste bounces at the bottom of the world: below 0 it was pulled up to Y 0, into the rock. */
@Pseudo
@Mixin(targets = "Reika.ReactorCraft.Entities.EntityNuclearWaste", remap = false)
public abstract class MixinEntityNuclearWaste_Deep extends Entity {

    private MixinEntityNuclearWaste_Deep(World world) {
        super(world);
    }

    /** {@code posY < 0} */
    @ModifyConstant(
        method = { "onUpdate()V", "func_70071_h_()V" },
        constant = @Constant(doubleValue = 0.0D, ordinal = 0),
        require = 1)
    private double bellow$floor(double original) {
        return BellowAPI.getMinY(this.worldObj);
    }

    /** {@code posY = max(posY, 0)} */
    @ModifyConstant(
        method = { "onUpdate()V", "func_70071_h_()V" },
        constant = @Constant(doubleValue = 0.0D, ordinal = 1),
        require = 1)
    private double bellow$floorPosition(double original) {
        return BellowAPI.getMinY(this.worldObj);
    }
}
