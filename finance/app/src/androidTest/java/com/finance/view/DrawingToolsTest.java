package com.finance.view;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;
import android.view.MotionEvent;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.finance.common.Const;
import com.finance.controller.Controller;
import com.finance.view.component.MacdView;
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
public class DrawingToolsTest {
    @Test
    public void toolbarPlacesSegmentAndCircleBelowRay() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    LinearLayout tools = (LinearLayout) field(activity, "trendToolContainer").get(activity);
                    int ray = -1;
                    int segment = -1;
                    int circle = -1;
                    for (int i = 0; i < tools.getChildCount(); i++) {
                        String text = ((TextView) tools.getChildAt(i)).getText().toString();
                        if ("射线".equals(text)) ray = i;
                        if ("线段".equals(text)) segment = i;
                        if ("圆圈".equals(text)) circle = i;
                    }
                    assertTrue(ray >= 0);
                    assertEquals(ray + 1, segment);
                    assertEquals(segment + 1, circle);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
        }
    }

    @Test
    public void circleAndChannelRenderAtRequestedGeometry() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    StickView view = new StickView(activity);
                    Method draw = StickView.class.getDeclaredMethod("drawLineShape",
                            Canvas.class, Paint.class, float.class, float.class,
                            float.class, float.class, int.class, float.class);
                    draw.setAccessible(true);
                    Paint paint = new Paint();
                    paint.setColor(Color.WHITE);
                    paint.setStrokeWidth(Const.TREND_LINE_WIDTH);
                    Bitmap bitmap = Bitmap.createBitmap(220, 150, Bitmap.Config.ARGB_8888);
                    Canvas canvas = new Canvas(bitmap);
                    draw.invoke(view, canvas, paint, 100f, 60f, 100f, 60f,
                            TrendLine.TYPE_CIRCLE, 0f);
                    assertEquals(Color.WHITE, bitmap.getPixel(100, 40));
                    assertEquals(Color.WHITE, bitmap.getPixel(80, 60));
                    assertEquals(Color.TRANSPARENT, bitmap.getPixel(100, 35));
                    assertEquals(Color.TRANSPARENT, bitmap.getPixel(100, 60));
                    int thickness = 0;
                    for (int y = 33; y < 50; y++) {
                        if (bitmap.getPixel(100, y) != Color.TRANSPARENT) thickness++;
                    }
                    assertEquals(6, thickness);
                    assertEquals(Const.TREND_LINE_WIDTH, paint.getStrokeWidth(), 0f);

                    bitmap.eraseColor(Color.TRANSPARENT);
                    paint.setStrokeWidth(1);
                    draw.invoke(view, canvas, paint, 10f, 30f, 210f, 30f,
                            TrendLine.TYPE_CHANNEL, 80f);
                    int drawn = 0;
                    int gaps = 0;
                    for (int x = 20; x < 200; x++) {
                        if (bitmap.getPixel(x, 70) == Color.TRANSPARENT) gaps++;
                        else drawn++;
                    }
                    assertTrue(drawn > 0);
                    assertTrue(gaps > 0);
                    assertEquals(Color.WHITE, bitmap.getPixel(30, 30));
                    assertEquals(Color.WHITE, bitmap.getPixel(30, 110));
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
        }
    }

    @Test
    public void circleCanBeCreatedAndMovedWithoutChangingSize() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            scenario.onActivity(activity -> {
                try {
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

                    StickView view = new StickView(activity);
                    view.setData(info, sticks, Collections.emptyList(), null);
                    view.layout(0, 0, info.getScreenWidth(), info.getStickHeight());
                    TrendLine[] saved = new TrendLine[1];
                    int[] deleted = {-1};
                    Field controllerField = field(activity, "controller");
                    Controller original = (Controller) controllerField.get(activity);
                    int oldType = activity.getTrendLineType();
                    Controller recording = new Controller(activity) {
                        @Override
                        public void saveTrendLine(TrendLine line) {
                            line.setId(123);
                            saved[0] = line;
                        }

                        @Override
                        public void deleteTrendLine(int id) {
                            deleted[0] = id;
                        }
                    };
                    controllerField.set(activity, recording);
                    field(activity, "trendLineType").setInt(activity, TrendLine.TYPE_CIRCLE);
                    try {
                        Point center = new Point(sticks.get(10).getLineRect().centerX(),
                                info.getStickHeight() / 2);
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, center);
                        Point preview = new Point(center.x, center.y + 40);
                        view.onTouchEvent(MotionEvent.ACTION_MOVE, preview);
                        assertEquals(preview, field(view, "loupeFocus").get(view));
                        view.onTouchEvent(MotionEvent.ACTION_CANCEL, preview);
                        assertEquals(null, field(view, "loupeFocus").get(view));

                        view.onTouchEvent(MotionEvent.ACTION_DOWN, center);
                        view.onTouchEvent(MotionEvent.ACTION_UP, center);
                        assertNotNull(saved[0]);
                        assertEquals(TrendLine.TYPE_CIRCLE, saved[0].getType());
                        assertEquals(saved[0].getDate1(), saved[0].getDate2());
                        assertFalse(view.hasSelectedLine());
                        float oldPrice = saved[0].getPrice1();
                        view.setData(info, sticks, new ArrayList<>(Collections.singletonList(saved[0])), null);
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, center);
                        view.onTouchEvent(MotionEvent.ACTION_UP, center);
                        assertFalse(view.hasSelectedLine());
                        Bitmap handles = Bitmap.createBitmap(info.getScreenWidth(),
                                info.getStickHeight(), Bitmap.Config.ARGB_8888);
                        Method drawHandles = StickView.class.getDeclaredMethod(
                                "drawSelectedHandles", Canvas.class);
                        drawHandles.setAccessible(true);
                        drawHandles.invoke(view, new Canvas(handles));
                        for (int x = center.x - 30; x <= center.x + 30; x++) {
                            assertEquals(Color.TRANSPARENT, handles.getPixel(x, center.y));
                        }
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, center);
                        Point moved = new Point(center.x, center.y + 40);
                        view.onTouchEvent(MotionEvent.ACTION_MOVE, moved);
                        assertEquals(moved, field(view, "loupeFocus").get(view));
                        view.onTouchEvent(MotionEvent.ACTION_UP, moved);
                        assertEquals(null, field(view, "loupeFocus").get(view));
                        assertEquals(123, saved[0].getId());
                        assertTrue(oldPrice != saved[0].getPrice1());
                        assertEquals(saved[0].getPrice1(), saved[0].getPrice2(), 0f);
                        assertFalse(view.hasSelectedLine());
                        view.setData(info, sticks, new ArrayList<>(Collections.singletonList(saved[0])), null);
                        view.onDoubleTap(moved);
                        assertEquals(123, deleted[0]);

                        field(activity, "trendLineType").setInt(activity, TrendLine.TYPE_SEGMENT);
                        Point start = new Point(10, info.getStickHeight() * 3 / 4);
                        Point end = new Point(200, info.getStickHeight() * 3 / 4);
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, start);
                        view.onTouchEvent(MotionEvent.ACTION_MOVE, end);
                        view.onTouchEvent(MotionEvent.ACTION_UP, end);
                        assertEquals(TrendLine.TYPE_SEGMENT, saved[0].getType());
                    } finally {
                        controllerField.set(activity, original);
                        field(activity, "trendLineType").setInt(activity, oldType);
                    }
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
        }
    }

    @Test
    public void smallChannelAndShortEndpointEditsPersistAtFreePositions() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            scenario.onActivity(activity -> {
                int oldWidth = activity.getStickWidth();
                try {
                    activity.setStickWidth(20);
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
                    StickView view = new StickView(activity);
                    view.setData(info, sticks, Collections.emptyList(), null);
                    TrendLine line = new TrendLine();
                    line.setId(123);
                    line.setType(TrendLine.TYPE_CHANNEL);
                    line.setDate1(sticks.get(4).getDate());
                    line.setDate2(sticks.get(16).getDate());
                    int y = info.getStickHeight() / 2;
                    line.setPrice1(sticks.get(0).getYValue(y));
                    line.setPrice2(line.getPrice1());
                    line.setOffset(sticks.get(0).getYValue(y + 60) - line.getPrice1());
                    TrendLine[] saved = new TrendLine[1];
                    Field controllerField = field(activity, "controller");
                    Controller original = (Controller) controllerField.get(activity);
                    controllerField.set(activity, new Controller(activity) {
                        @Override
                        public void saveTrendLine(TrendLine value) {
                            saved[0] = value;
                        }
                    });
                    try {
                        view.setData(info, sticks, new ArrayList<>(Collections.singletonList(line)), null);
                        field(view, "selectedLineId").setInt(view, line.getId());
                        Method linePoint = StickView.class.getDeclaredMethod(
                                "getLinePoint", TrendLine.class, int.class);
                        linePoint.setAccessible(true);
                        Point first = (Point) linePoint.invoke(view, line, 0);
                        Point second = (Point) linePoint.invoke(view, line, 1);
                        Point base = new Point((first.x + second.x) / 2, first.y);
                        Point moved = new Point(base.x + 17, base.y + 10);
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, base);
                        view.onTouchEvent(MotionEvent.ACTION_MOVE, moved);
                        view.onTouchEvent(MotionEvent.ACTION_UP, moved);
                        assertNotNull(saved[0]);
                        Point savedFirst = (Point) linePoint.invoke(view, saved[0], 0);
                        assertEquals(first.x + 17, savedFirst.x);
                        assertEquals(first.y + 10, savedFirst.y, 1);

                        line = saved[0];
                        view.setData(info, sticks, new ArrayList<>(Collections.singletonList(line)), null);
                        Point parallel = new Point(moved.x, moved.y + 60);
                        Point wider = new Point(parallel.x, parallel.y + 17);
                        saved[0] = null;
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, parallel);
                        view.onTouchEvent(MotionEvent.ACTION_MOVE, wider);
                        view.onTouchEvent(MotionEvent.ACTION_UP, wider);
                        assertNotNull(saved[0]);
                        assertTrue(saved[0].getOffset() != line.getOffset());

                        line = saved[0];
                        line.setType(TrendLine.TYPE_SEGMENT);
                        line.setDate2(sticks.get(8).getDate());
                        line.setPrice2(line.getPrice1());
                        line.setXOffset(1, 0f);
                        view.setData(info, sticks, new ArrayList<>(Collections.singletonList(line)), null);
                        first = (Point) linePoint.invoke(view, line, 0);
                        Point endpoint = new Point(first.x, first.y + 17);
                        saved[0] = null;
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, first);
                        view.onTouchEvent(MotionEvent.ACTION_MOVE, endpoint);
                        view.onTouchEvent(MotionEvent.ACTION_UP, endpoint);
                        assertNotNull(saved[0]);
                        savedFirst = (Point) linePoint.invoke(view, saved[0], 0);
                        assertEquals(endpoint.y, savedFirst.y, 1);
                    } finally {
                        controllerField.set(activity, original);
                    }
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                } finally {
                    activity.setStickWidth(oldWidth);
                }
            });
        }
    }

    @Test
    public void zoomedOutEditsKeepFractionalPositionsForChannelWaveAndCircle() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            scenario.onActivity(activity -> {
                int oldWidth = activity.getStickWidth();
                try {
                    activity.setStickWidth(1);
                    ComnInfo info = new ComnInfo(activity);
                    List<StickInfo> sticks = new ArrayList<>();
                    for (int i = 0; i < 200; i++) {
                        StickInfo stick = new StickInfo(info);
                        stick.setDate(String.format(Locale.US, "2026%04d", 200 - i));
                        stick.setOpen(50);
                        stick.setClose(50);
                        stick.setHigh(60);
                        stick.setLow(40);
                        sticks.add(stick);
                    }
                    StickView view = new StickView(activity);
                    view.setData(info, sticks, Collections.emptyList(), null);
                    float price = sticks.get(0).getYValue(info.getStickHeight() / 2);
                    TrendLine[] saved = new TrendLine[1];
                    Field controllerField = field(activity, "controller");
                    Controller original = (Controller) controllerField.get(activity);
                    controllerField.set(activity, new Controller(activity) {
                        @Override
                        public void saveTrendLine(TrendLine line) {
                            saved[0] = line;
                        }
                    });
                    try {
                        Method linePoint = StickView.class.getDeclaredMethod(
                                "getLinePoint", TrendLine.class, int.class);
                        linePoint.setAccessible(true);
                        TrendLine channel = new TrendLine();
                        channel.setId(123);
                        channel.setType(TrendLine.TYPE_CHANNEL);
                        channel.setDate1(sticks.get(5).getDate());
                        channel.setDate2(sticks.get(155).getDate());
                        channel.setPrice1(price);
                        channel.setPrice2(price);
                        channel.setXOffset(0, 0.35f);
                        channel.setXOffset(1, -0.35f);
                        channel.setOffset(sticks.get(0).getYValue(info.getStickHeight() / 2 + 60)
                                - price);
                        view.setData(info, sticks, new ArrayList<>(Collections.singletonList(channel)), null);
                        field(view, "selectedLineId").setInt(view, channel.getId());
                        Point p1 = (Point) linePoint.invoke(view, channel, 0);
                        Point p2 = (Point) linePoint.invoke(view, channel, 1);
                        Point base = new Point((p1.x + p2.x) / 2, p1.y);
                        Point moved = new Point(base.x, base.y + 25);
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, base);
                        view.onTouchEvent(MotionEvent.ACTION_MOVE, moved);
                        view.onTouchEvent(MotionEvent.ACTION_UP, moved);
                        assertNotNull(saved[0]);
                        assertEquals(0.35f, saved[0].getXOffset(0), 0f);
                        assertEquals(-0.35f, saved[0].getXOffset(1), 0f);

                        TrendLine segment = new TrendLine();
                        segment.setId(126);
                        segment.setType(TrendLine.TYPE_SEGMENT);
                        segment.setDate1(channel.getDate1());
                        segment.setDate2(channel.getDate2());
                        segment.setPrice1(price);
                        segment.setPrice2(price);
                        segment.setXOffset(0, 0.35f);
                        segment.setXOffset(1, -0.35f);
                        view.setData(info, sticks, new ArrayList<>(Collections.singletonList(segment)), null);
                        field(view, "selectedLineId").setInt(view, segment.getId());
                        p1 = (Point) linePoint.invoke(view, segment, 0);
                        moved = new Point(p1.x, p1.y + 25);
                        saved[0] = null;
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, p1);
                        view.onTouchEvent(MotionEvent.ACTION_MOVE, moved);
                        view.onTouchEvent(MotionEvent.ACTION_UP, moved);
                        assertNotNull(saved[0]);
                        assertEquals(0.35f, saved[0].getXOffset(0), 0f);
                        assertEquals(-0.35f, saved[0].getXOffset(1), 0f);

                        TrendLine wave = new TrendLine();
                        wave.setId(124);
                        wave.setType(TrendLine.TYPE_WAVE);
                        wave.setWavePoints(java.util.Arrays.asList(
                                new Object[] {sticks.get(5).getDate(), price, 0.35f},
                                new Object[] {sticks.get(80).getDate(), price, -0.35f},
                                new Object[] {sticks.get(155).getDate(), price, 0.25f}));
                        view.setData(info, sticks, new ArrayList<>(Collections.singletonList(wave)), null);
                        field(view, "selectedLineId").setInt(view, wave.getId());
                        p1 = (Point) linePoint.invoke(view, wave, 0);
                        moved = new Point(p1.x, p1.y + 25);
                        saved[0] = null;
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, p1);
                        view.onTouchEvent(MotionEvent.ACTION_MOVE, moved);
                        view.onTouchEvent(MotionEvent.ACTION_UP, moved);
                        assertNotNull(saved[0]);
                        assertEquals(0.35f, saved[0].getXOffset(0), 0f);
                        assertEquals(0.25f, saved[0].getXOffset(2), 0f);

                        TrendLine circle = new TrendLine();
                        circle.setId(125);
                        circle.setType(TrendLine.TYPE_CIRCLE);
                        circle.setDate1(sticks.get(80).getDate());
                        circle.setDate2(circle.getDate1());
                        circle.setPrice1(price);
                        circle.setPrice2(price);
                        circle.setXOffset(0, 0.35f);
                        circle.setXOffset(1, 0.35f);
                        view.setData(info, sticks, new ArrayList<>(Collections.singletonList(circle)), null);
                        p1 = (Point) linePoint.invoke(view, circle, 0);
                        moved = new Point(p1.x, p1.y + 25);
                        saved[0] = null;
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, p1);
                        view.onTouchEvent(MotionEvent.ACTION_MOVE, moved);
                        view.onTouchEvent(MotionEvent.ACTION_UP, moved);
                        assertNotNull(saved[0]);
                        assertEquals(0.35f, saved[0].getXOffset(0), 0f);
                        assertEquals(0.35f, saved[0].getXOffset(1), 0f);
                        circle = saved[0];
                        view.setData(info, sticks, new ArrayList<>(Collections.singletonList(circle)), null);
                        p1 = (Point) linePoint.invoke(view, circle, 0);
                        moved = new Point(p1.x + 25, p1.y);
                        saved[0] = null;
                        view.onTouchEvent(MotionEvent.ACTION_DOWN, p1);
                        view.onTouchEvent(MotionEvent.ACTION_MOVE, moved);
                        view.onTouchEvent(MotionEvent.ACTION_UP, moved);
                        assertNotNull(saved[0]);
                        assertEquals(circle.getPrice1(), saved[0].getPrice1(), 0f);
                        assertEquals(0.35f, saved[0].getXOffset(0), 0f);
                    } finally {
                        controllerField.set(activity, original);
                    }
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                } finally {
                    activity.setStickWidth(oldWidth);
                }
            });
        }
    }

    @Test
    public void distantRayRendersAcrossCandleAndKdjViews() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    ComnInfo info = new ComnInfo(activity);
                    StickView view = new StickView(activity);
                    view.layout(0, 0, 220, 150);
                    field(view, "comnInfo").set(view, info);
                    Method draw = StickView.class.getDeclaredMethod("drawLineShape",
                            Canvas.class, Paint.class, float.class, float.class,
                            float.class, float.class, int.class, float.class);
                    draw.setAccessible(true);
                    Bitmap bitmap = Bitmap.createBitmap(220, 150, Bitmap.Config.ARGB_8888);
                    Canvas canvas = new Canvas(bitmap);
                    Paint paint = new Paint();
                    paint.setColor(Color.WHITE);
                    paint.setStrokeWidth(1);
                    float start = 100 - 3f * (info.getScreenWidth() + info.getStickHeight());
                    draw.invoke(view, canvas, paint, start, 75f, start + 10, 75f,
                            TrendLine.TYPE_RAY, 0f);
                    assertEquals(Color.WHITE, bitmap.getPixel(200, 75));

                    bitmap.eraseColor(Color.TRANSPARENT);
                    draw.invoke(view, canvas, paint, start, 75f, start - 10, 75f,
                            TrendLine.TYPE_RAY, 0f);
                    assertEquals(Color.TRANSPARENT, bitmap.getPixel(200, 75));

                    MacdView macd = new MacdView(activity);
                    macd.layout(0, 0, 220, 150);
                    Method drawKdj = MacdView.class.getDeclaredMethod("drawKdjShape",
                            Canvas.class, int.class, int.class, Point.class, Point.class,
                            float.class);
                    drawKdj.setAccessible(true);
                    drawKdj.invoke(macd, canvas, TrendLine.TYPE_RAY, Color.WHITE,
                            new Point(-30000, 75), new Point(-29990, 75), 0f);
                    assertEquals(Color.WHITE, bitmap.getPixel(200, 75));
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
        }
    }

    private static Field field(Object object, String name) throws ReflectiveOperationException {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
