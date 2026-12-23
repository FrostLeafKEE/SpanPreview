package com.prtsnote.spanpreview.client;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded LRU cache of immutable SegmentMesh objects keyed by shape kind and dimensions.
 * Identical beacons, conduits, lightning rods, or spawners share the exact same cached geometry.
 */
public final class GeometryCache {
    public static final byte KIND_BEACON = 1;
    public static final byte KIND_CONDUIT = 2;
    public static final byte KIND_LIGHTNING_ROD = 3;
    public static final byte KIND_SPAWNER_ACTIVATION = 4;
    public static final byte KIND_SPAWNER_SPAWN = 5;
    public static final byte KIND_HORIZONTAL_CIRCLE = 6;

    private static final int MAX_ENTRIES = 64;

    private record Key(byte kind, int primary, int secondary, int dashBucket) {
    }

    private final Map<Key, DashGeometry.SegmentMesh> cache = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, DashGeometry.SegmentMesh> eldest) {
            return size() > MAX_ENTRIES;
        }
    };

    private int cachedConfigVersion = -1;

    public void syncConfigVersion(int configVersion) {
        if (cachedConfigVersion != configVersion) {
            cache.clear();
            cachedConfigVersion = configVersion;
        }
    }

    public void clear() {
        cache.clear();
        cachedConfigVersion = -1;
    }

    public DashGeometry.SegmentMesh getBeacon(int range, int verticalExtend, float dashScale) {
        int dashBucket = Math.round(dashScale * 20.0f);
        Key key = new Key(KIND_BEACON, range, verticalExtend, dashBucket);
        return cache.computeIfAbsent(key, k -> DashGeometry.buildBeacon(range, verticalExtend, dashScale));
    }

    public DashGeometry.SegmentMesh getSphere(byte kind, int radius, float dashScale, float alpha) {
        int dashBucket = Math.round(dashScale * 20.0f);
        int alphaBucket = Math.round(alpha * 100.0f);
        Key key = new Key(kind, radius, alphaBucket, dashBucket);
        return cache.computeIfAbsent(key, k -> DashGeometry.buildSphereOrthogonal(radius, dashScale, alpha));
    }

    public DashGeometry.SegmentMesh getHorizontalCircle(float radius, float yOffset, float dashScale, float alpha) {
        int radiusBucket = Math.round(radius * 4.0f);
        int yBucket = Math.round(yOffset * 2.0f);
        int dashBucket = Math.round(dashScale * 20.0f);
        // Pack yOffset slightly with dashBucket to avoid key collisions while keeping slice caching bounded
        Key key = new Key(KIND_HORIZONTAL_CIRCLE, radiusBucket, yBucket, dashBucket);
        return cache.computeIfAbsent(key, k -> DashGeometry.buildHorizontalCircle(radius, yOffset, dashScale, alpha));
    }

    public DashGeometry.SegmentMesh getLightningRod(int displayRadius, boolean showGuide, float dashScale) {
        int dashBucket = Math.round(dashScale * 20.0f);
        Key key = new Key(KIND_LIGHTNING_ROD, displayRadius, showGuide ? 1 : 0, dashBucket);
        return cache.computeIfAbsent(key, k -> DashGeometry.buildLightningRod(displayRadius, showGuide, dashScale));
    }

    public DashGeometry.SegmentMesh getSpawnerSpawnBox(int spawnRange, float dashScale) {
        int dashBucket = Math.round(dashScale * 20.0f);
        Key key = new Key(KIND_SPAWNER_SPAWN, spawnRange, 0, dashBucket);
        return cache.computeIfAbsent(key, k -> DashGeometry.buildSpawnerSpawnBox(spawnRange, dashScale));
    }

    public int size() {
        return cache.size();
    }
}
