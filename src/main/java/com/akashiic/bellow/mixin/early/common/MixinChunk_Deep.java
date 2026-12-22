package com.akashiic.bellow.mixin.early.common;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.akashiic.bellow.api.DeepConstants;
import com.akashiic.bellow.api.IDeepChunk;
import com.akashiic.bellow.api.IDeepWorld;
import com.akashiic.bellow.core.Compat;
import com.akashiic.bellow.storage.DeepDataManager;
import com.akashiic.bellow.storage.IDeepChunkInternal;
import com.akashiic.bellow.storage.IDormantData;
import com.akashiic.bellow.world.SkyHeights;

/**
 * Routes {@code storageArrays[y >> 4]} to the outer sections when the index is negative or 16 and more.
 * <p>
 * The block/metadata/light reads only redirect array element accesses (no {@code CallbackInfo} allocation on those
 * hot paths); writes and light updates get a HEAD callback that creates the outer section first. The surrounding
 * vanilla logic keeps working unchanged because {@code y & 15} already yields the correct local Y for negative Y.
 * <p>
 * The height of a column (the first Y that sees the sky) runs from the floor to the ceiling of the world. It is kept
 * apart from the public {@code heightMap}, which stays within 0..256 because vanilla and other mods index sections with
 * it; every vanilla method that decides something with it asks {@link SkyHeights} here.
 */
@Mixin(value = Chunk.class, priority = 1100)
public abstract class MixinChunk_Deep implements IDeepChunk, IDeepChunkInternal, IDormantData {

    @Shadow
    public World worldObj;

    @Shadow
    private ExtendedBlockStorage[] storageArrays;

    @Unique
    private ExtendedBlockStorage[] bellow$deep;

    @Unique
    private byte bellow$gen;

    @Unique
    private boolean bellow$fromDisk;

    @Unique
    private boolean bellow$lightPending;

    @Unique
    private boolean bellow$provisional;

    @Unique
    private boolean bellow$legacyRelight;

    @Unique
    private boolean bellow$skyChecked;

    @Unique
    private boolean bellow$skyPending;

    @Unique
    private int[] bellow$heights;

    @Unique
    private NBTTagCompound bellow$generators;

    @Unique
    private NBTTagList bellow$dormantTiles;

    @Unique
    private NBTTagList bellow$dormantEntities;

    // ---------------------------------------------------------------- IDormantData

    @Override
    public NBTTagList bellow$getDormantTiles() {
        return this.bellow$dormantTiles;
    }

    @Override
    public NBTTagList bellow$getDormantEntities() {
        return this.bellow$dormantEntities;
    }

    @Override
    public void bellow$setDormant(NBTTagList tiles, NBTTagList entities) {
        this.bellow$dormantTiles = tiles;
        this.bellow$dormantEntities = entities;
    }

    // ---------------------------------------------------------------- IDeepChunk, IDeepChunkInternal

    @Override
    public ExtendedBlockStorage[] bellow$getDeepSections() {
        ExtendedBlockStorage[] deep = this.bellow$deep;
        if (deep == null) {
            deep = this.bellow$deep = new ExtendedBlockStorage[DeepConstants.outerSlots()];
        }
        return deep;
    }

    @Override
    public ExtendedBlockStorage[] bellow$peekDeepSections() {
        return this.bellow$deep;
    }

    @Override
    public void bellow$setDeepSections(ExtendedBlockStorage[] sections) {
        if (sections != null && sections.length != DeepConstants.outerSlots()) {
            throw new IllegalArgumentException(
                "outer section array must have " + DeepConstants.outerSlots() + " slots");
        }
        this.bellow$deep = sections;
        this.bellow$heights = null;
    }

    @Override
    public byte bellow$getGenState() {
        return this.bellow$gen;
    }

    @Override
    public void bellow$setGenState(byte state) {
        this.bellow$gen = state;
    }

    @Override
    public boolean bellow$isFromDisk() {
        return this.bellow$fromDisk;
    }

