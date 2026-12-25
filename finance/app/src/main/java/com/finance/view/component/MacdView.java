package com.finance.view.component;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.PopupWindow;

import com.finance.R;
import com.finance.common.Const;
import com.finance.common.LogWriter;
import com.finance.model.net.YahooIndexQuote;
import com.finance.model.net.JpMarketSchedule;
import com.finance.model.net.UsMarketSchedule;
import com.finance.view.ChartActivity;
import com.finance.view.component.macd.MacdDivergenceCalculator;
import com.finance.view.component.macd.MacdCalculator;
import com.finance.view.component.macd.KdjCalculator;
import com.finance.view.component.macd.IndicatorAxis;
import com.finance.view.component.macd.FearGreedAlignment;
import com.finance.view.component.macd.MacdInfo;
import com.finance.view.component.macd.SignalLight;
import com.finance.view.component.macd.TrendScalpCalculator;
import com.finance.view.component.stick.ComnInfo;
import com.finance.view.component.stick.LineSelectionGesture;
import com.finance.view.component.stick.StickInfo;
import com.finance.view.component.trendline.RayGeometry;
import com.finance.view.component.trendline.TrendLine;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.TimeZone;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Created by gu zihan on 08/30/2015.
 */
public class MacdView  extends View {
    private static final String[] CRYPTO_TIMEFRAMES = {
            "5m", "15m", "1h", "4h", "d", "3d", "w", "m", "2M", "q", "y"
    };
    private static final String[] STOCK_TIMEFRAMES = {"d", "w", "m", "q", "y"};
    private static final String[] FNG_TIMEFRAMES = {"d", "3d", "w", "m", "y"};
    private static final int VISIBLE_CRYPTO_TIMEFRAMES = 5;
    private static final float CHART_TITLE_BASELINE = 45;
    private static final int GUIDE_COLOR = 0xFF80B8D0;
    private static final int KDJ_J_COLOR = 0xFFFF7070;
    private static final String DIVERGENCE_PREFS = "divergence_lines";
    private static final float DIVERGENCE_HIT_RADIUS_DP = 24;
    private static final String DIVERGENCE_DELETED = "deleted";

    // アクティビティ
    private ChartActivity activity;
    // 短期指数平滑移動平均線(EMA)
    private final int EMA_FAST = 12;
    // 長期指数平滑移動平均線(EMA)
    private final int EMA_SLOW = 26;
    // MACDの指数平滑化移動平均（MACD＝短期EMA－長期EMA）
    private final int SIGNAL = 9;
    // ローソク線の情報
    private List<StickInfo> stickList;
    // ローソク線の情報
    private List<MacdInfo> macdList;
    private MacdDivergenceCalculator.Divergence[] macdDivergences;
    private List<StickInfo> indicatorHistory;
    private MacdCalculator.Series indicatorSeries;
    private final Map<String, Integer> indicatorIndexByDate = new HashMap<>();
    private final List<Integer> divergenceIndices = new ArrayList<>();
    private final Set<String> invalidDivergenceWarnings = new HashSet<>();
    private int indicatorOffset;
    private boolean indicatorInverted;
    // 正在拖动的背离线端点
    private String draggingDivergenceKey;
    private boolean draggingDivergenceStart;
    private Point draggingDivergencePoint;
    private static final String KDJ_LINE_SUFFIX = "@kdj";
    private static final int KDJ_NEAR_LINE_PX = 100;
    private static final int KDJ_MIN_LENGTH_PX = 120;
    private List<TrendLine> kdjLines = new ArrayList<>();
    private TrendLine kdjEditLine;
    private Point kdjDownPoint;
    private Point kdjGestureStart;
    private int kdjGrabDx;
    private int kdjGrabDy;
    private Point kdjCurrentPoint;
    private boolean kdjTouchActive;
    private long kdjTapCreatedTime;
    private int kdjTapCreatedLineCount = -1;
    private static final String MACD_LINE_SUFFIX = "@macd";
    private List<TrendLine> macdLines = new ArrayList<>();
    private TrendLine macdEditLine;
    private boolean macdTouchActive;
    private float macdDownY;
    private float macdCurrentY;
    private int macdCurrentX;
    private long macdTapCreatedTime;
    private int macdTapCreatedLineCount = -1;

    private static final class DivergenceLine {
        String key;
        boolean isTop;
        String label;
        // 端点的索引可能在屏幕之外（超出范围的按等间距推算）
        int startIndex;
        int endIndex;
        String startDate;
        String endDate;
        float startMacd;
        float endMacd;
        Point startPoint;
        Point endPoint;

    }
    private float[] kdjK;
    private float[] kdjD;
    private float[] kdjJ;
    // 最大表示ローソクの数
    private int maxStickCount;
    // 信号线的计算开始位置
    private int start_Signal;
    // 双线柱体的计算开始位置
    private int start_Macd_Osci;
    // 取得数据的柱体数量
    private int sizeOfStick;
    // 计算的柱体的终了位置（由左至右计算）
    private int endOfStick = 0;
    // 单线还是双线
    private String macdType;
    // 表示中の銘柄
    private String symbol;
    // 表示中のタイムフレーム
    private String timeFrame;
    // 表示中のK線種別
    private String kLine;
    // 共通情報
    private ComnInfo comnInfo;
    // タッチ箇所
    private Point touchPoint;
    // タッチ箇所の日付
    private String touchedDate;
    private final Paint intervalButtonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private PopupWindow symbolPopupWindow;
    // 恐慌指数仪表点击弹出的指标菜单
    private PopupWindow indicatorPopupWindow;
    static final int INDICATOR_MACD = 0;
    static final int INDICATOR_FEAR_GREED = 1;
    static final int INDICATOR_Z_SCORE = 2;
    static final int INDICATOR_TREND_SCALP = 3;
    // 下拉菜单中当前选中项的颜色
    private static final int MENU_SELECTED_COLOR = 0xFF4DA3FF;
    private int firstVisibleCryptoTimeframe = 2;
    private String lastSelectedCryptoTimeframe;
    private float cryptoTimeframeScrollDistance;
    private final DecimalFormat cryptoPriceFormat = new DecimalFormat(
            "0.00", DecimalFormatSymbols.getInstance(Locale.US));
    // XRP价格在1~3美元左右，需要显示4位小数
    private final DecimalFormat xrpPriceFormat = new DecimalFormat(
            "0.0000", DecimalFormatSymbols.getInstance(Locale.US));
    private final DecimalFormat bnbsPriceFormat = new DecimalFormat(
            "0.00000", DecimalFormatSymbols.getInstance(Locale.US));
    private final DecimalFormat marketPriceFormat = new DecimalFormat(
            "#.###", DecimalFormatSymbols.getInstance(Locale.US));
    private SignalLight firstIndicatorSignal = SignalLight.RED;
    private SignalLight secondIndicatorSignal = SignalLight.RED;
    private boolean fearGreedPanel;
    private List<String> fearGreedRecords = new ArrayList<>();
    private List<String> cachedFearGreedRecords = new ArrayList<>();
    private Map<String, Float> fearGreedValues = new HashMap<>();
    private final Map<String, Float> fearGreedCandleValues = new HashMap<>();
    private String fearGreedValuesTimeframe;
    private float[] visibleFearGreedValues = new float[0];
    // BTC的MVRV Z-Score面板（与恐慌指数面板互斥）
    private boolean zScorePanel;
    private List<String> zScoreRecords = new ArrayList<>();
    private Map<String, Float> zScoreValues = new HashMap<>();
    private final Map<String, Float> zScoreCandleValues = new HashMap<>();
    private String zScoreValuesTimeframe;
    private float[] visibleZScoreValues = new float[0];
    private static final float Z_AXIS_MIN = -1f;
    private static final float Z_AXIS_MAX = 10f;
    private static final int Z_SCORE_COLOR = 0xFFFFA726;
    // Trend Scalp面板（与恐慌指数、Z-Score面板互斥），序列对应 indicatorHistory
    private float[] trendScalpSeries = new float[0];
    private static final float TREND_SCALP_LIMIT = TrendScalpCalculator.LIMIT;
    private static final int TREND_SCALP_LINE_COLOR = 0xFF2196F3;
    private static final int TREND_SCALP_DOWN_LINE_COLOR = 0xFFFF7043;
    private static final int TREND_SCALP_UP_FILL = 0x662196F3;
    private static final int TREND_SCALP_DOWN_FILL = 0x66B33A3A;
    private static final float TREND_GUIDE_WIDTH = 2f;

    public MacdView(Context context) {
        super(context);
        super.setBackgroundColor(Color.BLACK);
        this.activity = (ChartActivity)context;
    }

    /* ローソク足のデータを設定し、MACD情報を自動計算させる */
    public void setData(ComnInfo comnInfo, List<StickInfo> stickList,
                        String symbol, String timeFrame, String macdType, String kLine) {
        setData(comnInfo, stickList, stickList, symbol, timeFrame, macdType, kLine);
    }

    public void setData(ComnInfo comnInfo, List<StickInfo> stickList,
                        List<StickInfo> history, String symbol, String timeFrame,
                        String macdType, String kLine) {
        this.stickList = stickList;
        this.macdList = new ArrayList<>();
        this.sizeOfStick = stickList.size();
        this.kdjK = new float[sizeOfStick];
        this.kdjD = new float[sizeOfStick];
        this.kdjJ = new float[sizeOfStick];
        Arrays.fill(kdjK, Float.NaN);
        Arrays.fill(kdjD, Float.NaN);
        Arrays.fill(kdjJ, Float.NaN);
        boolean symbolChanged = !symbol.equals(this.symbol);
        this.symbol = symbol;
        this.timeFrame = timeFrame;
        // Only reset fearGreedPanel when symbol changes, not when timeFrame changes
        if (symbolChanged) {
            boolean isBmnr = Const.isBmnrClassSymbol(symbol);
            if (!(activity.isCryptoSymbol() || isBmnr) || !FearGreedAlignment.supports(timeFrame)) {
                fearGreedPanel = false;
            }
            // Z-Score面板只用于BTC，切换到其他品种时关闭
            if (!Const.Symbol.btc.toString().equals(symbol)
                    || !FearGreedAlignment.supports(timeFrame)) {
                zScorePanel = false;
            }
        }
        ensureFearGreedValues();
        ensureZScoreValues();
        this.macdType = macdType;
        this.kLine = kLine;
        this.comnInfo = comnInfo;
        if (indicatorHistory != history || indicatorInverted != activity.isPriceAxisInverted()) {
            calculateIndicatorHistory(history, activity.isPriceAxisInverted());
        }
        indicatorOffset = 0;
        if (!stickList.isEmpty()) {
            Integer index = indicatorIndexByDate.get(stickList.get(0).getDate());
            if (index == null) {
                throw new IllegalStateException("Visible candle is missing from indicator history");
            }
            indicatorOffset = index;
        }
        // MACDオブジェクト生成
        for (int i = 0; i < sizeOfStick; i ++) {
            MacdInfo macdInfo = new MacdInfo(comnInfo);
            macdInfo.setAxisInverted(activity.isPriceAxisInverted());
            macdInfo.setDate(stickList.get(i).getDate());
            int historyIndex = indicatorOffset + i;
            if (historyIndex >= history.size()
                    || !stickList.get(i).getDate().equals(history.get(historyIndex).getDate())) {
                throw new IllegalStateException("Visible candles do not match indicator history");
            }
            macdInfo.setMacd(indicatorSeries.dif[historyIndex]);
            macdInfo.setSignal(indicatorSeries.dea[historyIndex]);
            if (historyIndex <= indicatorSeries.lastValidIndex) {
                macdInfo.setMacd_osci(MacdCalculator.calculateHistogram(
                        macdInfo.getMacd(), macdInfo.getSignal()));
            }
            macdList.add(macdInfo);
        }
        this.start_Signal = Math.max(-1, Math.min(sizeOfStick - 1,
                indicatorSeries.lastValidIndex - indicatorOffset));
        this.start_Macd_Osci = start_Signal;
        // 画面表示最大のローソクの数
        this.maxStickCount = comnInfo.getMaxStickCount(stickList.size());
        updateVisibleFearGreedValues();
        updateVisibleZScoreValues();
        this.calculate();
        this.calculateKdj();
        this.calculateSignals();
    }

    public boolean isFearGreedPanel() {
        return fearGreedPanel;
    }

    public boolean isZScorePanel() {
        return zScorePanel;
    }

    /* MACD区域被恐慌指数或Z-Score面板替代 */
    public boolean isIndicatorPanel() {
        return fearGreedPanel || zScorePanel;
    }

    /* MACD+Trend 组合画面中点击MACD后显示的MACD，再点击返回组合画面 */
    private boolean macdExpandedFromTrend;

    /* Trend Scalp（上半）+ MACD（下半）组合画面 */
    private boolean isMacdTrendMode() {
        return Const.Macd.MacdTrend.toString().equals(macdType);
    }

    /* 仅显示Trend Scalp的全屏画面 */
    private boolean isTrendMode() {
        return Const.Macd.Trend.toString().equals(macdType);
    }

    public String macdModeForSymbolChange(String currentMode) {
        return macdModeForSymbolChange(currentMode, macdExpandedFromTrend);
    }

    static String macdModeForSymbolChange(String currentMode, boolean expandedFromTrend) {
        if (Const.Macd.MacdTrend.toString().equals(currentMode)
                || Const.Macd.Trend.toString().equals(currentMode)) {
            return currentMode;
        }
        if (expandedFromTrend && Const.Macd.Single.toString().equals(currentMode)) {
            return Const.Macd.MacdTrend.toString();
        }
        return Const.Macd.Both.toString();
    }

    public void setFearGreedPanel(boolean enabled) {
        fearGreedPanel = enabled;
        if (enabled) {
            zScorePanel = false;
            updateVisibleFearGreedValues();
        }
        invalidate();
    }

    public void setZScorePanel(boolean enabled) {
        zScorePanel = enabled;
        if (zScorePanel) {
            fearGreedPanel = false;
            updateVisibleZScoreValues();
        }
        invalidate();
    }

    public void setZScoreRecords(List<String> records) {
        zScoreRecords = new ArrayList<>(records);
        rebuildZScoreValues();
        invalidate();
    }

    private void ensureZScoreValues() {
        if (timeFrame != null && !timeFrame.equals(zScoreValuesTimeframe)) {
            rebuildZScoreValues();
        }
    }

    private void rebuildZScoreValues() {
        zScoreValuesTimeframe = timeFrame;
        zScoreCandleValues.clear();
        if (!FearGreedAlignment.supports(timeFrame)) {
            zScoreValues.clear();
            visibleZScoreValues = new float[0];
            return;
        }
        try {
            zScoreValues = FearGreedAlignment.latestByPeriod(zScoreRecords, timeFrame, -50f, 50f);
        } catch (IllegalArgumentException e) {
            zScoreValues.clear();
            LogWriter.getInstance(activity).error("Invalid MVRV Z-Score history", e);
        }
        updateVisibleZScoreValues();
    }

    private void updateVisibleZScoreValues() {
        if (!zScorePanel || stickList == null || !FearGreedAlignment.supports(timeFrame)) {
            visibleZScoreValues = new float[0];
            return;
        }
        int count = Math.min(maxStickCount, stickList.size());
        visibleZScoreValues = new float[count];
        for (int i = 0; i < count; i++) {
            String date = stickList.get(i).getDate();
            Float value = zScoreCandleValues.get(date);
            if (value == null) {
                Float match = zScoreValues.get(FearGreedAlignment.periodKey(date, timeFrame));
                value = match == null ? Float.NaN : match;
                zScoreCandleValues.put(date, value);
            }
            visibleZScoreValues[i] = value;
        }
    }

    public void setFearGreedRecords(List<String> records) {
        fearGreedRecords = new ArrayList<>(records);
        rebuildFearGreedValues();
        invalidate();
    }

    public void setCachedFearGreedRecords(List<String> records) {
        cachedFearGreedRecords = new ArrayList<>(records);
        rebuildFearGreedValues();
        invalidate();
    }

    private void ensureFearGreedValues() {
        if (timeFrame != null && !timeFrame.equals(fearGreedValuesTimeframe)) {
            rebuildFearGreedValues();
        }
    }

    private void rebuildFearGreedValues() {
        fearGreedValuesTimeframe = timeFrame;
        fearGreedCandleValues.clear();
        if (!FearGreedAlignment.supports(timeFrame)) {
            fearGreedValues.clear();
            visibleFearGreedValues = new float[0];
            return;
        }
        try {
            List<String> records = new ArrayList<>(fearGreedRecords);
            records.addAll(cachedFearGreedRecords);
            fearGreedValues = FearGreedAlignment.latestByPeriod(records, timeFrame);
        } catch (IllegalArgumentException e) {
            fearGreedValues.clear();
            LogWriter.getInstance(activity).error("Invalid fear and greed history", e);
            android.widget.Toast.makeText(activity, "恐慌指数数据格式错误",
                    android.widget.Toast.LENGTH_SHORT).show();
        }
        updateVisibleFearGreedValues();
    }

    private void updateVisibleFearGreedValues() {
        if (!fearGreedPanel || stickList == null || !FearGreedAlignment.supports(timeFrame)) {
            visibleFearGreedValues = new float[0];
            return;
        }
        int count = Math.min(maxStickCount, stickList.size());
        visibleFearGreedValues = new float[count];
        for (int i = 0; i < count; i++) {
            String date = stickList.get(i).getDate();
            Float value = fearGreedCandleValues.get(date);
            if (value == null) {
                Float match = fearGreedValues.get(FearGreedAlignment.periodKey(date, timeFrame));
                value = match == null ? Float.NaN : match;
                fearGreedCandleValues.put(date, value);
            }
            visibleFearGreedValues[i] = value;
        }
    }

