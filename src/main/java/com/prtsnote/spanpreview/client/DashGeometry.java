package com.prtsnote.spanpreview.client;

import java.util.Arrays;

/**
 * Pure float-array dashed segment geometry builder and immutable mesh container.
 * Each segment occupies 8 floats: x0, y0, z0, a0, x1, y1, z1, a1.
 * All coordinates are relative to the target anchor so meshes are reusable across identical ranges
 * and camera-relative double subtraction happens cleanly at render time.
 */
public final class DashGeometry {
    public static final int FLOATS_PER_SEGMENT = 8;

    private DashGeometry() {
    }

    public static final class SegmentMesh {
        public static final SegmentMesh EMPTY = new SegmentMesh(new float[0]);

        public final float[] data;
        public final int segmentCount;

        public SegmentMesh(float[] data) {
            this.data = data;
            this.segmentCount = data.length / FLOATS_PER_SEGMENT;
        }

        public boolean isEmpty() {
            return segmentCount == 0;
        }
    }

    public static final class Builder {
        private float[] buf;
        private int count; // number of floats written

        public Builder(int initialSegments) {
            this.buf = new float[Math.max(16, initialSegments) * FLOATS_PER_SEGMENT];
        }

        public void addSegment(float x0, float y0, float z0, float a0,
                               float x1, float y1, float z1, float a1) {
            ensureCapacity(FLOATS_PER_SEGMENT);
            int i = count;
            buf[i] = x0;
            buf[i + 1] = y0;
            buf[i + 2] = z0;
            buf[i + 3] = a0;
            buf[i + 4] = x1;
            buf[i + 5] = y1;
            buf[i + 6] = z1;
            buf[i + 7] = a1;
            count = i + FLOATS_PER_SEGMENT;
        }

        /**
         * Adds a dashed straight line from p0 to p1 with interpolated endpoint alphas.
         * Automatically centers the dash pattern so corners look balanced and symmetric.
         */
        public void addDashedLine(float x0, float y0, float z0, float a0,
                                  float x1, float y1, float z1, float a1,
                                  float dashLen, float gapLen) {
            float dx = x1 - x0;
            float dy = y1 - y0;
            float dz = z1 - z0;
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-4f) {
                return;
            }
            float period = dashLen + gapLen;
            if (dashLen <= 1e-4f || gapLen <= 1e-4f || len <= dashLen) {
                addSegment(x0, y0, z0, a0, x1, y1, z1, a1);
                return;
            }

            // Pick integer number of dashes so both ends land cleanly on dashes.
            int dashCount = Math.max(2, Math.round((len + gapLen) / period));
            float scaledDash = len / (dashCount + (dashCount - 1) * (gapLen / dashLen));
            float scaledGap = scaledDash * (gapLen / dashLen);
            float step = scaledDash + scaledGap;

            float invLen = 1.0f / len;
            for (int k = 0; k < dashCount; k++) {
                float s0 = k * step;
                float s1 = Math.min(len, s0 + scaledDash);
                float t0 = s0 * invLen;
                float t1 = s1 * invLen;
                addSegment(
                        x0 + dx * t0, y0 + dy * t0, z0 + dz * t0, a0 + (a1 - a0) * t0,
                        x0 + dx * t1, y0 + dy * t1, z0 + dz * t1, a0 + (a1 - a0) * t1
                );
            }
        }

        public void addDashedLine(float x0, float y0, float z0,
                                  float x1, float y1, float z1,
                                  float dashLen, float gapLen, float alpha) {
            addDashedLine(x0, y0, z0, alpha, x1, y1, z1, alpha, dashLen, gapLen);
        }

        public void addDashedHorizontalRect(float minX, float minZ, float maxX, float maxZ,
                                            float y, float dashLen, float gapLen, float alpha) {
            addDashedLine(minX, y, minZ, maxX, y, minZ, dashLen, gapLen, alpha);
            addDashedLine(maxX, y, minZ, maxX, y, maxZ, dashLen, gapLen, alpha);
            addDashedLine(maxX, y, maxZ, minX, y, maxZ, dashLen, gapLen, alpha);
            addDashedLine(minX, y, maxZ, minX, y, minZ, dashLen, gapLen, alpha);
        }