    @Override
    public void bellow$setFromDisk(boolean fromDisk) {
        this.bellow$fromDisk = fromDisk;
    }

    @Override
    public boolean bellow$isProvisional() {
        return this.bellow$provisional;
    }

    @Override
    public void bellow$setProvisional(boolean provisional) {
        this.bellow$provisional = provisional;
    }

    @Override
    public boolean bellow$isLegacyRelight() {
        return this.bellow$legacyRelight;
    }

    @Override
    public void bellow$setLegacyRelight(boolean relight) {
        this.bellow$legacyRelight = relight;
    }

    @Override
    public boolean bellow$isLightPending() {
        return this.bellow$lightPending;
    }

    @Override
    public void bellow$setLightPending(boolean pending) {
        this.bellow$lightPending = pending;
    }

    @Override
    public boolean bellow$isSkyChecked() {
        return this.bellow$skyChecked;
    }

    @Override
    public void bellow$setSkyChecked(boolean checked) {
        this.bellow$skyChecked = checked;
    }

    @Override
    public boolean bellow$isSkyPending() {
        return this.bellow$skyPending;
    }

    @Override
    public void bellow$setSkyPending(boolean pending) {
        this.bellow$skyPending = pending;
    }

    @Override
    public int[] bellow$peekHeights() {
        return this.bellow$heights;
    }

    @Override
    public void bellow$setHeights(int[] heights) {
        this.bellow$heights = heights;
    }

    @Override
    public NBTTagCompound bellow$getGeneratorRecords() {
        return this.bellow$generators;
    }

    @Override
    public void bellow$setGeneratorRecords(NBTTagCompound records) {
        this.bellow$generators = records;
    }

    // ---------------------------------------------------------------- section lookup

    @Unique
    private ExtendedBlockStorage bellow$outerGet(int sectionY) {
        ExtendedBlockStorage[] outer = this.bellow$deep;
        if (outer == null) return null;
        int slot = DeepConstants.slot(sectionY);
        // Outside the bounds of the world is void, even if dormant data exists there.
        return slot < 0 || !this.bellow$inWorld(sectionY) ? null : outer[slot];
    }

    @Unique
    private boolean bellow$inWorld(int sectionY) {
        IDeepWorld world = (IDeepWorld) this.worldObj;
        return sectionY < 0 ? sectionY << 4 >= world.bellow$getMinY() : sectionY << 4 < world.bellow$getMaxY();
    }

    /*
     * storageArrays[y >> 4] reads. The ordinal counts every access to the field: getBlock/getBlockMetadata first read
     * storageArrays.length, so their indexed read is the second access. getAreLevelsEmpty clamps its lower bound to 0,
     * so its read never sees a negative index (the outer part is answered by bellow$outerLevelsEmpty); the redirect is
     * kept as a guard should another mod remove that clamp.
     */
    @Redirect(
        method = { "func_150807_a(IIILnet/minecraft/block/Block;I)Z", "setBlockMetadata(IIII)Z",
            "setLightValue(Lnet/minecraft/world/EnumSkyBlock;IIII)V", "getBlockLightValue(IIII)I",
            "getAreLevelsEmpty(II)Z" },
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/world/chunk/Chunk;storageArrays:[Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;",
            args = "array=get",
            ordinal = 0),
        require = 5,
        allow = 5)
    private ExtendedBlockStorage bellow$readFirst(ExtendedBlockStorage[] array, int index) {
        return (index & ~15) == 0 ? array[index] : this.bellow$outerGet(index);
    }

    @Redirect(
        method = { "getBlock(III)Lnet/minecraft/block/Block;", "getBlockMetadata(III)I" },
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/world/chunk/Chunk;storageArrays:[Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;",
            args = "array=get",
            ordinal = 1),
        require = 2,
        allow = 2)
    private ExtendedBlockStorage bellow$readSecond(ExtendedBlockStorage[] array, int index) {
        return (index & ~15) == 0 ? array[index] : this.bellow$outerGet(index);
    }

