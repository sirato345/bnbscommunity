package com.finance.view.component.macd;

public final class KdjCalculator {

    public static final int PERIOD = 9;
    public static final float INITIAL_VALUE = 50f;
    private static final float MIN = -20f;
    private static final float MAX = 120f;
    private static final float LOW_GUIDE = 20f;
    private static final float HIGH_GUIDE = 80f;

    private KdjCalculator() {
    }

    public static float calculateRsv(float highest, float lowest, float close) {
        if (highest == lowest) {
            return INITIAL_VALUE;
        }
        return (close - lowest) / (highest - lowest) * 100f;
    }

    public static float calculateNextK(float rsv, float previousK) {
        return (2f * previousK + rsv) / 3f;
    }

    public static float calculateNextD(float currentK, float previousD) {
        return (2f * previousD + currentK) / 3f;
    }

    public static float calculateJ(float k, float d) {
        return 3f * k - 2f * d;
    }

    // 20/80 occupy the quarter points; the outer ranges retain their original clipping limits.
    public static float axisY(float value, float top, float bottom, boolean inverted) {
        float clamped = Math.max(MIN, Math.min(MAX, value));
        float fraction;
        if (clamped <= LOW_GUIDE) {
            fraction = (clamped - MIN) / (LOW_GUIDE - MIN) / 4f;
        } else if (clamped >= HIGH_GUIDE) {
            fraction = 0.75f + (clamped - HIGH_GUIDE) / (MAX - HIGH_GUIDE) / 4f;
        } else {
            fraction = 0.25f + (clamped - LOW_GUIDE) / (HIGH_GUIDE - LOW_GUIDE) / 2f;
        }
        return inverted ? top + fraction * (bottom - top) : bottom - fraction * (bottom - top);
    }

    public static float axisValue(float y, float top, float bottom, boolean inverted) {
        float fraction = Math.max(0f, Math.min(1f,
                (inverted ? y - top : bottom - y) / (bottom - top)));
        if (fraction <= 0.25f) {
            return MIN + fraction * 4f * (LOW_GUIDE - MIN);
        }
        if (fraction >= 0.75f) {
            return HIGH_GUIDE + (fraction - 0.75f) * 4f * (MAX - HIGH_GUIDE);
        }
        return LOW_GUIDE + (fraction - 0.25f) * 2f * (HIGH_GUIDE - LOW_GUIDE);
    }
}
