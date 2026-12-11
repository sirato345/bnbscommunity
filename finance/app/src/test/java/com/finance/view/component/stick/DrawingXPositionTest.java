package com.finance.view.component.stick;

import com.finance.view.component.trendline.TrendLine;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class DrawingXPositionTest {
    @Test
    public void positionRemainsRelativeToCandleWhenScrolledOrZoomed() {
        float offset = DrawingXPosition.offset(107, 100, 20);
        assertEquals(107, DrawingXPosition.x(100, 20, offset));
        assertEquals(67, DrawingXPosition.x(60, 20, offset));
        assertEquals(74, DrawingXPosition.x(60, 40, offset));
    }

    @Test
    public void verticalEditAtMinimumZoomPreservesSubpixelPosition() {
        float original = 0.35f;
        assertEquals(100, DrawingXPosition.x(100, 1, original));
        float saved = DrawingXPosition.movedOffset(original, 100, 100, 0, 1);
        assertEquals(107, DrawingXPosition.x(100, 20, saved));
    }

    @Test
    public void horizontalEditsKeepFractionAcrossCandlesAndRepeatedZooms() {
        float original = -0.35f;
        float moved = DrawingXPosition.movedOffset(original, 100, 103, 3, 1);
        assertEquals(93, DrawingXPosition.x(100, 20, moved));
        float movedBack = DrawingXPosition.movedOffset(moved, 103, 100, -3, 1);
        assertEquals(original, movedBack, 0f);
        assertEquals(93, DrawingXPosition.x(100, 20, movedBack));

        float acrossCandles = DrawingXPosition.movedOffset(0.35f, 100, 120, 17, 20);
        assertEquals(124, DrawingXPosition.x(120, 20, acrossCandles));
        assertEquals(248, DrawingXPosition.x(240, 40, acrossCandles));
    }

    @Test
    public void waveOffsetsRoundTripAndLegacyPointsStayCentered() {
        TrendLine line = new TrendLine();
        line.setWavePoints(Arrays.asList(
                new Object[] {"20260101", 1f, 0.25f},
                new Object[] {"20260102", 2f, -0.5f},
                new Object[] {"20260103", 3f, 0.1f}));
        TrendLine restored = new TrendLine();
        restored.setDate1(line.getDate1());
        restored.setPrice1(line.getPrice1());
        restored.setDate2(line.getDate2());
        restored.setPrice2(line.getPrice2());
        restored.setExtraPoints(line.getExtraPoints());
        restored.setXOffsets(line.getXOffsets());
        List<Object[]> points = restored.getWavePoints();
        assertEquals(0.25f, (Float) points.get(0)[2], 0f);
        assertEquals(-0.5f, (Float) points.get(1)[2], 0f);
        assertEquals(0.1f, (Float) points.get(2)[2], 0f);
        restored.setXOffsets("");
        assertEquals(0f, (Float) restored.getWavePoints().get(2)[2], 0f);
    }
}
