package com.finance.view.component;

import android.graphics.Point;
import android.view.MotionEvent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.finance.common.Const;
import com.finance.view.ChartActivity;
import com.finance.view.component.stick.ComnInfo;
import com.finance.view.component.stick.StickInfo;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class MacdLineSelectionTest {
    @Test
    public void selectedCandleLinePreventsNewKdjAndMacdGestures() {
        try (ActivityScenario<ChartActivity> scenario = ActivityScenario.launch(ChartActivity.class)) {
            scenario.onActivity(activity -> {
                activity.macd = Const.Macd.Both.toString();
                ComnInfo info = new ComnInfo(activity);
                List<StickInfo> sticks = new ArrayList<>();
                for (int i = 0; i < 80; i++) {
                    float close = 50 + (float) Math.sin(i * 0.3) * 15 + i * 0.1f;
                    StickInfo stick = new StickInfo(info);
                    stick.setDate(String.format(Locale.US, "2026%02d%02d",
                            1 + i / 28, 1 + i % 28));
                    stick.setOpen(close - 1);
                    stick.setHigh(close + 5);
                    stick.setLow(close - 5);
                    stick.setClose(close);
                    stick.setMinValue(0);
                    stick.setMaxValue(100);
                    stick.setIndex(80 - i);
                    stick.calculate();
                    sticks.add(stick);
                }
                MacdView view = new MacdView(activity);
                view.setData(info, sticks, "btc", "d", activity.macd, activity.kLine);
                view.layout(0, 0, info.getScreenWidth(), info.getMacdHeight());
                Point kdj = new Point(100, info.getStickHeight() + info.getMacdHeight() / 4);
                Point macd = new Point(100, info.getStickHeight() + info.getMacdHeight() * 3 / 4);

                assertFalse(view.handleKdjLineEdit(MotionEvent.ACTION_DOWN, kdj, true));
                assertFalse(view.handleKdjLineEdit(MotionEvent.ACTION_UP, kdj, true));
                assertTrue(view.handleKdjLineEdit(MotionEvent.ACTION_DOWN, kdj, false));
                assertTrue(view.handleKdjLineEdit(MotionEvent.ACTION_CANCEL, kdj, false));

                assertFalse(view.handleMacdLineEdit(MotionEvent.ACTION_DOWN, macd, true));
                assertFalse(view.handleMacdLineEdit(MotionEvent.ACTION_UP, macd, true));
                assertTrue(view.handleMacdLineEdit(MotionEvent.ACTION_DOWN, macd, false));
                assertTrue(view.handleMacdLineEdit(MotionEvent.ACTION_CANCEL, macd, false));
            });
        }
    }
}
