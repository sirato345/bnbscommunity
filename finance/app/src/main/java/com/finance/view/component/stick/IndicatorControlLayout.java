package com.finance.view.component.stick;

public final class IndicatorControlLayout {
    private final float[] starts;
    private final float[] ends;
    private final float scale;

    public IndicatorControlLayout(float[] widths, float gap, float availableWidth) {
        this(widths, createGaps(widths.length, gap), availableWidth);
    }

    public IndicatorControlLayout(float[] widths, float[] gaps, float availableWidth) {
        if (gaps.length != Math.max(0, widths.length - 1)) {
            throw new IllegalArgumentException("There must be one gap between each pair of controls");
        }
        starts = new float[widths.length];
        ends = new float[widths.length];
        float total = 0;
        for (float width : widths) {
            total += width;
        }
        for (float gap : gaps) {
            total += gap;
        }
        scale = total > 0 ? Math.min(1f, Math.max(0f, availableWidth) / total) : 1f;
        float x = 0;
        for (int i = 0; i < widths.length; i++) {
            starts[i] = x;
            ends[i] = x + widths[i] * scale;
            if (i < gaps.length) {
                x = ends[i] + gaps[i] * scale;
            }
        }
    }

    private static float[] createGaps(int widthCount, float gap) {
        float[] gaps = new float[Math.max(0, widthCount - 1)];
        for (int i = 0; i < gaps.length; i++) {
            gaps[i] = gap;
        }
        return gaps;
    }

    public float getScale() {
        return scale;
    }

    public float getStart(int index) {
        return starts[index];
    }

    public void offsetLastControl(float offset) {
        if (starts.length > 0) {
            starts[starts.length - 1] += offset;
            ends[ends.length - 1] += offset;
        }
    }

    public int hitTest(float x) {
        for (int i = 0; i < starts.length; i++) {
            float left = i == 0 ? starts[i] : (ends[i - 1] + starts[i]) / 2;
            float right = i == starts.length - 1 ? ends[i] : (ends[i] + starts[i + 1]) / 2;
            if (x >= left && (x < right || (i == starts.length - 1 && x == right))) {
                return i;
            }
        }
        return -1;
    }

    /* 只在文字本身及左右tolerance范围内命中（tolerance不超过间隔的一半，相邻控件不会重叠） */
    public int hitTest(float x, float tolerance) {
        float safeTolerance = Math.max(0f, tolerance);
        for (int i = starts.length - 1; i >= 0; i--) {
            if (x >= starts[i] && x <= ends[i]) {
                return i;
            }
        }
        for (int i = 0; i < starts.length; i++) {
            float leftMargin = i == 0 ? 0
                    : Math.min(safeTolerance, Math.max(0f, starts[i] - ends[i - 1]) / 2);
            float rightMargin = i == ends.length - 1 ? 0
                    : Math.min(safeTolerance, Math.max(0f, starts[i + 1] - ends[i]) / 2);
            if (x >= starts[i] - leftMargin && x <= ends[i] + rightMargin) {
                return i;
            }
        }
        return -1;
    }
}
