package com.finance.view;

import android.graphics.Point;
import android.view.MotionEvent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.finance.controller.Controller;
import com.finance.view.component.StickView;
import com.finance.view.component.stick.ComnInfo;
import com.finance.view.component.stick.StickInfo;
import com.finance.view.component.trendline.TrendLine;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class WaveEndpointTest {
    @Test
    public void sixthEndpointCanBeDraggedAShortDistance() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    StickView view = (StickView) getField(activity, "stickView");
                    ComnInfo info = new ComnInfo(activity);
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
                    TrendLine wave = new TrendLine();
                    wave.setId(123);
                    wave.setType(TrendLine.TYPE_WAVE);
                    List<Object[]> points = new ArrayList<>();
                    for (int i = 0; i <= 6; i++) {
                        points.add(new Object[] {sticks.get(20 - i * 2).getDate(),
                                i == 6 ? 55f : 45f + i % 2 * 5});
                    }
                    wave.setWavePoints(points);
                    view.setData(info, sticks, Collections.singletonList(wave), null);
                    setField(view, "selectedLineId", wave.getId());

                    Method virtualPoint = StickView.class.getDeclaredMethod(
                            "getVirtualPoint", String.class, float.class);
                    virtualPoint.setAccessible(true);
                    Point endpoint = (Point) virtualPoint.invoke(view,
                            points.get(6)[0], points.get(6)[1]);
                    assertNotNull(endpoint);
                    assertTrue(view.isSelectedWavePointHit(endpoint));

                    TrendLine[] saved = new TrendLine[1];
                    Controller original = (Controller) getField(activity, "controller");
                    Controller recording = new Controller(activity) {
                        @Override
                        public void saveTrendLine(TrendLine line) {
                            saved[0] = line;
                        }
                    };
                    setField(activity, "controller", recording);
                    try {
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, endpoint);
                        Point moved = new Point(endpoint.x, endpoint.y + 25);
                        view.onTouchEvent(MotionEvent.ACTION_MOVE, moved);
                        view.onTouchEvent(MotionEvent.ACTION_UP, moved);
                    } finally {
                        setField(activity, "controller", original);
                    }
                    assertNotNull(saved[0]);
                    assertEquals(7, saved[0].getWavePoints().size());
                    assertFalse(points.get(6)[1].equals(saved[0].getWavePoints().get(6)[1]));
                    assertEquals(points.get(5)[1], saved[0].getWavePoints().get(5)[1]);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
        }
    }

    @Test
    public void selectedWaveEndpointTakesPriorityOverPriceLabel() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    StickView original = (StickView) getField(activity, "stickView");
                    RecordingStickView view = new RecordingStickView(activity);
                    setField(activity, "stickView", view);
                    setField(activity, "isEidtMode", true);
                    long now = android.os.SystemClock.uptimeMillis();
                    MotionEvent event = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN,
                            activity.getComnInfo().getScreenWidth() - 10, 100, 0);
                    try {
                        view.onWavePoint = true;
                        activity.onTouchEvent(event);
                        assertTrue(view.receivedDown);

                        view.receivedDown = false;
                        view.onWavePoint = false;
                        activity.onTouchEvent(event);
                        assertFalse(view.receivedDown);
                    } finally {
                        event.recycle();
                        setField(activity, "stickView", original);
                    }
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
        }
    }

    private static Object getField(Object object, String name) throws ReflectiveOperationException {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static void setField(Object object, String name, Object value)
            throws ReflectiveOperationException {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }

    private static class RecordingStickView extends StickView {
        boolean onWavePoint;
        boolean receivedDown;

        RecordingStickView(ChartActivity activity) {
            super(activity);
        }

        @Override
        public boolean isPriceLimitHit(MotionEvent event) {
            return true;
        }

        @Override
        public boolean isSelectedWavePointHit(Point point) {
            return onWavePoint;
        }

        @Override
        public void onTouchEvent(int action, Point point) {
            receivedDown |= action == MotionEvent.ACTION_DOWN;
        }
    }
}