    /* 历史数据为从新到旧排列，Trend Scalp 需按时间从旧到新计算，结果再按原索引返回 */
    private static float[] calculateTrendScalpSeries(float[] highsNewestFirst, float[] lowsNewestFirst,
            float[] closesNewestFirst) {
        int size = closesNewestFirst.length;
        float[] highs = reverse(highsNewestFirst);
        float[] lows = reverse(lowsNewestFirst);
        float[] closes = reverse(closesNewestFirst);
        float[] result = TrendScalpCalculator.calculate(highs, lows, closes);
        return result.length == size ? reverse(result) : result;
    }

    private static float[] reverse(float[] source) {
        int size = source.length;
        float[] out = new float[size];
        for (int i = 0; i < size; i++) {
            out[i] = source[size - 1 - i];
        }
        return out;
    }

    private void calculateIndicatorHistory(List<StickInfo> history, boolean inverted) {
        int size = history.size();
        float[] highs = new float[size];
        float[] lows = new float[size];
        float[] closes = new float[size];
        indicatorIndexByDate.clear();
        for (int i = 0; i < size; i++) {
            StickInfo stick = history.get(i);
            highs[i] = stick.getHigh();
            lows[i] = stick.getLow();
            closes[i] = stick.getClose();
            indicatorIndexByDate.put(stick.getDate(), i);
        }
        indicatorSeries = MacdCalculator.calculateSeries(closes, EMA_FAST, EMA_SLOW, SIGNAL);
        trendScalpSeries = calculateTrendScalpSeries(highs, lows, closes);
        macdDivergences = MacdDivergenceCalculator.findDivergences(
                highs, lows, indicatorSeries.dif, indicatorSeries.dea,
                indicatorSeries.lastValidIndex, inverted);
        divergenceIndices.clear();
        for (int i = 0; i < size; i++) {
            if (macdDivergences[i].getType() != MacdDivergenceCalculator.Type.NONE) {
                divergenceIndices.add(i);
            }
        }
        indicatorHistory = history;
        indicatorInverted = inverted;
    }

    private void calculateKdj() {
        if (sizeOfStick < KdjCalculator.PERIOD) {
            return;
        }
        int firstIndex = sizeOfStick - KdjCalculator.PERIOD;
        float previousK = KdjCalculator.INITIAL_VALUE;
        float previousD = KdjCalculator.INITIAL_VALUE;
        for (int i = firstIndex; i >= 0; i--) {
            float highest = Float.NEGATIVE_INFINITY;
            float lowest = Float.POSITIVE_INFINITY;
            for (int j = i; j < i + KdjCalculator.PERIOD; j++) {
                StickInfo stick = stickList.get(j);
                highest = Math.max(highest, stick.getHigh());
                lowest = Math.min(lowest, stick.getLow());
            }
            float rsv = KdjCalculator.calculateRsv(
                    highest, lowest, stickList.get(i).getClose());
            float k = KdjCalculator.calculateNextK(rsv, previousK);
            float d = KdjCalculator.calculateNextD(k, previousD);
            kdjK[i] = k;
            kdjD[i] = d;
            kdjJ[i] = KdjCalculator.calculateJ(k, d);
            previousK = k;
            previousD = d;
        }
    }

    /* MACDの自身情報を計算 */
    private void calculate() {
        this.calcMaxValue();
        this.applyMacdLayout();
        this.calcPosition();
    }

    /* MACDとシグナル絶対最大値を取得 */
    private void calcMaxValue() {
        float absMaxValue = 0f;
        for (int i = start_Signal; i >= endOfStick; i--) {
            MacdInfo macdInfo = macdList.get(i);
            float macd = Math.abs(macdInfo.getMacd());
            float signal = Math.abs(macdInfo.getSignal());
            absMaxValue = Math.max(absMaxValue, Math.max(macd, signal));
        }
        for (int i = start_Signal; i >= endOfStick; i--) {
            MacdInfo macdInfo = macdList.get(i);
            macdInfo.setAbsMaxValue(absMaxValue);
        }
    }

    /* 位置情報を計算 */
    private void calcPosition() {
        for (int i = start_Signal; i >= endOfStick; i--) {
            StickInfo stickInfo = stickList.get(i);
            MacdInfo macdInfo = macdList.get(i);
            macdInfo.calculate(stickInfo);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        drawContent(canvas);
    }

    /* MACD系指标的区域与恐慌图标的上下边界一致；组合画面在中线处分上下 */
    private float macdSplitY() {
        return indicatorBandSplit(fearGreedTop(), fearGreedBottom());
    }

    static float indicatorBandSplit(float top, float bottom) {
        return top + (bottom - top) / 2f;
    }

    private float macdBandTop() {
        return isBothMode() || isMacdTrendMode() ? macdSplitY() : fearGreedTop();
    }

    private String macdBandKey = "";
    private ComnInfo macdBandInfo;

    private void applyMacdLayout() {
        if (comnInfo == null) {
            return;
        }
        boolean macdArea = Const.Macd.Single.toString().equals(macdType)
                || Const.Macd.Double.toString().equals(macdType) || isMacdTrendMode()
                || isBothMode();
        if (!macdArea || fearGreedPanel || zScorePanel) {
            comnInfo.clearMacdBand();
            macdBandKey = "";
            macdBandInfo = null;
            return;
        }
        float top = fearGreedTop();
        float bottom = fearGreedBottom();
        if (getHeight() <= 0 || bottom <= top) {
            comnInfo.clearMacdBand();
            macdBandKey = "";
            macdBandInfo = null;
            return;
        }
        String key = macdType + ":" + getHeight() + ":" + Math.round(top) + ":" + Math.round(bottom);
        if (key.equals(macdBandKey) && macdBandInfo == comnInfo) {
            return;
        }
        macdBandKey = key;
        macdBandInfo = comnInfo;
        comnInfo.setMacdBand(getHeight(), Math.round(macdBandTop()), Math.round(bottom));
        calcPosition();
    }

    private void drawContent(Canvas canvas) {
        applyMacdLayout();
        if (activity.isFearGreedSymbol()) {
            Paint background = new Paint();
            background.setColor(Const.FEAR_GREED_BACKGROUND);
            canvas.drawRect(0, 0, getWidth(), getHeight(), background);
        }
        if (fearGreedPanel) {
            drawFearGreedPanel(canvas);
        } else if (zScorePanel) {
            drawZScorePanel(canvas);
        } else if (isMacdTrendMode()) {
            drawMacdTrendPanels(canvas);
        } else if (isTrendMode()) {
            drawTrendScalpPanel(canvas, trendBandTop(), trendBandBottom());
        } else if (Const.Macd.Both.toString().equals(macdType)) {
            drawKdj(canvas);
            drawKdjLines(canvas);
            Paint divider = new Paint();
            divider.setColor(Color.DKGRAY);
            divider.setStrokeWidth(2);
            float splitY = macdSplitY();
            canvas.drawLine(0, splitY, getWidth(), splitY, divider);
            drawSingleMacd(canvas);
        } else if (Const.Macd.KDJ.toString().equals(macdType)) {
            drawKdj(canvas);
            drawKdjLines(canvas);
        } else if (Const.Macd.Double.toString().equals(macdType)) {// ダブル線
            canvas.save();
            canvas.clipRect(0, macdBandTop(), getWidth(), macdPanelHeight());
            this.drawMacdOsci(canvas);
            this.drawMacdLine(canvas, Color.parseColor("#FFFF00"));
            this.drawSignalLine(canvas, Color.parseColor("#00FFFF"));
            canvas.restore();
        } else {// シングル線
            drawSingleMacd(canvas);
        }
        this.drawText(canvas);
        drawSignals(canvas);
        if (!isIndicatorPanel() && isKdjMode()) {
            drawKdjValues(canvas);
        }
        this.drawTouchedLine(canvas);
        drawIntradayControls(canvas);
    }

    private float fearGreedTop() {
        float density = getResources().getDisplayMetrics().density;
        float markerSize = getIndicatorMarkerSize();
        float signalBottom = getSignalControlsTop(34 * density, markerSize)
                + 17 * density + markerSize / 2;
        float titleBottom = getTitleBaseline() + getTitleBounds().bottom;
        Rect priceBounds = getPriceTextBounds();
        if (priceBounds != null) {
            titleBottom = Math.max(titleBottom, getTitleBaseline() + getTitleBounds().top
                    - priceBounds.top + priceBounds.bottom);
        }
        RectF gaugeBounds = getFearGreedGaugeBounds();
        if (gaugeBounds != null) {
            signalBottom = Math.max(signalBottom, gaugeBounds.bottom);
        }
        return Math.max(signalBottom, titleBottom) + 4 * density;
    }

    private float fearGreedBottom() {
        return getTimeframeControlsTop() - 4 * getResources().getDisplayMetrics().density;
    }

    private static float fearGreedY(float value, float top, float bottom, boolean inverted) {
        return IndicatorAxis.yForValue(value, 0, 100, top, bottom, inverted);
    }

    private void drawFearGreedPanel(Canvas canvas) {
        canvas.save();
        canvas.clipRect(0, 0, getWidth(), getHeight());
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.BLACK);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        float top = fearGreedTop();
        float bottom = fearGreedBottom();
        if (bottom <= top) {
            canvas.restore();
            return;
        }
        canvas.clipRect(0, top, getWidth(), bottom);
        boolean inverted = activity.isPriceAxisInverted();
        float y80 = fearGreedY(80, top, bottom, inverted);
        float y100 = fearGreedY(100, top, bottom, inverted);
        float y20 = fearGreedY(20, top, bottom, inverted);
        float y0 = fearGreedY(0, top, bottom, inverted);
        paint.setColor(Const.BAND_GREEN_COLOR);
        canvas.drawRect(0, Math.min(y80, y100), getWidth(), Math.max(y80, y100), paint);
        paint.setColor(Const.BAND_RED_COLOR);
        canvas.drawRect(0, Math.min(y20, y0), getWidth(), Math.max(y20, y0), paint);
        paint.setColor(GUIDE_COLOR);
        paint.setStrokeWidth(2);
        paint.setTextSize(Const.FONT_SIZE);
        paint.setTextAlign(Paint.Align.RIGHT);
        for (int level = 0; level <= 100; level += 20) {
            float y = fearGreedY(level, top, bottom, inverted);
            paint.setPathEffect(level == 0 || level == 100 ? null
                    : new DashPathEffect(new float[] {10, 8}, 0));
            canvas.drawLine(0, y, getWidth(), y, paint);
            paint.setPathEffect(null);
            drawGuideLabel(canvas, paint, level, y, top, bottom);
        }
        paint.setStrokeWidth(3 * getResources().getDisplayMetrics().density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        float previous = Float.NaN;
        float previousX = 0;
        float previousY = 0;
        boolean hasValue = false;
        for (int i = 0; i < visibleFearGreedValues.length; i++) {
            StickInfo stick = stickList.get(i);
            float value = visibleFearGreedValues[i];
            if (Float.isNaN(value)) {
                previous = Float.NaN;
                continue;
            }
            hasValue = true;
            float x = stick.getLineRect().centerX();
            float y = fearGreedY(value, top, bottom, inverted);
            if (!Float.isNaN(previous)) {
                FearGreedLine.draw(canvas, paint, previousX, previousY, previous, x, y, value);
            } else {
                paint.setColor(FearGreedLine.color(value));
                canvas.drawPoint(x, y, paint);
            }
            previous = value;
            previousX = x;
            previousY = y;
        }
        if (!hasValue) {
            paint.setColor(Color.LTGRAY);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("该时段暂无恐慌指数数据", getWidth() / 2f,
                    (top + bottom) / 2, paint);
        }
        canvas.restore();
    }

    private boolean isBothMode() {
        return Const.Macd.Both.toString().equals(macdType);
    }

    /* 负号和数字之间加一个空格 */
    private static String formatZScore(float value) {
        return String.format(Locale.US, "%.2f", value).replace("-", "- ");
    }

    private static float zScoreY(float value, float top, float bottom, boolean inverted) {
        return IndicatorAxis.yForValue(value, Z_AXIS_MIN, Z_AXIS_MAX, top, bottom, inverted);
    }

    /* BTC的MVRV Z-Score：橙线，底部绿带（低估）、顶部红带（过热） */
    private void drawZScorePanel(Canvas canvas) {
        canvas.save();
        canvas.clipRect(0, 0, getWidth(), getHeight());
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.BLACK);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        float top = fearGreedTop();
        float bottom = fearGreedBottom();
        if (bottom <= top) {
            canvas.restore();
            return;
        }
        canvas.clipRect(0, top, getWidth(), bottom);
        boolean inverted = activity.isPriceAxisInverted();
        // 上方（Z-Score 7~9，过热）粉红，下方（-0.5~0.1，低估）绿色；颜色与恐慌指数画面一致
        paint.setColor(Const.BAND_RED_COLOR);
        canvas.drawRect(0, Math.min(zScoreY(9, top, bottom, inverted), zScoreY(7, top, bottom, inverted)),
                getWidth(), Math.max(zScoreY(9, top, bottom, inverted),
                        zScoreY(7, top, bottom, inverted)), paint);
        paint.setColor(Const.BAND_GREEN_COLOR);
        canvas.drawRect(0, Math.min(zScoreY(0.1f, top, bottom, inverted),
                        zScoreY(-0.5f, top, bottom, inverted)),
                getWidth(), Math.max(zScoreY(0.1f, top, bottom, inverted),
                        zScoreY(-0.5f, top, bottom, inverted)), paint);
        paint.setColor(GUIDE_COLOR);
        paint.setStrokeWidth(2);
        paint.setTextSize(Const.FONT_SIZE);
        paint.setTextAlign(Paint.Align.RIGHT);
        for (int level = 0; level <= 10; level += 2) {
            float y = zScoreY(level, top, bottom, inverted);
            paint.setPathEffect(level == 0 ? null : new DashPathEffect(new float[] {10, 8}, 0));
            canvas.drawLine(0, y, getWidth(), y, paint);
            paint.setPathEffect(null);
            drawGuideLabel(canvas, paint, level, y, top, bottom);
        }
        paint.setColor(Z_SCORE_COLOR);
        paint.setStrokeWidth(2 * getResources().getDisplayMetrics().density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        float previousX = 0;
        float previousY = 0;
        boolean previousValid = false;
        float latest = Float.NaN;
        for (int i = 0; i < visibleZScoreValues.length; i++) {
            float value = visibleZScoreValues[i];
            if (Float.isNaN(value)) {
                previousValid = false;
                continue;
            }
            if (Float.isNaN(latest)) {
                latest = value;
            }
            float x = stickList.get(i).getLineRect().centerX();
            float y = zScoreY(value, top, bottom, inverted);
            if (previousValid) {
                canvas.drawLine(previousX, previousY, x, y, paint);
            } else {
                canvas.drawPoint(x, y, paint);
            }
            previousX = x;
            previousY = y;
            previousValid = true;
        }
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(true);
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        float density = getResources().getDisplayMetrics().density;
        if (Float.isNaN(latest)) {
            paint.setColor(Color.LTGRAY);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(zScoreRecords.isEmpty() ? "Z-Score 数据加载中…" : "该时段暂无Z-Score数据",
                    getWidth() / 2f, (top + bottom) / 2, paint);
        } else {
            // 左边与标题的左边缘对齐（x=0），紧贴面板上沿
            canvas.drawText("MVRV Z-Score  " + formatZScore(latest),
                    0, top - paint.ascent() + 2 * density, paint);
        }
        canvas.restore();
    }

    private static float trendScalpY(float value, float top, float bottom, boolean inverted) {
        return IndicatorAxis.yForValue(value, -TREND_SCALP_LIMIT, TREND_SCALP_LIMIT,
                top, bottom, inverted);
    }

    /* Trend Scalp：蓝色（正）/橙色（负）填充区域与平滑曲线 */
    /* Trend Scalp在上半区，MACD在下半区 */
    private void drawMacdTrendPanels(Canvas canvas) {
        drawTrendScalpPanel(canvas, trendBandTop(), trendBandBottom());
        drawSingleMacd(canvas);
    }

    private void drawSingleMacd(Canvas canvas) {
        canvas.save();
        canvas.clipRect(0, macdBandTop(), getWidth(), macdPanelHeight());
        drawMacd(canvas, Color.parseColor("#FF9900"));
        drawMacdLines(canvas);
        drawSignalLine(canvas, Color.parseColor("#00FFFF"));
        drawMacdDivergences(canvas);
        canvas.restore();
    }

    private void drawTrendScalpPanel(Canvas canvas, float top, float bottom) {
        if (bottom <= top) {
            return;
        }
        canvas.save();
        canvas.clipRect(0, top, getWidth(), bottom);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.BLACK);
        canvas.drawRect(0, top, getWidth(), bottom, paint);
        boolean inverted = activity.isPriceAxisInverted();
        float density = getResources().getDisplayMetrics().density;
        float zeroY = trendScalpY(0, top, bottom, inverted);
        int count = Math.min(maxStickCount, stickList.size());
        float[] xs = new float[count];
        float[] ys = new float[count];
        float[] values = new float[count];
        int valid = 0;
        for (int i = 0; i < count; i++) {
            int index = indicatorOffset + i;
            if (index >= trendScalpSeries.length || Float.isNaN(trendScalpSeries[index])) {
                continue;
            }
            values[valid] = trendScalpSeries[index];
            xs[valid] = stickList.get(i).getLineRect().centerX();
            ys[valid] = trendScalpY(values[valid], top, bottom, inverted);
            valid++;
        }
        TrendScalpSegments segments = valid > 1
                ? splitTrendScalpAtZero(xs, ys, values, valid) : null;
        if (segments != null) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TREND_SCALP_UP_FILL);
            drawTrendScalpFills(canvas, paint, segments, zeroY, true);
            paint.setColor(TREND_SCALP_DOWN_FILL);
            drawTrendScalpFills(canvas, paint, segments, zeroY, false);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(TREND_GUIDE_WIDTH);
        paint.setColor(GUIDE_COLOR);
        for (float level : new float[] {0, TREND_SCALP_LIMIT, -TREND_SCALP_LIMIT}) {
            float y = trendGuideY(trendScalpY(level, top, bottom, inverted), top, bottom);
            canvas.drawLine(0, y, getWidth(), y, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(GUIDE_COLOR);
        paint.setStrokeWidth(2);
        paint.setTextSize(Const.FONT_SIZE);
        paint.setTextAlign(Paint.Align.RIGHT);
        for (int level : new int[] {(int) TREND_SCALP_LIMIT, 0, -(int) TREND_SCALP_LIMIT}) {
            float y = trendScalpY(level, top, bottom, inverted);
            drawGuideLabel(canvas, paint, level, y, top, bottom);
        }
        if (segments != null) {
            drawTrendScalpLine(canvas, paint, segments);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TREND_SCALP_LINE_COLOR);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(true);
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        if (valid > 0) {
            canvas.drawText(String.format(Locale.US, "Trend Scalp: %.2f", values[valid - 1]),
                    0, top - paint.ascent() + 2 * density, paint);
        }
        canvas.restore();
    }

    static float trendGuideY(float y, float top, float bottom) {
        float halfStroke = TREND_GUIDE_WIDTH / 2f;
        return Math.max(top + halfStroke, Math.min(bottom - halfStroke, y));
    }

    /* 在正负号切换处插入零轴交点，使每段只有一种颜色 */
    private static TrendScalpSegments splitTrendScalpAtZero(float[] xs, float[] ys,
                                                            float[] values, int count) {
        int capacity = count * 3;
        float[] ox = new float[capacity];
        float[] oy = new float[capacity];
        boolean[] op = new boolean[capacity];
        int m = 0;
        ox[m] = xs[0];
        oy[m] = ys[0];
        op[m] = values[0] >= 0;
        m++;
        for (int i = 1; i < count; i++) {
            float prev = values[i - 1];
            float cur = values[i];
            boolean prevPos = prev >= 0;
            boolean curPos = cur >= 0;
            if (prevPos != curPos) {
                float t = prev / (prev - cur);
                float ix = xs[i - 1] + t * (xs[i] - xs[i - 1]);
                float iy = ys[i - 1] + t * (ys[i] - ys[i - 1]);
                ox[m] = ix;
                oy[m] = iy;
                op[m] = prevPos;
                m++;
                ox[m] = ix;
                oy[m] = iy;
                op[m] = curPos;
                m++;
            }
            ox[m] = xs[i];
            oy[m] = ys[i];
            op[m] = curPos;
            m++;
        }
        return new TrendScalpSegments(Arrays.copyOf(ox, m), Arrays.copyOf(oy, m),
                Arrays.copyOf(op, m));
    }

    /* 绘制同一符号的连续区间填充，区间之间不重叠 */
    private static void drawTrendScalpFills(Canvas canvas, Paint paint,
                                            TrendScalpSegments seg, float zeroY,
                                            boolean positive) {
        int n = seg.xs.length;
        int start = 0;
        while (start < n) {
            int end = start;
            while (end + 1 < n && seg.pos[end + 1] == seg.pos[start]) {
                end++;
            }
            if (seg.pos[start] == positive && end > start) {
                Path fill = new Path();
                fill.moveTo(seg.xs[start], zeroY);
                for (int k = start; k <= end; k++) {
                    fill.lineTo(seg.xs[k], seg.ys[k]);
                }
                fill.lineTo(seg.xs[end], zeroY);
                fill.close();
                canvas.drawPath(fill, paint);
            }
            start = end + 1;
        }
    }

    /* 每个同符号区间内做 Catmull-Rom 平滑曲线，正区蓝色、负区橙色 */
    private static void drawTrendScalpLine(Canvas canvas, Paint paint,
                                           TrendScalpSegments seg) {
        int n = seg.xs.length;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4f);
        int start = 0;
        while (start < n) {
            int end = start;
            while (end + 1 < n && seg.pos[end + 1] == seg.pos[start]) {
                end++;
            }
            if (end > start) {
                paint.setColor(seg.pos[start] ? TREND_SCALP_LINE_COLOR : TREND_SCALP_DOWN_LINE_COLOR);
                Path curve = new Path();
                curve.moveTo(seg.xs[start], seg.ys[start]);
                for (int k = start; k < end; k++) {
                    int p0 = Math.max(k - 1, start);
                    int p3 = Math.min(k + 2, end);
                    float c1x = seg.xs[k] + (seg.xs[k + 1] - seg.xs[p0]) / 6f;
                    float c1y = seg.ys[k] + (seg.ys[k + 1] - seg.ys[p0]) / 6f;
                    float c2x = seg.xs[k + 1] - (seg.xs[p3] - seg.xs[k]) / 6f;
                    float c2y = seg.ys[k + 1] - (seg.ys[p3] - seg.ys[k]) / 6f;
                    curve.cubicTo(c1x, c1y, c2x, c2y, seg.xs[k + 1], seg.ys[k + 1]);
                }
                canvas.drawPath(curve, paint);
            }
            start = end + 1;
        }
    }

