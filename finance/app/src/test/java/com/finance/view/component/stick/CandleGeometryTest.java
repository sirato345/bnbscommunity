package com.finance.view.component.stick;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CandleGeometryTest {
    @Test
    public void minimumSpacingRetainsVisibleCandleBody() {
        // BETWEEN_SPACE = 0px，所以 bodyWidth = max(1, candleSpacing - 0) = candleSpacing
        assertEquals(1, CandleGeometry.bodyWidth(1));  // 1-0=1
        assertEquals(2, CandleGeometry.bodyWidth(2));  // 2-0=2
        assertEquals(3, CandleGeometry.bodyWidth(3));  // 3-0=3
        assertEquals(4, CandleGeometry.bodyWidth(4));  // 4-0=4
        assertEquals(20, CandleGeometry.bodyWidth(20)); // 20-0=20
    }
}
