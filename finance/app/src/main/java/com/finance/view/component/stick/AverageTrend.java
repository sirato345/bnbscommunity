package com.finance.view.component.stick;

/* 均线方向：均线相对N根之前连续几根都上升（或下降）才确认转向，没有确认反向之前保持原来的方向 */
public final class AverageTrend {
    public static final int UP = 1;
    public static final int DOWN = -1;
    public static final int FLAT = 0;
    // 与多少根之前的均线值比较
    public static final int SLOPE_BARS = 5;
    // 需要连续多少根保持同一方向才确认
    public static final int CONFIRM_BARS = 4;
    // 变化幅度小于均线值的0.0001%才视为走平，只用来排除浮点误差。
    // 分钟、小时等小周期上350均线每5根只变动万分之几，死区稍大就会漏判
    public static final float DEAD_ZONE = 0.000001f;

    private AverageTrend() {
    }

    /*
     * closes按最新在前排列。从最早的K线向最新逐根推进：连续CONFIRM_BARS根方向相同且与当前
     * 方向不同时才切换，其余情况（含走平、被打断）保持当前方向。数据不足、从未确认过时返回FLAT。
     */
    public static int direction(float[] closes, int period) {
        if (period <= 0 || closes == null
                || closes.length < period + SLOPE_BARS + CONFIRM_BARS - 1) {
            return FLAT;
        }
        double[] prefix = new double[closes.length + 1];
        for (int i = 0; i < closes.length; i++) {
            prefix[i + 1] = prefix[i] + closes[i];
        }
        int state = FLAT;
        int run = 0;
        int runDirection = FLAT;
        for (int bar = closes.length - period - SLOPE_BARS; bar >= 0; bar--) {
            double latest = (prefix[bar + period] - prefix[bar]) / period;
            double earlier = (prefix[bar + SLOPE_BARS + period] - prefix[bar + SLOPE_BARS]) / period;
            int current = FLAT;
            if (latest > 0) {
                double change = (latest - earlier) / latest;
                current = change > DEAD_ZONE ? UP : change < -DEAD_ZONE ? DOWN : FLAT;
            }
            if (current != FLAT && current == runDirection) {
                run++;
            } else {
                run = current == FLAT ? 0 : 1;
                runDirection = current;
            }
            if (run >= CONFIRM_BARS) {
                state = runDirection;
            }
        }
        return state;
    }
}