    private static final class TrendScalpSegments {
        final float[] xs;
        final float[] ys;
        final boolean[] pos;

        TrendScalpSegments(float[] xs, float[] ys, boolean[] pos) {
            this.xs = xs;
            this.ys = ys;
            this.pos = pos;
        }
    }

    private boolean isKdjMode() {
        return Const.Macd.KDJ.toString().equals(macdType) || isBothMode();
    }

    private void calculateSignals() {
        if (sizeOfStick >= EMA_SLOW + 1 && !Float.isNaN(kdjJ[0])
                && !Float.isNaN(kdjJ[1])) {
            float currentMacd = macdList.get(0).getMacd();
            float previousMacd = macdList.get(1).getMacd();
            float currentJ = kdjJ[0];
            float previousJ = kdjJ[1];
            firstIndicatorSignal = SignalLight.fromIndicatorDirections(
                    currentJ, previousJ, currentMacd, previousMacd,
                    activity.isPriceAxisInverted());
        } else {
            firstIndicatorSignal = SignalLight.RED;
        }

        if (sizeOfStick >= EMA_SLOW + SIGNAL - 1
                && !Float.isNaN(kdjK[0]) && !Float.isNaN(kdjD[0])) {
            secondIndicatorSignal = SignalLight.fromIndicatorCrosses(
                    kdjK[0], kdjD[0], macdList.get(0).getMacd(),
                    macdList.get(0).getSignal(), activity.isPriceAxisInverted());
        } else {
            secondIndicatorSignal = SignalLight.RED;
        }
    }

    private void drawSignals(Canvas canvas) {
        float density = getResources().getDisplayMetrics().density;
        float buttonWidth = 58 * density;
        float buttonHeight = 34 * density;
        float markerSize = getIndicatorMarkerSize();
        float markerGap = 12 * density;
        float secondSignalCenter = getSignalRightCenter(density, markerSize, markerGap);
        float firstSignalCenter = secondSignalCenter - markerSize - markerGap;
        float top = getSignalControlsTop(buttonHeight, markerSize);
        drawSignalMarker(canvas, firstSignalCenter - buttonWidth / 2, top,
                buttonWidth, buttonHeight, markerSize, firstIndicatorSignal);
        drawSignalMarker(canvas, secondSignalCenter - buttonWidth / 2, top,
                buttonWidth, buttonHeight,
                markerSize, secondIndicatorSignal);
        drawFearGreedGauge(canvas);
    }

    /* 仪表在两个指标标记的左侧；其他品种用空仪表打开指标菜单 */
    private int getFearGreedGaugeValue() {
        boolean fngSymbol = Const.Symbol.fng.toString().equals(symbol);
        if (fngSymbol) {
            return stickList == null || stickList.isEmpty() ? -1
                    : Math.max(0, Math.min(100, Math.round(stickList.get(0).getClose())));
        }
        return activity.isCryptoSymbol() || Const.isBmnrClassSymbol(symbol)
                ? com.finance.model.net.FearGreedIndex.getValue() : -1;
    }

    RectF getFearGreedGaugeBounds() {
        float density = getResources().getDisplayMetrics().density;
        float markerSize = getIndicatorMarkerSize();
        float markerGap = 12 * density;
        float firstSignalCenter = getSignalRightCenter(density, markerSize, markerGap)
                - markerSize - markerGap;
        float right = firstSignalCenter - markerSize / 2 - markerGap;
        float centerY = getSignalControlsTop(34 * density, markerSize) + 17 * density;
        RectF switchBounds = getCryptoSwitchBounds();
        float titleRight = switchBounds != null
                ? switchBounds.right : 8 * density + getTitleBounds().width();
        float width = Math.min(markerSize * 2.2f, right - titleRight - 8 * density);
        if (width < markerSize) {
            if (activity.isFearGreedSymbol()) {
                float top = Math.max(getTitleBaseline() + getTitleBounds().bottom,
                        centerY + markerSize / 2) + 8 * density;
                width = Math.min(markerSize * 2.2f,
                        Math.min(getWidth() - 16 * density,
                                2 * (getTimeframeControlsTop() - top - 4 * density)));
                if (width > 0) {
                    float left = (getWidth() - width) / 2;
                    return new RectF(left, top, left + width, top + width / 2);
                }
            }
            if (right <= 0) {
                return null;
            }
            width = Math.min(markerSize, right);
            return new RectF(Math.max(0, right - width), centerY - width / 4,
                    right, centerY + width / 4);
        }
        return new RectF(right - width, centerY - width / 4, right, centerY + width / 4);
    }

    private void drawFearGreedGauge(Canvas canvas) {
        RectF bounds = getFearGreedGaugeBounds();
        if (bounds == null) {
            return;
        }
        drawGaugeShape(canvas, bounds.centerX(), bounds.bottom, bounds.width(),
                getFearGreedGaugeValue());
    }

    public boolean handleFearGreedGaugeTap(MotionEvent event) {
        if (!isFearGreedGaugeHit(event)) {
            return false;
        }
        showIndicatorMenu();
        return true;
    }

    public boolean isIndicatorMenuShowing() {
        return indicatorPopupWindow != null && indicatorPopupWindow.isShowing();
    }

    public void dismissIndicatorMenu() {
        if (indicatorPopupWindow != null) {
            indicatorPopupWindow.dismiss();
        }
    }

