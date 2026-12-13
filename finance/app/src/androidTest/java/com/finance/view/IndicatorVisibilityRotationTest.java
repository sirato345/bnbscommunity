package com.finance.view;

import android.content.pm.ActivityInfo;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.SystemClock;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.finance.common.Const;
import com.finance.view.component.StickView;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Method;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class IndicatorVisibilityRotationTest {
    @Test
    public void hourlySarDefaultsOnAndManualChoiceSurvivesTimeframesAndRecreation() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            scenario.onActivity(activity -> {
                assertFalse(activity.isSarDisp);
                Intent settings = new Intent();
                settings.putExtra(Const.KEY_RESULT, Const.TimeFrame.h4);
                activity.onActivityResult(Const.REQUEST_CODE, Const.REQUEST_CODE, settings);
                assertTrue(activity.isSarDisp);
                activity.selectBinanceInterval("15m");
                assertFalse(activity.isSarDisp);
                activity.selectBinanceInterval("1h");
                assertTrue(activity.isSarDisp);
                activity.selectBinanceInterval("4h");
                assertTrue(activity.isSarDisp);
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                assertTrue(activity.isSarDisp);
                activity.selectBinanceInterval("15m");
                assertFalse(activity.isSarDisp);
                activity.selectBinanceInterval("1h");
                assertTrue(activity.isSarDisp);
                toggleSar(activity);
                assertFalse(activity.isSarDisp);
                activity.selectBinanceInterval("1h");
                assertFalse(activity.isSarDisp);
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                assertFalse(activity.isSarDisp);
                activity.selectBinanceInterval("4h");
                assertFalse(activity.isSarDisp);
                toggleSar(activity);
                activity.selectBinanceInterval("15m");
                assertTrue(activity.isSarDisp);
            });
        }
    }

    @Test
    public void hourlySarAndOtherIndicatorsSurviveActualScreenRotation() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            rotate(scenario, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                    Configuration.ORIENTATION_PORTRAIT);
            scenario.onActivity(activity -> {
                activity.selectBinanceInterval("1h");
                assertTrue(activity.isSarDisp);
                activity.isTdDisp = false;
                activity.isAvg200Disp = false;
                activity.isAvg350Disp = false;
            });

            rotate(scenario, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
                    Configuration.ORIENTATION_LANDSCAPE);
            scenario.onActivity(activity -> {
                assertHourlyVisibility(activity, "1h", true);
                toggleSar(activity);
            });

            rotate(scenario, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                    Configuration.ORIENTATION_PORTRAIT);
            scenario.onActivity(activity -> {
                assertHourlyVisibility(activity, "1h", false);
                activity.selectBinanceInterval("4h");
                assertHourlyVisibility(activity, "4h", false);
                toggleSar(activity);
            });

            rotate(scenario, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
                    Configuration.ORIENTATION_LANDSCAPE);
            scenario.onActivity(activity -> assertHourlyVisibility(activity, "4h", true));
        }
    }

    @Test
    public void indicatorVisibilitySurvivesRotationAndRecreation() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            rotate(scenario, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                    Configuration.ORIENTATION_PORTRAIT);
            scenario.onActivity(activity -> setVisibility(activity, false));

            rotate(scenario, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
                    Configuration.ORIENTATION_LANDSCAPE);
            scenario.onActivity(activity -> {
                assertVisibility(activity, false);
                setVisibility(activity, true);
            });

            rotate(scenario, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                    Configuration.ORIENTATION_PORTRAIT);
            scenario.onActivity(activity -> assertVisibility(activity, true));

            scenario.onActivity(activity -> setVisibility(activity, false));
            scenario.recreate();
            scenario.onActivity(activity -> assertVisibility(activity, false));
        }
    }

    private static void assertHourlyVisibility(ChartActivity activity, String interval,
                                               boolean sarVisible) {
        assertEquals(interval, activity.getIntradayInterval());
        assertEquals(sarVisible, activity.isSarDisp);
        assertFalse(activity.isTdDisp);
        assertFalse(activity.isAvg200Disp);
        assertFalse(activity.isAvg350Disp);
    }

    private static void toggleSar(ChartActivity activity) {
        try {
            Method toggle = ChartActivity.class.getDeclaredMethod(
                    "toggleIndicatorControl", int.class);
            toggle.setAccessible(true);
            toggle.invoke(activity, StickView.SAR_CONTROL);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void setVisibility(ChartActivity activity, boolean value) {
        activity.isAvg10Disp = value;
        activity.isAvg20Disp = !value;
        activity.isAvg50Disp = value;
        activity.isAvg200Disp = !value;
        activity.isAvg350Disp = value;
        activity.isSarDisp = !value;
        activity.isBollDisp = value;
        activity.isTdDisp = value;
    }

    private static void assertVisibility(ChartActivity activity, boolean value) {
        assertEquals(value, activity.isAvg10Disp);
        assertEquals(!value, activity.isAvg20Disp);
        assertEquals(value, activity.isAvg50Disp);
        assertEquals(!value, activity.isAvg200Disp);
        assertEquals(value, activity.isAvg350Disp);
        assertEquals(!value, activity.isSarDisp);
        assertEquals(value, activity.isBollDisp);
        assertEquals(value, activity.isTdDisp);
    }

    private static void rotate(ActivityScenario<ChartActivity> scenario, int requested,
                               int expected) {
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
