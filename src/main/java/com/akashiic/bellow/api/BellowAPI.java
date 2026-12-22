package com.akashiic.bellow.api;

import java.util.List;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.LongHashMap;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.akashiic.bellow.gen.DeepGenerators;
import com.akashiic.bellow.gen.DeepStages;
import com.akashiic.bellow.mixin.early.common.PlayerManagerAccessor;
import com.akashiic.bellow.net.IDeepPlayerInstance;
import com.akashiic.bellow.storage.GeneratorRecords;
import com.akashiic.bellow.storage.IDeepChunkInternal;

/**
 * Stable entry points for other mods (deep cave generators, map mods, etc.).
 */
public final class BellowAPI {

    /**
     * Version of this API, raised whenever something is added or removed. 2: deep generators
     * ({@link #registerGenerator})
     * and {@link #resendDeepSections}. 3: generator stages after the world tick ({@link IDeepGenerator#onLit}, the
     * light
     * stage), per-chunk generator records and data ({@link #getGeneratorStages}, {@link #getGeneratorData}),
     * {@link IDeepGenerator#appliesTo}, {@link IDeepGenerator#version}, priorities,
     * {@link IDeepRegion#placeOre}/{@link IDeepRegion#placeBlob}/{@link IDeepRegion#genStateAt},
     * {@link #runDeepStages}.
     * 4: Bellow is only the core: it places no content below 0 (no fill, no bedrock floor, no ores), the generators
     * make
     * the deep layer and receive its sections empty; the fill and host predicates of API 3 ({@code getFillBlock},
     * {@code getFillMeta}, {@code isDeepFill}, {@code isDeepHost}, {@code isBaseStone}) are gone. 5: dimensions claimed
     * by
     * the mod that owns them ({@link #claimDimension}, {@link #getDimensionOwner}). 6: the owner of a claimed dimension
     * chooses what replaces the legacy bedrock there ({@link IDeepGenerator#legacyBedrockReplacement}). 7: also where Y
     * -1 is open, and air or fluid sources (lit by the World at the light stage). 8: worlds up to Y 319
     * ({@link #getMaxY}, {@link #getOuterSection}, {@link #resendOuterSections}, {@link #getSurfaceHeight}) and direct
     * sun light below 0. Read at runtime: call
     * {@link #apiVersion()} (a mod compiled against version 2 that runs with version 1 gets a {@code NoSuchMethodError}
     * it can catch, instead of a value copied in at compile time).
     */
    public static int apiVersion() {
        return 8;
    }

    /** Same as {@link #apiVersion()}; not a compile-time constant, so javac does not copy it into other mods. */
    public static final int API_VERSION = apiVersion();

    private BellowAPI() {}

    /** Lowest valid block Y (inclusive). 0 for worlds without deep layers. */
    public static int getMinY(World world) {
        return world == null ? 0 : ((IDeepWorld) world).bellow$getMinY();
    }

    /**
     * First Y above the world (exclusive): 256, or up to {@link DeepConstants#ABSOLUTE_MAX_Y} for worlds with upper
     * layers. {@code World.getHeight()} keeps answering 256: other mods use it to walk the 16 vanilla sections.
     *
     * @since API 8
     */
    public static int getMaxY(World world) {
        return world == null ? 256 : ((IDeepWorld) world).bellow$getMaxY();
    }

    /**
     * Whether blocks exist outside Y 0..255 in this world.
     *
     * @since API 8
     */
    public static boolean isExtended(World world) {
        return world != null
            && (((IDeepWorld) world).bellow$getMinY() < 0 || ((IDeepWorld) world).bellow$getMaxY() > 256);
    }

    public static boolean hasDeepLayers(World world) {
        return getMinY(world) < 0;
    }

    /**
     * Returns the storage of a deep section ({@code minY >> 4 <= sectionY < 0}) or {@code null}; sections below the
     * world floor (dormant data the world itself never reads) are not exposed. Do not cache the result across ticks:
     * chunks may reload.
     */
    public static ExtendedBlockStorage getDeepSection(Chunk chunk, int sectionY) {
        return sectionY < 0 ? getOuterSection(chunk, sectionY) : null;
    }

    /**
     * Returns the storage of a section outside the vanilla column ({@code sectionY < 0} or {@code >= 16}, inside the
     * bounds of the world), or {@code null}. A missing section above Y 255 is open air. Same rules as
     * {@link #getDeepSection}.
     *
     * @since API 8
     */
    public static ExtendedBlockStorage getOuterSection(Chunk chunk, int sectionY) {
        int slot = DeepConstants.slot(sectionY);
        if (slot < 0) return null;
        ExtendedBlockStorage[] outer = ((IDeepChunk) chunk).bellow$peekDeepSections();
        if (outer == null || sectionY << 4 < getMinY(chunk.worldObj) || sectionY << 4 >= getMaxY(chunk.worldObj))
            return null;
        return outer[slot];
    }

    /**
     * First Y of a column that sees the sky, from the floor to the ceiling of the world: one above the highest block
     * that stops light, or the floor for an open column. {@code Chunk.heightMap} holds the same value clamped to
     * 0..256, because other mods index sections with it.
     *
     * @since API 8
     */
    public static int getSurfaceHeight(Chunk chunk, int localX, int localZ) {
        return chunk.getHeightValue(localX & 15, localZ & 15);
    }