    /* 单击恐慌指数仪表：弹出下拉菜单切换MACD区域显示的指标 */
    private void showIndicatorMenu() {
        if (isIndicatorMenuShowing()) {
            dismissIndicatorMenu();
            return;
        }
        RectF bounds = getFearGreedGaugeBounds();
        if (bounds == null) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        boolean zScoreAvailable = Const.Symbol.btc.toString().equals(symbol);
        List<Integer> items = new ArrayList<>();
        items.add(INDICATOR_MACD);
        items.add(INDICATOR_TREND_SCALP);
        if (activity.isCryptoSymbol() || Const.isBmnrClassSymbol(symbol)) {
            items.add(INDICATOR_FEAR_GREED);
        }
        if (zScoreAvailable) {
            items.add(INDICATOR_Z_SCORE);
        }
        // 与标题下拉菜单一致：透明背景、同字号粗体、同行距，通过 canvas 绘制
        final int itemSpacing = 50;
        final int itemCount = items.size();
        final String[] labels = new String[itemCount];
        final int[] labelTops = new int[itemCount];
        final boolean[] itemActive = new boolean[itemCount];
        final int[] itemIds = new int[itemCount];
        Paint optionPaint = createMenuTextPaint();
        // 与标题菜单一致：行距 = 大写字母高度 + itemSpacing，所有项目使用同一行高
        Rect capBounds = new Rect();
        optionPaint.getTextBounds("H", 0, 1, capBounds);
        final int rowHeight = capBounds.height();
        final int capTop = capBounds.top;
        int width = 0;
        int popupHeight = 0;
        for (int i = 0; i < itemCount; i++) {
            int item = items.get(i);
            itemIds[i] = item;
            itemActive[i] = item == activeIndicatorItem(macdType, fearGreedPanel, zScorePanel);
            labels[i] = getIndicatorItemLabel(item);
            width = Math.max(width, (int) Math.ceil(optionPaint.measureText(labels[i])));
            labelTops[i] = popupHeight;
            popupHeight += rowHeight + itemSpacing;
        }
        popupHeight -= itemSpacing;
        // 最后一行可能有下伸字母（如 p），弹窗高度需要包含字体下伸量
        popupHeight += (int) Math.ceil(optionPaint.descent());
        width += (int) (8 * density);
        final Paint menuPaint = createMenuTextPaint();
        menuPaint.setColor(getTextColor());
        View options = new View(getContext()) {
            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                for (int i = 0; i < labels.length; i++) {
                    menuPaint.setColor(itemActive[i] ? MENU_SELECTED_COLOR : getTextColor());
                    canvas.drawText(labels[i], 0, labelTops[i] - capTop, menuPaint);
                }
            }

            @Override
            public boolean onTouchEvent(MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_UP) {
                    for (int i = 0; i < labels.length; i++) {
                        float top = i == 0 ? Float.NEGATIVE_INFINITY
                                : labelTops[i] - itemSpacing / 2f;
                        float bottom = i == labels.length - 1 ? Float.POSITIVE_INFINITY
                                : labelTops[i] + rowHeight + itemSpacing / 2f;
                        if (event.getY() >= top && event.getY() <= bottom) {
                            indicatorPopupWindow.dismiss();
                            selectIndicatorItem(itemIds[i]);
                            return true;
                        }
                    }
                }
                return true;
            }
        };
        indicatorPopupWindow = new PopupWindow(options, width, popupHeight, false);
        indicatorPopupWindow.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        indicatorPopupWindow.setOutsideTouchable(false);
        indicatorPopupWindow.setElevation(0);
        int[] location = new int[2];
        getLocationOnScreen(location);
        indicatorPopupWindow.showAtLocation(this, Gravity.TOP | Gravity.LEFT,
                location[0] + (int) bounds.left,
                location[1] + (int) bounds.bottom + itemSpacing);
    }

    static int activeIndicatorItem(String macdType, boolean fearGreedPanel, boolean zScorePanel) {
        if (fearGreedPanel) {
            return INDICATOR_FEAR_GREED;
        }
        if (zScorePanel) {
            return INDICATOR_Z_SCORE;
        }
        if (Const.Macd.MacdTrend.toString().equals(macdType)
                || Const.Macd.Trend.toString().equals(macdType)) {
            return INDICATOR_TREND_SCALP;
        }
        return INDICATOR_MACD;
    }

    private String getIndicatorItemLabel(int item) {
        switch (item) {
            case INDICATOR_FEAR_GREED:
                return getResources().getString(R.string.indicator_menu_fear_greed);
            case INDICATOR_Z_SCORE:
                return getResources().getString(R.string.indicator_menu_z_score);
            case INDICATOR_TREND_SCALP:
                return getResources().getString(R.string.indicator_menu_macd_trend);
            default:
                return getResources().getString(R.string.indicator_menu_macd);
        }
    }

    private void selectIndicatorItem(int item) {
        macdExpandedFromTrend = false;
        if (item == INDICATOR_MACD) {
            // 返回MACD区域时显示MACD+KDJ结合画面
            setFearGreedPanel(false);
            setZScorePanel(false);
            activity.macd = Const.Macd.Both.toString();
            activity.showUI();
            return;
        }
        if (item == INDICATOR_TREND_SCALP) {
            // Trend Scalp在上、MACD在下的组合画面
            setFearGreedPanel(false);
            setZScorePanel(false);
            activity.macd = Const.Macd.MacdTrend.toString();
            activity.showUI();
            return;
        }
        // 当前周期支持（日、3日、周、月、年）时保持不变，不支持的周期才切换到日线
        if (!FearGreedAlignment.supports(timeFrame)) {
            activity.selectCryptoTimeframe("d");
        }
        if (!FearGreedAlignment.supports(timeFrame)) {
            return;
        }
        if (item == INDICATOR_FEAR_GREED) {
            setFearGreedPanel(true);
        } else {
            setZScorePanel(true);
            activity.requestZScoreData();
        }
    }

    public boolean isFearGreedGaugeHit(MotionEvent event) {
        RectF bounds = getFearGreedGaugeBounds();
        if (bounds == null) {
            return false;
        }
        int[] location = new int[2];
        getLocationOnScreen(location);
        return bounds.contains(event.getRawX() - location[0], event.getRawY() - location[1]);
    }

    private void drawGaugeShape(Canvas canvas, float centerX, float bottom, float width, int value) {
        float stroke = width * 0.12f;
        float radius = (width - stroke) / 2;
        RectF oval = new RectF(centerX - radius, bottom - radius,
                centerX + radius, bottom + radius);
        float arcCenterY = bottom;
        Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(stroke);
        arc.setShader(new android.graphics.SweepGradient(centerX, arcCenterY,
                new int[] {Color.rgb(46, 229, 157), Color.rgb(255, 77, 106),
                        Color.rgb(255, 152, 67), Color.rgb(253, 216, 53),
                        Color.rgb(46, 200, 140), Color.rgb(46, 229, 157)},
                new float[] {0f, 0.5f, 0.625f, 0.75f, 0.875f, 1f}));
        canvas.drawArc(oval, 180, 180, false, arc);

        if (value >= 0) {
            double angle = Math.toRadians(180 + value * 1.8);
            float pointerRadius = radius - stroke * 1.2f;
            float tipRadius = pointerRadius + stroke * 0.7f;
            float baseHalf = stroke * 0.45f;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            float bx = centerX + cos * pointerRadius;
            float by = arcCenterY + sin * pointerRadius;
            Path pointer = new Path();
            pointer.moveTo(centerX + cos * tipRadius, arcCenterY + sin * tipRadius);
            pointer.lineTo(bx - sin * baseHalf, by + cos * baseHalf);
            pointer.lineTo(bx + sin * baseHalf, by - cos * baseHalf);
            pointer.close();
            Paint pointerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            pointerPaint.setColor(Color.rgb(140, 150, 170));
            canvas.drawPath(pointer, pointerPaint);
        }

        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(Color.rgb(240, 242, 246));
        text.setTextAlign(Paint.Align.CENTER);
        text.setFakeBoldText(true);
        text.setTextSize(width * 0.34f);
        canvas.drawText(value >= 0 ? String.valueOf(value) : "--", centerX, bottom, text);
    }

    private float getSignalControlsTop(float buttonHeight, float markerSize) {
        float titleTop = getTitleBaseline() + getTitleBounds().top;
        return titleTop - (buttonHeight - markerSize) / 2;
    }

    private float getIndicatorMarkerSize() {
        Rect priceBounds = getPriceTextBounds(Const.FONT_SIZE_ARROW);
        return priceBounds == null ? getTitleBounds().height() : priceBounds.height() + 20;
    }

    /* 价格文字高度与左侧指标标记一致 */
    private float getPriceTextSize() {
        Rect baseBounds = getPriceTextBounds(Const.FONT_SIZE_ARROW);
        if (baseBounds == null || baseBounds.height() == 0) {
            return Const.FONT_SIZE_ARROW;
        }
        return Const.FONT_SIZE_ARROW * getIndicatorMarkerSize() / baseBounds.height();
    }

    private Rect getPriceTextBounds() {
        return getPriceTextBounds(getPriceTextSize());
    }

    /* 标题字号与右侧价格一致；没有价格时用默认大字号 */
    float getTitleTextSize() {
        return (getCurrentPriceText() == null ? Const.FONT_SIZE_ARROW : getPriceTextSize())
                - 1.6f * getResources().getDisplayMetrics().density;
    }

    private float getBtcTitleTextSize() {
        return getTitleTextSize();
    }

    /* 标题列表与仪表菜单共用的文字画笔，保证字号、字重一致 */
    private Paint createMenuTextPaint() {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(getTitleTextSize());
        paint.setFakeBoldText(true);
        return paint;
    }

    /* 标题变大后基线随之下移，避免顶部被裁掉 */
    private float getTitleBaseline() {
        return Math.max(CHART_TITLE_BASELINE, 10 - getTitleBounds().top);
    }

    private Rect getTitleBounds() {
        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setTextSize(getTitleTextSize());
        titlePaint.setFakeBoldText(true);
        Rect titleBounds = new Rect();
        String title = getSymbolTitle();
        titlePaint.getTextBounds(title, 0, title.length(), titleBounds);
        return titleBounds;
    }

    private Rect getPriceTextBounds(float textSize) {
        return getPriceTextBounds(getCurrentPriceText(), textSize);
    }

    static Rect getPriceTextBounds(String price, float textSize) {
        if (price == null) {
            return null;
        }
        String measuredPrice = "--".equals(price) ? "0" : price;
        Paint pricePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pricePaint.setTextSize(textSize);
        pricePaint.setFakeBoldText(true);
        Rect priceBounds = new Rect();
        pricePaint.getTextBounds(measuredPrice, 0, measuredPrice.length(), priceBounds);
        return priceBounds;
    }

    private float getSignalRightCenter(float density, float markerSize, float markerGap) {
        String price = getCurrentPriceText();
        if (price == null) {
            return getWidth() - 8 * density - 29 * density;
        }
        Paint pricePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pricePaint.setTextSize(getPriceTextSize());
        pricePaint.setFakeBoldText(true);
        float priceWidth = pricePaint.measureText(price);
        float priceLeft = getWidth() - 8 * density - priceWidth;
        return priceLeft - markerGap - markerSize / 2;
    }

    private float getIntradayControlsRight(float density) {
        float buttonWidth = 58 * density;
        float markerSize = 26 * density;
        return getWidth() - 8 * density - buttonWidth / 2 + markerSize / 2
                + 5 * density;
    }

    public float getTimeframeControlsLeft() {
        float density = getResources().getDisplayMetrics().density;
        float gap = 6 * density;
        return getIntradayControlsRight(density)
                - VISIBLE_CRYPTO_TIMEFRAMES * getCryptoTimeframeButtonWidth(density, gap)
                - (VISIBLE_CRYPTO_TIMEFRAMES - 1) * gap;
    }

    private void drawSignalMarker(Canvas canvas, float left, float top,
                                  float buttonWidth, float buttonHeight, float shapeSize,
                                  SignalLight signal) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float centerX = left + buttonWidth / 2;
        float centerY = top + buttonHeight / 2;
        switch (signal) {
            case GREEN:
                paint.setColor(StickInfo.RISING_COLOR);
                canvas.drawCircle(centerX, centerY, shapeSize / 2, paint);
                break;
            case YELLOW:
                paint.setColor(Color.rgb(255, 235, 59));
                canvas.drawRect(centerX - shapeSize / 2, centerY - shapeSize / 2,
                        centerX + shapeSize / 2, centerY + shapeSize / 2, paint);
                break;
            case RED:
                paint.setColor(Color.rgb(255, 82, 82));
                Path triangle = new Path();
                triangle.moveTo(centerX, centerY + shapeSize / 2);
                triangle.lineTo(centerX + shapeSize / 2, centerY - shapeSize / 2);
                triangle.lineTo(centerX - shapeSize / 2, centerY - shapeSize / 2);
                triangle.close();
                canvas.drawPath(triangle, paint);
                break;
        }
    }

    void drawKdj(Canvas canvas) {
        if (sizeOfStick < KdjCalculator.PERIOD || maxStickCount == 0) {
            return;
        }
        float top = kdjTop();
        float bottom = kdjBottom();
        if (bottom <= top) {
            return;
        }
        canvas.save();
        canvas.clipRect(0, top, getWidth(), bottom);
        Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        guidePaint.setColor(GUIDE_COLOR);
        guidePaint.setStrokeWidth(2);
        guidePaint.setTextSize(Const.FONT_SIZE);
        guidePaint.setTextAlign(Paint.Align.RIGHT);
        for (int level : new int[] {20, 80}) {
            float y = getKdjY(level, top, bottom);
            guidePaint.setPathEffect(new DashPathEffect(new float[] {10, 8}, 0));
            canvas.drawLine(0, y, getWidth(), y, guidePaint);
            guidePaint.setPathEffect(null);
            drawGuideLabel(canvas, guidePaint, level, y, top, bottom);
        }
        drawKdjLine(canvas, kdjK, Color.rgb(255, 193, 7), top, bottom);
        drawKdjLine(canvas, kdjD, Color.rgb(3, 218, 198), top, bottom);
        drawKdjLine(canvas, kdjJ, KDJ_J_COLOR, top, bottom);
        canvas.restore();
    }

    private void drawGuideLabel(Canvas canvas, Paint paint, int level, float y,
                                float top, float bottom) {
        float previousSize = paint.getTextSize();
        boolean previousBold = paint.isFakeBoldText();
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setFakeBoldText(true);
        String text = String.valueOf(level);
        Rect bounds = new Rect();
        paint.getTextBounds(text, 0, text.length(), bounds);
        float gap = 4 * getResources().getDisplayMetrics().density;
        float baseline = guideLabelBaseline(y, top, bottom, bounds.top, bounds.bottom, gap);
        canvas.drawText(text, getValueTextRight(), baseline, paint);
        paint.setTextSize(previousSize);
        paint.setFakeBoldText(previousBold);
    }

    static float guideLabelBaseline(float y, float top, float bottom,
                                    float textTop, float textBottom, float gap) {
        float above = y - gap - textBottom;
        if (above + textTop >= top) {
            return above;
        }
        float below = y + gap - textTop;
        return Math.min(below, bottom - textBottom);
    }

    private void drawKdjLine(Canvas canvas, float[] values, int color,
                             float top, float bottom) {
        Path path = new Path();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        paint.setStrokeWidth(2f * getResources().getDisplayMetrics().density);
        paint.setStyle(Paint.Style.STROKE);
        boolean started = false;
        int pointCount = Math.min(maxStickCount, sizeOfStick);
        for (int i = 0; i < pointCount; i++) {
            if (Float.isNaN(values[i])) {
                continue;
            }
            float x = stickList.get(i).getLineRect().centerX();
            float y = getKdjY(values[i], top, bottom);
            if (started) {
                path.lineTo(x, y);
            } else {
                path.moveTo(x, y);
                started = true;
            }
        }
        if (started) {
            canvas.drawPath(path, paint);
        }
    }

    private float getKdjY(float value, float top, float bottom) {
        return KdjCalculator.axisY(value, top, bottom, activity.isPriceAxisInverted());
    }

    private Paint kdjValuesPaint() {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(true);
        return paint;
    }

    float kdjValuesBaseline(Paint paint) {
        float density = getResources().getDisplayMetrics().density;
        float panelBottom = isBothMode() ? macdSplitY() : fearGreedBottom();
        float baseline = panelBottom - paint.descent();
        if (!isBothMode() && showsTimeframeControls()) {
            String kValue = String.format(Locale.US, "K: %.1f", kdjK[0]);
            String dValue = String.format(Locale.US, "D: %.1f", kdjD[0]);
            String jValue = String.format(Locale.US, "J: %.1f", kdjJ[0]);
            float valuesRight = paint.measureText(kValue) + paint.measureText(dValue)
                    + paint.measureText(jValue) + 24;
            if (valuesRight + 4 * density > getTimeframeControlsLeft()) {
                baseline = getTimeframeControlsTop() - 4 * density - paint.descent();
            }
        }
        return baseline;
    }

    private void drawKdjValues(Canvas canvas) {
        if (sizeOfStick == 0 || Float.isNaN(kdjK[0])) {
            return;
        }
        Paint paint = kdjValuesPaint();
        String kValue = String.format(Locale.US, "K: %.1f", kdjK[0]);
        String dValue = String.format(Locale.US, "D: %.1f", kdjD[0]);
        String jValue = String.format(Locale.US, "J: %.1f", kdjJ[0]);
        float baseline = kdjValuesBaseline(paint);
        paint.setColor(Color.rgb(255, 193, 7));
        canvas.drawText(kValue, 0, baseline, paint);
        float nextX = paint.measureText(kValue) + 12;
        paint.setColor(Color.rgb(3, 218, 198));
        canvas.drawText(dValue, nextX, baseline, paint);
        nextX += paint.measureText(dValue) + 12;
        paint.setColor(KDJ_J_COLOR);
        canvas.drawText(jValue, nextX, baseline, paint);
    }

    private boolean showsTimeframeControls() {
        return true;
    }

    private float getTimeframeControlsTop() {
        float density = getResources().getDisplayMetrics().density;
        return getHeight() - 7 * density - 34 * density * 0.88f;
    }

    private String[] getTimeframes() {
        if (activity.isFearGreedSymbol()) {
            return FNG_TIMEFRAMES;
        }
        return activity.isCryptoSymbol() ? CRYPTO_TIMEFRAMES : STOCK_TIMEFRAMES;
    }

    /* 恐慌指数面板显示时，恐慌指数不支持的周期不可选 */
    public boolean isTimeframeEnabled(String timeframe) {
        if ("2M".equals(timeframe) && !Const.isTwoMonthSymbol(symbol)) {
            return false;
        }
        return !isIndicatorPanel() || FearGreedAlignment.supports(timeframe);
    }

    private void drawIntradayControls(Canvas canvas) {
        if (!showsTimeframeControls()) {
            return;
        }
        final String[] timeframes = getTimeframes();
        float density = getResources().getDisplayMetrics().density;
        float gap = 6 * density;
        float buttonWidth = getCryptoTimeframeButtonWidth(density, gap);
        float buttonHeight = 34 * density * 0.88f;
        float controlsLeft = getTimeframeControlsLeft();
        float bottom = getHeight() - 7 * density;
        float textSize = 16 * density * 0.88f;
        intervalButtonPaint.setTextSize(textSize);
        intervalButtonPaint.setTextAlign(Paint.Align.CENTER);
        ensureSelectedTimeframeVisible();
        int first = activity.isCryptoSymbol() ? firstVisibleCryptoTimeframe : 0;
        int lastVisible = first + VISIBLE_CRYPTO_TIMEFRAMES - 1;
        for (int k = first; k <= lastVisible; k++) {
            int i = k % timeframes.length;
            float left = controlsLeft;
            float right = left + buttonWidth;
            float top = getTimeframeControlsTop();
            String timeframe = timeframes[i];
            boolean enabled = isTimeframeEnabled(timeframe);
            boolean selected = enabled && isCryptoTimeframeSelected(timeframe);
            intervalButtonPaint.setStyle(Paint.Style.FILL);
            intervalButtonPaint.setColor(Color.TRANSPARENT);
            canvas.drawRoundRect(left, top, right, bottom, 10 * density,
                    10 * density, intervalButtonPaint);
            intervalButtonPaint.setStyle(Paint.Style.STROKE);
            intervalButtonPaint.setStrokeWidth((selected ? 2.5f : 1.2f) * density);
            intervalButtonPaint.setColor(!enabled ? Color.rgb(60, 66, 70)
                    : selected ? Color.rgb(66, 165, 245) : Color.rgb(96, 125, 139));
            canvas.drawRoundRect(left, top, right, bottom, 10 * density,
                    10 * density, intervalButtonPaint);
            intervalButtonPaint.setStyle(Paint.Style.FILL);
            intervalButtonPaint.setColor(enabled ? Color.WHITE : Color.rgb(90, 96, 100));
            Paint.FontMetrics fontMetrics = intervalButtonPaint.getFontMetrics();
            float textY = top + (buttonHeight - fontMetrics.ascent - fontMetrics.descent) / 2;
            canvas.drawText(getCryptoTimeframeLabel(timeframe), (left + right) / 2,
                    textY, intervalButtonPaint);
            controlsLeft = right + gap;
        }
    }

    public boolean handleIntradayControlTap(MotionEvent event) {
        int[] location = new int[2];
        getLocationOnScreen(location);
        float x = event.getRawX() - location[0];
        float y = event.getRawY() - location[1];
        if (!showsTimeframeControls()) {
            return false;
        }
        final String[] timeframes = getTimeframes();
        float density = getResources().getDisplayMetrics().density;
        float gap = 6 * density;
        float buttonWidth = getCryptoTimeframeButtonWidth(density, gap);
        float controlsLeft = getTimeframeControlsLeft();
        float bottom = getHeight() - 7 * density;
        float top = getTimeframeControlsTop();
        int first = activity.isCryptoSymbol() ? firstVisibleCryptoTimeframe : 0;
        int lastVisible = first + VISIBLE_CRYPTO_TIMEFRAMES - 1;
        for (int k = first; k <= lastVisible; k++) {
            int i = k % timeframes.length;
            float left = controlsLeft;
            float right = left + buttonWidth;
            if (x >= left && x <= right && y >= top && y <= bottom) {
                if (isTimeframeEnabled(timeframes[i])) {
                    activity.selectCryptoTimeframe(timeframes[i]);
                }
                return true;
            }
            controlsLeft = right + gap;
        }
        return false;
    }

    public boolean handleCryptoTimeframeScroll(MotionEvent startEvent, float distanceX) {
        if (!activity.isCryptoSymbol()) {
            return false;
        }
        int[] location = new int[2];
        getLocationOnScreen(location);
        float x = startEvent.getRawX() - location[0];
        float y = startEvent.getRawY() - location[1];
        float density = getResources().getDisplayMetrics().density;
        float gap = 6 * density;
        float buttonWidth = getCryptoTimeframeButtonWidth(density, gap);
        float bottom = getHeight() - 7 * density;
        float top = getTimeframeControlsTop();
        float right = getIntradayControlsRight(density);
        float left = getTimeframeControlsLeft();
        if (x < left || x > right || y < top || y > bottom) {
            return false;
        }

        cryptoTimeframeScrollDistance += distanceX;
        float scrollStep = buttonWidth + gap;
        int count = CRYPTO_TIMEFRAMES.length;
        while (cryptoTimeframeScrollDistance >= scrollStep) {
            firstVisibleCryptoTimeframe = (firstVisibleCryptoTimeframe + 1) % count;
            cryptoTimeframeScrollDistance -= scrollStep;
        }
        while (cryptoTimeframeScrollDistance <= -scrollStep) {
            firstVisibleCryptoTimeframe = (firstVisibleCryptoTimeframe + count - 1) % count;
            cryptoTimeframeScrollDistance += scrollStep;
        }
        invalidate();
        return true;
    }

    public boolean isCryptoTimeframeControlTouch(MotionEvent event) {
        if (!showsTimeframeControls()) {
            return false;
        }
        int[] location = new int[2];
        getLocationOnScreen(location);
        float x = event.getRawX() - location[0];
        float y = event.getRawY() - location[1];
        float density = getResources().getDisplayMetrics().density;
        float right = getIntradayControlsRight(density);
        float left = getTimeframeControlsLeft();
        float bottom = getHeight() - 7 * density;
        float top = getTimeframeControlsTop();
        return x >= left && x <= right && y >= top && y <= bottom;
    }

    /* 选中的周期不在显示范围内时（如上下滑动切换），自动滑动周期栏使其可见 */
    private void ensureSelectedTimeframeVisible() {
        if (!activity.isCryptoSymbol()) {
            return;
        }
        String lastSelected = lastSelectedCryptoTimeframe;
        int selectedIndex = -1;
        for (int i = 0; i < CRYPTO_TIMEFRAMES.length; i++) {
            if (isCryptoTimeframeSelected(CRYPTO_TIMEFRAMES[i])) {
                selectedIndex = i;
                break;
            }
        }
        if (selectedIndex < 0) {
            return;
        }
        lastSelectedCryptoTimeframe = CRYPTO_TIMEFRAMES[selectedIndex];
        // 只在选中的周期发生变化时调整，不干扰用户手动滑动周期栏
        if (CRYPTO_TIMEFRAMES[selectedIndex].equals(lastSelected)) {
            return;
        }
        int count = CRYPTO_TIMEFRAMES.length;
        int offset = ((selectedIndex - firstVisibleCryptoTimeframe) % count + count) % count;
        if (offset >= VISIBLE_CRYPTO_TIMEFRAMES) {
            // 取较近的方向滑动：向右滑到选中项成为最右，或向左滑到选中项成为最左
            if (offset - VISIBLE_CRYPTO_TIMEFRAMES + 1 <= count - offset) {
                firstVisibleCryptoTimeframe = (firstVisibleCryptoTimeframe
                        + offset - VISIBLE_CRYPTO_TIMEFRAMES + 1) % count;
            } else {
                firstVisibleCryptoTimeframe = selectedIndex;
            }
        }
    }

    private float getCryptoTimeframeButtonWidth(float density, float gap) {
        float right = getIntradayControlsRight(density);
        float editButtonRight = 20 + 58 * density;
        float minimumLeft = editButtonRight + gap;
        float maxWidth = (right - minimumLeft
                - (VISIBLE_CRYPTO_TIMEFRAMES - 1) * gap) / VISIBLE_CRYPTO_TIMEFRAMES;
        return Math.max(0, Math.min(58 * density * 0.88f, maxWidth));
    }

    private boolean isCryptoTimeframeSelected(String timeframe) {
        if ("5m".equals(timeframe) || "15m".equals(timeframe)
                || "1h".equals(timeframe) || "4h".equals(timeframe)) {
            return timeframe.equals(activity.getIntradayInterval());
        }
        return activity.getIntradayInterval() == null && timeframe.equals(timeFrame);
    }

    private String getCryptoTimeframeLabel(String timeframe) {
        switch (timeframe) {
            case "5m":
            case "15m":
            case "1h":
            case "4h":
                return timeframe;
            case "d":
                return "1D";
            case "3d":
                return "3D";
            case "w":
                return "1W";
            case "m":
                return "1M";
            case "2M":
                return "2M";
            case "q":
                return "3M";
            case "y":
                return "1Y";
            default:
                throw new IllegalArgumentException("Unsupported timeframe: " + timeframe);
        }
    }

    /* MACD双线柱体 */
    private void drawMacdOsci(Canvas canvas) {
        // 描画オブジェクト
        Paint paint = new Paint();
        for (int i = 0; i < maxStickCount; i ++) {
            MacdInfo macdInfo = macdList.get(i);
            // ローソク足を描く
            Rect macdOsciRect = macdInfo.getMacdOsciRect();
            paint.setColor(macdInfo.getMacdOsciColor());
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRect(macdOsciRect, paint);
        }
    }

    private void drawMacdDivergences(Canvas canvas) {
        if (macdDivergences == null) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        float textSize = 12 * density;
        float gap = 12 * density;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(textSize);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.CENTER);
        Rect textBounds = new Rect();

        for (DivergenceLine line : buildDivergenceLines()) {
            boolean isTop = line.isTop;
            Point startPoint = line.startPoint;
            Point endPoint = line.endPoint;
            if (line.key.equals(draggingDivergenceKey) && draggingDivergencePoint != null) {
                Point dragged = new Point(draggingDivergencePoint.x,
                        Math.round(draggingDivergencePoint.y - macdOffsetY()));
                if (draggingDivergenceStart) {
                    startPoint = dragged;
                } else {
                    endPoint = dragged;
                }
            }
            paint.setColor(isTop ? StickInfo.FALLING_COLOR : Color.GREEN);
            paint.getTextBounds(line.label, 0, line.label.length(), textBounds);
            float baseline = isTop
                    ? endPoint.y - gap - textBounds.bottom
                    : endPoint.y + gap - textBounds.top;

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Const.CHART_LINE_WIDTH);
            canvas.drawLine(startPoint.x, startPoint.y, endPoint.x, endPoint.y, paint);

            paint.setStyle(Paint.Style.FILL);
            canvas.drawText(line.label, endPoint.x, baseline, paint);
        }
    }

    /* 自动计算的背离线，叠加用户手动调整过的端点 */
    private List<DivergenceLine> buildDivergenceLines() {
        List<DivergenceLine> lines = new ArrayList<>();
        if (macdDivergences == null || maxStickCount == 0 || start_Signal < 0) {
            return lines;
        }
        SharedPreferences prefs = getContext()
                .getSharedPreferences(DIVERGENCE_PREFS, Context.MODE_PRIVATE);
        for (int i : divergenceIndices) {
            MacdDivergenceCalculator.Divergence divergence = macdDivergences[i];
            MacdDivergenceCalculator.Type type = divergence.getType();
            DivergenceLine line = new DivergenceLine();
            line.key = symbol + "|" + timeFrame + "|" + indicatorHistory.get(i).getDate();
            line.isTop = type == MacdDivergenceCalculator.Type.TOP
                    || type == MacdDivergenceCalculator.Type.TOP_DEATH_CROSS;
            if (line.isTop) {
                line.label = type == MacdDivergenceCalculator.Type.TOP_DEATH_CROSS
                        ? "死叉顶背离" : "顶背离";
            } else {
                line.label = type == MacdDivergenceCalculator.Type.BOTTOM_GOLDEN_CROSS
                        ? "金叉底背离" : "底背离";
            }
            int previous = divergence.getComparisonIndex();
            line.startIndex = previous - indicatorOffset;
            line.endIndex = i - indicatorOffset;
            line.startDate = indicatorHistory.get(previous).getDate();
            line.endDate = indicatorHistory.get(i).getDate();
            line.startMacd = indicatorSeries.dif[previous];
            line.endMacd = indicatorSeries.dif[i];
            String saved = prefs.getString(line.key, null);
            if (DIVERGENCE_DELETED.equals(saved)) {
                continue;
            }
            if (saved != null) {
                String[] fields = saved.split("\\|", -1);
                try {
                    if (fields.length != 5) {
                        throw new IllegalArgumentException("Invalid field count");
                    }
                    Integer start = indicatorIndexByDate.get(fields[0]);
                    Integer end = indicatorIndexByDate.get(fields[1]);
                    int span = Integer.parseInt(fields[4]);
                    float startValue = Float.parseFloat(fields[2]);
                    float endValue = Float.parseFloat(fields[3]);
                    if (!Float.isFinite(startValue) || !Float.isFinite(endValue)
                            || (start == null && end == null)) {
                        throw new IllegalArgumentException("Invalid saved endpoints");
                    }
                    if (!hasValidDivergenceEndpoints(line, startValue, endValue)) {
                        throw new IllegalArgumentException("Saved endpoints cross the zero axis");
                    }
                    int startIndex = (start != null ? start : end + span) - indicatorOffset;
                    int endIndex = (end != null ? end : start - span) - indicatorOffset;
                    if (!MacdDivergenceCalculator.areEndpointsFarEnough(startIndex, endIndex)) {
                        throw new IllegalArgumentException("Saved endpoints are too close");
                    }
                    line.startDate = fields[0];
                    line.endDate = fields[1];
                    line.startMacd = startValue;
                    line.endMacd = endValue;
                    line.startIndex = startIndex;
                    line.endIndex = endIndex;
                } catch (IllegalArgumentException e) {
                    if (invalidDivergenceWarnings.add(line.key)) {
                        LogWriter.getInstance(activity).error(
                                "Invalid saved divergence line: " + line.key, e);
                        android.widget.Toast.makeText(activity,
                                "已保存的背离线不符合当前规则，暂时显示自动位置",
                                android.widget.Toast.LENGTH_SHORT).show();
                    }
                }
            }
            if (Math.max(line.startIndex, line.endIndex) < 0
                    || Math.min(line.startIndex, line.endIndex) >= maxStickCount) {
                continue;
            }
            resolveDivergencePoints(line, 0);
            lines.add(line);
        }
        return lines;
    }

    /* 屏幕之外的端点按K线等间距推算位置，纵向位置按保存的MACD值推算 */
    private void resolveDivergencePoints(DivergenceLine line, int referenceIndex) {
        Rect referenceRect = macdList.get(referenceIndex).getMacdRect();
        MacdInfo referenceInfo = macdList.get(referenceIndex);
        int stickWidth = comnInfo.getStickWidth();
        line.startPoint = new Point(
                referenceRect.centerX() - (line.startIndex - referenceIndex) * stickWidth,
                getPivotY(referenceInfo, line.startMacd));
        line.endPoint = new Point(
                referenceRect.centerX() - (line.endIndex - referenceIndex) * stickWidth,
                getPivotY(referenceInfo, line.endMacd));
    }

    private int getPivotY(MacdInfo info, float macd) {
        return info.getYPoint(macd);
    }

    private boolean hasValidDivergenceEndpoints(DivergenceLine line,
                                                 float startMacd, float endMacd) {
        boolean actualTop = line.isTop != activity.isPriceAxisInverted();
        return MacdDivergenceCalculator.areEndpointsOnCorrectSide(startMacd, endMacd, actualTop);
    }

    private float macdOffsetY() {
        return 0f;
    }

    private boolean isDivergenceMode() {
        return !isIndicatorPanel() && (Const.Macd.Single.toString().equals(macdType)
                || isBothMode() || isMacdTrendMode());
    }

    /* 编辑模式：拖动背离线端点重画。返回true表示事件已由背离线处理 */
    public boolean handleDivergenceEdit(int action, Point point) {
        if (!isDivergenceMode() || macdList == null
                || comnInfo == null) {
            return false;
        }
        float density = getResources().getDisplayMetrics().density;
        float x = point.x;
        // 视图坐标；与背离线端点比较时需减去MACD面板的偏移
        float y = point.y - comnInfo.getStickHeight();
        float offsetY = macdOffsetY();
        if (action == MotionEvent.ACTION_DOWN) {
            if (y < macdBandTop() || y > macdPanelHeight()) {
                return false;
            }
            float radius = DIVERGENCE_HIT_RADIUS_DP * density;
            float best = radius;
            draggingDivergenceKey = null;
            for (DivergenceLine line : buildDivergenceLines()) {
                Point startPoint = line.startPoint;
                Point endPoint = line.endPoint;
                float startDistance = (float) Math.hypot(startPoint.x - x, startPoint.y + offsetY - y);
                float endDistance = (float) Math.hypot(endPoint.x - x, endPoint.y + offsetY - y);
                if (startDistance <= best) {
                    best = startDistance;
                    draggingDivergenceKey = line.key;
                    draggingDivergenceStart = true;
                }
                if (endDistance < best) {
                    best = endDistance;
                    draggingDivergenceKey = line.key;
                    draggingDivergenceStart = false;
                }
            }
            if (draggingDivergenceKey == null) {
                return false;
            }
            draggingDivergencePoint = new Point((int) x, (int) y);
            invalidate();
            return true;
        }
        if (draggingDivergenceKey == null) {
            return false;
        }
        draggingDivergencePoint = new Point((int) x, (int) y);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (action == MotionEvent.ACTION_UP) {
                saveDraggedDivergence((int) x);
            }
            draggingDivergenceKey = null;
            draggingDivergencePoint = null;
        }
        invalidate();
        return true;
    }

    /* 编辑模式：双击背离线删除。返回true表示命中并已删除 */
    public boolean deleteDivergenceAt(Point point) {
        if (!isDivergenceMode() || macdList == null
                || comnInfo == null) {
            return false;
        }
        float density = getResources().getDisplayMetrics().density;
        float radius = DIVERGENCE_HIT_RADIUS_DP * density;
        float x = point.x;
        float y = point.y - comnInfo.getStickHeight() - macdOffsetY();
        DivergenceLine hit = null;
        float best = radius;
        for (DivergenceLine line : buildDivergenceLines()) {
            Point a = line.startPoint;
            Point b = line.endPoint;
            float distance = distanceToSegment(x, y, a.x, a.y, b.x, b.y);
            if (distance <= best) {
                best = distance;
                hit = line;
            }
        }
        draggingDivergenceKey = null;
        draggingDivergencePoint = null;
        if (hit == null) {
            return false;
        }
        getContext().getSharedPreferences(DIVERGENCE_PREFS, Context.MODE_PRIVATE)
                .edit().putString(hit.key, DIVERGENCE_DELETED).apply();
        invalidate();
        return true;
    }

    public void setMacdLines(List<TrendLine> lines) {
        this.macdLines = lines == null ? new ArrayList<>() : lines;
    }

    private boolean isMacdLineEditable() {
        return !isIndicatorPanel() && (Const.Macd.Single.toString().equals(macdType)
                || isBothMode() || isMacdTrendMode()) && !macdList.isEmpty() && stickList != null
                && !stickList.isEmpty() && comnInfo != null && maxStickCount > 0
                && getHeight() > 0 && macdList.get(0).getAbsMaxValue() > 0;
    }

    private float macdPanelHeight() {
        return fearGreedBottom();
    }

    private float macdValueAt(float panelY) {
        return macdList.get(0).getValueAt(panelY);
    }

    private float macdYOf(float value) {
        return macdList.get(0).getYPoint(value);
    }

    private static String formatMacdValue(float value) {
        float abs = Math.abs(value);
        if (abs >= 100f) {
            return String.format(Locale.US, "%.0f", value);
        } else if (abs >= 10f) {
            return String.format(Locale.US, "%.1f", value);
        }
        return String.format(Locale.US, "%.2f", value);
    }

    private TrendLine findMacdHorizontalLine(float y) {
        TrendLine best = null;
        float bestDistance = Const.EDIT_DISTANCE;
        for (TrendLine line : macdLines) {
            if (line.getType() != TrendLine.TYPE_HORIZONTAL) {
                continue;
            }
            float distance = Math.abs(y - macdYOf(line.getPrice1()));
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = line;
            }
        }
        return best;
    }

    /* 编辑模式：在MACD区域画水平线并可上下拖动。返回true表示事件已处理 */
    public boolean handleMacdLineEdit(int action, Point point, boolean candleLineSelected) {
        if (!isMacdLineEditable()) {
            return false;
        }
        float y = point.y - comnInfo.getStickHeight() - macdOffsetY();
        if (action == MotionEvent.ACTION_DOWN) {
            macdTouchActive = false;
            if (y < macdBandTop() || y > macdPanelHeight()) {
                return false;
            }
            macdEditLine = findMacdHorizontalLine(y);
            if (macdEditLine == null && (candleLineSelected
                    || activity.getTrendLineType() != TrendLine.TYPE_HORIZONTAL)) {
                return false;
            }
            macdTouchActive = true;
            macdDownY = y;
            macdCurrentY = y;
            macdCurrentX = point.x;
            invalidate();
            return true;
        }
        if (!macdTouchActive) {
            return false;
        }
        macdCurrentY = y;
        macdCurrentX = point.x;
        if (action == MotionEvent.ACTION_UP) {
            finishMacdLine();
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            macdTouchActive = false;
            macdEditLine = null;
        }
        invalidate();
        return true;
    }

    private void finishMacdLine() {
        float value = macdValueAt(macdCurrentY);
        if (macdEditLine != null) {
            if (Math.abs(macdCurrentY - macdDownY) > KDJ_MIN_LENGTH_PX) {
                TrendLine edit = macdEditLine;
                activity.deleteTrendLine(edit.getId());
                saveMacdLine(edit.getColor(), edit.getDate1(), value);
            }
            return;
        }
        String date = kdjDateAt(macdCurrentX);
        saveMacdLine(activity.getTrendLineColor(), date, value);
        if (Math.abs(macdCurrentY - macdDownY) <= KDJ_MIN_LENGTH_PX) {
            macdTapCreatedTime = SystemClock.uptimeMillis();
            macdTapCreatedLineCount = macdLines.size();
        }
    }

    private void saveMacdLine(int color, String date, float value) {
        TrendLine line = new TrendLine();
        line.setSymbol(activity.getSymbol());
        line.setTimeFrame(activity.getTrendLineTimeFrame() + MACD_LINE_SUFFIX);
        line.setType(TrendLine.TYPE_HORIZONTAL);
        line.setColor(color);
        line.setDate1(date);
        line.setPrice1(value);
        line.setDate2(date);
        line.setPrice2(value);
        activity.saveTrendLine(line);
    }

    /* 编辑模式：双击MACD区域的水平线删除。返回true表示命中并已删除 */
    public boolean deleteMacdLineAt(Point point) {
        if (!isMacdLineEditable()) {
            return false;
        }
        float y = point.y - comnInfo.getStickHeight() - macdOffsetY();
        if (y < macdBandTop() || y > macdPanelHeight()) {
            return false;
        }
        macdTouchActive = false;
        macdEditLine = null;
        // 双击的第一下点击可能刚画出一条水平线，先撤销它
        boolean undone = false;
        if (SystemClock.uptimeMillis() - macdTapCreatedTime <= 500
                && macdTapCreatedLineCount >= 0 && macdLines.size() > macdTapCreatedLineCount) {
            TrendLine created = macdLines.remove(macdLines.size() - 1);
            activity.deleteTrendLine(created.getId());
            undone = true;
        }
        macdTapCreatedLineCount = -1;
        TrendLine hit = findMacdHorizontalLine(y);
        if (hit == null) {
            invalidate();
            return undone;
        }
        macdLines.remove(hit);
        activity.deleteTrendLine(hit.getId());
        invalidate();
        return true;
    }

    /* 在MACD面板坐标系内绘制水平线及其数值 */
    private void drawMacdLines(Canvas canvas) {
        if (!isMacdLineEditable() || activity.isTrendLinesHidden()) {
            return;
        }
        canvas.save();
        canvas.clipRect(0, macdBandTop(), getWidth(), macdPanelHeight());
        for (TrendLine line : macdLines) {
            if (line.getType() != TrendLine.TYPE_HORIZONTAL) {
                continue;
            }
            if (macdTouchActive && macdEditLine != null && line.getId() == macdEditLine.getId()) {
                continue;
            }
            drawMacdHorizontal(canvas, line.getColor(), macdYOf(line.getPrice1()),
                    line.getPrice1());
        }
        if (macdTouchActive) {
            if (macdEditLine != null) {
                drawMacdHorizontal(canvas, macdEditLine.getColor(), macdCurrentY,
                        macdValueAt(macdCurrentY));
            } else {
                drawMacdHorizontal(canvas, activity.getTrendLineColor(), macdCurrentY,
                        macdValueAt(macdCurrentY));
            }
        }
        canvas.restore();
    }

    private void drawMacdHorizontal(Canvas canvas, int color, float y, float value) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        paint.setStrokeWidth(Const.CHART_LINE_WIDTH);
        canvas.drawLine(0, y, getWidth(), y, paint);
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        String text = formatMacdValue(value);
        float limit = isBothMode() || isMacdTrendMode() ? macdBandTop() : getTitleBaseline() + 6;
        drawRightValue(canvas, paint, text, horizontalValueBaseline(paint, text, y, limit));
    }

    public void setKdjLines(List<TrendLine> lines) {
        this.kdjLines = lines == null ? new ArrayList<>() : lines;
    }

    private boolean isKdjEditable() {
        return !isIndicatorPanel() && isKdjMode() && stickList != null
                && !stickList.isEmpty() && comnInfo != null && maxStickCount > 0
                && getHeight() > 0 && kdjBottom() > kdjTop();
    }

    private float kdjTop() {
        return fearGreedTop();
    }

    private float kdjBottom() {
        return isBothMode() ? macdSplitY() : fearGreedBottom();
    }

    private float kdjValueAt(float y) {
        return KdjCalculator.axisValue(y, kdjTop(), kdjBottom(),
                activity.isPriceAxisInverted());
    }

    private long parseKdjTime(String date) {
        try {
            SimpleDateFormat format = new SimpleDateFormat(
                    date.length() == 8 ? "yyyyMMdd" : "yyyy-MM-dd HH:mm", Locale.US);
            format.setTimeZone(TimeZone.getTimeZone("UTC"));
            return format.parse(date).getTime();
        } catch (Exception e) {
            return Long.MIN_VALUE;
        }
    }

    /* 日期对应的X坐标：画面内取K线中心；画面外按K线间距或时间比例外推 */
    private int kdjXOf(String date) {
        if (date == null) {
            return Integer.MIN_VALUE;
        }
        StickInfo anchor = stickList.get(0);
        if (activity.getCandleDateIndex() != null) {
            Integer x = activity.getCandleDateIndex().xForDate(date, anchor.getDate(),
                    anchor.getLineRect().centerX(), comnInfo.getStickWidth());
            if (x != null) {
                return x;
            }
        }
        int visible = Math.min(maxStickCount, stickList.size());
        for (int i = 0; i < visible; i++) {
            if (date.equals(stickList.get(i).getDate())) {
                return stickList.get(i).getLineRect().centerX();
            }
        }
        if (visible < 2) {
            return Integer.MIN_VALUE;
        }
        int x0 = stickList.get(0).getLineRect().centerX();
        int xN = stickList.get(visible - 1).getLineRect().centerX();
        for (int i = visible; i < stickList.size(); i++) {
            if (date.equals(stickList.get(i).getDate())) {
                return Math.round(x0 - i * (float) (x0 - xN) / (visible - 1));
            }
        }
        long t = parseKdjTime(date);
        long t0 = parseKdjTime(stickList.get(0).getDate());
        long tN = parseKdjTime(stickList.get(visible - 1).getDate());
        if (t == Long.MIN_VALUE || t0 == Long.MIN_VALUE || tN == Long.MIN_VALUE || t0 == tN) {
            return Integer.MIN_VALUE;
        }
        return (int) Math.round(xN + (double) (t - tN) * (x0 - xN) / (t0 - tN));
    }

    /* X坐标对应的日期，与kdjXOf互为逆运算 */
    private String kdjDateAt(int x) {
        int visible = Math.min(maxStickCount, stickList.size());
        StickInfo newest = stickList.get(0);
        if (activity.getCandleDateIndex() != null) {
            String date = activity.getCandleDateIndex().dateForX(x, newest.getDate(),
                    newest.getLineRect().centerX(), comnInfo.getStickWidth());
            if (date != null) {
                return date;
            }
        }
        if (visible < 2) {
            return newest.getDate();
        }
        int x0 = newest.getLineRect().centerX();
        int xN = stickList.get(visible - 1).getLineRect().centerX();
        if (x0 == xN) {
            return newest.getDate();
        }
        float index = (x0 - x) * (float) (visible - 1) / (x0 - xN);
        int rounded = Math.round(index);
        if (rounded >= 0 && rounded < stickList.size()) {
            return stickList.get(rounded).getDate();
        }
        long t0 = parseKdjTime(newest.getDate());
        long tN = parseKdjTime(stickList.get(visible - 1).getDate());
        if (t0 == Long.MIN_VALUE || tN == Long.MIN_VALUE || t0 == tN) {
            return newest.getDate();
        }
        long t = Math.round(t0 - index * (double) (t0 - tN) / (visible - 1));
        SimpleDateFormat format = new SimpleDateFormat(
                newest.getDate().length() == 8 ? "yyyyMMdd" : "yyyy-MM-dd HH:mm", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new java.util.Date(t));
    }

    private Point kdjPoint(String date, float value) {
        int x = kdjXOf(date);
        if (x == Integer.MIN_VALUE) {
            return null;
        }
        return new Point(x, Math.round(getKdjY(value, kdjTop(), kdjBottom())));
    }

    private double kdjLineDistance(TrendLine line, float x, float y) {
        Point p1 = kdjPoint(line.getDate1(), line.getPrice1());
        Point p2 = kdjPoint(line.getDate2(), line.getPrice2());
        if (p1 == null || p2 == null) {
            return Double.MAX_VALUE;
        }
        if (line.getType() == TrendLine.TYPE_HORIZONTAL) {
            return Math.abs(y - p1.y);
        }
        if (line.getType() == TrendLine.TYPE_RAY) {
            return RayGeometry.distanceToRay(p1.x, p1.y, p2.x, p2.y, x, y);
        }
        return distanceToSegment(x, y, p1.x, p1.y, p2.x, p2.y);
    }

    /* 射线从起点经过第二点延伸到屏幕外 */
    private Point rayEnd(Point p1, Point p2) {
        float[] end = RayGeometry.end(p1.x, p1.y, p2.x, p2.y, getWidth(), getHeight());
        return new Point(Math.round(end[0]), Math.round(end[1]));
    }

    private TrendLine findKdjEditLine(float x, float y) {
        TrendLine best = null;
        float bestDistance = Const.EDIT_DISTANCE;
        for (TrendLine line : kdjLines) {
            Point p1 = kdjPoint(line.getDate1(), line.getPrice1());
            Point p2 = kdjPoint(line.getDate2(), line.getPrice2());
            if (p1 == null || p2 == null) {
                continue;
            }
            if (line.getType() == TrendLine.TYPE_HORIZONTAL) {
                float distance = Math.abs(y - p1.y);
                if (distance <= bestDistance) {
                    bestDistance = distance;
                    best = line;
                    line.setEidtPoint(1);
                }
                continue;
            }
            float d1 = (float) Math.hypot(p1.x - x, p1.y - y);
            float d2 = (float) Math.hypot(p2.x - x, p2.y - y);
            if (d1 <= bestDistance) {
                bestDistance = d1;
                best = line;
                line.setEidtPoint(1);
            }
            if (d2 < bestDistance) {
                bestDistance = d2;
                best = line;
                line.setEidtPoint(2);
            }
        }
        return best;
    }

    /* 编辑模式：在KDJ区域画水平线、射线、线段，并可拖动端点。返回true表示事件已处理 */
    public boolean handleKdjLineEdit(int action, Point point, boolean candleLineSelected) {
        if (!isKdjEditable()) {
            return false;
        }
        float x = point.x;
        float y = point.y - comnInfo.getStickHeight();
        if (action == MotionEvent.ACTION_DOWN) {
            kdjTouchActive = y >= kdjTop() && y <= (isBothMode() ? macdSplitY() : fearGreedBottom());
            if (!kdjTouchActive) {
                return false;
            }
            kdjEditLine = findKdjEditLine(x, y);
            if (kdjEditLine == null && candleLineSelected) {
                kdjTouchActive = false;
                return false;
            }
            kdjDownPoint = new Point((int) x, (int) y);
            kdjGestureStart = new Point(kdjDownPoint);
            kdjGrabDx = 0;
            kdjGrabDy = 0;
            if (kdjEditLine != null && kdjEditLine.getType() == TrendLine.TYPE_RAY) {
                Point grabbed = kdjEditLine.getEidtPoint() == 1
                        ? kdjPoint(kdjEditLine.getDate1(), kdjEditLine.getPrice1())
                        : kdjPoint(kdjEditLine.getDate2(), kdjEditLine.getPrice2());
                if (grabbed != null) {
                    kdjGrabDx = grabbed.x - kdjDownPoint.x;
                    kdjGrabDy = grabbed.y - kdjDownPoint.y;
                }
            }
            kdjCurrentPoint = null;
            invalidate();
            return true;
        }
        if (!kdjTouchActive) {
            return false;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (kdjEditLine != null && kdjEditLine.getType() != TrendLine.TYPE_HORIZONTAL) {
                Point fixed = kdjEditLine.getEidtPoint() == 1
                        ? kdjPoint(kdjEditLine.getDate2(), kdjEditLine.getPrice2())
                        : kdjPoint(kdjEditLine.getDate1(), kdjEditLine.getPrice1());
                if (fixed != null) {
                    kdjDownPoint = fixed;
                }
            }
            kdjCurrentPoint = new Point((int) x + kdjGrabDx, (int) y + kdjGrabDy);
        } else {
            if (action == MotionEvent.ACTION_UP) {
                kdjCurrentPoint = new Point((int) x + kdjGrabDx, (int) y + kdjGrabDy);
                if (kdjEditLine != null && kdjEditLine.getType() == TrendLine.TYPE_RAY) {
                    Point fixed = kdjEditLine.getEidtPoint() == 1
                            ? kdjPoint(kdjEditLine.getDate2(), kdjEditLine.getPrice2())
                            : kdjPoint(kdjEditLine.getDate1(), kdjEditLine.getPrice1());
                    if (fixed != null) {
                        kdjDownPoint = fixed;
                    }
                }
                finishKdjLine();
            }
            kdjTouchActive = false;
            kdjEditLine = null;
            kdjDownPoint = null;
            kdjGestureStart = null;
            kdjCurrentPoint = null;
        }
        invalidate();
        return true;
    }

    private void finishKdjLine() {
        if (kdjDownPoint == null || kdjCurrentPoint == null && !isHorizontalDraft()) {
            return;
        }
        Point current = kdjCurrentPoint != null ? kdjCurrentPoint : kdjDownPoint;
        if (kdjEditLine != null) {
            TrendLine edit = kdjEditLine;
            if (edit.getType() == TrendLine.TYPE_HORIZONTAL) {
                float value = kdjValueAt(current.y);
                activity.deleteTrendLine(edit.getId());
                saveKdjLine(edit.getType(), edit.getColor(),
                        edit.getDate1(), value, edit.getDate2(), value);
            } else if ((edit.getType() != TrendLine.TYPE_RAY
                    || distance(kdjGestureStart,
                    new Point(current.x - kdjGrabDx, current.y - kdjGrabDy))
                    > 4 * getResources().getDisplayMetrics().density)
                    && LineSelectionGesture.canSaveEditedLength(
                    edit.getType() == TrendLine.TYPE_RAY,
                    distance(kdjDownPoint, current), KDJ_MIN_LENGTH_PX)) {
                activity.deleteTrendLine(edit.getId());
                if (edit.getEidtPoint() == 1) {
                    saveKdjLine(edit.getType(), edit.getColor(),
                            kdjDateAt(current.x), kdjValueAt(current.y),
                            edit.getDate2(), edit.getPrice2());
                } else {
                    saveKdjLine(edit.getType(), edit.getColor(),
                            edit.getDate1(), edit.getPrice1(),
                            kdjDateAt(current.x), kdjValueAt(current.y));
                }
            }
            return;
        }
        int type = activity.getTrendLineType();
        if (!isKdjSupportedType(type)) {
            return;
        }
        if (type == TrendLine.TYPE_HORIZONTAL) {
            float value = kdjValueAt(current.y);
            String date = kdjDateAt(current.x);
            saveKdjLine(type, activity.getTrendLineColor(), date, value, date, value);
            if (distance(kdjDownPoint, current) <= KDJ_MIN_LENGTH_PX) {
                kdjTapCreatedTime = SystemClock.uptimeMillis();
                kdjTapCreatedLineCount = kdjLines.size();
            }
        } else if (type != TrendLine.TYPE_HORIZONTAL
                && distance(kdjDownPoint, current) > KDJ_MIN_LENGTH_PX) {
            if (type != TrendLine.TYPE_RAY) {
                type = TrendLine.TYPE_SEGMENT;
            }
            saveKdjLine(type, activity.getTrendLineColor(),
                    kdjDateAt(kdjDownPoint.x), kdjValueAt(kdjDownPoint.y),
                    kdjDateAt(current.x), kdjValueAt(current.y));
        }
    }

    private static boolean isKdjSupportedType(int type) {
        return type == TrendLine.TYPE_SEGMENT || type == TrendLine.TYPE_RAY
                || type == TrendLine.TYPE_HORIZONTAL;
    }

    private boolean isHorizontalDraft() {
        return kdjEditLine != null ? kdjEditLine.getType() == TrendLine.TYPE_HORIZONTAL
                : activity.getTrendLineType() == TrendLine.TYPE_HORIZONTAL;
    }

    private static double distance(Point a, Point b) {
        return Math.hypot(a.x - b.x, a.y - b.y);
    }

    private void saveKdjLine(int type, int color, String date1, float value1,
                             String date2, float value2) {
        TrendLine line = new TrendLine();
        line.setSymbol(activity.getSymbol());
        line.setTimeFrame(activity.getTrendLineTimeFrame() + KDJ_LINE_SUFFIX);
        line.setType(type);
        line.setColor(color);
        line.setDate1(date1);
        line.setPrice1(value1);
        line.setDate2(date2);
        line.setPrice2(value2);
        activity.saveTrendLine(line);
    }

    /* 编辑模式：双击KDJ区域的线删除。返回true表示命中并已删除 */
    public boolean deleteKdjLineAt(Point point) {
        if (!isKdjEditable()) {
            return false;
        }
        float x = point.x;
        float y = point.y - comnInfo.getStickHeight();
        if (y < 0) {
            return false;
        }
        // 取消第二下按下后正在进行的画线/编辑，避免抬起时又保存
        kdjTouchActive = false;
        kdjEditLine = null;
        kdjDownPoint = null;
        kdjCurrentPoint = null;
        // 双击的第一下点击可能刚画出一条水平线，先撤销它
        boolean undone = false;
        if (SystemClock.uptimeMillis() - kdjTapCreatedTime <= 500
                && kdjTapCreatedLineCount >= 0 && kdjLines.size() > kdjTapCreatedLineCount) {
            TrendLine created = kdjLines.remove(kdjLines.size() - 1);
            activity.deleteTrendLine(created.getId());
            undone = true;
        }
        kdjTapCreatedLineCount = -1;
        TrendLine hit = null;
        double best = KDJ_NEAR_LINE_PX;
        for (TrendLine line : kdjLines) {
            double distance = kdjLineDistance(line, x, y);
            if (distance <= best) {
                best = distance;
                hit = line;
            }
        }
        if (hit == null) {
            invalidate();
            return undone;
        }
        kdjLines.remove(hit);
        activity.deleteTrendLine(hit.getId());
        invalidate();
        return true;
    }

    private void drawKdjLines(Canvas canvas) {
        if (!isKdjEditable() || activity.isTrendLinesHidden()) {
            return;
        }
        canvas.save();
        canvas.clipRect(0, kdjTop(), getWidth(), isBothMode() ? macdSplitY() : fearGreedBottom());
        boolean dragging = kdjTouchActive && kdjCurrentPoint != null;
        for (TrendLine line : kdjLines) {
            // 刷新会重新加载线对象，所以按id比较
            if (dragging && kdjEditLine != null && line.getId() == kdjEditLine.getId()) {
                continue;
            }
            Point p1 = kdjPoint(line.getDate1(), line.getPrice1());
            Point p2 = kdjPoint(line.getDate2(), line.getPrice2());
            if (p1 != null && p2 != null) {
                drawKdjShape(canvas, line.getType(), line.getColor(), p1, p2, line.getPrice1());
            }
        }
        if (dragging && kdjDownPoint != null
                && (kdjEditLine != null || isKdjSupportedType(activity.getTrendLineType()))) {
            int type = kdjEditLine != null ? kdjEditLine.getType() : activity.getTrendLineType();
            int color = kdjEditLine != null ? kdjEditLine.getColor() : activity.getTrendLineColor();
            if (type == TrendLine.TYPE_HORIZONTAL) {
                Point p = new Point(0, kdjCurrentPoint.y);
                drawKdjShape(canvas, type, color, p, p, kdjValueAt(kdjCurrentPoint.y));
            } else if (type == TrendLine.TYPE_RAY && kdjEditLine != null
                    && kdjEditLine.getEidtPoint() == 1) {
                drawKdjShape(canvas, type, color, kdjCurrentPoint, kdjDownPoint, 0f);
            } else {
                drawKdjShape(canvas, type == TrendLine.TYPE_RAY ? type : TrendLine.TYPE_SEGMENT,
                        color, kdjDownPoint, kdjCurrentPoint, 0f);
            }
        }
        canvas.restore();
    }

    private void drawKdjShape(Canvas canvas, int type, int color, Point p1, Point p2,
                              float value) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        paint.setStrokeWidth(Const.CHART_LINE_WIDTH);
        paint.setStyle(Paint.Style.STROKE);
        if (type == TrendLine.TYPE_HORIZONTAL) {
            canvas.drawLine(0, p1.y, getWidth(), p1.y, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(Const.FONT_SIZE_LARGE);
            paint.setFakeBoldText(true);
            String text = String.format(Locale.US, "%.1f", value);
            drawRightValue(canvas, paint, text,
                    horizontalValueBaseline(paint, text, p1.y, getTitleBaseline() + 6));
        } else if (type == TrendLine.TYPE_RAY) {
            Point end = rayEnd(p1, p2);
            canvas.drawLine(p1.x, p1.y, end.x, end.y, paint);
        } else {
            canvas.drawLine(p1.x, p1.y, p2.x, p2.y, paint);
        }
    }

    private static float distanceToSegment(float px, float py,
                                           float ax, float ay, float bx, float by) {
        float dx = bx - ax;
        float dy = by - ay;
        float lengthSquared = dx * dx + dy * dy;
        float t = lengthSquared == 0 ? 0
                : Math.max(0, Math.min(1, ((px - ax) * dx + (py - ay) * dy) / lengthSquared));
        return (float) Math.hypot(px - (ax + t * dx), py - (ay + t * dy));
    }

    private void saveDraggedDivergence(int x) {
        int nearest = -1;
        int nearestDistance = Integer.MAX_VALUE;
        int count = Math.min(maxStickCount, macdList.size());
        for (int i = 0; i < count; i++) {
            int distance = Math.abs(macdList.get(i).getMacdRect().centerX() - x);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = i;
            }
        }
        if (nearest < 0) {
            return;
        }
        for (DivergenceLine line : buildDivergenceLines()) {
            if (!line.key.equals(draggingDivergenceKey)) {
                continue;
            }
            int start = draggingDivergenceStart ? nearest : line.startIndex;
            int end = draggingDivergenceStart ? line.endIndex : nearest;
            if (!MacdDivergenceCalculator.areEndpointsFarEnough(start, end)) {
                android.widget.Toast.makeText(activity, "背离线端点至少相隔8根K线",
                        android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            MacdInfo nearestInfo = macdList.get(nearest);
            String startDate = draggingDivergenceStart ? nearestInfo.getDate() : line.startDate;
            String endDate = draggingDivergenceStart ? line.endDate : nearestInfo.getDate();
            float startMacd = draggingDivergenceStart ? nearestInfo.getMacd() : line.startMacd;
            float endMacd = draggingDivergenceStart ? line.endMacd : nearestInfo.getMacd();
            if (!hasValidDivergenceEndpoints(line, startMacd, endMacd)) {
                android.widget.Toast.makeText(activity, "背离线端点不能跨越零轴",
                        android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            getContext().getSharedPreferences(DIVERGENCE_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(line.key, startDate + "|" + endDate + "|" + startMacd + "|"
                            + endMacd + "|" + (start - end))
                    .apply();
            return;
        }
    }


    /* MACD单线柱体 */
    private void drawMacd(Canvas canvas, int color) {
        // 描画オブジェクト
        Paint paint = new Paint();
        for (int i = 0; i < maxStickCount; i ++) {
            MacdInfo macdInfo = macdList.get(i);
            // ローソク足を描く
            Rect macdRect = macdInfo.getMacdRect();
            paint.setColor(color);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRect(macdRect, paint);
        }
    }

    /* MACD双线中的MACD线（即单线中的柱体边缘线） */
    private void drawMacdLine(Canvas canvas, int color) {
        Path path = new Path();
        Paint paint = new Paint();
        paint.setColor(color);
        paint.setStrokeWidth(5);
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        // 計算した移動平均線のポイントの数が表示可能最大ローソク数により少ない場合
        int pointCount = Math.min(maxStickCount, start_Macd_Osci);
        // ＊K線の数がMACDの計算最小限を下回る場合、描かないとする＊
        if (pointCount <= 0) {
            return;
        }
        for (int i = 0; i < pointCount - 2; i += 2) {
            Point start = macdList.get(i).getMacdPoint();
            Point control = macdList.get(i + 1).getMacdPoint();
            Point next = macdList.get(i + 2).getMacdPoint();
            path.moveTo(start.x, start.y);
            path.quadTo(control.x, control.y, next.x, next.y);
        }
        Point lastPoint = macdList.get(pointCount - 1).getMacdPoint();
        path.lineTo(lastPoint.x, lastPoint.y);
        canvas.drawPath(path, paint);
    }

    /* MACD单线以及双线中信号线 */
    private void drawSignalLine(Canvas canvas, int color) {
        Path path = new Path();
        Paint paint = new Paint();
        paint.setColor(color);
        paint.setStrokeWidth(5);
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        // 計算した移動平均線のポイントの数が表示可能最大ローソク数により少ない場合
        int pointCount = Math.min(maxStickCount, start_Macd_Osci);
        // ＊K線の数がMACDの計算最小限を下回る場合、描かないとする＊
        if (pointCount <= 0) {
            return;
        }
        for (int i = 0; i < pointCount - 2; i += 2) {
            Point start = macdList.get(i).getSignalPoint();
            Point control = macdList.get(i + 1).getSignalPoint();
            Point next = macdList.get(i + 2).getSignalPoint();
            path.moveTo(start.x, start.y);
            path.quadTo(control.x, control.y, next.x, next.y);
        }
        Point lastPoint = macdList.get(pointCount - 1).getSignalPoint();
        path.lineTo(lastPoint.x, lastPoint.y);
        canvas.drawPath(path, paint);
    }

    /* 銘柄、タイムフレーム文字を表示 */
    private int getTextColor() {
        return Color.WHITE;
    }

    private void drawText(Canvas canvas) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(getTextColor());
        paint.setStrokeWidth(2);
        paint.setTextSize(getTitleTextSize());
        paint.setFakeBoldText(true);
        drawCurrentPrice(canvas);
        if (Const.Symbol.btc.toString().equals(symbol)) {
            paint.setTextSize(getBtcTitleTextSize());
            canvas.drawText(getChartTitle(), 0, getTitleBaseline(), paint);
        } else {
            canvas.drawText(getChartTitle(), 0, getTitleBaseline(), paint);
        }
        drawCryptoSwitch(canvas);
    }

    private RectF getCryptoSwitchBounds() {
        if (!Const.Symbol.btc.toString().equals(symbol)
                && !Const.Symbol.eth.toString().equals(symbol)) {
            return null;
        }
        float density = getResources().getDisplayMetrics().density;
        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setTextSize(getTitleTextSize());
        titlePaint.setFakeBoldText(true);
        float left = titlePaint.measureText(getSymbolTitle()) + 6 * density;
        Rect bounds = getTitleBounds();
        float centerY = getTitleBaseline() + bounds.top + getIndicatorMarkerSize() / 2;
        float size = getIndicatorMarkerSize();
        return new RectF(left, centerY - size / 2, left + size, centerY + size / 2);
    }

    private void drawCryptoSwitch(Canvas canvas) {
        RectF bounds = getCryptoSwitchBounds();
        if (bounds == null) {
            return;
        }
        float inset = bounds.width() * 0.1f;
        Path triangle = new Path();
        triangle.moveTo(bounds.left + inset, bounds.top + inset);
        triangle.lineTo(bounds.right - inset, bounds.centerY());
        triangle.lineTo(bounds.left + inset, bounds.bottom - inset);
        triangle.close();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.GREEN);
        canvas.drawPath(triangle, paint);
    }

    public boolean isCryptoSwitchHit(MotionEvent event) {
        RectF bounds = getCryptoSwitchBounds();
        if (bounds == null) {
            return false;
        }
        float padding = 8 * getResources().getDisplayMetrics().density;
        int[] location = new int[2];
        getLocationOnScreen(location);
        float x = event.getRawX() - location[0];
        float y = event.getRawY() - location[1];
        RectF gaugeBounds = getFearGreedGaugeBounds();
        float right = bounds.right + 24 * getResources().getDisplayMetrics().density;
        if (gaugeBounds != null) {
            right = Math.min(right, gaugeBounds.left);
        }
        float density = getResources().getDisplayMetrics().density;
        float markerSize = getIndicatorMarkerSize();
        float firstSignalLeft = getSignalRightCenter(density, markerSize, 12 * density)
                - markerSize - 12 * density - markerSize / 2;
        right = Math.min(right, firstSignalLeft);
        return x >= bounds.left && x < right
                && y >= bounds.top - padding && y < bounds.bottom + padding;
    }

    public void switchCryptoSymbol() {
        if (Const.Symbol.btc.toString().equals(symbol)) {
            activity.selectSymbol(Const.Symbol.eth);
        } else if (Const.Symbol.eth.toString().equals(symbol)) {
            activity.selectSymbol(Const.Symbol.btc);
        }
    }

    private void drawCurrentPrice(Canvas canvas) {
        String price = getCurrentPriceText();
        if (price == null) {
            return;
        }
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(getPriceTextSize());
        paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setColor(stickList == null || stickList.isEmpty()
                ? Color.LTGRAY : stickList.get(0).getColor());
        if (activity.isFearGreedSymbol() && stickList != null && !stickList.isEmpty()) {
            StickInfo current = stickList.get(0);
            StickInfo previous = stickList.size() > 1 ? stickList.get(1) : null;
            paint.setColor(fearGreedPriceColor(current.getClose(), current.getDate(),
                    previous == null ? null : previous.getClose(),
                    previous == null ? null : previous.getDate(), timeFrame));
        }
        if (activity.isUsIndexSymbol() && (activity.getIndexQuote() == null
                || activity.isIndexQuoteFailed()
                || !"Open".equals(activity.getIndexQuote().status(System.currentTimeMillis() / 1000,
                        isIndexSessionOpen(activity.getIndexQuote(), System.currentTimeMillis() / 1000))))) {
            paint.setColor(Color.LTGRAY);
        }
        float density = getResources().getDisplayMetrics().density;
        Rect priceBounds = getPriceTextBounds();
        float priceBaseline = getTitleBaseline() + getTitleBounds().top - priceBounds.top;
        canvas.drawText(price, getWidth() - 8 * density, priceBaseline, paint);
        if (activity.isUsIndexSymbol()) {
            YahooIndexQuote quote = activity.getIndexQuote();
            long now = System.currentTimeMillis() / 1000;
            String label;
            if (Const.isBmnrClassSymbol(symbol) && activity.isBmnrRateLimited()) {
                label = getResources().getString(R.string.index_quote_rate_limited);
            } else if (activity.isIndexQuoteFailed()) {
                label = getResources().getString(R.string.index_quote_error);
            } else if (quote == null) {
                label = getResources().getString(R.string.index_quote_loading);
            } else if ("Stale".equals(quote.status(now, isIndexSessionOpen(quote, now)))) {
                label = getResources().getString(R.string.index_quote_stale);
            } else {
                boolean marketOpen = isIndexSessionOpen(quote, now);
                boolean japan = Const.Symbol.nikkei.toString().equals(symbol);
                long nextOpen = japan ? JpMarketSchedule.nextOpen(now) : UsMarketSchedule.nextOpen(now);
                long close = japan ? quote.marketClose : UsMarketSchedule.sessionClose(now);
                long seconds = (marketOpen ? close : nextOpen) - now;
                long minutes = (seconds + 59) / 60;
                label = getResources().getString(marketOpen ? R.string.index_next_close
                                : R.string.index_next_open,
                        minutes / 60, minutes % 60);
            }
            paint.setColor(Color.LTGRAY);
            paint.setTextSize(Const.FONT_SIZE_MIDDLE * 1.1f);
            paint.setFakeBoldText(false);
            float labelBaseline = priceBaseline + paint.getFontSpacing();
            String extendedLabel = null;
            String extendedPrice = null;
            Float extendedPriceValue = null;
            boolean fullDayLabel = false;
            if (Const.isBmnrClassSymbol(symbol)) {
                if (showOtcQuote(quote, now)) {
                    fullDayLabel = true;
                    if (quote == null || quote.fullDayPrice == null) {
                        extendedLabel = getResources().getString(activity.isBmnrRateLimited()
                                ? R.string.fullday_rate_limited
                                : quote == null && !activity.isIndexQuoteFailed()
                                ? R.string.fullday_loading : R.string.fullday_error);
                    } else {
                        int resource = activity.isBmnrRateLimited() ? R.string.fullday_price_limited
                                : activity.isIndexQuoteFailed() ? R.string.fullday_price_error
                                : R.string.fullday_price;
                        extendedPriceValue = quote.fullDayPrice;
                        extendedPrice = marketPriceFormat.format(extendedPriceValue);
                        extendedLabel = getResources().getString(resource,
                                extendedPrice,
                                formatOtcUpdateTime(activity.getOtcReceivedAt()));
                    }
                }
            }
            if (extendedLabel == null) {
                canvas.drawText(label, getWidth() - 8 * density, labelBaseline, paint);
            } else {
                float textWidth = Math.max(paint.measureText(label), paint.measureText(extendedLabel));
                float left = getWidth() - 8 * density - textWidth - 55;
                paint.setTextAlign(Paint.Align.LEFT);
                canvas.drawText(label, left, labelBaseline - 12, paint);
                float extendedBaseline = labelBaseline + paint.getFontSpacing()
                        - (fullDayLabel ? 25 : 15);
                int priceStart = extendedPrice == null ? -1 : extendedLabel.indexOf(extendedPrice);
                if (priceStart < 0) {
                    canvas.drawText(extendedLabel, left, extendedBaseline, paint);
                } else {
                    int priceEnd = priceStart + extendedPrice.length();
                    canvas.drawText(extendedLabel, 0, priceStart, left, extendedBaseline, paint);
                    Float close = quote == null || activity.isIndexQuoteFailed()
                            || activity.isBmnrRateLimited() ? null : quote.latestRegularClose(now);
                    paint.setColor(extendedPriceColor(extendedPriceValue, close));
                    canvas.drawText(extendedLabel, priceStart, priceEnd,
                            left + paint.measureText(extendedLabel, 0, priceStart),
                            extendedBaseline, paint);
                    paint.setColor(Color.LTGRAY);
                    canvas.drawText(extendedLabel, priceEnd, extendedLabel.length(),
                            left + paint.measureText(extendedLabel, 0, priceEnd),
                            extendedBaseline, paint);
                }
            }
        }
    }

    private boolean isIndexSessionOpen(YahooIndexQuote quote, long now) {
        return Const.Symbol.nikkei.toString().equals(symbol)
                ? quote.isMarketOpen(now) : UsMarketSchedule.isSessionOpen(now);
    }

    static int extendedPriceColor(Float price, Float close) {
        if (price == null || close == null || !Float.isFinite(price)
                || !Float.isFinite(close) || price <= 0 || close <= 0) {
            return Color.LTGRAY;
        }
        return price > close ? Color.GREEN : price < close ? Color.RED : Color.LTGRAY;
    }

    static boolean showOtcQuote(YahooIndexQuote market, long now) {
        return market == null || !market.isMarketOpen(now);
    }

    static String formatOtcUpdateTime(long receivedAt) {
        return formatJapaneseTime(receivedAt, "HH:mm:ss");
    }

    private static String formatJapaneseTime(long quoteTime, String pattern) {
        SimpleDateFormat time = new SimpleDateFormat(pattern, Locale.US);
        time.setTimeZone(TimeZone.getTimeZone("Asia/Tokyo"));
        return time.format(new Date(quoteTime * 1000));
    }

    static int fearGreedPriceColor(float current, String currentDate, Float previous,
                                   String previousDate, String timeframe) {
        if (previous != null && previousDate != null && Float.isFinite(current)
                && Float.isFinite(previous) && FearGreedAlignment.supports(timeframe)
                && FearGreedAlignment.isPreviousPeriod(currentDate, previousDate, timeframe)
                && Math.round(current) > Math.round(previous)) {
            return StickInfo.RISING_COLOR;
        }
        return StickInfo.FALLING_COLOR;
    }

    String getCurrentPriceText() {
        if (activity.isUsIndexSymbol()) {
            YahooIndexQuote quote = activity.getIndexQuote();
            return quote == null ? "--" : marketPriceFormat.format(quote.price);
        }
        if (stickList == null || stickList.isEmpty()) {
            return null;
        }
        float close = stickList.get(0).getClose();
        if (Const.Symbol.fng.toString().equals(symbol)) {
            return String.valueOf(Math.round(close));
        }
        if (Const.Symbol.xrp.toString().equals(symbol)) {
            return xrpPriceFormat.format(close);
        }
        if (Const.Symbol.bnbs.toString().equals(symbol)
                || Const.Symbol.ethbtc.toString().equals(symbol)) {
            return bnbsPriceFormat.format(close);
        }
        if (Const.Symbol.btc.toString().equals(symbol)
                || Const.Symbol.eth.toString().equals(symbol)
                || Const.Symbol.hype.toString().equals(symbol)) {
            return cryptoPriceFormat.format(close);
        }
        return marketPriceFormat.format(close);
    }

    private String getChartTitle() {
        String symbolText = getSymbolTitle();
        return symbolText;
    }

    private String getSymbolTitle() {
        if (Const.Symbol.btc.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_btc));
        }
        if (Const.Symbol.eth.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_eth));
        }
        if (Const.Symbol.ethbtc.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_ethbtc));
        }
        if (Const.Symbol.hype.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_hype));
        }
        if (Const.Symbol.xrp.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_xrp));
        }
        if (Const.Symbol.bnbs.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_bnbs));
        }
        if (Const.Symbol.dow.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_dow));
        }
        if (Const.Symbol.sp500.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_sp500));
        }
        if (Const.Symbol.nasdaq.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_nasdaq));
        }
        if (Const.Symbol.nikkei.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_nikkei));
        }
        if (Const.Symbol.usdx.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_dollor));
        }
        if (Const.Symbol.usbond.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_usbond));
        }
        if (Const.Symbol.bmnr.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_bmnr));
        }
        if (Const.Symbol.mstr.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_mstr));
        }
        if (Const.Symbol.xauusd.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_gold));
        }
        if (Const.Symbol.xagusd.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_silver));
        }
        if (Const.Symbol.fng.toString().equals(symbol)) {
            return replace(getResources().getString(R.string.symbol_fng));
        }
        return "";
    }

    public boolean handleSymbolTitleTap(MotionEvent event) {
        if (!isSymbolTitleHit(event)) {
            return false;
        }
        showSymbolPicker();
        return true;
    }

    public boolean isSymbolTitleHit(MotionEvent event) {
        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setTextSize(Const.Symbol.btc.toString().equals(symbol)
                ? getBtcTitleTextSize() : getTitleTextSize());
        titlePaint.setFakeBoldText(true);
        String symbolTitle = getSymbolTitle();
        Rect symbolBounds = new Rect();
        titlePaint.getTextBounds(symbolTitle, 0, symbolTitle.length(), symbolBounds);
        int[] location = new int[2];
        getLocationOnScreen(location);
        float x = event.getRawX() - location[0];
        float y = event.getRawY() - location[1];
        float density = getResources().getDisplayMetrics().density;
        float padding = 6 * density;
        if (x < 0 || x > titlePaint.measureText(symbolTitle) + padding
                || y < getTitleBaseline() + symbolBounds.top - padding
                || y > getTitleBaseline() + symbolBounds.bottom + padding) {
            return false;
        }
        return true;
    }

    private void showSymbolPicker() {
        if (symbolPopupWindow != null && symbolPopupWindow.isShowing()) {
            symbolPopupWindow.dismiss();
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        Const.Symbol selectedSymbol = Const.Symbol.valueOf(symbol);
        boolean cryptoMenu = isCryptoMenuSymbol(selectedSymbol);
        Const.Symbol[] symbols = cryptoMenu
                ? new Const.Symbol[] {Const.Symbol.btc, Const.Symbol.eth, Const.Symbol.ethbtc,
                        Const.Symbol.hype, Const.Symbol.xrp,
                        Const.Symbol.bnbs,
                        Const.Symbol.bmnr, Const.Symbol.mstr, Const.Symbol.fng}
                : new Const.Symbol[] {Const.Symbol.dow, Const.Symbol.sp500,
                        Const.Symbol.nasdaq, Const.Symbol.usdx, Const.Symbol.usbond,
                        Const.Symbol.nikkei};
        // 排除当前选中的品种，保持原有的菜单内容
        List<Const.Symbol> otherSymbols = new ArrayList<>();
        for (Const.Symbol optionSymbol : symbols) {
            if (optionSymbol != selectedSymbol) {
                otherSymbols.add(optionSymbol);
            }
        }
        Paint optionPaint = createMenuTextPaint();
        int width = 0;
        for (Const.Symbol optionSymbol : otherSymbols) {
            width = Math.max(width, (int) Math.ceil(optionPaint.measureText(
                    getSymbolLabel(optionSymbol))));
        }
        width += (int) (8 * density);
        final int itemSpacing = 50;
        final int symbolCount = otherSymbols.size();
        final String[] labels = new String[symbolCount];
        final Rect[] labelBounds = new Rect[symbolCount];
        final int[] labelTops = new int[symbolCount];
        int popupHeight = 0;
        for (int i = 0; i < symbolCount; i++) {
            labels[i] = getSymbolLabel(otherSymbols.get(i));
            labelBounds[i] = new Rect();
            optionPaint.getTextBounds(labels[i], 0, labels[i].length(), labelBounds[i]);
            labelTops[i] = popupHeight;
            popupHeight += labelBounds[i].height() + itemSpacing;
        }
        popupHeight -= itemSpacing;
        final Paint menuPaint = createMenuTextPaint();
        menuPaint.setColor(getTextColor());
        View options = new View(getContext()) {
            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                for (int i = 0; i < labels.length; i++) {
                    canvas.drawText(labels[i], 0, labelTops[i] - labelBounds[i].top,
                            menuPaint);
                }
            }

            @Override
            public boolean onTouchEvent(MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_UP) {
                    // 每个选项的可点区域延伸到相邻选项间隔的中线，整行宽度都有效
                    for (int i = 0; i < labels.length; i++) {
                        float top = i == 0 ? Float.NEGATIVE_INFINITY
                                : labelTops[i] - itemSpacing / 2f;
                        float bottom = i == labels.length - 1 ? Float.POSITIVE_INFINITY
                                : labelTops[i] + labelBounds[i].height() + itemSpacing / 2f;
                        if (event.getY() >= top && event.getY() <= bottom) {
                            symbolPopupWindow.dismiss();
                            activity.selectSymbol(otherSymbols.get(i));
                            return true;
                        }
                    }
                }
                return true;
            }
        };
        symbolPopupWindow = new PopupWindow(
                options, width, popupHeight, true);
        symbolPopupWindow.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        symbolPopupWindow.setOutsideTouchable(true);
        symbolPopupWindow.setElevation(0);
        int[] location = new int[2];
        getLocationOnScreen(location);
        int popupTop = Math.max(0, location[1] + (int) getTitleBaseline()
                + getTitleBounds().bottom + itemSpacing);
        symbolPopupWindow.showAtLocation(this, Gravity.TOP | Gravity.LEFT,
                location[0], popupTop);
    }

    private String getSymbolLabel(Const.Symbol optionSymbol) {
        switch (optionSymbol) {
            case btc:
                return getResources().getString(R.string.symbol_btc);
            case eth:
                return getResources().getString(R.string.symbol_eth);
            case ethbtc:
                return getResources().getString(R.string.symbol_ethbtc);
            case hype:
                return getResources().getString(R.string.symbol_hype);
            case xrp:
                return getResources().getString(R.string.symbol_xrp);
            case bnbs:
                return getResources().getString(R.string.symbol_bnbs);
            case fng:
                return getResources().getString(R.string.symbol_fng);
            case dow:
                return replace(getResources().getString(R.string.symbol_dow));
            case sp500:
                return replace(getResources().getString(R.string.symbol_sp500));
            case nasdaq:
                return replace(getResources().getString(R.string.symbol_nasdaq));
            case nikkei:
                return replace(getResources().getString(R.string.symbol_nikkei));
            case usdx:
                return replace(getResources().getString(R.string.symbol_dollor));
            case usbond:
                return replace(getResources().getString(R.string.symbol_usbond));
            case bmnr:
                return replace(getResources().getString(R.string.symbol_bmnr));
            case mstr:
                return replace(getResources().getString(R.string.symbol_mstr));
            case xauusd:
                return replace(getResources().getString(R.string.symbol_gold));
            case xagusd:
                return replace(getResources().getString(R.string.symbol_silver));
            default:
                throw new IllegalArgumentException("Unsupported symbol: " + optionSymbol);
        }
    }

    private boolean isCryptoMenuSymbol(Const.Symbol target) {
        return target == Const.Symbol.btc || target == Const.Symbol.eth
                || target == Const.Symbol.ethbtc || target == Const.Symbol.hype
                || target == Const.Symbol.xrp
                || target == Const.Symbol.bnbs
                || Const.isBmnrClassSymbol(target.toString()) || target == Const.Symbol.fng;
    }

    /* 单击事件，由Activity转发事件；恐慌指数/Z-Score/Trend Scalp面板下点击不切换 */
    public void onSingleTapConfirmed(MotionEvent e) {
        if (isIndicatorPanel()) {
            return;
        }
        if (isTrendMode()) {
            // 全屏Trend点击后返回MACD+Trend组合画面
            activity.macd = Const.Macd.MacdTrend.toString();
            activity.showUI();
            return;
        }
        int[] location = new int[2];
        getLocationOnScreen(location);
        float localY = e.getRawY() - location[1];
        if (isMacdTrendMode()) {
            // 组合画面：点击上半显示Trend Scalp，点击下半显示MACD
            macdExpandedFromTrend = localY >= macdSplitY();
            activity.macd = (macdExpandedFromTrend ? Const.Macd.Single : Const.Macd.Trend).toString();
            activity.showUI();
            return;
        }
        if (isBothMode()) {
            activity.macd = modeAfterTap(macdType, localY, macdSplitY());
            activity.showUI();
            return;
        }
        if (macdExpandedFromTrend && Const.Macd.Single.toString().equals(macdType)) {
            macdExpandedFromTrend = false;
            activity.macd = Const.Macd.MacdTrend.toString();
            activity.showUI();
            return;
        }
        activity.macd = modeAfterTap(macdType, localY, macdSplitY());
        activity.showUI();
    }

    static String modeAfterTap(String currentMode, float localY, int height) {
        return modeAfterTap(currentMode, localY, height / 2f);
    }

    static String modeAfterTap(String currentMode, float localY, float splitY) {
        if (Const.Macd.Both.toString().equals(currentMode)) {
            return (localY < splitY ? Const.Macd.KDJ : Const.Macd.Single).toString();
        }
        return Const.Macd.Both.toString();
    }

    /* タッチ箇所の価格と日付を描く */
    private void drawTouchedLine(Canvas canvas) {
        if (touchPoint == null) {
            return;
        }
        Paint paint = new Paint();
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeWidth(2);
        paint.setColor(getTextColor());
        paint.setTextSize(Const.FONT_SIZE);
        if (touchedDate != null) {
            canvas.drawLine(touchPoint.x, 0, touchPoint.x, getHeight(), paint);
        }
        if (zScorePanel) {
            float y = touchPoint.y - comnInfo.getStickHeight();
            if (fearGreedBottom() > fearGreedTop()
                    && y >= fearGreedTop() && y <= fearGreedBottom()) {
                float value = IndicatorAxis.valueForY(y, Z_AXIS_MIN, Z_AXIS_MAX, fearGreedTop(),
                        fearGreedBottom(), activity.isPriceAxisInverted());
                String text = formatZScore(value);
                paint.setTextSize(Const.FONT_SIZE_LARGE);
                paint.setFakeBoldText(true);
                drawTouchedRightValue(canvas, paint, text, y,
                        horizontalValueBaseline(paint, text, y, fearGreedTop()));
            }
        } else if (fearGreedPanel) {
            float y = touchPoint.y - comnInfo.getStickHeight();
            if (fearGreedBottom() > fearGreedTop()
                    && y >= fearGreedTop() && y <= fearGreedBottom()) {
                float value = IndicatorAxis.valueForY(y, 0, 100, fearGreedTop(),
                        fearGreedBottom(), activity.isPriceAxisInverted());
                String text = String.format(Locale.US, "%.1f", value);
                paint.setTextSize(Const.FONT_SIZE_LARGE);
                paint.setFakeBoldText(true);
                drawTouchedRightValue(canvas, paint, text, y,
                        horizontalValueBaseline(paint, text, y, fearGreedTop()));
            }
        } else {
            drawKdjTouchedValue(canvas, paint);
            drawMacdTouchedValue(canvas, paint);
            if (isMacdTrendMode() || isTrendMode()) {
                drawTrendTouchedValue(canvas, paint);
            }
        }
    }

    /* MACD+Trend 组合画面下，长按显示 Trend Scalp 上半区的数值 */
    private void drawTrendTouchedValue(Canvas canvas, Paint paint) {
        float top = trendBandTop();
        float bottom = trendBandBottom();
        float y = touchPoint.y - comnInfo.getStickHeight();
        if (bottom <= top || y < top || y > bottom) {
            return;
        }
        float value = IndicatorAxis.valueForY(y, -TREND_SCALP_LIMIT, TREND_SCALP_LIMIT,
                top, bottom, activity.isPriceAxisInverted());
        String text = String.format(Locale.US, "%.1f", value);
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setFakeBoldText(true);
        drawTouchedRightValue(canvas, paint, text, y,
                horizontalValueBaseline(paint, text, y, top));
    }

    /* Trend Scalp 区域：单独时与恐慌图标边界一致；组合时位于上半区 */
    private float trendBandTop() {
        return fearGreedTop();
    }

    private float trendBandBottom() {
        return isMacdTrendMode() ? macdSplitY() : fearGreedBottom();
    }

    /* MACD(单独/下半区)模式下，长按显示该位置的数值 */
    private void drawMacdTouchedValue(Canvas canvas, Paint paint) {
        if (!(Const.Macd.Single.toString().equals(macdType) || isBothMode() || isMacdTrendMode())
                || comnInfo == null || macdList == null || macdList.isEmpty()
                || macdList.get(0).getAbsMaxValue() <= 0) {
            return;
        }
        float panelY = touchPoint.y - comnInfo.getStickHeight() - macdOffsetY();
        if (panelY < macdBandTop() || panelY > macdPanelHeight()) {
            return;
        }
        float y = panelY + macdOffsetY();
        String text = formatMacdValue(macdValueAt(panelY));
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setFakeBoldText(true);
        float limit = isBothMode() || isMacdTrendMode() ? macdBandTop() : getTitleBaseline() + 6;
        float baseline = horizontalValueBaseline(paint, text, y, limit);
        drawTouchedRightValue(canvas, paint, text, y, baseline);
    }

    /* KDJ模式下，长按显示该位置的数值 */
    private void drawKdjTouchedValue(Canvas canvas, Paint paint) {
        if (!isKdjMode() || comnInfo == null) {
            return;
        }
        float y = touchPoint.y - comnInfo.getStickHeight();
        if (y < kdjTop() || y > (isBothMode() ? macdSplitY() : fearGreedBottom())) {
            return;
        }
        float top = kdjTop();
        float bottom = kdjBottom();
        if (bottom <= top) {
            return;
        }
        float value = KdjCalculator.axisValue(y, top, bottom, activity.isPriceAxisInverted());
        String text = String.format(Locale.US, "%.1f", value);
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setFakeBoldText(true);
        float baseline = horizontalValueBaseline(paint, text, y, getTitleBaseline() + 6);
        drawTouchedRightValue(canvas, paint, text, y, baseline);
    }

    private float horizontalValueBaseline(Paint paint, String text, float y, float topLimit) {
        Paint.FontMetrics fm = paint.getFontMetrics();
        Rect textBounds = new Rect();
        paint.getTextBounds(text, 0, text.length(), textBounds);
        float gap = 4 + (textBounds.top - fm.ascent);
        float baseline = y - gap;
        return baseline + fm.ascent < topLimit ? y + gap - textBounds.top : baseline;
    }

    private float getValueTextRight() {
        return getWidth() - 4 * getResources().getDisplayMetrics().density;
    }

    private void drawRightValue(Canvas canvas, Paint paint, String text, float baseline) {
        Paint.Align previousAlign = paint.getTextAlign();
        paint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(text, getValueTextRight(), baseline, paint);
        paint.setTextAlign(previousAlign);
    }

    private void drawTouchedRightValue(Canvas canvas, Paint paint, String text,
                                       float y, float baseline) {
        canvas.drawLine(0, y, getWidth(), y, paint);
        drawRightValue(canvas, paint, text, baseline);
    }

    /* 去掉换行符 */
    private String replace(String in) {
        return in.replaceAll("\\n","");
    }

    public void setTouchPoint(Point touchPoint) {
        this.touchPoint = touchPoint;
    }

    public void setTouchedDate(String date) {
        this.touchedDate = date;
    }
}
