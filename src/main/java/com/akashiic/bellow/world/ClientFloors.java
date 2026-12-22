package com.akashiic.bellow.world;

import java.util.concurrent.ConcurrentHashMap;

/** World bounds announced by the server, keyed by dimension. Plain data: safe to reference on a dedicated server. */
public final class ClientFloors {

    private static final ConcurrentHashMap<Integer, int[]> BOUNDS = new ConcurrentHashMap<>();

    private ClientFloors() {}

    public static void put(int dimension, int minY, int maxY) {
        BOUNDS.put(dimension, new int[] { minY, maxY });
    }

    /** @return the announced {floor, ceiling}, or null when the server has not announced this dimension. */
    public static int[] get(int dimension) {
        return BOUNDS.get(dimension);
    }

    private static volatile boolean rendererDirty;

    /** The bounds of the client world changed: the terrain renderer must rebuild its vertical grid. */
    public static void markRendererDirty() {
        rendererDirty = true;
    }

    public static boolean consumeRendererDirty() {
        boolean d = rendererDirty;
        rendererDirty = false;
        return d;
    }

    public static void clear() {
        BOUNDS.clear();
    }
}
