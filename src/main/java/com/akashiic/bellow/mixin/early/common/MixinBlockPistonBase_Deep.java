package com.akashiic.bellow.mixin.early.common;

import net.minecraft.block.BlockPistonBase;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.world.Ceiling;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

/**
 * {@code if (j1 <= 0 || j1 >= world.getHeight()) return false;} in tryExtend. As in 1.18+, a piston may push along the
 * lowest layer of the world, only not out of it (in a world without deep layers Y 0 stays forbidden). Locals: x, y, z,
 * side are the int
 * parameters (ordinals 0..3), then i1, j1 (ordinal 5). The same check in canExtend lives in a method whose name
 * depends on the server: {@link MixinBlockPistonCanExtend_Forge} or {@link MixinBlockPistonCanExtend_Crucible}.
 */
@Mixin(value = BlockPistonBase.class, priority = 1100)
public abstract class MixinBlockPistonBase_Deep {

    @Definition(id = "j1", local = @Local(type = int.class, ordinal = 5))
    @Expression("j1 <= 0")
    @ModifyExpressionValue(method = "tryExtend", at = @At("MIXINEXTRAS:EXPRESSION"), require = 1, allow = 1)
    private boolean bellow$floorTryExtend(boolean original, @Local(argsOnly = true) World world,
        @Local(type = int.class, ordinal = 5) int j1) {
        int floor = BellowAPI.getMinY(world);
        return floor < 0 ? j1 < floor : original;
    }

    @ModifyExpressionValue(
        method = "tryExtend",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getHeight()I"),
        require = 1,
        allow = 1)
    private int bellow$ceilingTryExtend(int height, @Local(argsOnly = true) World world) {
        return Ceiling.raise(world, height);
    }
}