    /**
     * Registers a deep generator under a unique id (conventionally {@code modid:name}) with priority 0. Allowed until
     * the first server starts: register during preInit, init or postInit.
     *
     * @throws IllegalArgumentException for a duplicate id
     * @throws IllegalStateException    after registration closed
     */
    public static void registerGenerator(String id, IDeepGenerator generator) {
        DeepGenerators.register(id, generator, 0);
    }

    /**
     * Registers a deep generator with a priority. Generators run by ascending priority, then by id, whatever order the
     * mods loaded in (that order can change when mods are added); the list is logged and recorded per dimension in
     * {@code akashicbellow.dat}, with a warning when it changes.
     *
     * @since API 3
     */
    public static void registerGenerator(String id, IDeepGenerator generator, int priority) {
        DeepGenerators.register(id, generator, priority);
    }

    /**
     * Claims a dimension for the mod that defines its deep layer, until the first server starts (like
     * {@link #registerGenerator}). The dimension gets deep layers with this floor whatever {@code general.dimensions}
     * and
     * {@code general.minY} say, and only the given generator runs there: no other generator is asked, not even its
     * {@link IDeepGenerator#appliesTo}. A generator that claims dimensions runs only in the dimensions it claimed. A
     * save whose dimension already has a locked floor keeps it, with a warning. While the claimed generator is not
     * registered, no generator runs in the dimension (an error is logged; new chunks get the provisional layer).
     *
     * @param minY the floor, a multiple of 16 from -512 to -16
     * @throws IllegalArgumentException when the dimension is already claimed by another generator or with another
     *                                  floor (the same claim twice is allowed), or for an invalid floor or id
     * @throws IllegalStateException    after the first server started
     * @since API 5
     */
    public static void claimDimension(int dimensionId, int minY, String generatorId) {
        DeepGenerators.claim(dimensionId, minY, generatorId);
    }

    /**
     * The generator that claimed a dimension ({@link #claimDimension}), or null.
     *
     * @since API 5
     */
    public static String getDimensionOwner(int dimensionId) {
        return DeepGenerators.owner(dimensionId);
    }

    /** Ids of the registered deep generators, in the order they run (fixed once the first server starts). */
    public static List<String> getGeneratorIds() {
        return DeepGenerators.ids();
    }

    /**
     * Runs the deep stages that normally run after each world tick (sending decorated sections, {@code onDecorated},
     * the light stage, {@code onLit}) for everything queued now, including what they queue while running. For self
     * tests and tools that load chunks outside the tick loop (a server-started handler, a pre-generator); a running
     * server does this by itself.
     *
     * @since API 3
     */
    public static void runDeepStages(WorldServer world) {
        DeepStages.drain(world);
    }

    /**
     * Whether the chunk's deep layer is decorated (any state from {@link DeepConstants#GEN_DECORATED} on).
     *
     * @since API 3
     */
    public static boolean isDecorated(Chunk chunk) {
        return ((IDeepChunk) chunk).bellow$getGenState() >= DeepConstants.GEN_DECORATED;
    }

    /**
     * The {@code DeepConstants.STAGE_*} bits of what a generator did to a chunk, saved with the chunk: 0 when the
     * generator never saw it (a chunk generated before it was installed, or in a world it does not apply to). Server
     * side.
     *
     * @since API 3
     */
    public static int getGeneratorStages(Chunk chunk, String generatorId) {
        return GeneratorRecords.stages(chunk, generatorId);
    }

    /**
     * Data a generator keeps per chunk, saved with the chunk's deep data and kept unchanged while the generator is not
     * installed. Created empty on first use. Server main thread; call {@link Chunk#setChunkModified()} after changing
     * it. Keep it small: it is part of every save of the chunk.
     *
     * @since API 3
     */
    public static NBTTagCompound getGeneratorData(Chunk chunk, String generatorId) {
        return GeneratorRecords.data(chunk, generatorId);
    }

    /**
     * Whether the chunk still waits for the light stage: it was decorated with generators present, and the 5x5 chunks
     * around it were not all loaded and decorated since.
     *
     * @since API 3
     */
    public static boolean isLightPending(Chunk chunk) {
        return ((IDeepChunkInternal) chunk).bellow$isLightPending();
    }

    /**
     * Sends deep sections of a chunk again to the players that already received it, for blocks written straight into
     * the sections (writes through {@code World.setBlock} are sent by the world itself, and
     * {@link IDeepRegion#setBlock}
     * is sent when decoration ends). Players that receive the chunk later get it whole anyway. Does not mark the chunk
     * for saving: call {@link Chunk#setChunkModified()} too.
     *
     * @param slotMask bit {@link DeepConstants#slot slot(sectionY)} set for each section to send
     */
    public static void resendDeepSections(WorldServer world, Chunk chunk, int slotMask) {
        resendOuterSections(world, chunk, slotMask & 0xFFFFFFFFL);
    }

    /**
     * {@link #resendDeepSections} for sections below 0 and above Y 255.
     *
     * @param slotMask the {@link DeepConstants#outerBit} of each section to send
     * @since API 8
     */
    public static void resendOuterSections(WorldServer world, Chunk chunk, long slotMask) {
        if (slotMask == 0) return;
        LongHashMap instances = ((PlayerManagerAccessor) world.getPlayerManager()).bellow$getPlayerInstances();
        long key = (long) chunk.xPosition + 2147483647L | (long) chunk.zPosition + 2147483647L << 32;
        Object instance = instances.getValueByKey(key);
        if (instance != null) ((IDeepPlayerInstance) instance).bellow$resendDeep(slotMask);
    }
}