        public void addDashedBox(float minX, float minY, float minZ,
                                 float maxX, float maxY, float maxZ,
                                 float dashLen, float gapLen, float alpha) {
            addDashedHorizontalRect(minX, minZ, maxX, maxZ, minY, dashLen, gapLen, alpha);
            addDashedHorizontalRect(minX, minZ, maxX, maxZ, maxY, dashLen, gapLen, alpha);
            addDashedLine(minX, minY, minZ, minX, maxY, minZ, dashLen, gapLen, alpha);
            addDashedLine(maxX, minY, minZ, maxX, maxY, minZ, dashLen, gapLen, alpha);
            addDashedLine(maxX, minY, maxZ, maxX, maxY, maxZ, dashLen, gapLen, alpha);
            addDashedLine(minX, minY, maxZ, minX, maxY, maxZ, dashLen, gapLen, alpha);
        }

        /** Adds a subtle vertical guide that fades out toward its far end. */
        public void addFadingVerticalLine(float x, float yStart, float yEnd, float z,
                                          float startAlpha, float endAlpha,
                                          float dashLen, float gapLen) {
            addDashedLine(x, yStart, z, startAlpha, x, yEnd, z, endAlpha, dashLen, gapLen);
        }

        public void addDashedCircleXZ(float cx, float cy, float cz, float radius,
                                      int segments, float dashLen, float gapLen, float alpha) {
            addDashedCircle(cx, cy, cz, radius, segments, dashLen, gapLen, alpha, AxisPlane.XZ);
        }

        public void addDashedCircleXY(float cx, float cy, float cz, float radius,
                                      int segments, float dashLen, float gapLen, float alpha) {
            addDashedCircle(cx, cy, cz, radius, segments, dashLen, gapLen, alpha, AxisPlane.XY);
        }

        public void addDashedCircleYZ(float cx, float cy, float cz, float radius,
                                      int segments, float dashLen, float gapLen, float alpha) {
            addDashedCircle(cx, cy, cz, radius, segments, dashLen, gapLen, alpha, AxisPlane.YZ);
        }

        private enum AxisPlane {
            XZ, XY, YZ
        }

        private void addDashedCircle(float cx, float cy, float cz, float radius,
                                     int segments, float dashLen, float gapLen, float alpha, AxisPlane plane) {
            if (radius <= 0.01f) {
                return;
            }
            float circumference = (float) (2.0 * Math.PI * radius);
            float period = Math.max(0.2f, dashLen + gapLen);
            int dashCount = Math.max(8, Math.round(circumference / period));
            float duty = Math.max(0.15f, Math.min(0.95f, dashLen / period));
            float arcStep = (float) (2.0 * Math.PI / dashCount);
            float dashArc = arcStep * duty;
            int subSteps = Math.max(1, Math.min(4, (int) Math.ceil((double) segments * duty / dashCount)));

            for (int i = 0; i < dashCount; i++) {
                float thetaStart = i * arcStep;
                float subArc = dashArc / subSteps;
                for (int s = 0; s < subSteps; s++) {
                    float a = thetaStart + s * subArc;
                    float b = a + subArc;
                    float ca = (float) Math.cos(a) * radius;
                    float sa = (float) Math.sin(a) * radius;
                    float cb = (float) Math.cos(b) * radius;
                    float sb = (float) Math.sin(b) * radius;
                    switch (plane) {
                        case XZ -> addSegment(cx + ca, cy, cz + sa, alpha, cx + cb, cy, cz + sb, alpha);
                        case XY -> addSegment(cx + ca, cy + sa, cz, alpha, cx + cb, cy + sb, cz, alpha);
                        case YZ -> addSegment(cx, cy + ca, cz + sa, alpha, cx, cy + cb, cz + sb, alpha);
                    }
                }
            }
        }

        public SegmentMesh build() {
            if (count == 0) {
                return SegmentMesh.EMPTY;
            }
            return new SegmentMesh(Arrays.copyOf(buf, count));
        }

