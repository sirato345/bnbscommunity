package com.finance.view.component.macd;

/* Trend Scalp：差值先平滑再除以 Wilder ATR，按滚动 |raw| 均值自适应缩放后经 tanh 映射到 ±150；预热期输出 NaN */
public final class TrendScalpCalculator {
    public static final float LIMIT = 150f;
    private static final int FAST = 5, SLOW = 10, ATR_PERIOD = 5, SMOOTH = 5;
    private static final int WARMUP = SLOW + SMOOTH;
    private static final int SCALE_WINDOW = 50;

    private TrendScalpCalculator() {
    }

    /* 输入均为按时间从旧到新排列，返回与输入等长的数组；数据不足时返回空数组 */
    public static float[] calculate(float[] highs, float[] lows, float[] closes) {
        int n = closes.length;
        if (n < WARMUP + 2) return new float[0];

        float[] emaF = ema(closes, FAST);
        float[] emaS = ema(closes, SLOW);
        float[] atr = wilderAtr(highs, lows, closes, ATR_PERIOD);

        float[] diff = new float[n];
        for (int i = 0; i < n; i++) diff[i] = emaF[i] - emaS[i];
        float[] diffS = ema(diff, SMOOTH);

        float[] raw = new float[n];
        for (int i = 0; i < n; i++)
            raw[i] = diffS[i] / Math.max(atr[i], 1e-6f);

        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            if (i < WARMUP) { out[i] = Float.NaN; continue; }
            int from = Math.max(0, i - SCALE_WINDOW + 1);
            float sum = 0; int cnt = 0;
            for (int j = from; j <= i; j++) { sum += Math.abs(raw[j]); cnt++; }
            float scale = sum / cnt + 1e-6f;
            out[i] = LIMIT * (float) Math.tanh(raw[i] / scale);
        }
        return out;
    }

    private static float[] wilderAtr(float[] h, float[] l, float[] c, int p) {
        int n = c.length;
        float[] tr = new float[n];
        for (int i = 0; i < n; i++) {
            float r = h[i] - l[i];
            if (i > 0) r = Math.max(r, Math.max(Math.abs(h[i] - c[i - 1]), Math.abs(l[i] - c[i - 1])));
            tr[i] = r;
        }
        float[] atr = new float[n];
        float sum = 0;
        for (int i = 0; i < p; i++) sum += tr[i];
        float prev = sum / p;
        for (int i = 0; i < p; i++) atr[i] = prev;
        float k = 1f / p;
        for (int i = p; i < n; i++) {
            prev = tr[i] * k + prev * (1 - k);
            atr[i] = prev;
        }
        return atr;
    }

    private static float[] ema(float[] d, int p) {
        int n = d.length;
        float[] out = new float[n];
        if (n == 0) return out;
        if (n < p) {
            float s = 0;
            for (float v : d) s += v;
            java.util.Arrays.fill(out, s / n);
            return out;
        }
        float k = 2f / (p + 1);
        float sum = 0;
        for (int i = 0; i < p; i++) sum += d[i];
        float prev = sum / p;
        for (int i = 0; i < p; i++) out[i] = prev;
        for (int i = p; i < n; i++) {
            prev = d[i] * k + prev * (1 - k);
            out[i] = prev;
        }
        return out;
    }
}
