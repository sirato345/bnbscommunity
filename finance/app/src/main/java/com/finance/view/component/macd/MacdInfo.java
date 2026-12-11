package com.finance.view.component.macd;

import android.graphics.Color;
import android.graphics.Point;
import android.graphics.Rect;

import com.finance.common.Const;
import com.finance.view.component.stick.ComnInfo;
import com.finance.view.component.stick.StickInfo;

/**
 * Created by gu zihan on 09/20/2015.
 */
public class MacdInfo {

    // 共通情報
    private ComnInfo comnInfo;
    // ローソク足
    private StickInfo stickInfo;
    // 日付
    private String Date;
    // 短期指数平滑移動平均線(EMA)
    private float emaFast;
    // 長期指数平滑移動平均線(EMA)
    private float emaSlow;
    // MACDの指数平滑化移動平均(シグナル)
    private float signal;
    // MACD(短期EMA－長期EMA)
    private float macd;
    // MACD柱体(MACD－シグナル)
    private float macd_osci;
    // チャートに表示可能な最大値
    private float absMaxValue;
    // 零轴
    private int zero_axis;
    // MACDビューの高さ
    private int macd_height;
    private boolean axisInverted;

    ////////////////// 計算値 //////////////////
    // ローソク足の色
    private int macdOsciColor;
    private Rect macdOsciRect = new Rect();
    private Rect macdRect = new Rect();
    private Point macdPoint = new Point();
    private Point signalPoint = new Point();

    public MacdInfo (ComnInfo commInfo) {
        this.comnInfo = commInfo;
    }

    public void setAxisInverted(boolean inverted) {
        axisInverted = inverted;
    }

    public void calculate(StickInfo stickInfo) {
        this.stickInfo = stickInfo;
        int topInset = comnInfo.getMacdTopInset();
        this.macd_height = Math.max(1, comnInfo.getMacdPanelHeight()
                - topInset - comnInfo.getMacdBottomInset());
        this.zero_axis = topInset + macd_height / 2;
        this.setColor();
        this.calcMacdOsciRect();
        this.calcMacdRect();
        this.calcMacdPoint();
        this.calcSignalPoint();
    }

    /* ローソク足の色を設定 */
    private void setColor() {
        if (macd_osci < 0f) {// PINK
            macdOsciColor = Color.parseColor("#FFB6C1");
        } else {// LIME
            macdOsciColor = Color.parseColor("#A7F1FF");
        }
    }

    private void calcMacdOsciRect() {
        // X軸計算
        macdOsciRect.left = (stickInfo.getIndex() - 1) * comnInfo.getStickWidth();
        // X軸計算
        macdOsciRect.right = macdOsciRect.left + comnInfo.getStickWidth();
        int valueY = getYPoint(macd_osci);
        macdOsciRect.top = Math.min(valueY, zero_axis);
        macdOsciRect.bottom = Math.max(valueY, zero_axis);
    }

    private void calcMacdRect() {
        // X軸計算
        macdRect.left = (stickInfo.getIndex() - 1) * comnInfo.getStickWidth();
        // X軸計算
        macdRect.right = macdRect.left + comnInfo.getStickWidth();
        int valueY = getYPoint(macd);
        macdRect.top = Math.min(valueY, zero_axis);
        macdRect.bottom = Math.max(valueY, zero_axis);
    }

    private void calcMacdPoint() {
        macdPoint.y = getYPoint(macd);
        macdPoint.x = stickInfo.getLineRect().centerX();
    }

    private void calcSignalPoint() {
        signalPoint.y = getYPoint(signal);
        signalPoint.x = stickInfo.getLineRect().centerX();
    }

    /* 縦軸の値から最大値までの差により縦軸の画素数を計算 */
    public int getYPoint(float value) {
        return IndicatorAxis.macdY(value, absMaxValue, comnInfo.getMacdTopInset(),
                macd_height, axisInverted);
    }

    /* getYPoint的逆运算：由MACD面板内的Y坐标求数值 */
    public float getValueAt(float y) {
        return IndicatorAxis.macdValue(y, absMaxValue, comnInfo.getMacdTopInset(),
                macd_height, axisInverted);
    }

    public float getAbsMaxValue() {
        return absMaxValue;
    }

    public void setAbsMaxValue(float absMaxValue) {
        this.absMaxValue = absMaxValue;
    }

    public String getDate() {
        return Date;
    }

    public void setDate(String date) {
        Date = date;
    }

    public float getEmaFast() {
        return emaFast;
    }

    public void setEmaFast(float emaFast) {
        this.emaFast = emaFast;
    }

    public float getEmaSlow() {
        return emaSlow;
    }

    public void setEmaSlow(float emaSlow) {
        this.emaSlow = emaSlow;
    }

    public float getSignal() {
        return signal;
    }

    public void setSignal(float signal) {
        this.signal = signal;
    }

    public float getMacd() {
        return macd;
    }

    public void setMacd(float macd) {
        this.macd = macd;
    }

    public void setMacd_osci(float macd_osci) {
        this.macd_osci = macd_osci;
    }

    public Rect getMacdOsciRect() {
        return macdOsciRect;
    }

    public Point getMacdPoint() {
        return macdPoint;
    }

    public Point getSignalPoint() {
        return signalPoint;
    }

    public int getMacdOsciColor() {
        return macdOsciColor;
    }

    public Rect getMacdRect() {
        return macdRect;
    }
}
