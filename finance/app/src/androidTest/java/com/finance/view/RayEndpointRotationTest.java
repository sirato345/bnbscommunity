package com.finance.view;

import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Point;
import android.os.SystemClock;
import android.view.MotionEvent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class RayEndpointRotationTest {
    @Test
    public void rayEndpointsRemainEditableInBothOrientations() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            for (int[] orientation : new int[][] {
                    {ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, Configuration.ORIENTATION_PORTRAIT},
                    {ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE}
            }) {
                rotate(scenario, orientation[0], orientation[1]);
                scenario.onActivity(RayEndpointRotationTest::verifyRayEndpoints);
            }
        }
    }

    private static void verifyRayEndpoints(ChartActivity activity) {
        try {
            Field field = ChartActivity.class.getDeclaredField("stickView");
            field.setAccessible(true);
            StickView view = (StickView) field.get(activity);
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
            TrendLine ray = new TrendLine();
            ray.setId(123);
            ray.setType(TrendLine.TYPE_RAY);
            ray.setDate1(sticks.get(5).getDate());
            ray.setPrice1(45);
            ray.setDate2(sticks.get(20).getDate());
            ray.setPrice2(55);
            view.setData(info, sticks, Collections.singletonList(ray), null);

            Method virtualPoint = StickView.class.getDeclaredMethod(
                    "getVirtualPoint", String.class, float.class);
            virtualPoint.setAccessible(true);
            Point start = (Point) virtualPoint.invoke(view, ray.getDate1(), ray.getPrice1());
            Point end = (Point) virtualPoint.invoke(view, ray.getDate2(), ray.getPrice2());
            assertNotNull(start);
            assertNotNull(end);
            Point middle = new Point((start.x + end.x) / 2, (start.y + end.y) / 2);
            touch(activity, view, MotionEvent.ACTION_DOWN, middle);
            touch(activity, view, MotionEvent.ACTION_UP, middle);
            assertTrue(view.hasSelectedLine());

            for (int i = 0; i < 2; i++) {
                Point endpoint = i == 0 ? start : end;
                touch(activity, view, MotionEvent.ACTION_DOWN, endpoint);
                Field editLine = StickView.class.getDeclaredField("editLine");
                editLine.setAccessible(true);
                assertEquals(ray, editLine.get(view));
                assertEquals(i + 1, ray.getEidtPoint());
                Point moved = new Point(endpoint.x, endpoint.y + 20);
                touch(activity, view, MotionEvent.ACTION_MOVE, moved);
                Field currentPoint = StickView.class.getDeclaredField("currentPoint");
                currentPoint.setAccessible(true);
                assertEquals(moved.y, ((Point) currentPoint.get(view)).y);
                touch(activity, view, MotionEvent.ACTION_CANCEL, moved);
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void touch(ChartActivity activity, StickView view, int action, Point local)
            throws ReflectiveOperationException {
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, action,
                location[0] + local.x, location[1] + local.y, 0);
        try {
            event.offsetLocation(-17, -31);
            Method adjust = ChartActivity.class.getDeclaredMethod("ajustPoint", MotionEvent.class);
            adjust.setAccessible(true);
            Point point = (Point) adjust.invoke(activity, event);
            assertEquals(local, point);
            view.onTouchEvent(action, point);
        } finally {
            event.recycle();
        }
    }

    private static void rotate(ActivityScenario<ChartActivity> scenario, int requested, int expected) {
        scenario.onActivity(activity -> activity.setRequestedOrientation(requested));
        long deadline = SystemClock.elapsedRealtime() + 10000;
        int[] actual = new int[1];
        do {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity ->
                    actual[0] = activity.getResources().getConfiguration().orientation);
            if (actual[0] == expected) {
                return;
            }
            SystemClock.sleep(50);
        } while (SystemClock.elapsedRealtime() < deadline);
        assertEquals(expected, actual[0]);
    }
}
