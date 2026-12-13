package com.finance.view;

import android.app.Instrumentation;
import android.graphics.Point;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.finance.view.component.StickView;
import com.finance.view.component.stick.ComnInfo;
import com.finance.view.component.stick.StickInfo;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class IndicatorBlankAreaTest {
    @Test
    public void priceAndIndicatorTapsDoNotSwitchCandlestickMode() {
        AtomicReference<String> originalKLine = new AtomicReference<>();
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    Field field = ChartActivity.class.getDeclaredField("stickView");
                    field.setAccessible(true);
                    StickView view = (StickView) field.get(activity);
                    ComnInfo info = new ComnInfo(activity);
                    List<StickInfo> sticks = sticks(info);
                    view.setData(info, sticks, Collections.emptyList(), null);
                    assertTrue(activity.isCryptoSymbol());
                    originalKLine.set(activity.kLine);
                    Point price = findPricePosition(view);
                    assertNotNull(price);
                    MotionEvent priceEvent = event(view, MotionEvent.ACTION_DOWN, price);
                    try {
                        activity.onSingleTapConfirmed(priceEvent);
                        assertEquals(originalKLine.get(), activity.kLine);
                        boolean inverted = activity.isPriceAxisInverted();
                        activity.onDoubleTap(priceEvent);
                        assertEquals(!inverted, activity.isPriceAxisInverted());
                    } finally {
                        priceEvent.recycle();
                    }

                    view.setData(info, sticks, Collections.emptyList(), null);
                    Point average = findPosition(view, view.getHeight() - 1, 3);
                    assertNotNull(average);
                    MotionEvent averageEvent = event(view, MotionEvent.ACTION_DOWN, average);
                    try {
                        activity.onSingleTapConfirmed(averageEvent);
                        assertEquals(originalKLine.get(), activity.kLine);
                    } finally {
                        averageEvent.recycle();
                    }
                    boolean oldAverage = activity.isAvg200Disp;
                    tap(activity, view, average);
                    assertEquals(!oldAverage, activity.isAvg200Disp);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
            SystemClock.sleep(ViewConfiguration.getDoubleTapTimeout() + 200L);
            scenario.onActivity(activity -> assertEquals(originalKLine.get(), activity.kLine));
        }
    }

    @Test
    public void blankBandIgnoresTapsButControlsAndChartStillRespond() {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Instrumentation.ActivityMonitor monitor =
                instrumentation.addMonitor(ChildActivity.class.getName(), null, true);
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    Field field = ChartActivity.class.getDeclaredField("stickView");
                    field.setAccessible(true);
                    StickView view = (StickView) field.get(activity);
                    ComnInfo info = new ComnInfo(activity);
                    List<StickInfo> sticks = sticks(info);
                    view.setData(info, sticks, Collections.emptyList(), null);
                    int y = view.getHeight() - 1;
                    Point blank = findPosition(view, y, -1);
                    Point eye = findPosition(view, y, StickView.EYE_CONTROL);
                    Point average = findPosition(view, y, 3);
                    assertNotNull(blank);
                    assertNotNull(eye);
                    assertNotNull(average);

                    String originalKLine = activity.kLine;
                    MotionEvent blankEvent = event(view, MotionEvent.ACTION_DOWN, blank);
                    try {
                        assertTrue(view.isBlankIndicatorBand(blankEvent));
                        activity.onSingleTapConfirmed(blankEvent);
                        assertEquals(originalKLine, activity.kLine);
                        activity.onDoubleTap(blankEvent);
                        assertEquals(0, monitor.getHits());
                    } finally {
                        blankEvent.recycle();
                    }

                    boolean oldAverage = activity.isAvg200Disp;
                    tap(activity, view, average);
                    assertEquals(!oldAverage, activity.isAvg200Disp);
                    view.setData(info, sticks, Collections.emptyList(), null);
                    boolean oldEye = activity.isOverlayHiddenSetting();
                    tap(activity, view, eye);
                    assertEquals(!oldEye, activity.isOverlayHiddenSetting());

                    view.setData(info, sticks, Collections.emptyList(), null);
                    Point chart = new Point(view.getWidth() / 2, view.getHeight() / 2);
                    MotionEvent chartEvent = event(view, MotionEvent.ACTION_DOWN, chart);
                    try {
                        assertFalse(view.isBlankIndicatorBand(chartEvent));
                        activity.onSingleTapConfirmed(chartEvent);
                        assertFalse(originalKLine.equals(activity.kLine));
                    } finally {
                        chartEvent.recycle();
                    }
                    view.setData(info, sticks, Collections.emptyList(), null);
                    MotionEvent blankDown = event(view, MotionEvent.ACTION_DOWN, blank);
                    MotionEvent firstChartTap = event(view, MotionEvent.ACTION_DOWN, chart);
                    MotionEvent cancel = event(view, MotionEvent.ACTION_CANCEL, blank);
                    try {
                        activity.onTouchEvent(blankDown);
                        activity.onDoubleTap(firstChartTap);
                        assertEquals(0, monitor.getHits());
                        activity.onTouchEvent(cancel);
                        activity.onTouchEvent(firstChartTap);
                        activity.onDoubleTap(firstChartTap);
                        assertEquals(1, monitor.getHits());
                    } finally {
                        blankDown.recycle();
                        firstChartTap.recycle();
                        cancel.recycle();
                    }
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
        } finally {
            instrumentation.removeMonitor(monitor);
        }
    }

    private static List<StickInfo> sticks(ComnInfo info) {
        List<StickInfo> sticks = new ArrayList<>();
        for (int i = 0; i < 80; i++) {
            StickInfo stick = new StickInfo(info);
            stick.setDate(String.format(Locale.US, "2026%02d%02d",
                    3 - i / 28, 28 - i % 28));
            stick.setOpen(50);
            stick.setClose(50);
            stick.setHigh(60);
            stick.setLow(40);
            sticks.add(stick);
        }
        return sticks;
    }

    private static Point findPosition(StickView view, int y, int row) {
        for (int x = 0; x < view.getWidth(); x++) {
            Point point = new Point(x, y);
            MotionEvent event = event(view, MotionEvent.ACTION_DOWN, point);
            try {
                if (row < 0 ? view.isBlankIndicatorBand(event) && !view.isPriceLimitHit(event)
                        : view.getIndicatorControlRow(event) == row) {
                    return point;
                }
            } finally {
                event.recycle();
            }
        }
        return null;
    }

    private static void tap(ChartActivity activity, StickView view, Point point) {
        long downTime = SystemClock.uptimeMillis();
        MotionEvent down = event(view, MotionEvent.ACTION_DOWN, point, downTime);
        MotionEvent up = event(view, MotionEvent.ACTION_UP, point, downTime);
        try {
            activity.onTouchEvent(down);
            activity.onTouchEvent(up);
        } finally {
            down.recycle();
            up.recycle();
        }
    }

    private static MotionEvent event(StickView view, int action, Point point) {
        return event(view, action, point, SystemClock.uptimeMillis());
    }

    private static MotionEvent event(StickView view, int action, Point point, long downTime) {
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        return MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action,
                location[0] + point.x, location[1] + point.y, 0);
    }

    private static Point findPricePosition(StickView view) {
        int height = view.getHeight();
        int width = view.getWidth();
        for (int y = height - 1; y >= Math.max(0, height - 150); y--) {
            for (int x = width - 1; x >= Math.max(0, width - 200); x--) {
                Point point = new Point(x, y);
                MotionEvent event = event(view, MotionEvent.ACTION_DOWN, point);
                try {
                    if (view.isPriceLimitHit(event) && view.getIndicatorControlRow(event) < 0) {
                        return point;
                    }
                } finally {
                    event.recycle();
                }
            }
        }
        return null;
    }
}
