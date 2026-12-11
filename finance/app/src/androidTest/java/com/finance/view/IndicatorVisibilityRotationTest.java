package com.finance.view;

import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.os.SystemClock;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4.class)
public class IndicatorVisibilityRotationTest {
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
