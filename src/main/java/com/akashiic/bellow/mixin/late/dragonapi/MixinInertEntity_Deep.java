package com.akashiic.bellow.mixin.late.dragonapi;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import com.akashiic.bellow.api.BellowAPI;

/**
 * DragonAPI's base of effect entities (ChromatiCraft's auroras, bursts and pulses) has its own copy of
 * {@code Entity.onEntityUpdate}, with the void still at Y -64: it dies 64 blocks below the floor, as every entity does.
 */
@Pseudo
@Mixin(targets = "Reika.DragonAPI.Base.InertEntity", remap = false)
public abstract class MixinInertEntity_Deep extends Entity {

    private MixinInertEntity_Deep(World world) {
        super(world);
    }

    @ModifyConstant(
        method = { "onEntityUpdate()V", "func_70030_z()V" },
        constant = @Constant(doubleValue = -64.0D),
        require = 1)
    private double bellow$voidLevel(double original) {
        return original + BellowAPI.getMinY(this.worldObj);
    }
}
