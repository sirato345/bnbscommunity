package com.finance.view.component.stick;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AverageTrendTest {
    private static float[] series(int size, float newest, float step) {
        float[] closes = new float[size];
        for (int i = 0; i < size; i++) {
            closes[i] = newest - i * step;
        }
        return closes;
    }

    @Test
    public void risingAverageIsUp() {
        assertEquals(AverageTrend.UP, AverageTrend.direction(series(60, 200, 1), 10));
    }

    @Test
    public void fallingAverageIsDown() {
        assertEquals(AverageTrend.DOWN, AverageTrend.direction(series(60, 100, -1), 10));
    }

    @Test
    public void nearlyFlatAverageIsInsideDeadZone() {
        assertEquals(AverageTrend.FLAT, AverageTrend.direction(series(60, 1000, 0.0001f), 10));
    }

    @Test
    public void insufficientDataIsFlat() {
        assertEquals(AverageTrend.FLAT, AverageTrend.direction(series(16, 200, 1), 10));
        assertEquals(AverageTrend.UP, AverageTrend.direction(series(17, 200, 1), 10));
    }

    @Test
    public void turnNotConfirmedByAllRecentBarsIsFlat() {
        // 一直下跌后，最新一根大幅反弹：只有最新一根的均线方向变了，其他两根仍在下降
        float[] closes = series(60, 100, -1);
        closes[0] = 500;
        assertEquals(AverageTrend.FLAT, AverageTrend.direction(closes, 10));
    }
}
