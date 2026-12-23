package com.prtsnote.spanpreview.client;

/**
 * Pure, Minecraft-independent range formulas verified against MC 1.21.1 vanilla bytecode.
 */
public final class RangeMath {
    public static final int BEACON_MIN_TIER = 1;
    public static final int BEACON_MAX_TIER = 4;

    public static final int CONDUIT_MIN_ACTIVE_FRAMES = 16;
    public static final int CONDUIT_MAX_FRAMES = 42;
    public static final int CONDUIT_MIN_TIER = 2; // 32 blocks
    public static final int CONDUIT_MAX_TIER = 6; // 96 blocks
    public static final int CONDUIT_ATTACK_RANGE = 8;

    public static final int LIGHTNING_ROD_RADIUS = 128;

    public static final int DEFAULT_SPAWNER_ACTIVATION_RANGE = 16;
    public static final int DEFAULT_SPAWNER_SPAWN_RANGE = 4;

    private RangeMath() {
    }

    /** BeaconBlockEntity.applyEffects: range = levels * 10 + 10 (20/30/40/50). */
    public static int beaconRange(int level) {
        int clamped = clampInt(level, BEACON_MIN_TIER, BEACON_MAX_TIER);
        return clamped * 10 + 10;
    }

    /** ConduitBlockEntity.applyEffects: range = (frameCount / 7) * 16 (0 if < 16 frames). */
    public static int conduitRangeFromFrames(int frameBlocks) {
        if (frameBlocks < CONDUIT_MIN_ACTIVE_FRAMES) {
            return 0;
        }
        int clamped = Math.min(frameBlocks, CONDUIT_MAX_FRAMES);
        return (clamped / 7) * 16;
    }

    /** Conduit preview tier (2..6) mapped to exact vanilla range (32/48/64/80/96). */
    public static int conduitRangeFromTier(int tier) {
        int clamped = clampInt(tier, CONDUIT_MIN_TIER, CONDUIT_MAX_TIER);
        return clamped * 16;
    }

    /** Radius of a horizontal slice circle intersecting a sphere of given radius at height offset dy. */
    public static double sphereSliceRadius(double radius, double dy) {
        double rSq = radius * radius;
        double dSq = dy * dy;
        if (dSq >= rSq) {
            return 0.0;
        }
        return Math.sqrt(rSq - dSq);
    }

    /** Smooth cubic hermite distance fade: 1.0 within fadeStart, 0.0 beyond fadeEnd. */
    public static float distanceFade(double distance, double fadeStart, double fadeEnd) {
        if (fadeEnd <= fadeStart) {
            return distance <= fadeStart ? 1.0f : 0.0f;
        }
        if (distance <= fadeStart) {
            return 1.0f;
        }
        if (distance >= fadeEnd) {
            return 0.0f;
        }
        double t = (distance - fadeStart) / (fadeEnd - fadeStart);
        double smooth = t * t * (3.0 - 2.0 * t);
        return (float) (1.0 - smooth);
    }

    /** Adaptive dash length so small boxes look crisp and 128-block rings never flicker or blow up vertex count. */
    public static float recommendedDashLength(double radius) {
        if (radius <= 6.0) {
            return 0.45f;
        }
        if (radius <= 18.0) {
            return 0.72f;
        }
        if (radius <= 52.0) {
            return 1.05f;
        }
        if (radius <= 100.0) {
            return 1.45f;
        }
        return 2.40f;
    }

    /** Adaptive gap length paired with recommendedDashLength. */
    public static float recommendedGapLength(double radius) {
        return recommendedDashLength(radius) * 0.62f;
    }

    /** Adaptive circle segment count matching visual smoothness without wasting vertices. */
    public static int recommendedCircleSegments(double radius) {
        int raw = (int) Math.round(radius * 3.2);
        return clampInt(raw, 48, 224);
    }

    /**
     * Distance-aware ribbon half-width: slims close-up rings (e.g. underwater conduit inner ring)
     * and enforces a subtle ~1.5 px projection floor at 1080p for distant 50-128 block arcs.
     */
    public static float ribbonHalfWidth(float baseHalfWidth, double distance) {
        if (distance < 8.0) {
            float t = clampFloat((float) ((distance - 1.5) / 6.5), 0.0f, 1.0f);
            float scale = 0.52f + 0.48f * t;
            return baseHalfWidth * scale;
        }
        float farScale = 1.0f + Math.max(0.0f, (float) distance - 16.0f) * 0.017f;
        // ~1.5 px full width at 1080p / 70 deg vertical FOV: dist * 0.00098 half-width
        float pixelFloorHalfWidth = (float) (distance * 0.00098);
        float candidate = Math.max(baseHalfWidth * farScale, pixelFloorHalfWidth);
        return clampFloat(candidate, baseHalfWidth, baseHalfWidth * 5.2f);
    }

    public static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static float clampFloat(float value, float min, float max) {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }
}
