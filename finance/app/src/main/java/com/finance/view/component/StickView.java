package com.finance.view.component;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import com.finance.common.Const;
import com.finance.view.ChartActivity;
import com.finance.view.component.stick.AverageTrend;
import com.finance.view.component.stick.BollingerBandsCalculator;
import com.finance.view.component.stick.ComnInfo;
import com.finance.view.component.stick.DrawingXPosition;
import com.finance.view.component.stick.IndicatorControlLayout;
import com.finance.view.component.stick.LineSelectionGesture;
import com.finance.view.component.stick.ParabolicSarCalculator;
import com.finance.view.component.stick.PriceAxisPan;
import com.finance.view.component.stick.SharinganShape;
import com.finance.view.component.stick.StickInfo;
import com.finance.view.component.stick.TdSequentialCalculator;
import com.finance.view.component.trendline.RayGeometry;
import com.finance.view.component.trendline.TrendLine;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.TimeZone;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StickView extends View {

    private static final int SNAP_DISTANCE = 50;
    private static final int NO_X = Integer.MIN_VALUE;
    private static final long NO_TIME = Long.MIN_VALUE;

    private ChartActivity activity;
    // 共通情報
    private ComnInfo comnInfo;
    // ローソク線の情報
    private List<StickInfo> stickList;
    // 10日移動平均線
    private List<Point> average10;
    // 20日移動平均線
    private List<Point> average20;
    // 50日移動平均線
    private List<Point> average50;
    // 200日移動平均線
    private List<Point> average200;
    // 350日移動平均線
    private List<Point> average350;
    // 各均线（10/20/50/200/350）的方向
    private final int[] averageDirections = new int[AVERAGE_PERIODS.length];
    // Parabolic SAR values aligned with the candle list
    private Map<String, Float> sarValuesByDate = new HashMap<>();
    private BollingerBandsCalculator.Bands[] bollingerBands = new BollingerBandsCalculator.Bands[0];
    private static final int BOLL_MIDDLE_COLOR = Color.YELLOW;
    private static final int BOLL_OUTER_COLOR = Const.BOLL_OUTER_COLOR;
    private static final String[] INDICATOR_LABELS = {"10", "20", "50", "200", "350", "SAR", "BOLL", "TD"};
    public static final int AVERAGE_COUNT = 5;
    private static final int[] AVERAGE_PERIODS = {10, 20, 50, 200, 350};
    public static final int SAR_CONTROL = 5;
    public static final int BOLL_CONTROL = 6;
    public static final int TD_CONTROL = 7;
    private static final float TD_LABEL_OFFSET_X = -12f;
    private static final float TD_LABEL_OFFSET_Y = 1f;
    // 隐藏/显示所有画线和均线的眼睛图标，画在均线数字的左侧
    public static final int EYE_CONTROL = 8;
    // 控件在一行中的位置：眼睛(0)、均线等标签(1~8)
    private static final int EYE_POSITION = 0;
    // 画面表示最大のローソクの数
    private int maxStickCount;
    // 对小数四舍五入
    private final DecimalFormat digitFormat = new DecimalFormat(
            "#.###", DecimalFormatSymbols.getInstance(Locale.US));
    private final DecimalFormat btcDigitFormat = new DecimalFormat(
            "#0.00", DecimalFormatSymbols.getInstance(Locale.US));
    private final DecimalFormat xrpDigitFormat = new DecimalFormat(
            "#0.0000", DecimalFormatSymbols.getInstance(Locale.US));
    private final DecimalFormat bnbsDigitFormat = new DecimalFormat(
            "#0.00000", DecimalFormatSymbols.getInstance(Locale.US));
    // タッチ箇所
    private Point touchPoint;
    // 編集モードの押下ポイント
    private Point downPoint;
    // 編集モードの当面ポイント
    private Point currentPoint;
    // タッチ箇所の日付
    private String touchedDate;
    // タッチ位置の価格
    private Float currentValue;
    // 编辑中趋势线
    private TrendLine editLine;
    private int selectedLineId = -1;
    private Point selectionDownPoint;
    private boolean selectionMoved;
    private boolean selectedLineBlocksDrawing;
    private boolean ignoreGesture;
    // 正在调整宽度的通道线及当前偏移（像素）
    private TrendLine channelLine;
    private float channelOffsetPx;
    private boolean channelMove;
    // 最近一次点击新建水平线的时间与当时的线条数，用于双击时撤销这条新线
    private static final int WAVE_POINT_COUNT = 23;
    private int editGrabDx;
    private int editGrabDy;
    private static final int WAVE_HOLD_MS = 1000;
    private boolean waveGesture;
    private Point loupeFocus;
    private boolean loupeOnRight;
    private Bitmap loupeBitmap;
    private Canvas loupeCanvas;
    private TrendLine waveEditLine;
    private int waveEditIndex;
    private Point waveHoldAnchor;
    // 点击时手指的自然抖动范围，小于此距离不当作拖动
    private static final int TAP_SLOP_PX = 30;
    private static final float CIRCLE_RADIUS_PX = 20f;
    private float channelStartOffsetPx;
    // 区间：圆圈命中半径与圆圈绘制半径（dp），区间背景透明度
    private static final int RANGE_FILL_ALPHA = 0x33;
    private static final int RANGE_EDGE_ALPHA = 0x80;
    // 正在拖动的区间；拖动圆圈时只改另一边，拖动区间内部时整体平移
    private TrendLine rangeLine;
    private int rangeDownY;
    private int rangeCurrentY;
    private static final float[] FIB_LEVELS = {0f, 0.236f, 0.382f, 0.5f, 0.618f, 0.786f, 1f};
    private static final float FNG_AXIS_MAX = 100f;
    private static final float FNG_AXIS_MIN = 0f;
    private List<TrendLine> trendLines = new ArrayList<>();
    private List<StickInfo> tdHistorySource;
    private Map<String, int[]> tdCountsByDate = Collections.emptyMap();
    private boolean tdSequentialEnabled;

    public StickView(Context context) {
        super(context);
        // 背景色
        super.setBackgroundColor(Color.BLACK);
        // 画面対象
        this.activity = (ChartActivity)context;
    }

    /* ローソク足のデータを設定し、自動計算させる */
    public void setData(ComnInfo comnInfo, List<StickInfo> stickList,
                        List<TrendLine> trendLines, List<StickInfo> tdHistory) {
        this.comnInfo = comnInfo;
        this.stickList = stickList;
        this.trendLines = trendLines;
        this.tdSequentialEnabled = tdHistory != null;
        if (selectedLineId != -1 && getSelectedLine() == null) {
            selectedLineId = -1;
        }
        this.average10 = new ArrayList<>();
        this.average20 = new ArrayList<>();
        this.average50 = new ArrayList<>();
        this.average200 = new ArrayList<>();
        this.average350 = new ArrayList<>();
        this.calculate(this.stickList);
        this.calAverageLine(this.stickList, average10, 10);
        this.calAverageLine(this.stickList, average20, 20);
        this.calAverageLine(this.stickList, average50, 50);
        this.calAverageLine(this.stickList, average200, 200);
        this.calAverageLine(this.stickList, average350, 350);
        this.calculateAverageDirections();
        this.calculateSar(this.stickList);
        float[] closes = new float[this.stickList.size()];
        for (int i = 0; i < closes.length; i++) {
            closes[i] = this.stickList.get(i).getClose();
        }
        this.bollingerBands = BollingerBandsCalculator.calculate(closes);
        this.calTDtdSequential(tdHistory);
    }

    private void calculateSar(List<StickInfo> sticks) {
        List<Float> sarValues = ParabolicSarCalculator.calculate(sticks);
        sarValuesByDate = new HashMap<>();
        for (int i = 0; i < sticks.size(); i++) {
            String date = sticks.get(i).getDate();
            if (date != null) {
                sarValuesByDate.put(date, sarValues.get(i));
            }
        }
    }

    public void setSarHistory(List<StickInfo> sticks) {
        calculateSar(sticks);
    }

    /* ローソク足の自身情報を計算 */
    public void calculate(List<StickInfo> stickList) {
        // 最大値
        float maxValue = 0.0f;
        // 最小値
        float minValue = 0.0f;
        // 画面表示最大のローソクの数
        this.maxStickCount = comnInfo.getMaxStickCount(stickList.size());
        // 画面表示最大値と最小値を計算、表示可能なローソクのみを統計
        for (int i = 0; i < maxStickCount; i++) {
            StickInfo stickInfo = stickList.get(i);
            float low = stickInfo.getLow();
            float high = stickInfo.getHigh();
            if (minValue == 0) {
                minValue = low;
            } else {
                minValue = minValue <= low ? minValue : low;
            }
            if (maxValue == 0) {
                maxValue = high;
            } else {
                maxValue = maxValue >= high ? maxValue : high;
            }
        }
        // 贪婪恐慌指数固定为0-100的纵轴，上下各留一点空白
        if (activity.isFearGreedSymbol()) {
            maxValue = FNG_AXIS_MAX;
            minValue = FNG_AXIS_MIN;
        }
        float dataMax = maxValue;
        float dataMin = minValue;
        // 上下缩放：以价格区间中点为中心缩放显示范围，大于1时K线变矮，小于1时K线变高
        float zoom = activity.getPriceZoom();
        if (zoom != 1f && !activity.isFearGreedSymbol() && maxValue > minValue) {
            float mid = (maxValue + minValue) / 2f;
            float half = (maxValue - minValue) / 2f * zoom;
            maxValue = mid + half;
            minValue = mid - half;
        }
        float shift = PriceAxisPan.priceShift(activity.getPricePan(), minValue, maxValue);
        maxValue += shift;
        minValue += shift;
        // ローソク足に計算値を設定し、ローソク自身情報も計算
        for (int i = 0; i < maxStickCount; i++) {
            // ローソク足
            StickInfo stickInfo = stickList.get(i);
            // 表示番号設定（左から計算）
            stickInfo.setIndex(maxStickCount - i);
            // 最大上限値
            stickInfo.setMaxValue(maxValue);
            // 最小下限値
            stickInfo.setMinValue(minValue);
            stickInfo.setPriceAxisInverted(activity.isPriceAxisInverted());
            // 最大値ローソク足のフラグを設定
            if (stickInfo.getHigh() == dataMax) {
                stickInfo.setIsMaxValueStick(true);
            }
            // 最小値ローソク足のフラグを設定
            if (stickInfo.getLow() == dataMin) {
                stickInfo.setIsMinValueStick(true);
            }
            // ローソク足自身情報を計算
            stickInfo.calculate();
        }
    }

    /* 移動平均線計算 */
    public void calAverageLine(List<StickInfo> stickList, List<Point> averageList, int average) {
        int size = stickList.size() - average;
        StickInfo stickInfo;
        float averageValue;
        Point point = null;
        for (int i = 0; i < size; i++) {
            float averageClose = 0.0f;
            for (int j = i; j < i + average; j++) {
                point = new Point();
                stickInfo = stickList.get(j);
                averageClose = averageClose + stickInfo.getClose();
            }
            stickInfo = stickList.get(i);
            averageValue = averageClose / average;
            point.y = stickInfo.getYPoint(averageValue);
            point.x = stickInfo.getLineRect().centerX();
            averageList.add(point);
        }
    }

    /* TD序列 */
    private void calTDtdSequential(List<StickInfo> history) {
        if (history == null || history.isEmpty()) {
            tdHistorySource = null;
            tdCountsByDate = Collections.emptyMap();
        } else if (tdHistorySource != history) {
            float[] closes = new float[history.size()];
            float[] highs = new float[history.size()];
            float[] lows = new float[history.size()];
            for (int i = 0; i < history.size(); i++) {
                StickInfo stick = history.get(i);
                closes[i] = stick.getClose();
                highs[i] = stick.getHigh();
                lows[i] = stick.getLow();
            }
            TdSequentialCalculator.Result result = TdSequentialCalculator.calculate(
                    closes, highs, lows, history.size());
            Map<String, int[]> countsByDate = new HashMap<>();
            for (int i = 0; i < history.size(); i++) {
                String date = history.get(i).getDate();
                if (date != null) {
                    countsByDate.put(date, new int[] {
                            result.setupCounts[i], result.countdownCounts[i]});
                }
            }
            tdHistorySource = history;
            tdCountsByDate = countsByDate;
        }

        for (StickInfo stick : stickList) {
            int[] counts = stick.getDate() == null ? null : tdCountsByDate.get(stick.getDate());
            int setupCount = counts == null ? 0 : counts[0];
            int countdownCount = counts == null ? 0 : counts[1];
            stick.setTdSequentialUp(Math.max(0, setupCount));
            stick.setTdSequentialDown(Math.max(0, -setupCount));
            stick.setTdCountdownUp(Math.max(0, countdownCount));
            stick.setTdCountdownDown(Math.max(0, -countdownCount));
        }
    }

    public void onTouchEvent(int action, Point point) {
        if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)
                && loupeFocus != null) {
            // 无论手势走哪条分支，抬手都要收起放大镜
            loupeFocus = null;
            invalidate();
        }
        if (action == MotionEvent.ACTION_DOWN) {
            ignoreGesture = point.y < 0 || point.y >= comnInfo.getStickHeight();
            if (ignoreGesture) {
                return;
            }
            TrendLine range = findRangeTouch(point);
            if (range != null) {
                rangeLine = range;
                rangeDownY = point.y;
                rangeCurrentY = point.y;
                invalidate();
                return;
            }
            selectionDownPoint = new Point(point);
            selectionMoved = false;
            boolean wavePoint = this.hitWavePoint(point);
            editGrabDx = 0;
            editGrabDy = 0;
            if (wavePoint) {
                List<Point> pixels = this.getWavePixels(waveEditLine.getWavePoints());
                if (pixels != null && waveEditIndex < pixels.size()) {
                    editGrabDx = pixels.get(waveEditIndex).x - point.x;
                    editGrabDy = pixels.get(waveEditIndex).y - point.y;
                }
            }
            TrendLine selected = getSelectedLine();
            TrendLine circle = selected == null ? findCircle(point) : null;
            boolean onSelected = selected != null
                    && getLineDistance(selected, point) <= Const.EDIT_DISTANCE;
            selectedLineBlocksDrawing = !LineSelectionGesture.canStartDrawing(
                    selected != null, onSelected || wavePoint);
            if (selectedLineBlocksDrawing) {
                waveGesture = false;
                return;
            }
            waveGesture = wavePoint || (circle == null && isWaveType(activity.getTrendLineType())
                    && !onSelected);
        }
        if (rangeLine != null) {
            onRangeTouch(action, point);
            return;
        }
        if (ignoreGesture || selectionDownPoint == null) {
            return;
        }
        if (action == MotionEvent.ACTION_MOVE
                && getDistance(selectionDownPoint, point) > TAP_SLOP_PX) {
            selectionMoved = true;
        }
        if (action == MotionEvent.ACTION_UP
                && (channelLine == null || channelLine.getType() != TrendLine.TYPE_CIRCLE)
                && LineSelectionGesture.isTap(selectionMoved,
                getDistance(selectionDownPoint, point), TAP_SLOP_PX,
                editLine != null || channelLine != null || waveEditLine != null,
                4 * getResources().getDisplayMetrics().density)) {
            TrendLine hit = findSelectableLine(point);
            if (hit != null || selectedLineId != -1) {
                selectedLineId = hit == null ? -1 : hit.getId();
                cancelDrawingGesture();
                invalidate();
                return;
            }
        }
        if (selectedLineBlocksDrawing) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                selectedLineBlocksDrawing = false;
                selectionDownPoint = null;
            }
            return;
        }
        updateLoupe(action, point);
        if (waveGesture) {
            if (action == MotionEvent.ACTION_CANCEL) {
                cancelDrawingGesture();
                return;
            }
            this.onWaveTouch(action, point);
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                waveGesture = false;
                selectionDownPoint = null;
                selectedLineBlocksDrawing = false;
            }
            return;
        }
        activity.getWaveDraft().clear();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                this.editLine = this.getEditLine(point);
                this.channelLine = editLine == null && getSelectedLine() == null
                        ? findCircle(point) : null;
                if (editLine == null && channelLine == null) {
                    this.channelLine = this.getChannelLine(point);
                }
                this.channelOffsetPx = channelLine == null ? 0 : this.getChannelOffsetPx(channelLine);
                this.channelStartOffsetPx = channelOffsetPx;
                this.channelMove = channelLine != null
                        && (channelLine.getType() != TrendLine.TYPE_CHANNEL
                        || this.isOnChannelBase(channelLine, point));
                this.currentPoint = null;
                if (editLine != null) {
                    Point end = editLine.getEidtPoint() == 1
                            ? this.getLinePoint(editLine, 0)
                            : this.getLinePoint(editLine, 1);
                    if (end != null) {
                        editGrabDx = end.x - point.x;
                        editGrabDy = end.y - point.y;
                    }
                }
                this.downPoint = editLine == null && channelLine == null
                        ? this.snap(point) : point;
                break;
            case MotionEvent.ACTION_MOVE:
                if (this.channelLine != null) {
                    if (!channelMove) {
                        // 以按下时的间距为起点按位移调整，避免线跳到手指位置
                        this.channelOffsetPx = channelStartOffsetPx + (point.y - downPoint.y);
                    }
                    this.currentPoint = point;
                    break;
                }
                if (this.editLine != null && editLine.getType() != TrendLine.TYPE_HORIZONTAL) {
                    Point fixed = editLine.getEidtPoint() == 1
                            ? this.getLinePoint(editLine, 1)
                            : this.getLinePoint(editLine, 0);
                    if (fixed != null) {
                        this.downPoint = fixed;
                    }
                }
                this.currentPoint = this.snap(editLine != null ? this.grabbed(point) : point);
                break;
            case MotionEvent.ACTION_UP:
                if (channelLine != null && currentPoint != null) {
                    currentPoint = point;
                    if (!channelMove) {
                        channelOffsetPx = channelStartOffsetPx + (point.y - downPoint.y);
                    }
                } else if (editLine != null && currentPoint != null
                        && editLine.getType() != TrendLine.TYPE_HORIZONTAL) {
                    Point fixed = editLine.getEidtPoint() == 1
                            ? this.getLinePoint(editLine, 1)
                            : this.getLinePoint(editLine, 0);
                    if (fixed != null) {
                        downPoint = fixed;
                        currentPoint = this.snap(this.grabbed(point));
                    }
                }
                if (channelLine != null) {
                    if (currentPoint != null) {
                        if (channelMove) {
                            this.saveChannelMove();
                        } else {
                            this.saveChannelOffset();
                        }
                    }
                    channelMove = false;
                    channelLine = null;
                    downPoint = null;
                    currentPoint = null;
                    editLine = null;
                    selectionDownPoint = null;
                    selectedLineBlocksDrawing = false;
                    break;
                }
                int activeType = editLine != null ? editLine.getType()
                        : activity.getTrendLineType();
                if (downPoint != null && editLine == null
                        && (activeType == TrendLine.TYPE_HORIZONTAL
                        || activeType == TrendLine.TYPE_VERTICAL
                        || activeType == TrendLine.TYPE_CIRCLE
                        || activeType == TrendLine.TYPE_RANGE)) {
                    // 单点图形支持直接点击创建；区间拖动距离很小时同样视为点击
                    boolean tap = currentPoint == null || (activeType == TrendLine.TYPE_RANGE
                            && Math.abs(currentPoint.y - downPoint.y) <= TAP_SLOP_PX);
                    if (tap) {
                        currentPoint = downPoint;
                    }
                    this.saveTrendLine();
                } else if (downPoint != null && currentPoint != null) {
                    int length = this.getDistance(downPoint, currentPoint);
                    if ((editLine != null && length > 0)
                            || (editLine == null && length > 120) || (editLine != null
                            && (editLine.getType() == TrendLine.TYPE_HORIZONTAL
                            || editLine.getType() == TrendLine.TYPE_VERTICAL))) {
                        this.saveTrendLine();
                    }
                }
                downPoint = null;
                currentPoint = null;
                editLine = null;
                selectionDownPoint = null;
                break;
            case MotionEvent.ACTION_CANCEL:
                cancelDrawingGesture();
                break;
        }
    }

    public boolean hasSelectedLine() {
        return getSelectedLine() != null;
    }

    public void clearLineSelection() {
        selectedLineId = -1;
        cancelDrawingGesture();
        invalidate();
    }

    private void cancelDrawingGesture() {
        waveHandler.removeCallbacks(waveHoldTask);
        activity.getWaveDraft().clear();
        waveGesture = false;
        waveEditLine = null;
        editLine = null;
        channelLine = null;
        channelMove = false;
        downPoint = null;
        currentPoint = null;
        selectionDownPoint = null;
        selectedLineBlocksDrawing = false;
    }

    private TrendLine getSelectedLine() {
        for (TrendLine line : trendLines) {
            if (line.getId() == selectedLineId) {
                return line;
            }
        }
        return null;
    }

    private TrendLine findSelectableLine(Point point) {
        TrendLine nearest = null;
        double best = Const.EDIT_DISTANCE;
        for (TrendLine line : trendLines) {
            if (line.getType() == TrendLine.TYPE_CIRCLE) {
                continue;
            }
            double distance = getLineDistance(line, point);
            if (distance <= best) {
                nearest = line;
                best = distance;
            }
        }
        return nearest;
    }

    private TrendLine findCircle(Point point) {
        TrendLine nearest = null;
        double best = 8 * getResources().getDisplayMetrics().density;
        for (TrendLine line : trendLines) {
            if (line.getType() != TrendLine.TYPE_CIRCLE) {
                continue;
            }
            double distance = getLineDistance(line, point);
            if (distance <= best) {
                nearest = line;
                best = distance;
            }
        }
        return nearest;
    }

    public boolean isUnselectedCircleHit(Point point) {
        return getSelectedLine() == null && findCircle(point) != null;
    }

    /*
     * 五浪：按下后拖动画折线，手指停顿1秒固定当前端点并继续拖动画下一段；
     * 松手即结束，不足22浪（23点）也保存，末端加箭头。
     * 保存后的折线可拖动任一端点编辑。
     */
    private void onWaveTouch(int action, Point point) {
        List<Object[]> draft = activity.getWaveDraft();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                editLine = null;
                channelLine = null;
                downPoint = point;
                currentPoint = waveEditLine != null ? null : this.snap(point);
                waveHoldAnchor = null;
                break;
            case MotionEvent.ACTION_MOVE:
                if (downPoint == null) {
                    break;
                }
                currentPoint = this.snap(waveEditLine != null ? this.grabbed(point) : point);
                if (waveEditLine == null && (waveHoldAnchor == null
                        || this.getDistance(waveHoldAnchor, point) > TAP_SLOP_PX)) {
                    waveHoldAnchor = point;
                    waveHandler.removeCallbacks(waveHoldTask);
                    waveHandler.postDelayed(waveHoldTask, WAVE_HOLD_MS);
                }
                break;
            case MotionEvent.ACTION_UP:
                waveHandler.removeCallbacks(waveHoldTask);
                waveHoldAnchor = null;
                if (downPoint != null) {
                    if (waveEditLine != null) {
                        if (currentPoint != null) {
                            currentPoint = this.snap(this.grabbed(point));
                        }
                        this.saveWaveEdit();
                    } else {
                        boolean moved = currentPoint != null
                                && this.getDistance(downPoint, currentPoint) > TAP_SLOP_PX;
                        Point target = currentPoint != null ? currentPoint : this.snap(downPoint);
                        if (draft.isEmpty() && moved) {
                            this.commitWavePoint(this.snap(downPoint));
                        }
                        if (!draft.isEmpty() && this.isFarFromLastWavePoint(target)) {
                            this.commitWavePoint(target);
                        }
                        // 松手即结束：不足五浪也保存，末端加箭头
                        this.finishWave();
                    }
                }
                waveEditLine = null;
                downPoint = null;
                currentPoint = null;
                break;
            default:
                break;
        }
    }

    private final Handler waveHandler = new Handler(Looper.getMainLooper());
    private final Runnable waveHoldTask = new Runnable() {
        @Override
        public void run() {
            if (waveEditLine != null || downPoint == null || currentPoint == null) {
                return;
            }
            List<Object[]> draft = activity.getWaveDraft();
            if (draft.isEmpty()) {
                if (getDistance(downPoint, currentPoint) <= TAP_SLOP_PX) {
                    return;
                }
                commitWavePoint(snap(downPoint));
            }
            if (isFarFromLastWavePoint(currentPoint)) {
                commitWavePoint(currentPoint);
                activity.showUI();
            }
        }
    };

    private boolean isFarFromLastWavePoint(Point p) {
        List<Object[]> draft = activity.getWaveDraft();
        if (draft.isEmpty()) {
            return true;
        }
        Object[] last = draft.get(draft.size() - 1);
        Point lastPixel = this.getVirtualPoint((String) last[0], (Float) last[1],
                last.length > 2 ? (Float) last[2] : 0f);
        return lastPixel == null || this.getDistance(lastPixel, p) > TAP_SLOP_PX;
    }

    private static boolean isWaveType(int type) {
        return type == TrendLine.TYPE_WAVE;
    }

    private void commitWavePoint(Point p) {
        List<Object[]> draft = activity.getWaveDraft();
        draft.add(this.getDrawingPoint(p));
        if (draft.size() >= WAVE_POINT_COUNT) {
            this.finishWave();
        }
    }

    /* 保存当前折线（不足五浪时也保存，末端带箭头） */
    private void finishWave() {
        List<Object[]> draft = activity.getWaveDraft();
        if (draft.size() >= 2) {
            TrendLine trendLine = new TrendLine();
            trendLine.setSymbol(activity.getSymbol());
            trendLine.setTimeFrame(activity.getTrendLineTimeFrame());
            trendLine.setType(TrendLine.TYPE_WAVE);
            trendLine.setColor(activity.getTrendLineColor());
            trendLine.setWavePoints(draft);
            draft.clear();
            saveAndSelectNewLine(trendLine);
        }
        draft.clear();
        // 结束本次手势的后续取点
        downPoint = null;
        currentPoint = null;
    }

    private void saveWaveEdit() {
        if (currentPoint == null) {
            return;
        }
        List<Object[]> points = waveEditLine.getWavePoints();
        points.set(waveEditIndex, activity.isTrendSnapEnabled()
                ? this.getDrawingPoint(currentPoint)
                : this.moveDrawingPoint(points.get(waveEditIndex), currentPoint));
        TrendLine trendLine = new TrendLine();
        trendLine.setId(waveEditLine.getId());
        trendLine.setSymbol(waveEditLine.getSymbol());
        trendLine.setTimeFrame(waveEditLine.getTimeFrame());
        trendLine.setType(waveEditLine.getType());
        trendLine.setColor(waveEditLine.getColor());
        trendLine.setWavePoints(points);
        activity.saveTrendLine(trendLine);
    }

    private void saveAndSelectNewLine(TrendLine line) {
        activity.saveTrendLine(line);
        if (line.getId() <= 0) {
            return;
        }
        selectedLineId = line.getId();
    }

    private int selectedWavePointIndex(Point point) {
        TrendLine selected = getSelectedLine();
        if (selected == null || !isWaveType(selected.getType())) {
            return -1;
        }
        List<Point> pixels = getWavePixels(selected.getWavePoints());
        double best = Const.EDIT_DISTANCE;
        int index = -1;
        for (int i = 0; pixels != null && i < pixels.size(); i++) {
            double distance = getDistance(pixels.get(i), point);
            if (distance <= best) {
                best = distance;
                index = i;
            }
        }
        return index;
    }

    public boolean isSelectedWavePointHit(Point point) {
        return selectedWavePointIndex(point) >= 0;
    }

    /* 触摸点是否落在已保存五浪线的端点上，命中则记录线和端点序号 */
    private boolean hitWavePoint(Point point) {
        waveEditIndex = selectedWavePointIndex(point);
        waveEditLine = waveEditIndex >= 0 ? getSelectedLine() : null;
        return waveEditLine != null;
    }

    private List<Point> getWavePixels(List<Object[]> points) {
        List<Point> pixels = new ArrayList<>();
        for (Object[] item : points) {
            Point p = this.getVirtualPoint((String) item[0], (Float) item[1],
                    item.length > 2 ? (Float) item[2] : 0f);
            if (p == null) {
                return null;
            }
            pixels.add(p);
        }
        return pixels;
    }

    /* 折线 + 1~n浪数字；arrow为true时在末端加箭头 */
    private void drawWave(Canvas canvas, Paint paint, List<Point> pixels, boolean arrow) {
        float textSize = paint.getTextSize();
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setFakeBoldText(true);
        for (int i = 1; i < pixels.size(); i++) {
            canvas.drawLine(pixels.get(i - 1).x, pixels.get(i - 1).y,
                    pixels.get(i).x, pixels.get(i).y, paint);
        }
        Paint.FontMetrics fm = paint.getFontMetrics();
        // 箭头尖始终画在末端K线价格点上，该点可拖动编辑
        float head = 36;
        float labelGap = 30;
        Point tip = pixels.get(pixels.size() - 1);
        float tipX = tip.x;
        float tipY = tip.y;
        for (int i = 1; i < pixels.size(); i++) {
            Point p = pixels.get(i);
            boolean peak = pixels.get(i - 1).y > p.y
                    && (i + 1 >= pixels.size() || pixels.get(i + 1).y > p.y);
            String label = String.valueOf(i);
            float x = p.x - paint.measureText(label) / 2;
            float y = peak ? p.y - 8 - fm.descent : p.y + 8 - fm.ascent;
            if (arrow && i == pixels.size() - 1) {
                // 末端数字写在箭头左侧：向上时不高于箭头尖，向下时不低于箭头尖
                float width = paint.measureText(label);
                x = tipX - labelGap - width >= 0 ? tipX - labelGap - width : tipX + labelGap;
                y = pixels.get(i - 1).y > p.y ? tipY - fm.ascent : tipY - fm.descent;
            }
            canvas.drawText(label, x, y, paint);
        }
        if (arrow && pixels.size() >= 2) {
            Point from = pixels.get(pixels.size() - 2);
            double angle = Math.atan2(tip.y - from.y, tip.x - from.x);
            for (double side : new double[] {Math.PI / 7, -Math.PI / 7}) {
                canvas.drawLine(tipX, tipY,
                        (float) (tipX - head * Math.cos(angle + side)),
                        (float) (tipY - head * Math.sin(angle + side)), paint);
            }
        }
        paint.setFakeBoldText(false);
        paint.setTextSize(textSize);
    }

    /* 双击：删除线。双击的第一下点击可能刚画出一条水平线，先撤销它，再删除原有的线 */
    public void onDoubleTap(Point point) {
        TrendLine selected = getSelectedLine();
        if (selected == null) {
            selected = findCircle(point);
        }
        cancelDrawingGesture();
        ignoreGesture = true;
        if (selected != null && (selected.getType() == TrendLine.TYPE_CIRCLE
                || getLineDistance(selected, point) <= Const.EDIT_DISTANCE)) {
            activity.deleteTrendLine(selected.getId());
            trendLines.remove(selected);
            selectedLineId = -1;
            invalidate();
        }
    }

    /* 触摸点到线的距离：通道线含平行线，斐波那契线取各水平线 */
    private double getLineDistance(TrendLine trendLine, Point point) {
        if (isWaveType(trendLine.getType())) {
            List<Point> pixels = this.getWavePixels(trendLine.getWavePoints());
            double best = Double.MAX_VALUE;
            for (int i = 1; pixels != null && i < pixels.size(); i++) {
                best = Math.min(best, this.pointToLine(pixels.get(i - 1).x, pixels.get(i - 1).y,
                        pixels.get(i).x, pixels.get(i).y, point.x, point.y));
            }
            return best;
        }
        Point p1 = this.getLinePoint(trendLine, 0);
        Point p2 = this.getLinePoint(trendLine, 1);
        if (p1 == null || p2 == null) {
            return Double.MAX_VALUE;
        }
        if (trendLine.getType() == TrendLine.TYPE_RANGE) {
            float top = Math.min(p1.y, p2.y);
            float bottom = Math.max(p1.y, p2.y);
            if (point.y >= top && point.y <= bottom) {
                return 0;
            }
            return Math.min(Math.abs(point.y - p1.y), Math.abs(point.y - p2.y));
        }
        if (trendLine.getType() == TrendLine.TYPE_VERTICAL) {
            return Math.abs(point.x - p1.x);
        }
        if (trendLine.getType() == TrendLine.TYPE_CIRCLE) {
            return Math.max(0, Math.hypot(point.x - p1.x, point.y - p1.y)
                    - CIRCLE_RADIUS_PX);
        }
        if (trendLine.getType() == TrendLine.TYPE_FIBONACCI) {
            double best = Double.MAX_VALUE;
            for (float level : FIB_LEVELS) {
                best = Math.min(best, Math.abs(point.y - this.getFibY(p1, p2, level)));
            }
            return best;
        }
        if (trendLine.getType() == TrendLine.TYPE_BOX) {
            int l = Math.min(p1.x, p2.x), r = Math.max(p1.x, p2.x);
            int t = Math.min(p1.y, p2.y), b = Math.max(p1.y, p2.y);
            return Math.min(Math.min(
                    this.pointToLine(l, t, r, t, point.x, point.y),
                    this.pointToLine(l, b, r, b, point.x, point.y)),
                    Math.min(this.pointToLine(l, t, l, b, point.x, point.y),
                            this.pointToLine(r, t, r, b, point.x, point.y)));
        }
        if (trendLine.getType() == TrendLine.TYPE_RAY) {
            return RayGeometry.distanceToRay(p1.x, p1.y, p2.x, p2.y, point.x, point.y);
        }
        double distance = this.pointToLine(p1.x, p1.y, p2.x, p2.y, point.x, point.y);
        if (trendLine.getType() == TrendLine.TYPE_CHANNEL) {
            int offsetPx = Math.round(this.getChannelOffsetPx(trendLine));
            distance = Math.min(distance, this.pointToLine(p1.x, p1.y + offsetPx,
                    p2.x, p2.y + offsetPx, point.x, point.y));
        } else {
            float[] ends = this.getLineEnds(p1.x, p1.y, p2.x, p2.y, trendLine.getType());
            distance = this.pointToLine((int) ends[0], (int) ends[1],
                    (int) ends[2], (int) ends[3], point.x, point.y);
        }
        return distance;
    }

    private float getFibY(Point p1, Point p2, float level) {
        return p2.y + (p1.y - p2.y) * level;
    }

    /* 通道线平行线相对基准线的像素偏移 */
    private float getChannelOffsetPx(TrendLine trendLine) {
        if (stickList == null || stickList.isEmpty()) {
            return 0;
        }
        StickInfo latest = stickList.get(0);
        return latest.getYPoint(trendLine.getPrice1() + trendLine.getOffset())
                - latest.getYPoint(trendLine.getPrice1());
    }

    /* 触摸点附近的通道线（基准线或平行线），用于拖动调整宽度 */
    private TrendLine getChannelLine(Point point) {
        TrendLine best = null;
        double bestDistance = Const.EDIT_DISTANCE;
        for (TrendLine trendLine : trendLines) {
            if (trendLine.getId() != selectedLineId) {
                continue;
            }
            if (trendLine.getType() == TrendLine.TYPE_HORIZONTAL) {
                continue;
            }
            double distance = this.getLineDistance(trendLine, point);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = trendLine;
            }
        }
        return best;
    }

    /* 手指所在位置相对基准线的垂直偏移 */
    private float getChannelDragOffsetPx(TrendLine trendLine, Point point) {
        Point p1 = this.getLinePoint(trendLine, 0);
        Point p2 = this.getLinePoint(trendLine, 1);
        if (p1 == null || p2 == null) {
            return 0;
        }
        float baseY = p2.x == p1.x ? p1.y
                : p1.y + (float) (p2.y - p1.y) * (point.x - p1.x) / (p2.x - p1.x);
        return point.y - baseY;
    }

    /* 已有平行线时，按在基准线上才整体移动；尚无平行线时拖动用于拉出平行线 */
    private boolean isOnChannelBase(TrendLine trendLine, Point point) {
        float offsetPx = this.getChannelOffsetPx(trendLine);
        if (offsetPx == 0) {
            return false;
        }
        Point p1 = this.getLinePoint(trendLine, 0);
        Point p2 = this.getLinePoint(trendLine, 1);
        if (p1 == null || p2 == null) {
            return false;
        }
        double base = this.pointToLine(p1.x, p1.y, p2.x, p2.y, point.x, point.y);
        double parallel = this.pointToLine(p1.x, p1.y + Math.round(offsetPx),
                p2.x, p2.y + Math.round(offsetPx), point.x, point.y);
        return base <= parallel;
    }

    /* 整体平移通道线（基准线和平行线一起） */
    private void saveChannelMove() {
        Point p1 = this.getLinePoint(channelLine, 0);
        Point p2 = this.getLinePoint(channelLine, 1);
        if (p1 == null || p2 == null || downPoint == null) {
            return;
        }
        // 区间只关心价格，水平位移忽略，避免日期漂出屏幕后区间消失
        int dx = channelLine.getType() == TrendLine.TYPE_RANGE ? 0 : currentPoint.x - downPoint.x;
        int dy = currentPoint.y - downPoint.y;
        if (dx == 0 && dy == 0) {
            return;
        }
        TrendLine trendLine = new TrendLine();
        trendLine.setId(channelLine.getId());
        trendLine.setSymbol(channelLine.getSymbol());
        trendLine.setTimeFrame(channelLine.getTimeFrame());
        trendLine.setType(channelLine.getType());
        trendLine.setColor(channelLine.getColor());
        if (isWaveType(channelLine.getType())) {
            List<Object[]> originalPoints = channelLine.getWavePoints();
            List<Point> pixels = getWavePixels(originalPoints);
            if (pixels == null) {
                return;
            }
            List<Object[]> points = new ArrayList<>();
            for (int i = 0; i < pixels.size(); i++) {
                Point pixel = pixels.get(i);
                Point moved = new Point(pixel.x + dx, pixel.y + dy);
                points.add(moveDrawingPoint(originalPoints.get(i), moved));
            }
            trendLine.setWavePoints(points);
        } else {
            Object[] first = moveDrawingPoint(getLineDataPoint(channelLine, 0),
                    new Point(p1.x + dx, p1.y + dy));
            Object[] second = moveDrawingPoint(getLineDataPoint(channelLine, 1),
                    new Point(p2.x + dx, p2.y + dy));
            trendLine.setDate1((String) first[0]);
            trendLine.setPrice1((Float) first[1]);
            trendLine.setXOffset(0, (Float) first[2]);
            trendLine.setDate2((String) second[0]);
            trendLine.setPrice2((Float) second[1]);
            trendLine.setXOffset(1, (Float) second[2]);
        }
        trendLine.setOffset(channelLine.getOffset());
        activity.saveTrendLine(trendLine);
    }

    private void saveChannelOffset() {
        Point p1 = this.getLinePoint(channelLine, 0);
        if (p1 == null || channelOffsetPx == channelStartOffsetPx) {
            return;
        }
        TrendLine trendLine = new TrendLine();
        trendLine.setId(channelLine.getId());
        trendLine.setSymbol(channelLine.getSymbol());
        trendLine.setTimeFrame(channelLine.getTimeFrame());
        trendLine.setType(channelLine.getType());
        trendLine.setColor(channelLine.getColor());
        trendLine.setDate1(channelLine.getDate1());
        trendLine.setPrice1(channelLine.getPrice1());
        trendLine.setDate2(channelLine.getDate2());
        trendLine.setPrice2(channelLine.getPrice2());
        trendLine.setXOffsets(channelLine.getXOffsets());
        trendLine.setOffset(this.getPrice(new Point(0, Math.round(p1.y + channelOffsetPx)))
                - channelLine.getPrice1());
        activity.saveTrendLine(trendLine);
    }

    // 计算点之间的距离
    private int getDistance(Point startPoint, Point endPoint) {
        return (int) Math.sqrt(Math.pow(startPoint.x - endPoint.x, 2) +
                                Math.pow(startPoint.y - endPoint.y, 2));
    }

    // 计算触摸位置是否有可编辑的趋势线（取距离最近的端点）
    private TrendLine getEditLine(Point point) {
        TrendLine best = null;
        int bestPoint = 0;
        int bestDistance = Integer.MAX_VALUE;
        for (TrendLine trendLine : trendLines) {
            if (trendLine.getId() != selectedLineId) {
                continue;
            }
            Point startPoint = this.getLinePoint(trendLine, 0);
            Point endPoint = this.getLinePoint(trendLine, 1);
            if (isWaveType(trendLine.getType())
                    || trendLine.getType() == TrendLine.TYPE_CIRCLE
                    || trendLine.getType() == TrendLine.TYPE_RANGE) {
                continue;
            }
            if (trendLine.getType() == TrendLine.TYPE_VERTICAL && startPoint != null) {
                int distance = Math.abs(point.x - startPoint.x);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = trendLine;
                    bestPoint = 1;
                }
                continue;
            }
            if (trendLine.getType() == TrendLine.TYPE_BOX) {
                // 箱体四个顶点都可抓取；命中后以对角顶点为固定点
                String[] dates = {trendLine.getDate1(), trendLine.getDate2()};
                float[] prices = {trendLine.getPrice1(), trendLine.getPrice2()};
                for (int a = 0; a < 2; a++) {
                    for (int b = 0; b < 2; b++) {
                        Point corner = this.getVirtualPoint(dates[a], prices[b],
                                trendLine.getXOffset(a));
                        if (corner == null) {
                            continue;
                        }
                        int distance = this.getDistance(point, corner);
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            best = trendLine;
                            bestPoint = 3 + a * 2 + b;
                        }
                    }
                }
                continue;
            }
            if (trendLine.getType() == TrendLine.TYPE_HORIZONTAL && startPoint != null) {
                int distance = Math.abs(point.y - startPoint.y);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = trendLine;
                    bestPoint = 1;
                }
                continue;
            }
            if (startPoint != null) {
                int distance = this.getDistance(point, startPoint);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = trendLine;
                    bestPoint = 1;
                }
            }
            if (endPoint != null) {
                int distance = this.getDistance(point, endPoint);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = trendLine;
                    bestPoint = 2;
                }
            }
        }
        if (best == null || bestDistance > Const.EDIT_DISTANCE) {
            return null;
        }
        if (best.getType() == TrendLine.TYPE_BOX && bestPoint >= 3) {
            // 把被拖动的顶点转成第2点，对角顶点转成第1点（固定点），之后沿用线端点编辑流程
            int k = bestPoint - 3;
            boolean dragDate2 = k / 2 == 1;
            boolean dragPrice2 = k % 2 == 1;
            String movedDate = dragDate2 ? best.getDate2() : best.getDate1();
            String fixedDate = dragDate2 ? best.getDate1() : best.getDate2();
            float movedOffset = best.getXOffset(dragDate2 ? 1 : 0);
            float fixedOffset = best.getXOffset(dragDate2 ? 0 : 1);
            float movedPrice = dragPrice2 ? best.getPrice2() : best.getPrice1();
            float fixedPrice = dragPrice2 ? best.getPrice1() : best.getPrice2();
            best.setDate1(fixedDate);
            best.setPrice1(fixedPrice);
            best.setDate2(movedDate);
            best.setPrice2(movedPrice);
            best.setXOffset(0, fixedOffset);
            best.setXOffset(1, movedOffset);
            bestPoint = 2;
        }
        best.setEidtPoint(bestPoint);
        return best;
    }

    /* 编辑端点时保持按下时手指与端点的相对位置，避免端点跳到手指处 */
    private Point grabbed(Point point) {
        return new Point(point.x + editGrabDx, point.y + editGrabDy);
    }

    /* 吸附到触摸位置K线的开高低收价 */
    private Point snap(Point point) {
        boolean horizontal = waveGesture ? false : editLine != null
                ? isFlatType(editLine.getType())
                : isFlatType(activity.getTrendLineType());
        // 水平线需要设置到任意价格，不吸附到K线价格
        if (horizontal || !activity.isTrendSnapEnabled()
                || stickList == null || stickList.isEmpty()) {
            return point;
        }
        StickInfo stick = this.getRelatedStick(point.x);
        if (stick == null) {
            return point;
        }
        float[] prices = {stick.getOpen(), stick.getHigh(), stick.getLow(), stick.getClose()};
        int bestY = point.y;
        int bestGap = SNAP_DISTANCE + 1;
        for (float price : prices) {
            int y = stick.getYPoint(price);
            int gap = Math.abs(y - point.y);
            if (gap < bestGap) {
                bestGap = gap;
                bestY = y;
            }
        }
        if (bestGap > SNAP_DISTANCE) {
            return new Point(stick.getLineRect().centerX(), point.y);
        }
        return new Point(stick.getLineRect().centerX(), bestY);
    }

    /* 线的实际绘制端点：射线向第二点方向延伸，水平线横跨整个画面 */
    private float[] getLineEnds(TrendLine trendLine) {
        Point p1 = this.getLinePoint(trendLine, 0);
        Point p2 = this.getLinePoint(trendLine, 1);
        if (p1 == null || p2 == null) {
            return null;
        }
        return this.getLineEnds(p1.x, p1.y, p2.x, p2.y, trendLine.getType());
    }

    private float[] getLineEnds(float x1, float y1, float x2, float y2, int type) {
        if (type == TrendLine.TYPE_VERTICAL) {
            return new float[] {x1, 0, x1, comnInfo.getStickHeight()};
        }
        if (type == TrendLine.TYPE_HORIZONTAL) {
            return new float[] {0, y1, comnInfo.getScreenWidth(), y1};
        }
        if (type == TrendLine.TYPE_RAY) {
            float[] end = RayGeometry.end(x1, y1, x2, y2,
                    Math.max(getWidth(), comnInfo.getScreenWidth()),
                    Math.max(getHeight(), comnInfo.getStickHeight()));
            return new float[] {x1, y1, end[0], end[1]};
        }
        return new float[] {x1, y1, x2, y2};
    }

    @Override
    protected void onDraw(Canvas canvas) {
        this.drawContent(canvas);
        this.drawLoupe(canvas);
    }

    public void hideLoupe() {
        if (loupeFocus != null) {
            loupeFocus = null;
            invalidate();
        }
    }

    /* 放大镜用于可拖动定位的画线 */
    private boolean isLoupeType(int type) {
        return type == TrendLine.TYPE_WAVE || type == TrendLine.TYPE_CHANNEL
                || type == TrendLine.TYPE_RAY || type == TrendLine.TYPE_FIBONACCI
                || type == TrendLine.TYPE_BOX || type == TrendLine.TYPE_CIRCLE;
    }

    private float loupeRadius() {
        return 45 * getResources().getDisplayMetrics().density;
    }

    private float loupeCenterX() {
        float margin = 8 * getResources().getDisplayMetrics().density;
        return loupeOnRight ? getWidth() - margin - loupeRadius() : margin + loupeRadius();
    }

    private float loupeCenterY() {
        return 8 * getResources().getDisplayMetrics().density + loupeRadius();
    }

    /* 手指拖动超过很小距离后显示放大镜；手指进入放大镜区域时左右互换 */
    private void updateLoupe(int action, Point point) {
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (loupeFocus != null) {
                loupeFocus = null;
                invalidate();
            }
            return;
        }
        int type = waveGesture ? TrendLine.TYPE_WAVE
                : channelLine != null ? channelLine.getType()
                : editLine != null ? editLine.getType() : activity.getTrendLineType();
        if (action != MotionEvent.ACTION_MOVE || !isLoupeType(type) || getWidth() == 0
                || getDistance(selectionDownPoint, point)
                <= 4 * getResources().getDisplayMetrics().density) {
            return;
        }
        if (type == TrendLine.TYPE_CIRCLE && channelLine != null && downPoint != null) {
            Point center = getLinePoint(channelLine, 0);
            loupeFocus = center == null ? point : new Point(
                    center.x + point.x - downPoint.x, center.y + point.y - downPoint.y);
        } else {
            loupeFocus = type == TrendLine.TYPE_CIRCLE ? snap(point) : grabbed(point);
        }
        float dx = point.x - loupeCenterX();
        float dy = point.y - loupeCenterY();
        float reach = loupeRadius() + 12 * getResources().getDisplayMetrics().density;
        if (dx * dx + dy * dy < reach * reach) {
            loupeOnRight = !loupeOnRight;
        }
        invalidate();
    }

    private void drawLoupe(Canvas canvas) {
        if (loupeFocus == null || stickList == null || stickList.isEmpty()) {
            return;
        }
        float radius = loupeRadius();
        float scale = 2.5f;
        float cx = loupeCenterX();
        float cy = loupeCenterY();
        int size = Math.max(1, Math.round(radius * 2));
        if (loupeBitmap == null || loupeBitmap.getWidth() != size) {
            loupeBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            loupeCanvas = new Canvas(loupeBitmap);
        }
        loupeBitmap.eraseColor(Color.BLACK);
        loupeCanvas.save();
        loupeCanvas.translate(radius, radius);
        loupeCanvas.scale(scale, scale);
        loupeCanvas.translate(-loupeFocus.x, -loupeFocus.y);
        this.drawContent(loupeCanvas);
        loupeCanvas.restore();
        canvas.save();
        Path circle = new Path();
        circle.addCircle(cx, cy, radius, Path.Direction.CW);
        canvas.clipPath(circle);
        canvas.drawBitmap(loupeBitmap, cx - radius, cy - radius, null);
        canvas.restore();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3);
        paint.setColor(Color.DKGRAY);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setStrokeWidth(1);
        paint.setColor(Color.RED);
        canvas.drawLine(cx - radius, cy, cx + radius, cy, paint);
        canvas.drawLine(cx, cy - radius, cx, cy + radius, paint);
    }

    private void calculateAverageDirections() {
        float[] closes = new float[stickList.size()];
        for (int i = 0; i < closes.length; i++) {
            closes[i] = stickList.get(i).getClose();
        }
        for (int i = 0; i < AVERAGE_PERIODS.length; i++) {
            averageDirections[i] = AverageTrend.direction(closes, AVERAGE_PERIODS[i]);
        }
    }

    /* 在均线最右端画箭头：向上或向下，走平或数据不足时不画 */
    private void drawAverageDirection(Canvas canvas, List<Point> averageList, int index) {
        int direction = averageDirections[index];
        if (direction == AverageTrend.FLAT || averageList.isEmpty()) {
            return;
        }
        float size = 12 * getResources().getDisplayMetrics().density;
        // 价格轴反转时，均线上升在屏幕上是向下，箭头与线的走势保持一致
        int screenDirection = activity.isPriceAxisInverted() ? -direction : direction;
        Point end = averageList.get(0);
        // 三角形画在均线端点的右侧，均线对准三角形的中心（重心），避免挡住K线
        float height = size * 1.2f;
        float halfWidth = size * 0.7f;
        float x = end.x + comnInfo.getStickWidth() / 2f
                + 2 * getResources().getDisplayMetrics().density + halfWidth;
        x = Math.min(x, getWidth() - halfWidth);
        float tip = end.y - screenDirection * height * 2f / 3f;
        float base = end.y + screenDirection * height / 3f;
        Path arrow = new Path();
        arrow.moveTo(x, tip);
        arrow.lineTo(x - halfWidth, base);
        arrow.lineTo(x + halfWidth, base);
        arrow.close();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Const.AVERAGE_COLORS[index]);
        canvas.drawPath(arrow, paint);
    }

    private void drawContent(Canvas canvas) {
        if (activity.isFearGreedSymbol()) {
            this.drawFearGreedBands(canvas);
            this.drawFearGreedLine(canvas);
        } else {
            this.drawStick(canvas);
        }
        // 眼睛图标隐藏时，不画均线和所有画线（画线编辑模式下仍显示，便于编辑）
        boolean showOverlays = !activity.isOverlayHidden();
        if (showOverlays && activity.isAverageDisplayed(0)) {
            this.drawAverageLine(canvas, average10, Const.AVERAGE_COLORS[0]);
            this.drawAverageDirection(canvas, average10, 0);
        }
        if (showOverlays && activity.isAverageDisplayed(1)) {
            this.drawAverageLine(canvas, average20, Const.AVERAGE_COLORS[1]);
            this.drawAverageDirection(canvas, average20, 1);
        }
        if (showOverlays && activity.isAverageDisplayed(2)) {
            this.drawAverageLine(canvas, average50, Const.AVERAGE_COLORS[2]);
            this.drawAverageDirection(canvas, average50, 2);
        }
        if (showOverlays && activity.isAverageDisplayed(3)) {
            this.drawAverageLine(canvas, average200, Const.AVERAGE_COLORS[3]);
            this.drawAverageDirection(canvas, average200, 3);
        }
        if (showOverlays && activity.isAverageDisplayed(4)) {
            this.drawAverageLine(canvas, average350, Const.AVERAGE_COLORS[4]);
            this.drawAverageDirection(canvas, average350, 4);
        }
        if (showOverlays && activity.isFearGreedSymbol() && activity.isFearGreedSarDisp) {
            this.drawSar(canvas, true);
        } else if (showOverlays && !activity.isFearGreedSymbol() && activity.isSarDisp) {
            this.drawSar(canvas);
        }
        if (showOverlays && (activity.isFearGreedSymbol()
                ? activity.isFearGreedBollDisp : activity.isBollDisp)) {
            this.drawBollingerBands(canvas);
        }
        if (!activity.isFearGreedSymbol()) {
            this.drawText(canvas);
        }
        this.drawTouchedLine(canvas);
        if (showOverlays && !activity.isTrendLinesHidden()) {
            this.drawTrandLine(canvas);
        }
        if (showOverlays && tdSequentialEnabled && activity.isTdDisp
                && !activity.isFearGreedSymbol()) {
            this.drawTDtdSequential(canvas);
        }
        this.drawIndicatorControls(canvas);
    }

    /* 贪婪恐慌指数：黑底，80以上淡绿、20以下淡红 */
    private void drawFearGreedBands(Canvas canvas) {
        if (stickList == null || stickList.isEmpty()) {
            return;
        }
        Paint background = new Paint();
        background.setColor(Const.FEAR_GREED_BACKGROUND);
        canvas.drawRect(0, 0, getWidth(), getHeight(), background);
        StickInfo latest = stickList.get(0);
        int width = comnInfo.getScreenWidth();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.FILL);
        float y100 = latest.getYPoint(100);
        float y80 = latest.getYPoint(80);
        float y20 = latest.getYPoint(20);
        float y0 = latest.getYPoint(0);
        paint.setColor(Const.BAND_GREEN_COLOR);
        canvas.drawRect(0, Math.min(y100, y80), width, Math.max(y100, y80), paint);
        paint.setColor(Const.BAND_RED_COLOR);
        canvas.drawRect(0, Math.min(y20, y0), width, Math.max(y20, y0), paint);
        paint.setColor(Color.DKGRAY);
        paint.setStrokeWidth(2);
        canvas.drawLine(0, latest.getYPoint(100), width, latest.getYPoint(100), paint);
        canvas.drawLine(0, latest.getYPoint(0), width, latest.getYPoint(0), paint);
        Paint dash = new Paint(paint);
        dash.setStrokeWidth(2);
        dash.setStyle(Paint.Style.STROKE);
        dash.setPathEffect(new DashPathEffect(new float[] {10, 8}, 0));
        for (int v = 20; v <= 80; v += 20) {
            Path path = new Path();
            path.moveTo(0, latest.getYPoint(v));
            path.lineTo(width, latest.getYPoint(v));
            canvas.drawPath(path, dash);
        }
        paint.setColor(Color.LTGRAY);
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setTextAlign(Paint.Align.RIGHT);
        float margin = 4 * getResources().getDisplayMetrics().density;
        for (int v = 0; v <= 100; v += 20) {
            float y = latest.getYPoint(v);
            // 0在分界线上方，其余在分界线下方
            float textY = v == 0 ? y - margin : y + paint.getTextSize();
            canvas.drawText(String.valueOf(v), width - margin, textY, paint);
        }
    }

    /* 贪婪恐慌指数按数值区间分色的折线 */
    private void drawFearGreedLine(Canvas canvas) {
        if (stickList == null || stickList.isEmpty()) {
            return;
        }
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(9);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i + 1 < maxStickCount; i++) {
            StickInfo from = stickList.get(i);
            StickInfo to = stickList.get(i + 1);
            float v1 = from.getClose();
            float v2 = to.getClose();
            float x1 = from.getLineRect().left;
            float x2 = to.getLineRect().left;
            FearGreedLine.draw(canvas, paint, x1, from.getYPoint(v1), v1,
                    x2, to.getYPoint(v2), v2);
        }
    }

    private void drawSar(Canvas canvas) {
        drawSar(canvas, false);
    }

    private void drawBollingerBands(Canvas canvas) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Const.CHART_LINE_WIDTH);
        for (int i = 0; i + 1 < maxStickCount; i++) {
            BollingerBandsCalculator.Bands from = bollingerBands[i];
            BollingerBandsCalculator.Bands to = bollingerBands[i + 1];
            if (from == null || to == null) {
                continue;
            }
            StickInfo first = stickList.get(i);
            StickInfo second = stickList.get(i + 1);
            float x1 = first.getLineRect().centerX();
            float x2 = second.getLineRect().centerX();
            paint.setColor(BOLL_MIDDLE_COLOR);
            canvas.drawLine(x1, first.getYPoint(from.middle), x2, second.getYPoint(to.middle), paint);
            paint.setColor(BOLL_OUTER_COLOR);
            canvas.drawLine(x1, first.getYPoint(from.upper), x2, second.getYPoint(to.upper), paint);
            canvas.drawLine(x1, first.getYPoint(from.lower), x2, second.getYPoint(to.lower), paint);
        }
    }

    private void drawSar(Canvas canvas, boolean outlined) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float density = getResources().getDisplayMetrics().density;
        float radius = 3 * density;
        float outlineWidth = 1.5f * density;
        for (int i = 0; i < maxStickCount; i++) {
            StickInfo stick = stickList.get(i);
            Float sar = sarValuesByDate.get(stick.getDate());
            if (sar == null || Float.isNaN(sar)) {
                continue;
            }
            int color = sar < stick.getClose()
                    ? Const.SAR_RISING_COLOR : Const.SAR_FALLING_COLOR;
            if (outlined) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(outlineWidth);
                paint.setColor(Color.WHITE);
                canvas.drawCircle(stick.getLineRect().centerX(), stick.getYPoint(sar),
                        radius + outlineWidth / 2, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            canvas.drawCircle(stick.getLineRect().centerX(), stick.getYPoint(sar),
                    radius, paint);
        }
    }

    /* ローソク足を描く */
    private void drawStick(Canvas canvas) {
        // 描画オブジェクト
        Paint paint = new Paint();
        for (int i = 0; i < maxStickCount; i++) {
            StickInfo stickInfo = stickList.get(i);
            // ローソク足を描く
            Rect stickReck = stickInfo.getStickRect();
            paint.setColor(stickInfo.getColor());
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRect(stickReck, paint);
            // ローソク足の線を描く
            Rect lineRect = stickInfo.getLineRect();
            paint.setStrokeWidth(Math.min(3, stickReck.width()));
            paint.setTextSize(Const.FONT_SIZE);
            canvas.drawLine(lineRect.left, lineRect.top, lineRect.right, lineRect.bottom, paint);
        }
    }

    /* 移動平均線を描く */
    private void drawAverageLine(Canvas canvas, List<Point> averageList, int color) {
        Path path = new Path();
        Paint paint = new Paint();
        paint.setColor(color);
        paint.setStrokeWidth(Const.CHART_LINE_WIDTH);
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        // 計算した移動平均線のポイントの数が表示可能最大ローソク数により少ない場合
        int pointCount = maxStickCount > averageList.size() ? averageList.size() : maxStickCount;
        // ＊K線の数が移動平均線の計算最小限を下回る場合、描かないとする＊
        if (pointCount < 3) {
            // 可表示的点小于三个时，不画线
            return;
        }
        for (int i = 0; i < pointCount - 2; i += 2) {
            Point start = averageList.get(i);
            Point control = averageList.get(i + 1);
            Point next = averageList.get(i + 2);
            path.moveTo(start.x, start.y);
            path.quadTo(control.x, control.y, next.x, next.y);
        }
        Point lastPoint = averageList.get(pointCount - 1);
        path.lineTo(lastPoint.x, lastPoint.y);
        canvas.drawPath(path, paint);
    }

    /* 最高と最低、現在価格の水平線と価格を描く */
    private void drawText(Canvas canvas) {
        // 描画オブジェクト
        Paint paint = new Paint();
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setStrokeWidth(2);
        for (int i = 0; i < maxStickCount; i++) {
            StickInfo stickInfo = stickList.get(i);
            // 缩放后最高最低价格线显示在区域上下沿
            boolean zoomed = (activity.getPriceZoom() != 1f || activity.getPricePan() != 0f)
                    && !activity.isFearGreedSymbol();
            if (stickInfo.isMaxValueStick()) {
                drawPriceLimit(canvas, paint, stickInfo, true, zoomed);
            }
            if (stickInfo.isMinValueStick()) {
                drawPriceLimit(canvas, paint, stickInfo, false, zoomed);
            }
        }
    }

    private float priceLimitValue(StickInfo stick, boolean high, boolean zoomed) {
        return high ? (zoomed ? stick.getMaxValue() : stick.getHigh())
                : (zoomed ? stick.getMinValue() : stick.getLow());
    }

    private float priceLimitY(StickInfo stick, boolean high, boolean zoomed) {
        return stick.getYPoint(priceLimitValue(stick, high, zoomed));
    }

    private float priceLimitBaseline(Paint paint, float y, boolean high) {
        boolean atTop = high != activity.isPriceAxisInverted();
        return atTop ? y - paint.ascent() : y - 8;
    }

    private void drawPriceLimit(Canvas canvas, Paint paint, StickInfo stick,
                                boolean high, boolean zoomed) {
        float y = priceLimitY(stick, high, zoomed);
        paint.setColor(Color.GREEN);
        canvas.drawLine(0, y, comnInfo.getScreenWidth(), y, paint);
        paint.setColor(Color.WHITE);
        paint.setFakeBoldText(true);
        drawRightPriceText(canvas, paint, getLimitDigit(priceLimitValue(stick, high, zoomed)),
                priceLimitBaseline(paint, y, high));
    }

    public boolean isPriceLimitHit(MotionEvent event) {
        if (stickList == null || stickList.isEmpty() || maxStickCount == 0) {
            return false;
        }
        int[] location = new int[2];
        getLocationOnScreen(location);
        float x = event.getRawX() - location[0];
        float y = event.getRawY() - location[1];
        Paint paint = new Paint();
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setFakeBoldText(true);
        float padding = 8 * getResources().getDisplayMetrics().density;
        boolean zoomed = activity.getPriceZoom() != 1f || activity.getPricePan() != 0f;
        for (int i = 0; i < maxStickCount; i++) {
            StickInfo stick = stickList.get(i);
            for (int side = 0; side < 2; side++) {
                boolean high = side == 0;
                if (high ? !stick.isMaxValueStick() : !stick.isMinValueStick()) {
                    continue;
                }
                float baseline = priceLimitBaseline(paint, priceLimitY(stick, high, zoomed), high);
                String label = getLimitDigit(priceLimitValue(stick, high, zoomed));
                if (x >= getPriceTextRight() - paint.measureText(label) - padding
                        && x <= getPriceTextRight() + padding
                        && y >= baseline + paint.ascent() - padding
                        && y <= baseline + paint.descent() + padding) {
                    return true;
                }
            }
        }
        return false;
    }

    private Paint indicatorPaint() {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setFakeBoldText(true);
        return paint;
    }

    /* TD 标签只在显示 TD 的周期（日线、三日线）里出现 */
    private int indicatorLabelCount() {
        return tdSequentialEnabled && !activity.isFearGreedSymbol()
                ? INDICATOR_LABELS.length : INDICATOR_LABELS.length - 1;
    }

    private IndicatorControlLayout indicatorLayout(Paint paint) {
        float[] widths = new float[indicatorLabelCount() + 1];
        widths[EYE_POSITION] = paint.getTextSize() * 1.2f;
        for (int i = 0; i < indicatorLabelCount(); i++) {
            widths[i + 1] = paint.measureText(INDICATOR_LABELS[i]);
        }
        float density = getResources().getDisplayMetrics().density;
        float[] gaps = new float[widths.length - 1];
        for (int i = 0; i < gaps.length; i++) {
            gaps[i] = 8 * density;
        }
        gaps[EYE_POSITION] = 4 * density;
        IndicatorControlLayout layout = new IndicatorControlLayout(widths, gaps,
                getWidth() - indicatorLeftPadding());
        if (indicatorLabelCount() == INDICATOR_LABELS.length) {
            layout.offsetLastControl(TD_LABEL_OFFSET_X);
        }
        paint.setTextSize(paint.getTextSize() * layout.getScale());
        return layout;
    }

    /* 指示器一行距离左边框的留白 */
    private float indicatorLeftPadding() {
        return 4 * getResources().getDisplayMetrics().density;
    }

    private float indicatorBaseline(Paint paint) {
        return getHeight() - paint.descent() - 2 * getResources().getDisplayMetrics().density;
    }

    /* 数字行上移，使数字顶部与写轮眼顶部对齐，下划线因此不会压到分界线 */
    private float indicatorTextBaseline(Paint paint) {
        float radius = eyeIconSize(paint) * 0.46f;
        float eyeTop = indicatorBaseline(paint) + paint.descent()
                - 1.5f * getResources().getDisplayMetrics().density - 2 * radius;
        Rect digit = new Rect();
        paint.getTextBounds("0", 0, 1, digit);
        return eyeTop - digit.top;
    }

    private void drawIndicatorControls(Canvas canvas) {
        if (stickList == null || stickList.isEmpty()) {
            return;
        }
        Paint paint = indicatorPaint();
        IndicatorControlLayout layout = indicatorLayout(paint);
        StickInfo latest = stickList.get(0);
        Float sar = sarValuesByDate.get(latest.getDate());
        int sarColor = sar != null && !Float.isNaN(sar)
                ? (sar < latest.getClose() ? Const.SAR_RISING_COLOR
                : Const.SAR_FALLING_COLOR) : Color.WHITE;
        int[] colors = {Const.AVERAGE_COLORS[0], Const.AVERAGE_COLORS[1],
                Const.AVERAGE_COLORS[2], Const.AVERAGE_COLORS[3], Const.AVERAGE_COLORS[4],
                sarColor, BOLL_OUTER_COLOR, StickInfo.RISING_COLOR};
        float pad = indicatorLeftPadding();
        for (int i = 0; i < indicatorLabelCount(); i++) {
            paint.setColor(colors[i]);
            float x = pad + layout.getStart(i + 1);
            float baseline = indicatorTextBaseline(paint)
                    + (i == TD_CONTROL ? TD_LABEL_OFFSET_Y : 0f);
            float underlineStart = x;
            if (i == 0) {
                // 下划线从数字“1”的字形左边缘开始，去掉左侧的空白
                Rect bounds = new Rect();
                paint.getTextBounds(INDICATOR_LABELS[i], 0, 1, bounds);
                underlineStart = x + bounds.left;
                canvas.save();
                canvas.clipRect(underlineStart, 0, getWidth(), getHeight());
                canvas.drawText(INDICATOR_LABELS[i], x, baseline, paint);
                canvas.restore();
            } else {
                canvas.drawText(INDICATOR_LABELS[i], x, baseline, paint);
            }
            drawIndicatorUnderline(canvas, paint, colors[i], underlineStart,
                    x + paint.measureText(INDICATOR_LABELS[i]), baseline,
                    activity.isIndicatorDefaultOn(i));
        }
        drawEye(canvas, pad + layout.getStart(EYE_POSITION), indicatorBaseline(paint), paint,
                activity.isOverlayHiddenSetting());
    }

    /* 默认显示的指标画双下划线，否则画单下划线 */
    private void drawIndicatorUnderline(Canvas canvas, Paint textPaint, int color,
                                        float startX, float endX, float baseline,
                                        boolean isDefault) {
        float density = getResources().getDisplayMetrics().density;
        Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        linePaint.setColor(color);
        linePaint.setStrokeWidth(Math.max(1f, textPaint.getTextSize() / 14f));
        float y = baseline + 3 * density;
        float gap = 2.5f * density;
        canvas.drawLine(startX, y, endX, y, linePaint);
        if (isDefault) {
            canvas.drawLine(startX, y + gap, endX, y + gap, linePaint);
        }
    }


    /* 神威的写轮眼（卡卡西）：红色眼珠、黑色外圈、三片宽大的黑色叶片和中间的红色瞳孔；隐藏时整体变灰 */
    private void drawEye(Canvas canvas, float left, float baseline, Paint textPaint,
                         boolean hidden) {
        float size = eyeIconSize(textPaint);
        float radius = size * 0.46f;
        float centerX = left + size / 2;
        // 图标底部离底边留出一点距离，不压到底部线
        float centerY = eyeCenterY(textPaint, baseline, radius);
        int iris = hidden ? Color.rgb(120, 120, 120) : Color.rgb(230, 20, 20);
        // 只画红色部分：黑色的外圈、叶片、弧线不画，用清除模式挖掉，露出后面的K线
        int layer = canvas.saveLayer(centerX - radius - 2, centerY - radius - 2,
                centerX + radius + 2, centerY + radius + 2, null);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(iris);
        // 红色区域轮廓取自参考图，黑色部分（含三个尖角的叶片）保持透明
        canvas.drawPath(SharinganShape.build(centerX, centerY, radius * 0.97f), paint);
        canvas.restoreToCount(layer);
    }

    /* 写轮眼图标在原有尺寸上放大5% */
    private float eyeIconSize(Paint textPaint) {
        return textPaint.getTextSize() * 1.08f * 1.05f;
    }

    private float eyeCenterY(Paint textPaint, float baseline, float radius) {
        return baseline + textPaint.descent()
                - 1.5f * getResources().getDisplayMetrics().density - radius;
    }

    private float indicatorIconTop(Paint textPaint) {
        float width = textPaint.getTextSize();
        float stroke = Math.max(1f, width * 0.05f);
        float bottom = indicatorBaseline(textPaint) + textPaint.descent() - stroke / 2
                - 2 * getResources().getDisplayMetrics().density;
        float height = Math.min(width, textPaint.descent() - textPaint.ascent()) - stroke;
        return bottom - height;
    }

    private void drawVerticalDateAndLine(Canvas canvas, Paint linePaint, float x, String date) {
        if (date == null) {
            return;
        }
        String label = DateView.formatDateForDisplay(date,
                activity.getIntradayInterval() != null);
        Paint textPaint = new Paint(linePaint);
        textPaint.setStyle(Paint.Style.FILL);
        textPaint.setTextSize(Const.FONT_SIZE_LARGE);
        textPaint.setFakeBoldText(true);
        textPaint.setTextAlign(Paint.Align.CENTER);
        Paint sequentialPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        sequentialPaint.setTextSize(Const.FONT_SIZE_LARGE);
        sequentialPaint.setFakeBoldText(true);
        String sequentialLabel = "9";
        StickInfo stick = getRelatedStick(x);
        if (stick != null) {
            if (stick.getTdSequentialUp() >= 8) {
                sequentialLabel = String.valueOf(stick.getTdSequentialUp());
            }
            if (stick.getTdSequentialDown() >= 8) {
                sequentialLabel = String.valueOf(stick.getTdSequentialDown());
            }
        }
        Rect sequentialBounds = new Rect();
        sequentialPaint.getTextBounds(sequentialLabel, 0, sequentialLabel.length(),
                sequentialBounds);
        float sequentialBaseline = -sequentialPaint.ascent();
        float sequentialInkBottom = sequentialBaseline + sequentialBounds.bottom;
        Rect dateBounds = new Rect();
        textPaint.getTextBounds(label, 0, label.length(), dateBounds);
        float baseline = sequentialInkBottom + 5f - dateBounds.top;
        float labelInkBottom = baseline + dateBounds.bottom;
        canvas.drawText(label, x, baseline, textPaint);

        Paint eraserPaint = indicatorPaint();
        indicatorLayout(eraserPaint);
        float halfStroke = Math.max(0.5f, linePaint.getStrokeWidth() / 2f);
        float lineBottom = Math.min(indicatorIconTop(eraserPaint) - 2f - halfStroke,
                comnInfo.getStickHeight() - halfStroke);
        float lineTop = labelInkBottom + 5f + halfStroke;
        if (lineTop < lineBottom) {
            canvas.drawLine(x, lineTop, x, lineBottom, linePaint);
        }
    }

    public int getIndicatorControlRow(MotionEvent event) {
        int[] location = new int[2];
        getLocationOnScreen(location);
        float x = event.getRawX() - location[0];
        float y = event.getRawY() - location[1];
        if (x < 0 || y < 0 || stickList == null || stickList.isEmpty()) {
            return -1;
        }
        Paint paint = indicatorPaint();
        IndicatorControlLayout layout = indicatorLayout(paint);
        if (y < indicatorTextBaseline(paint) + paint.ascent() || y > getHeight()) {
            return -1;
        }
        // 只在图标或数字（含左右少量余量）上命中，空白处不响应
        int position = layout.hitTest(x - indicatorLeftPadding(),
                4 * getResources().getDisplayMetrics().density);
        if (position < 0 || (position == TD_CONTROL + 1
                && y < indicatorTextBaseline(paint) + paint.ascent() + TD_LABEL_OFFSET_Y)) {
            return -1;
        }
        return position == EYE_POSITION ? EYE_CONTROL : position - 1;
    }

    public boolean isBlankIndicatorBand(MotionEvent event) {
        int[] location = new int[2];
        getLocationOnScreen(location);
        float x = event.getRawX() - location[0];
        float y = event.getRawY() - location[1];
        if (x < 0 || x >= getWidth() || y < 0 || y >= getHeight()) {
            return false;
        }
        Paint paint = indicatorPaint();
        indicatorLayout(paint);
        float radius = eyeIconSize(paint) * 0.46f;
        float eyeTop = eyeCenterY(paint, indicatorBaseline(paint), radius) - radius;
        return y >= eyeTop && getIndicatorControlRow(event) < 0;
    }

    /* タッチ箇所の価格と日付を描く */
    private void drawTouchedLine(Canvas canvas) {
        if (touchPoint == null) {
            return;
        }
        Paint paint = new Paint();
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeWidth(3);
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setColor(Color.WHITE);
        if (touchPoint.y <= comnInfo.getStickHeight()) {
            if (currentValue != null) {
                // 价格线
                // 文字粗体
                paint.setFakeBoldText(true);
                String valueText = getLimitDigit(currentValue);
                canvas.drawLine(0, touchPoint.y, comnInfo.getScreenWidth(), touchPoint.y, paint);
                drawRightPriceText(canvas, paint, valueText,
                        horizontalPriceBaseline(paint, touchPoint.y));
            } else {
                canvas.drawLine(0, touchPoint.y, comnInfo.getScreenWidth(), touchPoint.y, paint);
            }

        }
        if (touchedDate != null) {
            // 日期线
            canvas.drawLine(touchPoint.x, 0, touchPoint.x, comnInfo.getStickHeight(), paint);
        }
    }

    // 保存趋势线（编辑时保留未被拖动端点的原日期和价格，以及线型和颜色）
    private void saveTrendLine() {
        TrendLine trendLine = new TrendLine();
        trendLine.setSymbol(activity.getSymbol());
        trendLine.setTimeFrame(activity.getTrendLineTimeFrame());
        String date1;
        float price1;
        String date2;
        float price2;
        if (editLine == null) {
            trendLine.setType(activity.getTrendLineType());
            trendLine.setColor(activity.getTrendLineColor());
            date1 = this.getDate(downPoint);
            price1 = this.getPrice(downPoint);
            date2 = this.getDate(currentPoint);
            price2 = this.getPrice(currentPoint);
            trendLine.setXOffset(0, this.getDrawingXOffset(downPoint, date1));
            trendLine.setXOffset(1, this.getDrawingXOffset(currentPoint, date2));
        } else {
            trendLine.setId(editLine.getId());
            trendLine.setType(editLine.getType());
            trendLine.setColor(editLine.getColor());
            trendLine.setXOffsets(editLine.getXOffsets());
            Object[] moved = activity.isTrendSnapEnabled()
                    && editLine.getType() != TrendLine.TYPE_HORIZONTAL
                    ? getDrawingPoint(currentPoint)
                    : moveDrawingPoint(
                            getLineDataPoint(editLine, editLine.getEidtPoint() == 1 ? 0 : 1),
                            currentPoint);
            if (editLine.getEidtPoint() == 1) {
                date1 = (String) moved[0];
                price1 = (Float) moved[1];
                trendLine.setXOffset(0, (Float) moved[2]);
                date2 = editLine.getDate2();
                price2 = editLine.getPrice2();
            } else {
                date1 = editLine.getDate1();
                price1 = editLine.getPrice1();
                date2 = (String) moved[0];
                price2 = (Float) moved[1];
                trendLine.setXOffset(1, (Float) moved[2]);
            }
        }
        if (trendLine.getType() == TrendLine.TYPE_RANGE && editLine == null) {
            // 区间：基准价为按下点，另一侧价为拖动终点
            price2 = this.getPrice(currentPoint);
        } else if (isFlatType(trendLine.getType())) {
            float price = editLine == null ? this.getPrice(currentPoint)
                    : editLine.getEidtPoint() == 1 ? price1 : price2;
            price1 = price;
            price2 = price;
        } else if (trendLine.getType() == TrendLine.TYPE_VERTICAL
                || trendLine.getType() == TrendLine.TYPE_CIRCLE) {
            String date = editLine == null ? this.getDate(currentPoint) : date1;
            float price = editLine == null ? this.getPrice(currentPoint) : price1;
            date1 = date;
            date2 = date;
            float xOffset = editLine == null ? this.getDrawingXOffset(currentPoint, date)
                    : trendLine.getXOffset(0);
            trendLine.setXOffset(0, xOffset);
            trendLine.setXOffset(1, xOffset);
            price1 = price;
            price2 = price;
        }
        trendLine.setDate1(date1);
        trendLine.setPrice1(price1);
        trendLine.setDate2(date2);
        trendLine.setPrice2(price2);
        if (trendLine.getType() == TrendLine.TYPE_CHANNEL) {
            // 新通道线先只画基准线，平行线之后从线中间拖出
            trendLine.setOffset(editLine != null ? editLine.getOffset() : 0f);
        }
        if (editLine == null && trendLine.getType() != TrendLine.TYPE_CIRCLE) {
            saveAndSelectNewLine(trendLine);
        } else {
            activity.saveTrendLine(trendLine);
        }
    }

    private String getDate(Point point) {
        int maxStickCount = comnInfo.getMaxStickCount(stickList.size());
        StickInfo stick = getRelatedStick(point.x);
        if (stick != null) {
            return stick.getDate();
        }
        return extrapolateDate(point.x, maxStickCount);
    }

    private float getDrawingXOffset(Point point, String date) {
        int x = getX(date);
        if (x == NO_X) {
            throw new IllegalStateException("Cannot locate drawing date: " + date);
        }
        return DrawingXPosition.offset(point.x, x, comnInfo.getStickWidth());
    }

    private Object[] getDrawingPoint(Point point) {
        String date = getDate(point);
        return new Object[] {date, getPrice(point), getDrawingXOffset(point, date)};
    }

    private Object[] getLineDataPoint(TrendLine line, int index) {
        return index == 0
                ? new Object[] {line.getDate1(), line.getPrice1(), line.getXOffset(0)}
                : new Object[] {line.getDate2(), line.getPrice2(), line.getXOffset(1)};
    }

    private Object[] moveDrawingPoint(Object[] original, Point target) {
        String oldDate = (String) original[0];
        float oldPrice = (Float) original[1];
        float oldOffset = (Float) original[2];
        Point start = getVirtualPoint(oldDate, oldPrice, oldOffset);
        if (start == null) {
            throw new IllegalStateException("Cannot locate drawing date: " + oldDate);
        }
        int dx = target.x - start.x;
        int dy = target.y - start.y;
        String date = dx == 0 ? oldDate : getDate(target);
        int oldCandleX = getX(oldDate);
        int newCandleX = getX(date);
        if (newCandleX == NO_X) {
            throw new IllegalStateException("Cannot locate drawing date: " + date);
        }
        float offset = DrawingXPosition.movedOffset(oldOffset, oldCandleX, newCandleX,
                dx, comnInfo.getStickWidth());
        float price = dy == 0 ? oldPrice : oldPrice + (getPrice(target) - getPrice(start));
        return new Object[] {date, price, offset};
    }

    /* 画面外（右侧空白、左侧屏幕外）的X坐标换算成日期，与getX互为逆运算 */
    private String extrapolateDate(int x, int maxStickCount) {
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
        long t0 = parseTime(newest.getDate());
        long tN = parseTime(stickList.get(visible - 1).getDate());
        if (t0 == NO_TIME || tN == NO_TIME || t0 == tN) {
            return newest.getDate();
        }
        long t = Math.round(t0 - index * (double) (t0 - tN) / (visible - 1));
        boolean daily = newest.getDate().length() == 8;
        SimpleDateFormat format = new SimpleDateFormat(
                daily ? "yyyyMMdd" : "yyyy-MM-dd HH:mm", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new java.util.Date(t));
    }

    private float getPrice(Point point) {
        StickInfo stick = stickList.get(0);
        return stick.getYValue(point.y);
    }

    /* 編集モードの線を描く */
    private void drawTrandLine(Canvas canvas) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeWidth(Const.TREND_LINE_WIDTH);
        // 描画已经保存的线（超出画面的部分由画布裁剪，线的角度保持不变）
        for (TrendLine trendLine : trendLines) {
            boolean dragging = currentPoint != null && (editLine != null
                    ? editLine.getId() == trendLine.getId()
                    : channelLine != null && channelLine.getId() == trendLine.getId());
            if (dragging && editLine != null) {
                continue;
            }
            Point p1 = this.getLinePoint(trendLine, 0);
            Point p2 = this.getLinePoint(trendLine, 1);
            if (p1 == null || p2 == null) {
                continue;
            }
            if (isWaveType(trendLine.getType())) {
                List<Point> pixels = this.getWavePixels(trendLine.getWavePoints());
                if (pixels != null) {
                    if (waveEditLine != null && waveEditLine.getId() == trendLine.getId()
                            && currentPoint != null && waveEditIndex < pixels.size()) {
                        pixels.set(waveEditIndex, currentPoint);
                    } else if (channelLine != null && channelLine.getId() == trendLine.getId()
                            && currentPoint != null && downPoint != null) {
                        int dx = currentPoint.x - downPoint.x;
                        int dy = currentPoint.y - downPoint.y;
                        for (Point pixel : pixels) {
                            pixel.offset(dx, dy);
                        }
                    }
                    paint.setColor(trendLine.getColor());
                    this.drawWave(canvas, paint, pixels, true);
                }
                continue;
            }
            if (trendLine.getType() == TrendLine.TYPE_RANGE) {
                float[] ys = rangeDrawYs(trendLine, p1.y, p2.y);
                paint.setColor(trendLine.getColor());
                drawRange(canvas, paint, ys[0], ys[1]);
                continue;
            }
            float offsetPx = dragging && !channelMove
                    ? channelOffsetPx : this.getChannelOffsetPx(trendLine);
            if (dragging && channelMove && downPoint != null) {
                int dx = currentPoint.x - downPoint.x;
                int dy = currentPoint.y - downPoint.y;
                p1 = new Point(p1.x + dx, p1.y + dy);
                p2 = new Point(p2.x + dx, p2.y + dy);
            }
            paint.setColor(trendLine.getColor());
            this.drawLineShape(canvas, paint, p1.x, p1.y, p2.x, p2.y,
                    trendLine.getType(), offsetPx,
                    dragging && channelMove ? null : Float.valueOf(trendLine.getPrice1()));
        }
        if (activity.isChartEditMode()) {
            drawSelectedHandles(canvas);
        }
        // 描画当前正在画的线
        if (waveEditLine != null) {
            return;
        }
        drawCurrentTrendLine(canvas, paint);
    }

    private void drawSelectedHandles(Canvas canvas) {
            TrendLine selected = getSelectedLine();
            if (selected == null) {
                return;
            }
            if (selected.getType() == TrendLine.TYPE_CIRCLE) {
                return;
            }
            List<Point> points = new ArrayList<>();
            if (selected.getType() == TrendLine.TYPE_RANGE) {
                float[] ys = getRangeEdgeYs(selected);
                if (ys == null) {
                    return;
                }
                float y = rangeDrawYs(selected, ys[0], ys[1])[0];
                points.add(new Point(getWidth() / 2, Math.round(y)));
            } else if (isWaveType(selected.getType())) {
                List<Point> wavePoints = getWavePixels(selected.getWavePoints());
                if (wavePoints == null) {
                    return;
                }
                points.addAll(wavePoints);
                if (waveEditLine != null && currentPoint != null && waveEditIndex < points.size()) {
                    points.set(waveEditIndex, currentPoint);
                } else if (channelLine != null && channelMove && currentPoint != null && downPoint != null) {
                    int dx = currentPoint.x - downPoint.x;
                    int dy = currentPoint.y - downPoint.y;
                    for (Point point : points) {
                        point.offset(dx, dy);
                    }
                }
            } else {
                Point p1 = getLinePoint(selected, 0);
                Point p2 = getLinePoint(selected, 1);
                if (p1 == null || p2 == null) {
                    return;
                }
                if (selected.getType() == TrendLine.TYPE_HORIZONTAL) {
                    float y = editLine != null && currentPoint != null ? currentPoint.y : p1.y;
                    points.add(new Point(Math.round(12 * getResources().getDisplayMetrics().density), Math.round(y)));
                    points.add(new Point(getWidth() - Math.round(12 * getResources().getDisplayMetrics().density), Math.round(y)));
                } else if (selected.getType() == TrendLine.TYPE_VERTICAL) {
                    int x = editLine != null && currentPoint != null ? currentPoint.x : p1.x;
                    points.add(new Point(x, Math.round(getHeight() / 2f)));
                } else {
                    if (channelLine != null && channelMove && currentPoint != null && downPoint != null) {
                        int dx = currentPoint.x - downPoint.x;
                        int dy = currentPoint.y - downPoint.y;
                        p1.offset(dx, dy);
                        p2.offset(dx, dy);
                    } else if (editLine != null && currentPoint != null) {
                        if (editLine.getEidtPoint() == 1) {
                            p1 = currentPoint;
                        } else {
                            p2 = currentPoint;
                        }
                    }
                    points.add(p1);
                    points.add(p2);
                    if (selected.getType() == TrendLine.TYPE_BOX) {
                        points.add(new Point(p1.x, p2.y));
                        points.add(new Point(p2.x, p1.y));
                    }
                }
            }
            Paint marker = new Paint(Paint.ANTI_ALIAS_FLAG);
            float radius = 6 * getResources().getDisplayMetrics().density;
            marker.setStyle(Paint.Style.STROKE);
            marker.setColor(selected.getColor());
            marker.setStrokeWidth(Const.CHART_LINE_WIDTH);
            for (Point point : points) {
                canvas.drawCircle(point.x, point.y, radius, marker);
            }
        }

    private void drawCurrentTrendLine(Canvas canvas, Paint paint) {
        if (waveGesture && waveEditLine == null) {
            List<Point> pixels = this.getWavePixels(activity.getWaveDraft());
            if (pixels != null && pixels.isEmpty() && downPoint != null && currentPoint != null) {
                pixels.add(downPoint);
            }
            if (pixels != null && !pixels.isEmpty()) {
                if (currentPoint != null && downPoint != null) {
                    pixels.add(currentPoint);
                }
                paint.setColor(activity.getTrendLineColor());
                this.drawWave(canvas, paint, pixels, false);
            }
            return;
        }
        if (downPoint == null || currentPoint == null || channelLine != null) {
            return;
        }
        int type = editLine != null ? editLine.getType() : activity.getTrendLineType();
        paint.setColor(editLine != null ? editLine.getColor() : activity.getTrendLineColor());
        float y1 = type == TrendLine.TYPE_HORIZONTAL ? currentPoint.y : downPoint.y;
        float y2 = type == TrendLine.TYPE_HORIZONTAL ? y1 : currentPoint.y;
        float offsetPx = editLine != null ? this.getChannelOffsetPx(editLine) : 0;
        if (editLine != null && type == TrendLine.TYPE_RAY && editLine.getEidtPoint() == 1) {
            // 编辑射线起点：起点跟随手指，方向仍指向固定的第二点
            this.drawLineShape(canvas, paint, currentPoint.x, y2, downPoint.x, y1, type, offsetPx);
            return;
        }
        this.drawLineShape(canvas, paint, downPoint.x, y1, currentPoint.x, y2, type, offsetPx);
    }

    /* 水平线与区间都是平线（两端价格相同） */
    private static boolean isFlatType(int type) {
        return type == TrendLine.TYPE_HORIZONTAL || type == TrendLine.TYPE_RANGE;
    }

    /* 区间的两条边在屏幕上的y坐标：price1为基准线，price2为另一边 */
    private float[] getRangeEdgeYs(TrendLine line) {
        Point p1 = getLinePoint(line, 0);
        Point p2 = getLinePoint(line, 1);
        if (p1 == null || p2 == null) {
            return null;
        }
        return new float[] {p1.y, p2.y};
    }

    /* 已选中区间的另一侧边界线（同通道的平行线）：拖动只改变该边；基准线与圆圈区域整体移动 */
    private TrendLine findRangeTouch(Point point) {
        TrendLine selected = getSelectedLine();
        if (selected == null || selected.getType() != TrendLine.TYPE_RANGE) {
            return null;
        }
        float[] ys = getRangeEdgeYs(selected);
        if (ys == null) {
            return null;
        }
        double toEdge = Math.abs(point.y - ys[1]);
        double toBase = Math.abs(point.y - ys[0]);
        if (toEdge <= Const.EDIT_DISTANCE && toEdge < toBase) {
            return selected;
        }
        return null;
    }

    private void onRangeTouch(int action, Point point) {
        rangeCurrentY = point.y;
        if (action == MotionEvent.ACTION_UP) {
            if (Math.abs(rangeCurrentY - rangeDownY) > TAP_SLOP_PX) {
                saveRangeDrag(rangeLine);
            }
            selectedLineId = rangeLine.getId();
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            rangeLine = null;
        }
        invalidate();
    }

    private void saveRangeDrag(TrendLine line) {
        float[] ys = getRangeEdgeYs(line);
        if (ys == null) {
            return;
        }
        float price1 = line.getPrice1();
        float price2 = getPrice(new Point(0, Math.round(ys[1] + rangeCurrentY - rangeDownY)));
        TrendLine trendLine = new TrendLine();
        trendLine.setId(line.getId());
        trendLine.setSymbol(activity.getSymbol());
        trendLine.setTimeFrame(activity.getTrendLineTimeFrame());
        trendLine.setType(TrendLine.TYPE_RANGE);
        trendLine.setColor(line.getColor());
        trendLine.setXOffsets(line.getXOffsets());
        trendLine.setDate1(line.getDate1());
        trendLine.setDate2(line.getDate2());
        trendLine.setPrice1(price1);
        trendLine.setPrice2(price2);
        activity.saveTrendLine(trendLine);
    }

    /* 拖动另一侧边界线时该边按位移移动（不跳到手指位置）；整体拖动时两边同步平移，其余使用保存位置 */
    private float[] rangeDrawYs(TrendLine line, float y1, float y2) {
        if (rangeLine != null && rangeLine.getId() == line.getId()) {
            return new float[] {y1, y2 + rangeCurrentY - rangeDownY};
        }
        if (channelLine != null && channelMove && channelLine.getId() == line.getId()
                && currentPoint != null && downPoint != null) {
            int dy = currentPoint.y - downPoint.y;
            return new float[] {y1 + dy, y2 + dy};
        }
        return new float[] {y1, y2};
    }

    /* 区间：半透明背景横跨画面，两边为半透明横线；圆圈在选中时由 drawSelectedHandles 绘制 */
    private void drawRange(Canvas canvas, Paint paint, float y1, float y2) {
        int width = getWidth();
        Paint fill = new Paint(paint);
        fill.setStyle(Paint.Style.FILL);
        fill.setAlpha(RANGE_FILL_ALPHA);
        canvas.drawRect(0, Math.min(y1, y2), width, Math.max(y1, y2), fill);
        Paint edge = new Paint(paint);
        edge.setAlpha(RANGE_EDGE_ALPHA);
        canvas.drawLine(0, y1, width, y1, edge);
        if (y2 != y1) {
            canvas.drawLine(0, y2, width, y2, edge);
        }
    }

    /* 按线型绘制：通道线带平行线，斐波那契线为水平回撤线（0在第二点，1在第一点） */
    private void drawLineShape(Canvas canvas, Paint paint, float x1, float y1,
                               float x2, float y2, int type, float offsetPx) {
        this.drawLineShape(canvas, paint, x1, y1, x2, y2, type, offsetPx, null);
    }

    private void drawLineShape(Canvas canvas, Paint paint, float x1, float y1,
                               float x2, float y2, int type, float offsetPx, Float fixedPrice) {
        if (type == TrendLine.TYPE_VERTICAL) {
            drawVerticalDateAndLine(canvas, paint, x2,
                    this.getDate(new Point(Math.round(x2), Math.round(y2))));
            return;
        }
        if (type == TrendLine.TYPE_RANGE) {
            drawRange(canvas, paint, y1, y2);
            return;
        }
        if (type == TrendLine.TYPE_CIRCLE) {
            Paint.Style style = paint.getStyle();
            float strokeWidth = paint.getStrokeWidth();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Const.CHART_LINE_WIDTH);
            canvas.drawCircle(x2, y2, CIRCLE_RADIUS_PX, paint);
            paint.setStrokeWidth(strokeWidth);
            paint.setStyle(style);
            return;
        }
        if (type == TrendLine.TYPE_FIBONACCI) {
            this.drawFibonacci(canvas, paint, x1, y1, x2, y2);
            return;
        }
        if (type == TrendLine.TYPE_BOX) {
            Paint.Style style = paint.getStyle();
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawRect(Math.min(x1, x2), Math.min(y1, y2),
                    Math.max(x1, x2), Math.max(y1, y2), paint);
            paint.setStyle(style);
            this.drawBoxCandleCount(canvas, paint, x1, y1, x2, y2);
            return;
        }
        float[] ends = this.getLineEnds(x1, y1, x2, y2, type);
        canvas.drawLine(ends[0], ends[1], ends[2], ends[3], paint);
        if (type == TrendLine.TYPE_HORIZONTAL) {
            this.drawHorizontalPrice(canvas, paint, y1, fixedPrice);
        }
        if (type == TrendLine.TYPE_CHANNEL) {
            canvas.drawLine(x1, y1 + offsetPx, x2, y2 + offsetPx, paint);
            if (offsetPx != 0) {
                Paint midline = new Paint(paint);
                midline.setStyle(Paint.Style.STROKE);
                midline.setPathEffect(new DashPathEffect(new float[] {10, 8}, 0));
                canvas.drawLine(x1, y1 + offsetPx / 2f, x2, y2 + offsetPx / 2f, midline);
            }
        }
    }

    /* 框体内的K线数量（含左右边缘所在的K线），以框体颜色显示在内部左上角 */
    private void drawBoxCandleCount(Canvas canvas, Paint linePaint, float x1, float y1,
                                    float x2, float y2) {
        int width = comnInfo.getStickWidth();
        if (width <= 0) {
            return;
        }
        float left = Math.min(x1, x2);
        float right = Math.max(x1, x2);
        int count = (int) (Math.floor(right / width) - Math.floor(left / width)) + 1;
        Paint textPaint = new Paint(linePaint);
        textPaint.setStyle(Paint.Style.FILL);
        textPaint.setTextSize(Const.FONT_SIZE_LARGE);
        textPaint.setFakeBoldText(true);
        float margin = 10;
        // 按数字实际的字形边界定位，使其与左、上边框的视觉距离都等于margin
        String text = String.valueOf(count);
        Rect bounds = new Rect();
        textPaint.getTextBounds(text, 0, text.length(), bounds);
        float textWidth = bounds.width();
        // 左边缘在画面外时，数字贴着画面左侧显示，但不超出框体右边缘
        float visibleLeft = Math.min(Math.max(left, 0), right - margin - textWidth);
        float x = visibleLeft + margin - bounds.left;
        float y = Math.max(Math.min(y1, y2), 0) + margin - bounds.top;
        canvas.drawText(text, x, y, textPaint);
    }

    /* 水平线的价格：显示在线上方，上方放不下（超出上边沿）时显示在线下方 */
    private void drawHorizontalPrice(Canvas canvas, Paint linePaint, float y, Float fixedPrice) {
        float price = fixedPrice != null ? fixedPrice
                : this.getPrice(new Point(0, Math.round(y)));
        String text = getLimitDigit(price);
        Paint textPaint = new Paint(linePaint);
        textPaint.setStyle(Paint.Style.FILL);
        textPaint.setTextSize(Const.FONT_SIZE_LARGE);
        textPaint.setFakeBoldText(true);
        drawRightPriceText(canvas, textPaint, text, horizontalPriceBaseline(textPaint, y));
    }

    private float horizontalPriceBaseline(Paint textPaint, float y) {
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float margin = 2;
        float baseline = y - margin - fm.descent;
        if (baseline + fm.ascent < 0) {
            baseline = y + margin - fm.ascent;
        }
        return baseline;
    }

    private void drawFibonacci(Canvas canvas, Paint paint, float x1, float y1,
                               float x2, float y2) {
        float textSize = paint.getTextSize();
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setFakeBoldText(true);
        canvas.drawLine(x1, y1, x2, y2, paint);
        float left = Math.min(x1, x2);
        for (float level : FIB_LEVELS) {
            float y = y2 + (y1 - y2) * level;
            canvas.drawLine(left, y, comnInfo.getScreenWidth(), y, paint);
            String label = String.format(Locale.US, "%s (%s)", level,
                    getLimitDigit(this.getPrice(new Point(0, Math.round(y)))));
            canvas.drawText(label, left + 4, y - 4, paint);
        }
        paint.setFakeBoldText(false);
        paint.setTextSize(textSize);
    }

    private float getPriceTextRight() {
        return getWidth() - 4 * getResources().getDisplayMetrics().density;
    }

    private void drawRightPriceText(Canvas canvas, Paint paint, String text, float baseline) {
        Paint.Align previousAlign = paint.getTextAlign();
        paint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(text, getPriceTextRight(), baseline, paint);
        paint.setTextAlign(previousAlign);
    }

    /* TD Sequential Setup and Countdown counts */
    private void drawTDtdSequential(Canvas canvas) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(Const.FONT_SIZE_LARGE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        Paint.FontMetrics metrics = paint.getFontMetrics();
        float textHeight = metrics.descent - metrics.ascent;
        float margin = 3 * getResources().getDisplayMetrics().density;
        float stackGap = 2 * getResources().getDisplayMetrics().density;
        List<RectF> countdownBounds = new ArrayList<>();
        for (int i = 0; i < maxStickCount; i++) {
            StickInfo stickInfo = stickList.get(i);
            int setupUp = stickInfo.getTdSequentialUp();
            int setupDown = stickInfo.getTdSequentialDown();
            int countdownUp = stickInfo.getTdCountdownUp();
            int countdownDown = stickInfo.getTdCountdownDown();
            if (setupUp == 0 && setupDown == 0
                    && countdownUp == 0 && countdownDown == 0) {
                continue;
            }
            float x = stickInfo.getStickRect().centerX();
            float highY = stickInfo.getYPoint(stickInfo.getHigh());
            float lowY = stickInfo.getYPoint(stickInfo.getLow());
            float topY = Math.min(highY, lowY);
            float bottomY = Math.max(highY, lowY);
            if (setupUp == 9) {
                paint.setColor(Color.parseColor("#00FF00"));
                canvas.drawText(String.valueOf(setupUp), x,
                        topY - margin - metrics.descent, paint);
            }
            if (setupDown == 9) {
                paint.setColor(Color.parseColor("#FFB6C1"));
                canvas.drawText(String.valueOf(setupDown), x,
                        bottomY + margin - metrics.ascent, paint);
            }

            if (countdownUp > 0) {
                paint.setColor(Color.rgb(255, 167, 38));
                float baseline = topY - margin - metrics.descent;
                if (setupUp == 9) {
                    baseline -= textHeight + stackGap;
                }
                drawCountdownLabel(canvas, paint, String.valueOf(countdownUp), x,
                        baseline, textHeight + stackGap, true, countdownBounds);
            }
            if (countdownDown > 0) {
                paint.setColor(Color.rgb(79, 195, 247));
                float baseline = bottomY + margin - metrics.ascent;
                if (setupDown == 9) {
                    baseline += textHeight + stackGap;
                }
                drawCountdownLabel(canvas, paint, String.valueOf(countdownDown), x,
                        baseline, textHeight + stackGap, false, countdownBounds);
            }
        }
    }

    private void drawCountdownLabel(Canvas canvas, Paint paint, String text, float x,
                                    float baseline, float step, boolean moveUp,
                                    List<RectF> occupiedBounds) {
        Rect textBounds = new Rect();
        paint.getTextBounds(text, 0, text.length(), textBounds);
        float textOffset = paint.measureText(text) / 2;
        RectF labelBounds = new RectF(
                x + textBounds.left - textOffset, baseline + textBounds.top,
                x + textBounds.right - textOffset, baseline + textBounds.bottom);
        while (intersectsAny(labelBounds, occupiedBounds)) {
            float offset = moveUp ? -step : step;
            labelBounds.offset(0, offset);
            baseline += offset;
        }
        canvas.drawText(text, x, baseline, paint);
        occupiedBounds.add(labelBounds);
    }

    private boolean intersectsAny(RectF bounds, List<RectF> otherBounds) {
        for (RectF other : otherBounds) {
            if (bounds.left < other.right && bounds.right > other.left
                    && bounds.top < other.bottom && bounds.bottom > other.top) {
                return true;
            }
        }
        return false;
    }

    /* 日期对应的X坐标：画面内取K线中心；画面外按K线间距或时间比例外推 */
    private int getX(String date) {
        if (date == null || stickList == null || stickList.isEmpty()) {
            return NO_X;
        }
        int visible = Math.min(comnInfo.getMaxStickCount(stickList.size()), stickList.size());
        StickInfo anchor = stickList.get(0);
        if (activity.getCandleDateIndex() != null) {
            Integer x = activity.getCandleDateIndex().xForDate(date, anchor.getDate(),
                    anchor.getLineRect().centerX(), comnInfo.getStickWidth());
            if (x != null) {
                return x;
            }
        }
        for (int i = 0; i < visible; i++) {
            StickInfo stick = stickList.get(i);
            if (date.equals(stick.getDate())) {
                return stick.getLineRect().centerX();
            }
        }
        if (visible < 2) {
            return NO_X;
        }
        StickInfo newest = stickList.get(0);
        StickInfo oldest = stickList.get(visible - 1);
        int x0 = newest.getLineRect().centerX();
        int xN = oldest.getLineRect().centerX();
        // 已加载但在画面左侧的K线按序号计算
        for (int i = visible; i < stickList.size(); i++) {
            if (date.equals(stickList.get(i).getDate())) {
                return Math.round(x0 - i * (float) (x0 - xN) / (visible - 1));
            }
        }
        long t = parseTime(date);
        long t0 = parseTime(newest.getDate());
        long tN = parseTime(oldest.getDate());
        if (t == NO_TIME || t0 == NO_TIME || tN == NO_TIME || t0 == tN) {
            return NO_X;
        }
        return (int) Math.round(xN + (double) (t - tN) * (x0 - xN) / (t0 - tN));
    }

    private long parseTime(String date) {
        try {
            SimpleDateFormat format = new SimpleDateFormat(
                    date.length() == 8 ? "yyyyMMdd" : "yyyy-MM-dd HH:mm", Locale.US);
            format.setTimeZone(TimeZone.getTimeZone("UTC"));
            return format.parse(date).getTime();
        } catch (Exception e) {
            return NO_TIME;
        }
    }

    /* 超过价格边界线,按照边界线计算 */
    private int getY(float price) {
        StickInfo stick = stickList.get(0);
        if (stick.getMaxValue() < price || stick.getMinValue() > price) {
            return -1;
        } else {
            return stick.getYPoint(price);
        }
    }

    /* 表示时,MACD区域内画线也可以表示 */
    private Point getLinePoint(TrendLine line, int index) {
        return index == 0
                ? getVirtualPoint(line.getDate1(), line.getPrice1(), line.getXOffset(0))
                : getVirtualPoint(line.getDate2(), line.getPrice2(), line.getXOffset(1));
    }

    private Point getVirtualPoint(String date, float price, float offset) {
        int x = this.getX(date);
        if (x == NO_X) {
            return null;
        }
        return new Point(DrawingXPosition.x(x, comnInfo.getStickWidth(), offset),
                stickList.get(0).getYPoint(price));
    }

    /* 单击事件，由Activity转发事件 */
    public void onSingleTapConfirmed(MotionEvent e) {
        if (activity.kLine.equals(Const.K_Line.Normal.toString())) {// K線図
            activity.kLine = Const.K_Line.Average.toString();
        } else {// 平均K線図
            activity.kLine = Const.K_Line.Normal.toString();
        }
        activity.showUI();
    }

    /* 价格显示精度 */
    public String getLimitDigit(float value) {
        String symbol = activity.getSymbol();
        DecimalFormat format = "bnbs".equals(symbol) || "ethbtc".equals(symbol) ? bnbsDigitFormat
                : "xrp".equals(symbol) ? xrpDigitFormat
                : "btc".equals(symbol) || "eth".equals(symbol) || "hype".equals(symbol)
                ? btcDigitFormat : digitFormat;
        return format.format(value).replaceAll("-", "－");
    }

    public void setTouchPoint(Point touchPoint) {
        this.touchPoint = touchPoint;
    }

    public void setTouchedDate(String date) {
        this.touchedDate = date;
    }

    // 根据触摸位置,将x轴调整为同位置K线的中心
    public StickInfo getRelatedStick(float x) {
        for (int i = 0; i < maxStickCount; i++) {
            StickInfo stickInfo = stickList.get(i);
            int left = (stickInfo.getIndex() - 1) * comnInfo.getStickWidth();
            if (x >= left && x < left + comnInfo.getStickWidth()) {
                return stickInfo;
            }
        }
        return null;
    }

    public List<StickInfo> getStickList() {
        return stickList;
    }

    public void setCurrentValue(Float currentValue) {
        this.currentValue = currentValue;
    }

    // 点到直线的最短距离的判断 点（x0,y0） 到由两点组成的线段（x1,y1） ,( x2,y2 )
    private double pointToLine(int x1, int y1, int x2, int y2, int x0,
                               int y0) {
        double space = 0;
        double a, b, c;
        a = lineSpace(x1, y1, x2, y2);// 线段的长度
        b = lineSpace(x1, y1, x0, y0);// (x1,y1)到点的距离
        c = lineSpace(x2, y2, x0, y0);// (x2,y2)到点的距离
        if (c <= 0.000001 || b <= 0.000001) {
            space = 0;
            return space;
        }
        if (a <= 0.000001) {
            space = b;
            return space;
        }
        if (c * c >= a * a + b * b) {
            space = b;
            return space;
        }
        if (b * b >= a * a + c * c) {
            space = c;
            return space;
        }
        double p = (a + b + c) / 2;// 半周长
        double s = Math.sqrt(p * (p - a) * (p - b) * (p - c));// 海伦公式求面积
        space = 2 * s / a;// 返回点到线的距离（利用三角形面积公式求高）
        return space;
    }

    // 计算两点之间的距离
    private double lineSpace(int x1, int y1, int x2, int y2) {
        double lineLength = 0;
        lineLength = Math.sqrt((x1 - x2) * (x1 - x2) + (y1 - y2)
                * (y1 - y2));
        return lineLength;
    }
}
