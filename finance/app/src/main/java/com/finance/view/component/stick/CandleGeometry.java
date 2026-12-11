package com.finance.view.component.stick;

public final class CandleGeometry {
    private CandleGeometry() {
    }

    public static int bodyWidth(int candleSpacing) {
        return Math.max(1, candleSpacing - StickInfo.BETWEEN_SPACE);
    }

    public static int bodyLeft(int slotLeft, int candleSpacing) {
        return slotLeft + (candleSpacing - bodyWidth(candleSpacing) + 1) / 2;
    }
}