    /** Both reads start with {@code y >> 4 < storageArrays.length}, else air: let the upper sections through. */
    @Redirect(
        method = { "getBlock(III)Lnet/minecraft/block/Block;", "getBlockMetadata(III)I" },
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/world/chunk/Chunk;storageArrays:[Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;",
            args = "array=length",
            ordinal = 0),
        require = 2,
        allow = 2)
    private int bellow$sectionsToRead(ExtendedBlockStorage[] array) {
        return 16 + DeepConstants.MAX_UPPER_SECTIONS;
    }

    /*
     * Section creation. Vanilla does 'ebs = storageArrays[y >> 4] = new ExtendedBlockStorage(...)' when the section is
     * missing; that store cannot be redirected (DUP_X2 idiom) and an outer index would throw. Creating the outer
     * section up front means the vanilla creation branch is never taken there; where no section may exist (outside
     * the world, or a chunk whose deep data is of a newer format and read-only) the call is cancelled instead, as
     * World does for those positions. A new section starts with full sky light where its column sees the sky, as
     * vanilla's generateSkylightMap (which runs on that branch) does.
     */
    @Inject(
        method = "func_150807_a(IIILnet/minecraft/block/Block;I)Z",
        at = @At("HEAD"),
        cancellable = true,
        require = 1)
    private void bellow$prepareForBlock(int x, int y, int z, Block block, int meta,
        CallbackInfoReturnable<Boolean> cir) {
        if (block == Blocks.air) return;
        if ((y & ~255) == 0) this.bellow$ensureInnerSection(y);
        else if (!this.bellow$ensureOuterSection(y)) cir.setReturnValue(false);
    }

