package com.finance.view.component;

import com.finance.common.Const;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MacdModeTapTest {
    @Test
    public void combinedModeSelectsTappedPanel() {
        String both = Const.Macd.Both.toString();
        assertEquals(Const.Macd.KDJ.toString(), MacdView.modeAfterTap(both, 0, 400));
        assertEquals(Const.Macd.KDJ.toString(), MacdView.modeAfterTap(both, 199, 400));
        assertEquals(Const.Macd.Single.toString(), MacdView.modeAfterTap(both, 200, 400));
        assertEquals(Const.Macd.Single.toString(), MacdView.modeAfterTap(both, 399, 400));
    }

    @Test
    public void singleModesReturnToCombinedMode() {
        for (Const.Macd mode : new Const.Macd[] {
                Const.Macd.KDJ, Const.Macd.Single, Const.Macd.Double
        }) {
            assertEquals(Const.Macd.Both.toString(),
                    MacdView.modeAfterTap(mode.toString(), 100, 400));
        }
    }

    @Test
    public void combinedModeUsesIndicatorBandMidpoint() {
        String both = Const.Macd.Both.toString();
        float split = MacdView.indicatorBandSplit(91.3f, 816.24f);
        assertEquals(453.77f, split, 0.001f);
        assertEquals(Const.Macd.KDJ.toString(), MacdView.modeAfterTap(both, split - 1, split));
        assertEquals(Const.Macd.Single.toString(), MacdView.modeAfterTap(both, split, split));
    }

    @Test
    public void indicatorPanelOverridesUnderlyingTrendSelection() {
        for (Const.Macd trend : new Const.Macd[] {Const.Macd.MacdTrend, Const.Macd.Trend}) {
            String mode = trend.toString();
            assertEquals(MacdView.INDICATOR_TREND_SCALP,
                    MacdView.activeIndicatorItem(mode, false, false));
            assertEquals(MacdView.INDICATOR_FEAR_GREED,
                    MacdView.activeIndicatorItem(mode, true, false));
            assertEquals(MacdView.INDICATOR_Z_SCORE,
                    MacdView.activeIndicatorItem(mode, false, true));
        }
        assertEquals(MacdView.INDICATOR_MACD,
                MacdView.activeIndicatorItem(Const.Macd.Both.toString(), false, false));
    }

    @Test
    public void trendSelectionSurvivesSymbolChanges() {
        assertEquals(Const.Macd.MacdTrend.toString(),
                MacdView.macdModeForSymbolChange(Const.Macd.MacdTrend.toString(), false));
        assertEquals(Const.Macd.Trend.toString(),
                MacdView.macdModeForSymbolChange(Const.Macd.Trend.toString(), false));
        assertEquals(Const.Macd.MacdTrend.toString(),
                MacdView.macdModeForSymbolChange(Const.Macd.Single.toString(), true));
        assertEquals(Const.Macd.Both.toString(),
                MacdView.macdModeForSymbolChange(Const.Macd.Single.toString(), false));
    }
}
