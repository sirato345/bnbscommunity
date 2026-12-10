package com.finance.view.component.stick;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LineSelectionGestureTest {
    @Test
    public void selectsOnlyWhenFingerIsReleasedWithoutDragging() {
        assertTrue(LineSelectionGesture.isTap(false, 0, 30));
        assertTrue(LineSelectionGesture.isTap(false, 30, 30));
        assertFalse(LineSelectionGesture.isTap(false, 31, 30));
        assertFalse(LineSelectionGesture.isTap(true, 0, 30));
    }

    @Test
    public void smallDragOnSelectedLineIsAnEditNotATap() {
        // 从线上开始的拖动，超过很小的距离就是编辑，不能当点按丢弃
        assertFalse(LineSelectionGesture.isTap(false, 10, 30, true, 4));
        assertTrue(LineSelectionGesture.isTap(false, 3, 30, true, 4));
        // 不是从线上开始的手势保持原来的点按判定
        assertTrue(LineSelectionGesture.isTap(false, 10, 30, false, 4));
    }

    @Test
    public void onlyAllowsDrawingWhenNoLineIsSelectedOrGestureStartsOnSelectedLine() {
        assertTrue(LineSelectionGesture.canStartDrawing(false, false));
        assertTrue(LineSelectionGesture.canStartDrawing(false, true));
        assertTrue(LineSelectionGesture.canStartDrawing(true, true));
        assertFalse(LineSelectionGesture.canStartDrawing(true, false));
    }

    @Test
    public void rayEditsAllowShortLengthsButNotCoincidentEndpoints() {
        assertTrue(LineSelectionGesture.canSaveEditedLength(true, 10, 120));
        assertFalse(LineSelectionGesture.canSaveEditedLength(true, 0, 120));
        assertFalse(LineSelectionGesture.canSaveEditedLength(false, 10, 120));
        assertTrue(LineSelectionGesture.canSaveEditedLength(false, 121, 120));
    }

    @Test
    public void rayTranslationsAllowSmallMovements() {
        assertTrue(LineSelectionGesture.canSaveTranslation(true, 10, 30));
        assertFalse(LineSelectionGesture.canSaveTranslation(true, 0, 30));
        assertFalse(LineSelectionGesture.canSaveTranslation(false, 10, 30));
        assertTrue(LineSelectionGesture.canSaveTranslation(false, 30, 30));
    }
}
