package com.finance.view.component.stick;

/* 均线方向：最新的连续几根K线上，均线相对N根之前都在上升（或下降）才算成立 */
public final class AverageTrend {
    public static final int UP = 1;
    public static final int DOWN = -1;
    public static final int FLAT = 0;
    // 与多少根之前的均线值比较
    public static final int SLOPE_BARS = 5;
    // 需要连续多少根保持同一方向
    public static final int CONFIRM_BARS = 3;
    // 变化幅度小于均线值的0.005%视为走平（过大会让走势平缓的指数、小周期的长均线漏判）
    public static final float DEAD_ZONE = 0.00005f;

    private AverageTrend() {
    }

    /* closes按最新在前排列；数据不足或方向不一致、走平时返回FLAT */
    public static int direction(float[] closes, int period) {
        if (period <= 0 || closes == null
                || closes.length < period + SLOPE_BARS + CONFIRM_BARS - 1) {
            return FLAT;
        }
        int result = FLAT;
        for (int bar = 0; bar < CONFIRM_BARS; bar++) {
            float latest = average(closes, bar, period);
            float earlier = average(closes, bar + SLOPE_BARS, period);
            if (!(latest > 0)) {
                return FLAT;
            }
            float change = (latest - earlier) / latest;
            int current = change > DEAD_ZONE ? UP : change < -DEAD_ZONE ? DOWN : FLAT;
            if (current == FLAT || (bar > 0 && current != result)) {
                return FLAT;
            }
            result = current;
        }
        return result;
    }

    private static float average(float[] closes, int start, int period) {
        float sum = 0;
        for (int i = start; i < start + period; i++) {
            sum += closes[i];
        }
        return sum / period;
    }
}
