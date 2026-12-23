package com.prtsnote.spanpreview.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.prtsnote.spanpreview.SpanPreviewMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SpanConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path configPath;

    private static Data data = new Data();
    private static int version = 1;

    private SpanConfig() {
    }

    private static Path getConfigPath() {
        if (configPath == null) {
            configPath = FabricLoader.getInstance().getConfigDir().resolve("spanpreview.json");
        }
        return configPath;
    }

    public enum PreviewMode {
        AUTO,
        ALWAYS_ON,
        OFF;

        public PreviewMode next() {
            return switch (this) {
                case AUTO -> ALWAYS_ON;
                case ALWAYS_ON -> OFF;
                case OFF -> AUTO;
            };
        }

        public String translationKey() {
            return switch (this) {
                case AUTO -> "message.spanpreview.mode.auto";
                case ALWAYS_ON -> "message.spanpreview.mode.always_on";
                case OFF -> "message.spanpreview.mode.off";
            };
        }
    }

    public enum ChunkMode {
        OFF,
        CHUNK,
        CHUNK_AND_SECTION;

        public ChunkMode next() {
            return switch (this) {
                case OFF -> CHUNK;
                case CHUNK -> CHUNK_AND_SECTION;
                case CHUNK_AND_SECTION -> OFF;
            };
        }

        public String translationKey() {
            return switch (this) {
                case OFF -> "message.spanpreview.chunk.off";
                case CHUNK -> "message.spanpreview.chunk.only";
                case CHUNK_AND_SECTION -> "message.spanpreview.chunk.section";
            };
        }
    }

    public enum LightningDisplayMode {
        TRUE_128,
        LOCAL_GUIDE;

        public LightningDisplayMode next() {
            return this == TRUE_128 ? LOCAL_GUIDE : TRUE_128;
        }
    }

    public static final class Data {
        public PreviewMode mode = PreviewMode.AUTO;
        public ChunkMode chunkMode = ChunkMode.OFF;

        public float opacity = 0.72f;
        public float occludedAlphaFactor = 0.22f;
        public float fadeStart = 40.0f;
        public float fadeEnd = 104.0f;
        public float dashScale = 1.0f;
        public float lineHalfWidth = 0.028f;

        public boolean showBeacon = true;
        public boolean showConduit = true;
        public boolean showLightningRod = true;
        public boolean showSpawner = true;

        public int beaconVerticalExtend = 18;
        public boolean conduitSliceRing = true;
        public boolean conduitAttackRing = true;
        public LightningDisplayMode lightningDisplayMode = LightningDisplayMode.TRUE_128;

        public int heldBeaconTier = 4;
        public int heldConduitTier = 6;

        public int chunkVerticalSpan = 28;

        public boolean hideOnF1 = true;
    }

    public static Data get() {
        return data;
    }

    public static int getVersion() {
        return version;
    }

    public static PreviewMode cycleMode() {
        data.mode = data.mode.next();
        version++;
        save();
        return data.mode;
    }

    public static ChunkMode cycleChunkMode() {
        data.chunkMode = data.chunkMode.next();
        version++;
        save();
        return data.chunkMode;
    }

    public static void markModifiedAndSave() {
        sanitize();
        version++;
        save();
    }

    public static void notifyChanged() {
        sanitize();
        version++;
    }

    public static void load() {
        Path path = getConfigPath();
        if (!Files.exists(path)) {
            data = new Data();
            sanitize();
            save();
            version++;
            return;
        }
        try (Reader reader = Files.newBufferedReader(path)) {
            Data loaded = GSON.fromJson(reader, Data.class);
            data = loaded != null ? loaded : new Data();
        } catch (Exception e) {
            SpanPreviewMod.LOGGER.warn("Failed to read {}, using defaults.", path, e);
            data = new Data();
        }
        sanitize();
        version++;
    }

    public static void save() {
        Path path = getConfigPath();
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path)) {
                GSON.toJson(data, writer);
            }
        } catch (IOException e) {
            SpanPreviewMod.LOGGER.warn("Failed to save {}", path, e);
        }
    }

    private static void sanitize() {
        if (data.mode == null) {
            data.mode = PreviewMode.AUTO;
        }
        if (data.chunkMode == null) {
            data.chunkMode = ChunkMode.OFF;
        }
        if (data.lightningDisplayMode == null) {
            data.lightningDisplayMode = LightningDisplayMode.TRUE_128;
        }
        data.opacity = RangeMath.clampFloat(data.opacity, 0.10f, 0.95f);
        data.occludedAlphaFactor = RangeMath.clampFloat(data.occludedAlphaFactor, 0.0f, 0.65f);
        data.fadeStart = RangeMath.clampFloat(data.fadeStart, 8.0f, 128.0f);
        data.fadeEnd = RangeMath.clampFloat(data.fadeEnd, Math.max(16.0f, data.fadeStart + 8.0f), 196.0f);
        data.dashScale = RangeMath.clampFloat(data.dashScale, 0.5f, 2.0f);
        data.lineHalfWidth = RangeMath.clampFloat(data.lineHalfWidth, 0.012f, 0.08f);
        data.beaconVerticalExtend = RangeMath.clampInt(data.beaconVerticalExtend, 0, 64);
        data.heldBeaconTier = RangeMath.clampInt(data.heldBeaconTier, RangeMath.BEACON_MIN_TIER, RangeMath.BEACON_MAX_TIER);
        data.heldConduitTier = RangeMath.clampInt(data.heldConduitTier, RangeMath.CONDUIT_MIN_TIER, RangeMath.CONDUIT_MAX_TIER);
        data.chunkVerticalSpan = RangeMath.clampInt(data.chunkVerticalSpan, 8, 64);
    }
}
