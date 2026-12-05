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

    /* 先下跌fallBars根，再上涨riseBars根（按时间顺序），返回最新在前的数组 */
    private static float[] fallThenRise(int fallBars, int riseBars) {
        int size = fallBars + riseBars;
        float[] closes = new float[size];
        float price = 200;
        for (int t = 0; t < size; t++) {
            price += t < fallBars ? -1 : 1;
            closes[size - 1 - t] = price;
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
    public void nearlyFlatAverageIsNeverConfirmed() {
        assertEquals(AverageTrend.FLAT, AverageTrend.direction(series(60, 1000, 0.0001f), 10));
    }

    @Test
    public void insufficientDataIsFlat() {
        assertEquals(AverageTrend.FLAT, AverageTrend.direction(series(17, 200, 1), 10));
        assertEquals(AverageTrend.UP, AverageTrend.direction(series(18, 200, 1), 10));
    }

    @Test
    public void singleBarBlipKeepsPreviousDirection() {
        // 一直下跌，最新一根大幅反弹：没有连续确认反向，仍保持向下
        float[] closes = series(60, 100, -1);
        closes[0] = 500;
        assertEquals(AverageTrend.DOWN, AverageTrend.direction(closes, 10));
    }

    @Test
    public void confirmedReversalSwitchesDirection() {
        assertEquals(AverageTrend.DOWN, AverageTrend.direction(fallThenRise(60, 3), 10));
        assertEquals(AverageTrend.UP, AverageTrend.direction(fallThenRise(60, 40), 10));
    }
}
