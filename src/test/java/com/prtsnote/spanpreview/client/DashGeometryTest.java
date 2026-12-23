package com.prtsnote.spanpreview.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DashGeometryTest {
    @Test
    void beaconMeshCoversExactVanillaBounds() {
        DashGeometry.SegmentMesh mesh = DashGeometry.buildBeacon(50, 16, 1.0f);
        assertFalse(mesh.isEmpty());
        assertEquals(0, mesh.data.length % DashGeometry.FLOATS_PER_SEGMENT);

        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY;
        float maxZ = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < mesh.data.length; i += DashGeometry.FLOATS_PER_SEGMENT) {
            minX = Math.min(minX, Math.min(mesh.data[i], mesh.data[i + 4]));
            maxX = Math.max(maxX, Math.max(mesh.data[i], mesh.data[i + 4]));
            minZ = Math.min(minZ, Math.min(mesh.data[i + 2], mesh.data[i + 6]));
            maxZ = Math.max(maxZ, Math.max(mesh.data[i + 2], mesh.data[i + 6]));
        }
        assertEquals(-50.0f, minX, 1e-4f);
        assertEquals(51.0f, maxX, 1e-4f);
        assertEquals(-50.0f, minZ, 1e-4f);
        assertEquals(51.0f, maxZ, 1e-4f);
    }

    @Test
    void geometryCacheReusesIdenticalMeshes() {
        GeometryCache cache = new GeometryCache();
        DashGeometry.SegmentMesh a = cache.getBeacon(50, 18, 1.0f);
        DashGeometry.SegmentMesh b = cache.getBeacon(50, 18, 1.0f);
        assertSame(a, b);
        assertEquals(1, cache.size());

        DashGeometry.SegmentMesh c = cache.getBeacon(40, 18, 1.0f);
        assertNotSame(a, c);
        assertEquals(2, cache.size());

        cache.syncConfigVersion(99);
        assertEquals(0, cache.size());
    }

    @Test
    void spawnerSpawnBoxMatchesVanillaRange() {
        DashGeometry.SegmentMesh mesh = DashGeometry.buildSpawnerSpawnBox(4, 1.0f);
        assertFalse(mesh.isEmpty());
        float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < mesh.data.length; i += DashGeometry.FLOATS_PER_SEGMENT) {
            minX = Math.min(minX, Math.min(mesh.data[i], mesh.data[i + 4]));
            maxX = Math.max(maxX, Math.max(mesh.data[i], mesh.data[i + 4]));
            minY = Math.min(minY, Math.min(mesh.data[i + 1], mesh.data[i + 5]));
            maxY = Math.max(maxY, Math.max(mesh.data[i + 1], mesh.data[i + 5]));
        }
        assertEquals(-3.5f, minX, 1e-4f);
        assertEquals(4.5f, maxX, 1e-4f);
        assertEquals(-1.0f, minY, 1e-4f);
        assertEquals(2.0f, maxY, 1e-4f);
    }

    @Test
    void orthogonalSphereHasReasonableSegmentBudget() {
        DashGeometry.SegmentMesh mesh = DashGeometry.buildSphereOrthogonal(96, 1.0f, 0.9f);
        assertTrue(mesh.segmentCount > 100 && mesh.segmentCount < 4000,
                "Unexpected segment count: " + mesh.segmentCount);
    }

    @Test
    void horizontalCircleMeshUsesUnitAlphaAndReusesCache() {
        GeometryCache cache = new GeometryCache();
        DashGeometry.SegmentMesh first = cache.getHorizontalCircle(8.0f, 0.5f, 1.0f);
        DashGeometry.SegmentMesh second = cache.getHorizontalCircle(8.0f, 0.5f, 1.0f);
        assertSame(first, second);
        assertFalse(first.isEmpty());
        for (int i = 0; i < first.data.length; i += DashGeometry.FLOATS_PER_SEGMENT) {
            assertEquals(1.0f, first.data[i + 3], 1e-6f);
            assertEquals(1.0f, first.data[i + 7], 1e-6f);
        }
    }
}
