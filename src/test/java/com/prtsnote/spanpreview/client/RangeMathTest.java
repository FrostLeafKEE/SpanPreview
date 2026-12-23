package com.prtsnote.spanpreview.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RangeMathTest {
    @Test
    void beaconRangesMatchVanilla() {
        assertEquals(20, RangeMath.beaconRange(1));
        assertEquals(30, RangeMath.beaconRange(2));
        assertEquals(40, RangeMath.beaconRange(3));
        assertEquals(50, RangeMath.beaconRange(4));
        assertEquals(20, RangeMath.beaconRange(0));
        assertEquals(50, RangeMath.beaconRange(9));
    }

    @Test
    void conduitRangesMatchVanillaFormula() {
        assertEquals(0, RangeMath.conduitRangeFromFrames(0));
        assertEquals(0, RangeMath.conduitRangeFromFrames(15));
        assertEquals(32, RangeMath.conduitRangeFromFrames(16));
        assertEquals(32, RangeMath.conduitRangeFromFrames(20));
        assertEquals(48, RangeMath.conduitRangeFromFrames(21));
        assertEquals(64, RangeMath.conduitRangeFromFrames(28));
        assertEquals(80, RangeMath.conduitRangeFromFrames(35));
        assertEquals(96, RangeMath.conduitRangeFromFrames(42));
        assertEquals(96, RangeMath.conduitRangeFromFrames(99));
    }

    @Test
    void sphereSliceRadiusIsExact() {
        assertEquals(50.0, RangeMath.sphereSliceRadius(50.0, 0.0), 1e-6);
        assertEquals(30.0, RangeMath.sphereSliceRadius(50.0, 40.0), 1e-6);
        assertEquals(0.0, RangeMath.sphereSliceRadius(50.0, 50.0), 1e-6);
        assertEquals(0.0, RangeMath.sphereSliceRadius(50.0, 80.0), 1e-6);
    }

    @Test
    void distanceFadeIsSmoothAndBounded() {
        assertEquals(1.0f, RangeMath.distanceFade(0.0, 40.0, 100.0), 1e-6f);
        assertEquals(1.0f, RangeMath.distanceFade(40.0, 40.0, 100.0), 1e-6f);
        assertEquals(0.5f, RangeMath.distanceFade(70.0, 40.0, 100.0), 1e-6f);
        assertEquals(0.0f, RangeMath.distanceFade(100.0, 40.0, 100.0), 1e-6f);
        assertEquals(0.0f, RangeMath.distanceFade(150.0, 40.0, 100.0), 1e-6f);
    }

    @Test
    void ribbonWidthSlimsNearAndCompensatesFar() {
        float base = 0.028f;
        float veryNear = RangeMath.ribbonHalfWidth(base, 1.5);
        float mid = RangeMath.ribbonHalfWidth(base, 16.0);
        float far = RangeMath.ribbonHalfWidth(base, 128.0);
        assertTrue(veryNear < mid, "Close-up ribbons should slim down");
        assertEquals(base, mid, 1e-6f);
        assertTrue(far >= 0.12f, "128-block arc should stay ~1.5 px wide at 1080p");
        assertTrue(far <= base * 5.2f + 1e-6f);
    }
}