    @Inject(
        method = "setLightValue(Lnet/minecraft/world/EnumSkyBlock;IIII)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 1)
    private void bellow$prepareForLight(EnumSkyBlock type, int x, int y, int z, int value, CallbackInfo ci) {
        if ((y & ~255) == 0) this.bellow$ensureInnerSection(y);
        else if (!this.bellow$ensureOuterSection(y)) ci.cancel();
    }

    /**
     * Vanilla answers a missing section with full sky light, right for the empty air above the terrain. In a taller
     * world it may be under a roof: it has sky light only where its column sees the sky.
     */
    @Inject(method = "getBlockLightValue(IIII)I", at = @At("HEAD"), cancellable = true, require = 1)
    private void bellow$lightWithoutSection(int x, int y, int z, int skylightSubtracted,
        CallbackInfoReturnable<Integer> cir) {
        if (this.bellow$sectionAt(y >> 4) != null || (y & ~255) == 0 && !SkyHeights.applies(this.worldObj)) return;
        cir.setReturnValue(
            !this.worldObj.provider.hasNoSky && this.canBlockSeeTheSky(x, y, z) ? Math.max(0, 15 - skylightSubtracted)
                : 0);
    }

    /**
     * For a missing section of Y 0..255 vanilla runs {@code generateSkylightMap}: heights and straight light of the
     * whole chunk again, without taking away the light that a block placed there now keeps out (bright spots under it).
     * With the section already there it takes the other branch, which relights the column. Phosphor has its own way.
     */
    @Unique
    private void bellow$ensureInnerSection(int y) {
        if (this.storageArrays[y >> 4] != null || Compat.phosphor || !SkyHeights.applies(this.worldObj)) return;
        ExtendedBlockStorage ebs = new ExtendedBlockStorage(y >> 4 << 4, !this.worldObj.provider.hasNoSky);
        SkyHeights.lightNewSection((Chunk) (Object) this, ebs);
        this.storageArrays[y >> 4] = ebs;
    }

    @Unique
    private ExtendedBlockStorage bellow$sectionAt(int sectionY) {
        return (sectionY & ~15) == 0 ? this.storageArrays[sectionY] : this.bellow$outerGet(sectionY);
    }

    /** Whether the outer section of {@code y} exists now (created if it may). */
    @Unique
    private boolean bellow$ensureOuterSection(int y) {
        int sectionY = y >> 4;
        int slot = DeepConstants.slot(sectionY);
        if (slot < 0 || !this.bellow$inWorld(sectionY)) return false;
        // deep data of a newer format is read-only: a section created here would be dropped on save (and sent)
        if (DeepDataManager.isNewer((Chunk) (Object) this)) return false;
        ExtendedBlockStorage[] deep = this.bellow$getDeepSections();
        if (deep[slot] == null) {
            ExtendedBlockStorage ebs = new ExtendedBlockStorage(sectionY << 4, !this.worldObj.provider.hasNoSky);
            SkyHeights.lightNewSection((Chunk) (Object) this, ebs);
            deep[slot] = ebs;
        }
        return true;
    }

    /**
     * Vanilla clamps the range to 0..255. Check the outer part here and let vanilla answer for the rest (for a range
     * wholly outside, its loop does not execute and it returns true).
     */
    @Inject(method = "getAreLevelsEmpty(II)Z", at = @At("HEAD"), cancellable = true, require = 1)
    private void bellow$outerLevelsEmpty(int minY, int maxY, CallbackInfoReturnable<Boolean> cir) {
        if (minY >= 0 && maxY < 256 || this.bellow$deep == null) return;
        for (int slot = 0; slot < this.bellow$deep.length; slot++) {
            int sectionY = DeepConstants.sectionY(slot);
            if ((sectionY << 4) + 15 < minY || sectionY << 4 > maxY) continue;
            ExtendedBlockStorage ebs = this.bellow$outerGet(sectionY);
            if (ebs != null && !ebs.isEmpty()) {
                cir.setReturnValue(false);
                return;
            }
        }
    }

    // ---------------------------------------------------------------- heights

    @Shadow
    public abstract boolean canBlockSeeTheSky(int x, int y, int z);

    /*
     * Every heightMap[z << 4 | x] read that means "the height of the column". In func_150807_a it decides whether the
     * change opens or covers the column.
     */
    @Redirect(
        method = { "getHeightValue(II)I", "func_150807_a(IIILnet/minecraft/block/Block;I)Z" },
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/world/chunk/Chunk;heightMap:[I",
            args = "array=get",
            ordinal = 0),
        require = 2,
        allow = 2)
    private int bellow$columnHeight(int[] map, int index) {
        return SkyHeights.applies(this.worldObj) ? SkyHeights.get((Chunk) (Object) this, index & 15, index >> 4)
            : map[index];
    }

    /**
     * Apart from the others because DragonAPI's coremod replaces the whole body with a call to its CanSeeSkyEvent; its
     * default answer is corrected by MixinCanSeeSkyEvent_Deep. The self test (HeightProbe) checks the result, whichever
     * of the two applies.
     */
    @Redirect(
        method = "canBlockSeeTheSky(III)Z",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/world/chunk/Chunk;heightMap:[I",
            args = "array=get",
            ordinal = 0),
        require = 0,
        allow = 1)
    private int bellow$skyHeight(int[] map, int index) {
        return this.bellow$columnHeight(map, index);
    }

    @Inject(method = "getPrecipitationHeight(II)I", at = @At("HEAD"), cancellable = true, require = 1)
    private void bellow$rainHeight(int x, int z, CallbackInfoReturnable<Integer> cir) {
        if (SkyHeights.applies(this.worldObj)) cir.setReturnValue(SkyHeights.rain((Chunk) (Object) this, x, z));
    }

    @Inject(method = "relightBlock(III)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void bellow$relight(int x, int y, int z, CallbackInfo ci) {
        if (!SkyHeights.applies(this.worldObj)) return;
        SkyHeights.relight((Chunk) (Object) this, x, y, z);
        ci.cancel();
    }

    @Inject(method = "generateSkylightMap()V", at = @At("HEAD"), cancellable = true, require = 1)
    private void bellow$generateSkylight(CallbackInfo ci) {
        if (!SkyHeights.applies(this.worldObj)) return;
        SkyHeights.generateSkylight((Chunk) (Object) this);
        ci.cancel();
    }
}
