package com.akashiic.bellow.mixin.early.common;

import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.akashiic.bellow.api.IDeepWorld;
import com.akashiic.bellow.compat.archaic.DeepLightingInstaller;
import com.akashiic.bellow.core.Compat;
import com.akashiic.bellow.gen.StrictGuard;
import com.akashiic.bellow.storage.DeepDataManager;
import com.akashiic.bellow.world.ClientFloors;
import com.akashiic.bellow.world.DeepWorlds;
import com.akashiic.bellow.world.IDeepWorldInternal;
import com.akashiic.bellow.world.LegacyGeneration;
import com.akashiic.bellow.world.SkyHeights;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

/**
 * Moves the hard-coded floor and ceiling of {@link World}.
 * <p>
 * The targets are matched as expressions over the {@code y} parameter ({@code y < 0}, {@code y >= 256}...),
 * not by constant ordinal: callbacks injected by other mods add {@code iconst_0/1} instructions and would shift
 * ordinals. For worlds without extra layers the bounds are 0 and 256 and every handler returns the original value.
 * Every injector has an exact {@code require}/{@code allow}, so a changed target fails at startup.
 */
@Mixin(value = World.class, priority = 1100)
public abstract class MixinWorld_Deep implements IDeepWorld, IDeepWorldInternal {

    @Unique
    private static final int bellow$UNRESOLVED = Integer.MIN_VALUE;

    @Unique
    private volatile int bellow$minY = bellow$UNRESOLVED;

    @Override
    public int bellow$getMinY() {
        int v = this.bellow$minY;
        if (v == bellow$UNRESOLVED) {
            v = DeepWorlds.resolve((World) (Object) this);
            this.bellow$minY = v;
        }
        return v;
    }

    @Unique
    private volatile int bellow$maxY = bellow$UNRESOLVED;

    @Override
    public int bellow$getMaxY() {
        int v = this.bellow$maxY;
        if (v == bellow$UNRESOLVED) {
            v = DeepWorlds.resolveCeiling((World) (Object) this);
            this.bellow$maxY = v;
        }
        return v;
    }

    @Override
    public void bellow$setBounds(int minY, int maxY) {
        boolean changed = this.bellow$minY != minY || this.bellow$maxY != maxY;
        this.bellow$minY = minY;
        this.bellow$maxY = maxY;
        if (changed && ((World) (Object) this).isRemote) ClientFloors.markRendererDirty();
        if ((minY < 0 || maxY > 256) && Compat.phosphor) DeepLightingInstaller.install((World) (Object) this);
    }

    // -------------------------------------------------------------- upper bound

