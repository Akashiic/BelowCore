package com.akashiic.bellow.mixin.late.coroutil;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import com.akashiic.bellow.api.BellowAPI;

/** Blocks thrown by CoroUtil vanished below Y 0. */
@Pseudo
@Mixin(targets = "CoroUtil.entity.block.MovingBlock", remap = false)
public abstract class MixinMovingBlock_Deep extends Entity {

    private MixinMovingBlock_Deep(World world) {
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
