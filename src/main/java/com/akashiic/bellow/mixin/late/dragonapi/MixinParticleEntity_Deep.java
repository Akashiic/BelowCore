package com.akashiic.bellow.mixin.late.dragonapi;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import com.akashiic.bellow.api.BellowAPI;

/** DragonAPI's particle entities die outside Y 0..256: outside the world instead. */
@Pseudo
@Mixin(targets = "Reika.DragonAPI.Base.ParticleEntity", remap = false)
public abstract class MixinParticleEntity_Deep extends Entity {

    private MixinParticleEntity_Deep(World world) {
        super(world);
    }

    @ModifyConstant(
        method = { "onUpdate()V", "func_70071_h_()V" },
        constant = @Constant(doubleValue = 256.0D),
        require = 1)
    private double bellow$ceiling(double original) {
        return BellowAPI.getMaxY(this.worldObj);
    }

    /** The first three zeros of the method compare the motion; the fourth is {@code posY < 0}. */
    @ModifyConstant(
        method = { "onUpdate()V", "func_70071_h_()V" },
        constant = @Constant(doubleValue = 0.0D, ordinal = 3),
        require = 1)
    private double bellow$floor(double original) {
        return BellowAPI.getMinY(this.worldObj);
    }
}