    @Expression("256")
    @ModifyExpressionValue(
        method = "getBlock(III)Lnet/minecraft/block/Block;",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private int bellow$ceiling0(int height) {
        return this.bellow$getMaxY();
    }

    @Expression("256")
    @ModifyExpressionValue(method = "blockExists(III)Z", at = @At("MIXINEXTRAS:EXPRESSION"), require = 1, allow = 1)
    private int bellow$ceiling1(int height) {
        return this.bellow$getMaxY();
    }

    @Expression("256")
    @ModifyExpressionValue(
        method = "setLightValue(Lnet/minecraft/world/EnumSkyBlock;IIII)V",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private int bellow$ceiling2(int height) {
        return this.bellow$getMaxY();
    }

    @Expression("256")
    @ModifyExpressionValue(
        method = "getTileEntity(III)Lnet/minecraft/tileentity/TileEntity;",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private int bellow$ceiling3(int height) {
        return this.bellow$getMaxY();
    }

    // checkChunksExist(minX, minY, minZ, maxX, maxY, maxZ): if (maxY >= 0 && minY < 256)
    @Expression("256")
    @ModifyExpressionValue(
        method = "checkChunksExist(IIIIII)Z",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private int bellow$rangeReachesCeiling(int height) {
        return this.bellow$getMaxY();
    }

    @Expression("256")
    @ModifyExpressionValue(
        method = { "getBlockMetadata(III)I", "getFullBlockLightValue(III)I", "getBlockLightValue_do(IIIZ)I",
            "getSavedLightValue(Lnet/minecraft/world/EnumSkyBlock;III)I" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 4,
        allow = 4)
    private int bellow$atCeiling(int height) {
        return this.bellow$getMaxY();
    }

    @Expression("256")
    @ModifyExpressionValue(
        method = "getBlockLightOpacity(III)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        remap = false,
        require = 1,
        allow = 1)
    private int bellow$opacityAtCeiling(int height) {
        return this.bellow$getMaxY();
    }

    // legacy population keeps the old ceiling, as it keeps the old floor
    @Expression("256")
    @ModifyExpressionValue(
        method = { "setBlock(IIILnet/minecraft/block/Block;II)Z", "setBlockMetadataWithNotify(IIIII)Z" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 2,
        allow = 2)
    private int bellow$writeAtCeiling(int height, @Local(argsOnly = true, ordinal = 0) int x,
        @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        return y >= 256 && (LegacyGeneration.active() || this.bellow$frozen(x, z)) ? 256 : this.bellow$getMaxY();
    }

    // if (y >= 256) y = 255;
    @Expression("255")
    @ModifyExpressionValue(
        method = { "getFullBlockLightValue(III)I", "getBlockLightValue_do(IIIZ)I",
            "getSavedLightValue(Lnet/minecraft/world/EnumSkyBlock;III)I" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 3,
        allow = 3)
    private int bellow$clampToCeiling(int top) {
        return this.bellow$getMaxY() - 1;
    }

    // cave sounds: int j1 = k >> 16 & 255, a height of the old world; the same bits over the whole height instead
    @ModifyVariable(method = "func_147467_a", at = @At(value = "STORE", ordinal = 0), ordinal = 5, require = 0)
    private int bellow$caveSoundHeight(int y, @Local(type = int.class, ordinal = 2) int bits) {
        int floor = this.bellow$getMinY();
        return floor < 0 ? floor + ((bits >> 16 & 0x3FFF) * (this.bellow$getMaxY() - floor) >> 14) : y;
    }

    // -------------------------------------------------------------- snow and ice

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y >= 0")
    @ModifyExpressionValue(
        method = { "canBlockFreezeBody(IIIZ)Z", "canSnowAtBody(IIIZ)Z" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        remap = false,
        require = 2,
        allow = 2)
    private boolean bellow$freezesFromFloor(boolean original, @Local(argsOnly = true, ordinal = 1) int y) {
        return y >= this.bellow$getMinY();
    }

    @Expression("256")
    @ModifyExpressionValue(
        method = { "canBlockFreezeBody(IIIZ)Z", "canSnowAtBody(IIIZ)Z" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        remap = false,
        require = 2,
        allow = 2)
    private int bellow$freezesToCeiling(int height) {
        return this.bellow$getMaxY();
    }

    /** Vanilla scans from the top vanilla section to Y 1 and answers -1 for "nothing", a real height below 0. */
    @Inject(method = "getTopSolidOrLiquidBlock(II)I", at = @At("HEAD"), cancellable = true, require = 1)
    private void bellow$topSolid(int x, int z, CallbackInfoReturnable<Integer> cir) {
        World self = (World) (Object) this;
        if (!SkyHeights.applies(self) || LegacyGeneration.active()) return;
        cir.setReturnValue(SkyHeights.topSolidOrLiquid(self, x, z));
    }

    /** The legacy decorators draw heights with {@code nextInt(getHeightValue(x, z) * 2)}: 0..256 for them. */
    @ModifyReturnValue(method = "getHeightValue(II)I", at = @At("RETURN"), require = 1)
    private int bellow$legacyHeight(int height) {
        return LegacyGeneration.active() ? Math.max(0, Math.min(height, 256)) : height;
    }

    // -------------------------------------------------------------- y >= 0

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y >= 0")
    @ModifyExpressionValue(
        method = "getBlock(III)Lnet/minecraft/block/Block;",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private boolean bellow$atLeastFloor0(boolean original, @Local(argsOnly = true, ordinal = 1) int y) {
        return y >= this.bellow$getMinY();
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y >= 0")
    @ModifyExpressionValue(method = "blockExists(III)Z", at = @At("MIXINEXTRAS:EXPRESSION"), require = 1, allow = 1)
    private boolean bellow$atLeastFloor1(boolean original, @Local(argsOnly = true, ordinal = 1) int y) {
        return y >= this.bellow$getMinY();
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y >= 0")
    @ModifyExpressionValue(
        method = "setLightValue(Lnet/minecraft/world/EnumSkyBlock;IIII)V",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private boolean bellow$atLeastFloor2(boolean original, @Local(argsOnly = true, ordinal = 1) int y) {
        return y >= this.bellow$getMinY();
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y >= 0")
    @ModifyExpressionValue(
        method = "getTileEntity(III)Lnet/minecraft/tileentity/TileEntity;",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private boolean bellow$atLeastFloor3(boolean original, @Local(argsOnly = true, ordinal = 1) int y) {
        return y >= this.bellow$getMinY();
    }

    // checkChunksExist(minX, minY, minZ, maxX, maxY, maxZ): if (maxY >= 0 && minY < 256)
    @Definition(id = "maxY", local = @Local(type = int.class, argsOnly = true, ordinal = 4))
    @Expression("maxY >= 0")
    @ModifyExpressionValue(
        method = "checkChunksExist(IIIIII)Z",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private boolean bellow$rangeReachesFloor(boolean original, @Local(argsOnly = true, ordinal = 4) int maxY) {
        return maxY >= this.bellow$getMinY();
    }

    // isAnyLiquid and checkBlockCollision: if (box.minY < 0.0D) --minY. Meant for coordinates floor() rounds toward
    // zero (it does not), it also scans the block under any box below 0: a swimming player pressed against a ledge
    // never left the water there (isOffsetPositionInLiquid found the water under its raised box).
    @Definition(id = "minY", field = "Lnet/minecraft/util/AxisAlignedBB;minY:D")
    @Expression("?.minY < 0.0")
    @ModifyExpressionValue(
        method = { "isAnyLiquid(Lnet/minecraft/util/AxisAlignedBB;)Z",
            "checkBlockCollision(Lnet/minecraft/util/AxisAlignedBB;)Z" },
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 2,
        allow = 2)
    private boolean bellow$noExtraBlockBelow(boolean original) {
        return false;
    }

    // -------------------------------------------------------------- y < 0 (and, in strict mode, generator contract)

    /** Deep data of a newer format is read-only in this session: a write there would be dropped on save. */
    @Unique
    private boolean bellow$frozen(int x, int z) {
        return DeepDataManager.anyNewer()
            && DeepDataManager.isNewer(((World) (Object) this).getChunkFromChunkCoords(x >> 4, z >> 4));
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y < 0")
    @ModifyExpressionValue(
        method = "setBlock(IIILnet/minecraft/block/Block;II)Z",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private boolean bellow$belowFloor0(boolean original, @Local(argsOnly = true, ordinal = 0) int x,
        @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        return y < this.bellow$getMinY() || y < 0 && (LegacyGeneration.active() || this.bellow$frozen(x, z))
            || StrictGuard.refuses((World) (Object) this, x, y, z);
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y < 0")
    @ModifyExpressionValue(
        method = "getBlockMetadata(III)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private boolean bellow$belowFloor1(boolean original, @Local(argsOnly = true, ordinal = 1) int y) {
        return y < this.bellow$getMinY();
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y < 0")
    @ModifyExpressionValue(
        method = "setBlockMetadataWithNotify(IIIII)Z",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private boolean bellow$belowFloor2(boolean original, @Local(argsOnly = true, ordinal = 0) int x,
        @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        return y < this.bellow$getMinY() || y < 0 && (LegacyGeneration.active() || this.bellow$frozen(x, z))
            || StrictGuard.refuses((World) (Object) this, x, y, z);
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y < 0")
    @ModifyExpressionValue(
        method = "getFullBlockLightValue(III)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private boolean bellow$belowFloor3(boolean original, @Local(argsOnly = true, ordinal = 1) int y) {
        return y < this.bellow$getMinY();
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y < 0")
    @ModifyExpressionValue(
        method = "getBlockLightValue_do(IIIZ)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private boolean bellow$belowFloor4(boolean original, @Local(argsOnly = true, ordinal = 1) int y) {
        return y < this.bellow$getMinY();
    }

    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y < 0")
    @ModifyExpressionValue(
        method = "getSavedLightValue(Lnet/minecraft/world/EnumSkyBlock;III)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private boolean bellow$belowFloor5(boolean original, @Local(argsOnly = true, ordinal = 1) int y) {
        return y < this.bellow$getMinY();
    }

    // Forge's getBlockLightOpacity: if (y < 0 || y >= 256) return 0;
    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y < 0")
    @ModifyExpressionValue(
        method = "getBlockLightOpacity(III)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        remap = false,
        require = 1,
        allow = 1)
    private boolean bellow$opacityBelowFloor(boolean original, @Local(argsOnly = true, ordinal = 1) int y) {
        return y < this.bellow$getMinY();
    }

    // getSavedLightValue: if (y < 0) y = 0; -> clamp to the floor instead of 0
    @Definition(id = "y", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("y = @(0)")
    @ModifyExpressionValue(
        method = "getSavedLightValue(Lnet/minecraft/world/EnumSkyBlock;III)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 1,
        allow = 1)
    private int bellow$clampToFloor(int zero) {
        return this.bellow$getMinY();
    }
}
