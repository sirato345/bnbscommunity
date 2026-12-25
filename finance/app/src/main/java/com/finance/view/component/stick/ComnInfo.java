package com.finance.view.component.stick;

import android.content.res.Configuration;
import android.graphics.Rect;
import android.util.DisplayMetrics;
import android.view.Window;

import com.finance.view.ChartActivity;

import com.finance.common.Const;

public class ComnInfo {

    // 画面の幅（絶対画素）
    private int screenWidth;
    // 画面の高（絶対画素）
    private int screenHeight;
    // ローソク線エリアの高（絶対画素）
    private int stickHeight;
    // ローソク線エリアの幅（絶対画素）
    private int stickWidth;
    // MACDエリアの高（絶対画素）
    private int macdHeight;
    // 指定されたMACD描画区域（視図座標）。未設定時は従来のレイアウトを使う
    private boolean macdBandSet;
    private int macdBandPanelHeight;
    private int macdBandTop;
    private int macdBandBottomInset;
    // 日付エリアの高（絶対画素）
    private int dateHeight;
    // 日付目盛り線の高（絶対画素）
    private int dateTickHeight;
    // アクティビティ
    private ChartActivity activity;

    public ComnInfo(ChartActivity activity) {
        this.activity = activity;
        // デフォルト表示モード設定
        if (activity.getStickWidth() == 0) {
            activity.setStickWidth(Const.ZOOM_OUT);
        }
        DisplayMetrics dMetrics = new DisplayMetrics();
        activity.getWindowManager().getDefaultDisplay().getMetrics(dMetrics);
        screenWidth = dMetrics.widthPixels;
        // 调节K线区和MACD区交界
        // oppo手机
        if (activity.getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT) {
            // 竖屏
            screenHeight = dMetrics.heightPixels - Const.scale(30);
        } else {
            // 横屏
            screenHeight = dMetrics.heightPixels - Const.scale(100);
        }
        // LG手机
//        if (activity.getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT) {
//            // 竖屏
//            screenHeight = dMetrics.heightPixels + 125;
//        } else {
//            // 横屏
//            screenHeight = dMetrics.heightPixels - 80;
//        }

        // PAD
//        if (activity.getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT) {
//            // 竖屏
//            screenHeight = dMetrics.heightPixels - 55;
//        } else {
//            // 横屏
//            screenHeight = dMetrics.heightPixels - 55;
//        }
        boolean isPortrait = activity.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_PORTRAIT;
        stickHeight = screenHeight * Const.WEIGHT_STICK / Const.WEIGHT_ALL;
        int baseMacdHeight = screenHeight * Const.WEIGHT_MACD / Const.WEIGHT_ALL;
        int baseDateHeight = screenHeight * Const.WEIGHT_DATE / Const.WEIGHT_ALL;
        int baseDateTickHeight = baseDateHeight / 3;
        int heightAdjustment = isPortrait ? baseDateTickHeight / 2 : 0;
        stickHeight = Math.max(1, stickHeight - Const.MACD_AREA_HEIGHT_SHIFT
                - activity.getMacdExtraHeight());
        macdHeight = baseMacdHeight + heightAdjustment
                + Const.MACD_AREA_HEIGHT_SHIFT + activity.getMacdExtraHeight();
        dateHeight = baseDateHeight - heightAdjustment;
        dateTickHeight = baseDateTickHeight - heightAdjustment;
        stickWidth = activity.getStickWidth();
    }

    // 画面表示の最大ローソクの数を計算
    public int getMaxStickCount(int stickListSize) {
        int maxStickCount = getMaxStickCount();
        // ローソク足の数が画面表示可能の最大数より少ない場合、実際のローソク足の数で設定
        if(maxStickCount > stickListSize) {
            maxStickCount = stickListSize;
        }
        return maxStickCount;
    }

    // 画面表示の最大ローソクの数を計算
    public int getMaxStickCount() {
        int space_right = Const.DEFAULT_OFFSET - activity.getOffset();
        if (space_right < 0) {
            space_right = 0;
        }
        return Math.max(1, getMaxDispCount() - space_right);
    }

    // 画面表示可能最大k线数量
    public int getMaxDispCount() {
        return (int)Math.ceil(this.getScreenWidth() / activity.getStickWidth());
    }

    public int getMinDispCount() {
        return Math.max(1, getMaxDispCount() - Const.DEFAULT_OFFSET);
    }

    public int getScreenWidth() {
        return screenWidth;
    }

    public int getScreenHeight() {
        return screenHeight;
    }

    public int getStickHeight() {
        return stickHeight;
    }

    public int getStickWidth() {
        return stickWidth;
    }

    public int getMacdHeight() {
        return macdHeight;
    }

    /* 指定MACD图形在视图内的区域（视图坐标）：上边界、下边界由调用方决定 */
    public void setMacdBand(int panelHeight, int bandTop, int bandBottom) {
        macdBandSet = true;
        macdBandPanelHeight = panelHeight;
        macdBandTop = bandTop;
        macdBandBottomInset = panelHeight - bandBottom;
    }

    public void clearMacdBand() {
        macdBandSet = false;
    }

    /* MACD图形实际绘制区域高度：由MacdView按恐慌图标的上下边界设定，未设定时使用整个高度 */
    public int getMacdPanelHeight() {
        return macdBandSet ? macdBandPanelHeight : macdHeight;
    }

    /* MACD图形上边距：不使用固定像素间距，完全由恐慌图标的边界决定 */
    public int getMacdTopInset() {
        return macdBandSet ? macdBandTop : 0;
    }

    public int getMacdBottomInset() {
        return macdBandSet ? macdBandBottomInset : 0;
    }
    public int getDateHeight() {
        return dateHeight;
    }

    public int getDateTickHeight() {
        return dateTickHeight;
    }
}
