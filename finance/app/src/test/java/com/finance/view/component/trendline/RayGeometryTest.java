package com.finance.view.component.trendline;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class RayGeometryTest {
    @Test
    public void extendsBeyondViewportFromDistantOriginsInBothDirections() {
        float[] right = RayGeometry.end(-4500, 300, -4490, 300, 1000, 600);
        assertTrue(right[0] > 1000);
        assertTrue(right[1] == 300);
        float[] left = RayGeometry.end(25000, 300, 24990, 300, 1000, 600);
        assertTrue(left[0] < 0);
        assertTrue(left[1] == 300);
        float[] down = RayGeometry.end(500, -25000, 500, -24990, 1000, 600);
        assertTrue(down[0] == 500);
        assertTrue(down[1] > 600);
        float[] up = RayGeometry.end(500, 30000, 500, 29990, 1000, 600);
        assertTrue(up[0] == 500);
        assertTrue(up[1] < 0);
    }

    @Test
    public void keepsDirectionForDiagonalAndDoesNotInventDirectionForCoincidentPoints() {
        float[] diagonal = RayGeometry.end(-6000, -6000, -5999, -5999, 1000, 600);
        assertTrue(diagonal[0] > 1000);
        assertTrue(diagonal[1] > 600);
        assertArrayEquals(new float[] {120, 80},
                RayGeometry.end(120, 80, 120, 80, 1000, 600), 0f);
    }

    @Test
    public void distantRayRemainsSelectableOnlyAlongItsForwardDirection() {
        assertEquals(0, RayGeometry.distanceToRay(-100000, 75, -99990, 75, 200, 75), 0);
        assertEquals(10, RayGeometry.distanceToRay(10, 0, 20, 0, 0, 0), 0);
        assertEquals(1, RayGeometry.distanceToRay(-100000, 75, -99990, 75, 200, 76), 0);
        assertEquals(5, RayGeometry.distanceToRay(1, 2, 1, 2, 4, 6), 0);
    }
}
