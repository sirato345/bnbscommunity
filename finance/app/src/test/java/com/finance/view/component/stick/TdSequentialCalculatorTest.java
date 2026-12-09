package com.finance.view.component.stick;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TdSequentialCalculatorTest {
    @Test
    public void countsNineConsecutiveSetupBars() {
        float[] closes = new float[13];
        for (int i = 0; i < closes.length; i++) {
            closes[i] = closes.length - i;
        }
        TdSequentialCalculator.Result result = calculate(closes);
        assertEquals(9, result.setupCounts[0]);
        assertEquals(8, result.setupCounts[1]);
        assertEquals(1, result.setupCounts[8]);
        assertEquals(0, result.setupCounts[9]);
        assertEquals(1, result.countdownCounts[0]);
    }

    @Test
    public void countsBuySetupWithNegativeDirection() {
        float[] closes = new float[13];
        for (int i = 0; i < closes.length; i++) {
            closes[i] = i;
        }
        TdSequentialCalculator.Result result = calculate(closes);
        assertEquals(-9, result.setupCounts[0]);
        assertEquals(-8, result.setupCounts[1]);
        assertEquals(-1, result.setupCounts[8]);
        assertEquals(-1, result.countdownCounts[0]);
    }

    @Test
    public void countsNonconsecutivelyToThirteenAfterSetupCompletes() {
        float[] closes = new float[50];
        float[] highs = new float[50];
        float[] lows = new float[50];
        for (int i = 0; i < closes.length; i++) {
            float chronologicalClose = (closes.length - 1 - i) * 2f;
            closes[i] = chronologicalClose;
            highs[i] = chronologicalClose + 1;
            lows[i] = chronologicalClose - 1;
        }
        highs[38] = closes[36] + 2;
        TdSequentialCalculator.Result result = TdSequentialCalculator.calculate(
                closes, highs, lows, closes.length);
        assertEquals(9, result.setupCounts[37]);
        assertEquals(1, result.countdownCounts[37]);
        assertEquals(0, result.countdownCounts[36]);
        assertEquals(2, result.countdownCounts[35]);
        assertEquals(13, result.countdownCounts[24]);
        assertEquals(0, result.countdownCounts[23]);
    }

    @Test
    public void restartsCountdownInTheDirectionOfANewSetup() {
        float[] closes = new float[50];
        float[] highs = new float[50];
        float[] lows = new float[50];
        for (int i = 0; i < closes.length; i++) {
            closes[i] = 100 - i;
            highs[i] = closes[i] + 1;
            lows[i] = closes[i] - 1;
        }
        float[] bearishCloses = {59, 58, 57, 56, 55, 54, 53, 52, 51};
        for (int i = 0; i < bearishCloses.length; i++) {
            int index = 36 - i;
            closes[index] = bearishCloses[i];
            highs[index] = 100;
        }
        TdSequentialCalculator.Result result = TdSequentialCalculator.calculate(
                closes, highs, lows, closes.length);
        assertEquals(1, result.countdownCounts[37]);
        assertEquals(-9, result.setupCounts[28]);
        assertEquals(-1, result.countdownCounts[28]);
    }

    private static TdSequentialCalculator.Result calculate(float[] closes) {
        float[] highs = new float[closes.length];
        float[] lows = new float[closes.length];
        for (int i = 0; i < closes.length; i++) {
            highs[i] = closes[i] + 1;
            lows[i] = closes[i] - 1;
        }
        return TdSequentialCalculator.calculate(closes, highs, lows, closes.length);
    }
}
