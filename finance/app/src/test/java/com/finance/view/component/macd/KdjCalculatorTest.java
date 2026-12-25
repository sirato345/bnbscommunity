package com.finance.view.component.macd;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class KdjCalculatorTest {

    @Test
    public void calculatesRsvAndSmoothedKdjValues() {
        float rsv = KdjCalculator.calculateRsv(15f, 5f, 10f);
        float k = KdjCalculator.calculateNextK(rsv, 50f);
        float d = KdjCalculator.calculateNextD(k, 50f);
        float j = KdjCalculator.calculateJ(k, d);

        assertEquals(50f, rsv, 0f);
        assertEquals(50f, k, 0f);
        assertEquals(50f, d, 0f);
        assertEquals(50f, j, 0f);
    }

    @Test
    public void usesNeutralRsvWhenPriceRangeIsFlat() {
        assertEquals(50f, KdjCalculator.calculateRsv(10f, 10f, 10f), 0f);
    }

    @Test
    public void calculatesJOutsideTheKAndDRange() {
        float k = KdjCalculator.calculateNextK(80f, 50f);
        float d = KdjCalculator.calculateNextD(k, 50f);

        assertEquals(60f, k, 0f);
        assertEquals(53.333332f, d, 0.00001f);
        assertEquals(73.333336f, KdjCalculator.calculateJ(k, d), 0.00001f);
    }

    @Test
    public void guideLevelsAreCenteredInEachHalfOfThePanel() {
        assertEquals(125f, KdjCalculator.axisY(80f, 100f, 200f, false), 0f);
        assertEquals(175f, KdjCalculator.axisY(20f, 100f, 200f, false), 0f);
        assertEquals(125f, KdjCalculator.axisY(20f, 100f, 200f, true), 0f);
        assertEquals(175f, KdjCalculator.axisY(80f, 100f, 200f, true), 0f);
    }

    @Test
    public void axisMappingPreservesExtremesAndRoundTrips() {
        for (boolean inverted : new boolean[] {false, true}) {
            assertEquals(inverted ? 100f : 200f, KdjCalculator.axisY(-20f, 100f, 200f, inverted), 0f);
            assertEquals(inverted ? 200f : 100f, KdjCalculator.axisY(120f, 100f, 200f, inverted), 0f);
            for (float value : new float[] {-20f, -10f, 0f, 20f, 50f, 80f, 100f, 120f}) {
                float y = KdjCalculator.axisY(value, 100f, 200f, inverted);
                assertEquals(value, KdjCalculator.axisValue(y, 100f, 200f, inverted), 0.001f);
            }
        }
    }
}
