package com.finance.view.component.stick;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class IndicatorControlLayoutTest {
    @Test
    public void laysOutAndHitsEachControlIncludingGaps() {
        IndicatorControlLayout layout = new IndicatorControlLayout(
                new float[] {20, 20, 20, 30, 30, 40}, 10, 300);
        assertEquals(1f, layout.getScale(), 0f);
        for (int i = 0; i < 6; i++) {
            assertEquals(i, layout.hitTest(layout.getStart(i) + 1));
        }
        assertEquals(0, layout.hitTest(24));
        assertEquals(1, layout.hitTest(25));
        assertEquals(-1, layout.hitTest(-1));
        assertEquals(-1, layout.hitTest(300));
    }

    @Test
    public void toleranceHitAreaOnlyCoversTextAndSmallMargin() {
        IndicatorControlLayout layout = new IndicatorControlLayout(
                new float[] {20, 20, 20, 30, 30, 40}, 10, 300);
        // 文字区域及左右余量内命中
        assertEquals(1, layout.hitTest(layout.getStart(1) + 10, 4));
        assertEquals(1, layout.hitTest(layout.getStart(1) - 3, 4));
        assertEquals(1, layout.hitTest(layout.getStart(1) + 20 + 3, 4));
        // 间隔的正中（离两个文字都超过余量）不命中
        assertEquals(-1, layout.hitTest(25, 2));
        // 余量不超过间隔的一半，相邻控件不会重叠
        assertEquals(0, layout.hitTest(24, 100));
        assertEquals(1, layout.hitTest(26, 100));
        // 最后一个控件右侧之外不命中
        assertEquals(-1, layout.hitTest(300 + 6, 4));
        assertEquals(-1, layout.hitTest(-6, 4));
    }

    @Test
    public void scalesRowToFitNarrowScreens() {
        IndicatorControlLayout layout = new IndicatorControlLayout(
                new float[] {20, 20, 20, 30, 30, 40}, 10, 105);
        assertEquals(0.5f, layout.getScale(), 0f);
        assertEquals(5, layout.hitTest(105));
        assertEquals(-1, layout.hitTest(105.01f));
        for (int i = 0; i < 6; i++) {
            assertEquals(i, layout.hitTest(layout.getStart(i) + 1));
        }
    }

    @Test
    public void eraserHasItsOwnHitAreaAfterBoll() {
        IndicatorControlLayout layout = new IndicatorControlLayout(
                new float[] {20, 20, 20, 30, 30, 40, 30}, 10, 125);
        assertEquals(5, layout.hitTest(layout.getStart(5) + 1));
        assertEquals(6, layout.hitTest(layout.getStart(6) + 1));
        assertEquals(6, layout.hitTest(125));
        assertEquals(-1, layout.hitTest(126));
    }

    @Test
    public void supportsCustomGapBetweenEyeAndFirstIndicator() {
        IndicatorControlLayout layout = new IndicatorControlLayout(
                new float[] {20, 20, 20}, new float[] {4, 10}, 100);
        assertEquals(24, layout.getStart(1), 0f);
        assertEquals(54, layout.getStart(2), 0f);
        assertEquals(0, layout.hitTest(21));
        assertEquals(1, layout.hitTest(23));
    }

    @Test
    public void offsetLastControlMovesItsHitAreaByPixelsWithoutMovingOtherLabels() {
        IndicatorControlLayout layout = new IndicatorControlLayout(
                new float[] {20, 20, 20}, 8, 56);
        float previousStart = layout.getStart(1);
        float lastStart = layout.getStart(2);
        layout.offsetLastControl(-10);
        assertEquals(previousStart, layout.getStart(1), 0f);
        assertEquals(lastStart - 10, layout.getStart(2), 0f);
        assertEquals(2, layout.hitTest(lastStart - 9, 4));
        assertEquals(-1, layout.hitTest(56, 4));
    }
}