        private void ensureCapacity(int additional) {
            if (count + additional <= buf.length) {
                return;
            }
            int newLen = Math.max(buf.length * 2, count + additional);
            buf = Arrays.copyOf(buf, newLen);
        }
    }

    /** Builds a Beacon horizontal square + subtle fading vertical corner extensions. */
    public static SegmentMesh buildBeacon(int range, int verticalExtend, float dashScale) {
        float minX = -range;
        float maxX = 1.0f + range;
        float minZ = -range;
        float maxZ = 1.0f + range;
        float dash = RangeMath.recommendedDashLength(range) * dashScale;
        float gap = RangeMath.recommendedGapLength(range) * dashScale;

        Builder b = new Builder(256);
        // Primary horizontal plane at beacon base level (+0.04 lift avoids z-fighting with floor)
        b.addDashedHorizontalRect(minX, minZ, maxX, maxZ, 0.04f, dash, gap, 1.0f);
        // Soft inner crosshair anchor ticks around the corners
        float cornerTick = Math.min(3.0f, range * 0.12f);
        b.addSegment(minX, 0.04f, minZ, 0.9f, minX + cornerTick, 0.04f, minZ, 0.9f);
        b.addSegment(minX, 0.04f, minZ, 0.9f, minX, 0.04f, minZ + cornerTick, 0.9f);
        b.addSegment(maxX, 0.04f, minZ, 0.9f, maxX - cornerTick, 0.04f, minZ, 0.9f);
        b.addSegment(maxX, 0.04f, minZ, 0.9f, maxX, 0.04f, minZ + cornerTick, 0.9f);
        b.addSegment(maxX, 0.04f, maxZ, 0.9f, maxX - cornerTick, 0.04f, maxZ, 0.9f);
        b.addSegment(maxX, 0.04f, maxZ, 0.9f, maxX, 0.04f, maxZ - cornerTick, 0.9f);
        b.addSegment(minX, 0.04f, maxZ, 0.9f, minX + cornerTick, 0.04f, maxZ, 0.9f);
        b.addSegment(minX, 0.04f, maxZ, 0.9f, minX, 0.04f, maxZ - cornerTick, 0.9f);

        if (verticalExtend > 0) {
            float up = verticalExtend;
            float down = -Math.min(verticalExtend, range);
            float vDash = dash * 0.9f;
            float vGap = gap * 1.1f;
            // Subtle fading corner verticals (upward extends toward sky, downward toward beacon floor)
            b.addFadingVerticalLine(minX, 0.04f, up, minZ, 0.55f, 0.0f, vDash, vGap);
            b.addFadingVerticalLine(maxX, 0.04f, up, minZ, 0.55f, 0.0f, vDash, vGap);
            b.addFadingVerticalLine(maxX, 0.04f, up, maxZ, 0.55f, 0.0f, vDash, vGap);
            b.addFadingVerticalLine(minX, 0.04f, up, maxZ, 0.55f, 0.0f, vDash, vGap);

            b.addFadingVerticalLine(minX, 0.04f, down, minZ, 0.35f, 0.0f, vDash, vGap);
            b.addFadingVerticalLine(maxX, 0.04f, down, minZ, 0.35f, 0.0f, vDash, vGap);
            b.addFadingVerticalLine(maxX, 0.04f, down, maxZ, 0.35f, 0.0f, vDash, vGap);
            b.addFadingVerticalLine(minX, 0.04f, down, maxZ, 0.35f, 0.0f, vDash, vGap);
        }
        return b.build();
    }

    /** Builds three orthogonal dashed great circles centered at (0.5, 0.5, 0.5) for spherical range. */
    public static SegmentMesh buildSphereOrthogonal(int radius, float dashScale, float alpha) {
        if (radius <= 0) {
            return SegmentMesh.EMPTY;
        }
        float dash = RangeMath.recommendedDashLength(radius) * dashScale;
        float gap = RangeMath.recommendedGapLength(radius) * dashScale;
        int segs = RangeMath.recommendedCircleSegments(radius);

        Builder b = new Builder(segs * 3);
        b.addDashedCircleXZ(0.5f, 0.5f, 0.5f, radius, segs, dash, gap, alpha);
        b.addDashedCircleXY(0.5f, 0.5f, 0.5f, radius, segs, dash, gap, alpha * 0.72f);
        b.addDashedCircleYZ(0.5f, 0.5f, 0.5f, radius, segs, dash, gap, alpha * 0.72f);
        return b.build();
    }

    /** Builds a single horizontal dashed circle centered at (0.5, yOffset, 0.5) with unit alpha. */
    public static SegmentMesh buildHorizontalCircle(float radius, float yOffset, float dashScale) {
        if (radius <= 0.1f) {
            return SegmentMesh.EMPTY;
        }
        float dash = RangeMath.recommendedDashLength(radius) * dashScale;
        float gap = RangeMath.recommendedGapLength(radius) * dashScale;
        int segs = RangeMath.recommendedCircleSegments(radius);

        Builder b = new Builder(segs);
        b.addDashedCircleXZ(0.5f, yOffset, 0.5f, radius, segs, dash, gap, 1.0f);
        return b.build();
    }

    /** Builds Lightning Rod ring + subtle fading vertical column guide centered on the rod block. */
    public static SegmentMesh buildLightningRod(int displayRadius, boolean showGuide, float dashScale) {
        float dash = RangeMath.recommendedDashLength(displayRadius) * dashScale;
        float gap = RangeMath.recommendedGapLength(displayRadius) * dashScale;
        int segs = RangeMath.recommendedCircleSegments(displayRadius);

        Builder b = new Builder(segs + 32);
        // Main horizontal protection ring
        b.addDashedCircleXZ(0.5f, 0.08f, 0.5f, displayRadius, segs, dash, gap, 0.95f);
        // Subtle compass ticks pointing inward from cardinal edges
        float tick = Math.min(6.0f, displayRadius * 0.08f);
        b.addSegment(0.5f + displayRadius, 0.08f, 0.5f, 0.9f, 0.5f + displayRadius - tick, 0.08f, 0.5f, 0.2f);
        b.addSegment(0.5f - displayRadius, 0.08f, 0.5f, 0.9f, 0.5f - displayRadius + tick, 0.08f, 0.5f, 0.2f);
        b.addSegment(0.5f, 0.08f, 0.5f + displayRadius, 0.9f, 0.5f, 0.08f, 0.5f + displayRadius - tick, 0.2f);
        b.addSegment(0.5f, 0.08f, 0.5f - displayRadius, 0.9f, 0.5f, 0.08f, 0.5f - displayRadius + tick, 0.2f);
        if (showGuide) {
            // Subtle inner anchor halo around the rod itself
            b.addDashedCircleXZ(0.5f, 0.05f, 0.5f, 2.5f, 32, 0.35f, 0.25f, 0.70f);
            // Gentle vertical spire guide fading into sky
            b.addFadingVerticalLine(0.5f, 1.0f, 30.0f, 0.5f, 0.65f, 0.0f, 0.85f, 0.55f);
        }
        return b.build();
    }

    /**
     * Builds Spawner spawn volume box.
     * Vanilla BaseSpawner offsets spawn positions horizontally by (rand-rand)*spawnRange around (x+0.5, z+0.5)
     * and vertically across y-1 .. y+2.
     */
    public static SegmentMesh buildSpawnerSpawnBox(int spawnRange, float dashScale) {
        float minX = 0.5f - spawnRange;
        float maxX = 0.5f + spawnRange;
        float minZ = 0.5f - spawnRange;
        float maxZ = 0.5f + spawnRange;
        float minY = -1.0f;
        float maxY = 2.0f;
        float dash = RangeMath.recommendedDashLength(spawnRange) * dashScale;
        float gap = RangeMath.recommendedGapLength(spawnRange) * dashScale;

        Builder b = new Builder(96);
        b.addDashedBox(minX, minY, minZ, maxX, maxY, maxZ, dash, gap, 0.90f);
        return b.build();
    }
}
