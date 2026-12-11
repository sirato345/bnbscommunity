package com.finance.view.component.stick;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CandleGeometryTest {
    @Test
    public void candleBodiesRetainSpacingAndStayCentered() {
        assertEquals(1, CandleGeometry.bodyWidth(1));
        assertEquals(1, CandleGeometry.bodyWidth(2));
        assertEquals(1, CandleGeometry.bodyWidth(3));
        assertEquals(2, CandleGeometry.bodyWidth(4));
        assertEquals(16, CandleGeometry.bodyWidth(18));
        for (int spacing = 1; spacing <= 60; spacing++) {
            int width = CandleGeometry.bodyWidth(spacing);
            int left = CandleGeometry.bodyLeft(0, spacing);
            assertEquals(spacing / 2, left + width / 2);
            assertEquals(Math.min(2, spacing - 1), spacing - width);
        }
    }
}
