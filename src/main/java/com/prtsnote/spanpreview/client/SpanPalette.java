package com.prtsnote.spanpreview.client;

/**
 * Low-saturation, screenshot-friendly palette inspired by architectural drafting lines.
 * Intentionally distinct from LumenPreview's semantic green/yellow/red/cyan heatmap colors.
 */
public final class SpanPalette {
    /** Soft ice cyan for Beacon horizontal range and vertical corner extensions. */
    public static final int BEACON = 0x7CC7D9;
    /** Subtle cool slate for inactive/unpowered Beacon base indicator. */
    public static final int BEACON_INACTIVE = 0x8FAAB8;

    /** Muted sea teal for Conduit spherical effect range. */
    public static final int CONDUIT = 0x5BBFB5;
    /** Slightly brighter mist teal for the Conduit 8-block attack range ring. */
    public static final int CONDUIT_ATTACK = 0x8FE0D6;

    /** Warm brushed copper/amber for Lightning Rod protection range. */
    public static final int LIGHTNING_ROD = 0xD9A76A;

    /** Muted rose coral for Spawner player activation sphere. */
    public static final int SPAWNER_ACTIVATION = 0xD97878;
    /** Soft apricot for Spawner spawn volume box. */
    public static final int SPAWNER_SPAWN = 0xE0A26E;

    /** Misty slate white for 16x16 chunk boundaries. */
    public static final int CHUNK = 0xC8D3DC;
    /** Pale ice blue for 16x16x16 sub-chunk (section) boundaries. */
    public static final int SUB_CHUNK = 0x9AB5CC;

    private SpanPalette() {
    }

    public static float red(int rgb) {
        return ((rgb >> 16) & 0xFF) / 255.0f;
    }

    public static float green(int rgb) {
        return ((rgb >> 8) & 0xFF) / 255.0f;
    }

    public static float blue(int rgb) {
        return (rgb & 0xFF) / 255.0f;
    }
}
