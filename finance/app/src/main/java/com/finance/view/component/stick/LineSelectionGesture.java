package com.finance.view.component.stick;

public final class LineSelectionGesture {
    private LineSelectionGesture() {
    }

    public static boolean isTap(boolean movedBeyondSlop, double finalDistance, float slop) {
        return !movedBeyondSlop && finalDistance <= slop;
    }

    /*
     * 手势从已选中的线上开始（拖动线或端点）时，只要手指有明显移动就是编辑，不当作点按，
     * 否则小幅拖动松手时会被当作点按丢弃，线弹回原位。
     */
    public static boolean isTap(boolean movedBeyondSlop, double finalDistance, float slop,
                                boolean startedOnLine, float editMinMove) {
        return isTap(movedBeyondSlop, finalDistance, slop)
                && !(startedOnLine && finalDistance > editMinMove);
    }

    public static boolean canStartDrawing(boolean hasSelectedLine, boolean startsOnSelectedLine) {
        return !hasSelectedLine || startsOnSelectedLine;
    }

    public static boolean canSaveEditedLength(boolean ray, double length, double minimumLength) {
        return ray ? length > 0 : length > minimumLength;
    }

    public static boolean canSaveTranslation(boolean ray, double distance, double minimumDistance) {
        return ray ? distance > 0 : distance >= minimumDistance;
    }
}
