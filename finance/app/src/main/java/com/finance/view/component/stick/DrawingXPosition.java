package com.finance.view.component.stick;

public final class DrawingXPosition {
    private DrawingXPosition() {
    }

    public static float offset(int x, int candleX, int candleWidth) {
        if (candleWidth <= 0) {
            throw new IllegalArgumentException("Candle width must be positive");
        }
        return (x - candleX) / (float) candleWidth;
    }

    public static int x(int candleX, int candleWidth, float offset) {
        return candleX + Math.round(candleWidth * offset);
    }

    public static float movedOffset(float originalOffset, int originalCandleX, int newCandleX,
                                    int dx, int candleWidth) {
        return originalOffset + offset(originalCandleX + dx, newCandleX, candleWidth);
    }
}
