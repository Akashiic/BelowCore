package com.akashiic.bellow.api;

public final class DeepConstants {

    /** Deepest floor supported by storage, network and lighting encodings. */
    public static final int ABSOLUTE_MIN_Y = -512;

    /** Number of deep section slots per chunk ({@code -ABSOLUTE_MIN_Y / 16}). */
    public static final int MAX_DEEP_SECTIONS = 32;

    /**
     * Highest ceiling (exclusive) supported by storage, network and lighting encodings: the one of modern Minecraft.
     *
     * @since API 8
     */
    public static final int ABSOLUTE_MAX_Y = 320;

    /**
     * Number of section slots per chunk above the vanilla column ({@code (ABSOLUTE_MAX_Y - 256) / 16}).
     *
     * @since API 8
     */
    public static final int MAX_UPPER_SECTIONS = 4;

    // Generation states of a chunk (IDeepChunk.bellow$getGenState). A later version may add states after DECORATED,
    // always numbered above it and without changing the saved format: compare with >=, never ==.
    public static final byte GEN_NONE = 0;
    public static final byte GEN_TERRAIN = 1;
    public static final byte GEN_DECORATED = 2;

    // Stages a deep generator went through on a chunk (BellowAPI.getGeneratorStages), saved with the chunk.
    /** {@link IDeepGenerator#generateTerrain} ran. */
    public static final int STAGE_TERRAIN = 1;
    /** {@link IDeepGenerator#decorate} ran with this chunk at the centre. */
    public static final int STAGE_DECORATE = 2;
    /** {@link IDeepGenerator#onDecorated} ran (or failed {@code 3} times). */
    public static final int STAGE_ON_DECORATED = 4;
    /** {@link IDeepGenerator#onLit} ran (or failed {@code 3} times). */
    public static final int STAGE_ON_LIT = 8;

    private DeepConstants() {}

    /**
     * Slots per chunk outside the vanilla column: the deep ones (0..31), then the upper ones (32..35). Not a
     * compile-time constant for other mods: it may grow.
     *
     * @since API 8
     */
    public static int outerSlots() {
        return MAX_DEEP_SECTIONS + MAX_UPPER_SECTIONS;
    }

    /**
     * Slot of a section index {@code sy = y >> 4} outside the vanilla column ({@code sy < 0}, and since API 8
     * {@code sy >= 16}), or -1 when it is a vanilla section or out of storage range.
     */
    public static int slot(int sectionY) {
        if (sectionY < 0) return sectionY >= -MAX_DEEP_SECTIONS ? sectionY + MAX_DEEP_SECTIONS : -1;
        return sectionY >= 16 && sectionY < 16 + MAX_UPPER_SECTIONS ? sectionY - 16 + MAX_DEEP_SECTIONS : -1;
    }

    /**
     * Section index of a slot, the inverse of {@link #slot}.
     *
     * @since API 8
     */
    public static int sectionY(int slot) {
        return slot < MAX_DEEP_SECTIONS ? slot - MAX_DEEP_SECTIONS : slot - MAX_DEEP_SECTIONS + 16;
    }

    /**
     * Bit of a deep section in the slot mask of {@link BellowAPI#resendDeepSections}, 0 when it is not a deep section.
     */
    public static int slotBit(int sectionY) {
        return sectionY < 0 && sectionY >= -MAX_DEEP_SECTIONS ? 1 << sectionY + MAX_DEEP_SECTIONS : 0;
    }

    /**
     * Bit of a section in the slot mask of {@link BellowAPI#resendOuterSections}, 0 when it is a vanilla section or
     * out of storage range.
     *
     * @since API 8
     */
    public static long outerBit(int sectionY) {
        int slot = slot(sectionY);
        return slot < 0 ? 0L : 1L << slot;
    }

    /** Rounds a configured floor down to a multiple of 16 and clamps it to the supported range. */
    public static int sanitizeMinY(int minY) {
        if (minY >= 0) return 0;
        int floored = minY & ~15;
        return Math.max(floored, ABSOLUTE_MIN_Y);
    }

    /**
     * Rounds a configured ceiling (exclusive) up to a multiple of 16 and clamps it to the supported range.
     *
     * @since API 8
     */
    public static int sanitizeMaxY(int maxY) {
        if (maxY <= 256) return 256;
        return Math.min(maxY + 15 & ~15, ABSOLUTE_MAX_Y);
    }
}
