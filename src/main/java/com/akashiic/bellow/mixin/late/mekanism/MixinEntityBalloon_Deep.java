package com.akashiic.bellow.mixin.late.mekanism;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import com.akashiic.bellow.api.BellowAPI;

/** Balloons pop at the top of the world instead of at Y 255. */
@Pseudo
@Mixin(targets = "mekanism.common.entity.EntityBalloon", remap = false)
public abstract class MixinEntityBalloon_Deep extends Entity {

    private MixinEntityBalloon_Deep(World world) {
        super(world);
    }

    @ModifyConstant(
        method = { "onUpdate()V", "func_70071_h_()V" },
        constant = @Constant(doubleValue = 255.0D),
        require = 1)
    private double bellow$ceiling(double original) {
        return original + BellowAPI.getMaxY(this.worldObj) - 256;
    }
}
