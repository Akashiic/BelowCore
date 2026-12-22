package com.akashiic.bellow.mixin.late.chromaticraft;

import net.minecraft.entity.item.EntityItem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import com.akashiic.bellow.api.BellowAPI;

/** A dropped tier 2 ender eye saves itself from the void: below 0 it shot up through the rock. */
@Pseudo
@Mixin(targets = "Reika.ChromatiCraft.Items.ItemT2EnderEye", remap = false)
public abstract class MixinItemT2EnderEye_Deep {

    /** The first zero is an argument; the second is {@code posY < 0}. */
    @ModifyConstant(
        method = "onEntityItemUpdate(Lnet/minecraft/entity/item/EntityItem;)Z",
        constant = @Constant(doubleValue = 0.0D, ordinal = 1),
        require = 1)
    private double bellow$floor(double original, EntityItem item) {
        return BellowAPI.getMinY(item.worldObj);
    }
}
