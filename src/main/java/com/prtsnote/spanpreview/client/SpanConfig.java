package com.prtsnote.spanpreview.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.prtsnote.spanpreview.SpanPreviewMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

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

        /** Base opacity for visible dashed lines (0.10 .. 0.95). */
        public float opacity = 0.72f;
        /** Multiplier applied to segments occluded behind blocks (0.0 disables occluded pass). */
        public float occludedAlphaFactor = 0.22f;
        /** Smooth distance fade start/end in blocks for normal-scale ranges. */
        public float fadeStart = 40.0f;
        public float fadeEnd = 104.0f;
        /** Scale factor applied to adaptive dash/gap lengths (0.5 .. 2.0). */
        public float dashScale = 1.0f;
        /** Half-width in world blocks for ribbon quads before distance compensation. */
        public float lineHalfWidth = 0.028f;

        public boolean showBeacon = true;
        public boolean showConduit = true;
        public boolean showLightningRod = true;
        public boolean showSpawner = true;

        /** Height of faint fading corner extensions on Beacon preview (0 .. 64). */
        public int beaconVerticalExtend = 18;
        /** Show horizontal slice ring matching player height for Conduit spheres. */
        public boolean conduitSliceRing = true;
        /** Show subtle 8-block inner attack ring on fully framed (42-block) Conduits. */
        public boolean conduitAttackRing = true;
        /** TRUE_128 shows real 128-block radius with strong distance fade; LOCAL_GUIDE shows compact 48-block compass ring. */
        public LightningDisplayMode lightningDisplayMode = LightningDisplayMode.TRUE_128;

        /** Preview tier used when holding a Beacon item (1..4 -> 20/30/40/50). */
        public int heldBeaconTier = 4;
        /** Preview tier used when holding a Conduit item (2..6 -> 32/48/64/80/96). */
        public int heldConduitTier = 6;

        /** Vertical height span (above and below player) for soft chunk corner lines. */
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
            backupCorruptConfig(path);
            SpanPreviewMod.LOGGER.warn("Failed to read {}, backed up corrupt file and using defaults.", path, e);
            data = new Data();
        }
        sanitize();
        version++;
    }

    private static void backupCorruptConfig(Path path) {
        try {
            Path backup = path.resolveSibling(path.getFileName().toString() + ".corrupt." + System.currentTimeMillis());
            Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            SpanPreviewMod.LOGGER.warn("Failed to back up corrupt config {}", path, ex);
        }
    }

    public static void save() {
        Path path = getConfigPath();
        try {
            Files.createDirectories(path.getParent());
            Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(tmp)) {
                GSON.toJson(data, writer);
            }
            try {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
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
