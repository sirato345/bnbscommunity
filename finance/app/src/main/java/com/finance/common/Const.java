package com.finance.common;

/**
 * Created by gu zihan on 03/29/2015.
 */
public class Const {

    public static final String DB_NAME = "finance.db";

    public static final String BMNR_HISTORY_START = "20210501";

    public static final String SYMBOL_PROPERTY = "symbol.properties";

    public static final String TREND_LINE_TABLE = "trendline";

    public static final String LOG_FILE = "finance_log_";

    public static final String ERR_FILE = "finance_err_";

    public static final int DB_VERSION = 19;

    public static String[] timeFrames = new String[] { "d", "w", "m", "q", "y" };

    // 平均Ｋ线的平滑周期
    public static final int SMOOTHED = 4;

    // Stick Viewの高さの比率
    public static final int WEIGHT_STICK = 15;

    // MACD Viewの高さの比率
    public static final int WEIGHT_MACD = 8;

    // Date Viewの高さの比率
    public static final int WEIGHT_DATE = 1;

    public static final int MACD_AREA_HEIGHT_SHIFT = 0;
    // KDJ和MACD同时显示时，MACD区域额外增加的高度(px)
    public static int MACD_BOTH_EXTRA_HEIGHT;

    public static int MACD_CHART_VERTICAL_INSET;
    // KDJ+MACD同时显示时，两图之间的上下边距(px)
    public static final int MACD_BOTH_INNER_INSET = 0;
    public static int MACD_BOTH_OUTER_INSET;

    // 画面全体の高さの比率
    public static final int WEIGHT_ALL = 24;

    // 文字サイズ
    public static int FONT_SIZE;
    // 恐慌指数、Z-Score画面的色带颜色（绿：80以上，红：20以下）
    public static final int BAND_GREEN_COLOR = 0x6600C07A;
    public static final int BAND_RED_COLOR = 0x66FF3B3B;
    // 恐慌指数画面的背景
    public static final int FEAR_GREED_BACKGROUND = 0xFF000000;

    // 文字サイズ
    public static int FONT_SIZE_MIDDLE;

    // 文字サイズ
    public static int FONT_SIZE_HALF;

    // 文字サイズ_ビッグ
    public static int FONT_SIZE_LARGE;

    // 文字サイズ_ビッグ
    public static int FONT_SIZE_ARROW;

    public static float CHART_LINE_WIDTH;

    // SAR在价格下方（上涨）/上方（下跌）的颜色
    public static final int SAR_RISING_COLOR = 0xFF00E676;
    public static final int SAR_FALLING_COLOR = 0xFFFF5252;
    // 布林带外轨颜色
    public static final int BOLL_OUTER_COLOR = 0xFF40C4FF;
    // 10/20/50/200/350日均线的颜色（SAR绿、黄、亮橙、青、玫红）
    public static final int[] AVERAGE_COLORS =
            {SAR_RISING_COLOR, 0xFFFFFF00, 0xFFFF9100, 0xFF00FFFF, 0xFFFF4081};
    // 画线颜色选择：与均线颜色和顺序一致，再加上BOLL的蓝（SAR的绿已是10日线的颜色）
    public static final int[] TREND_COLORS = {
            AVERAGE_COLORS[0], AVERAGE_COLORS[1], AVERAGE_COLORS[2],
            AVERAGE_COLORS[3], AVERAGE_COLORS[4],
            BOLL_OUTER_COLOR};
    public static float TREND_LINE_WIDTH;

    // 編集要否の距離
    public static int EDIT_DISTANCE;

    // タイムフレーム
    public enum TimeFrame {
        d("d"), d3("3d"), w("w"), m("m"), q("q"), y("y"),
        h4("4h"), h1("1h"), m15("15m"), m5("5m"), m2M("2M");

        private final String value;

        TimeFrame(String value) {
            this.value = value;
        }

        @Override
        public String toString() {
            return value;
        }
    }
    // MACDタイプ
    public enum Macd {
        Single, Double, KDJ, Both;
    }
    // ローソク線タイプ
    public enum K_Line {
        Normal, Average;
    }
    // ローソク線タイプ
    public enum Symbol {
        btc, eth, xrp, bnbs, dow, sp500, nasdaq, nikkei, usdx, usbond, bmnr, mstr, xauusd, xagusd, fng,
        ethbtc, hype
    }

    /* 2M（2个月）周期仅对BTC、ETH、ETH/BTC提供，由月线合成 */
    public static boolean isTwoMonthSymbol(String symbol) {
        return Symbol.btc.toString().equals(symbol)
                || Symbol.eth.toString().equals(symbol)
                || Symbol.ethbtc.toString().equals(symbol);
    }

    /* BMNR类股票（与加密货币相关，使用恐慌指数图标和盘外报价） */
    public static boolean isBmnrClassSymbol(String symbol) {
        return Symbol.bmnr.toString().equals(symbol)
                || Symbol.mstr.toString().equals(symbol);
    }

    /* 使用Yahoo实时报价（指数、BMNR类股票）的品种，日经指数按东京交易时间处理 */
    public static boolean isUsIndexSymbol(String symbol) {
        return Symbol.dow.toString().equals(symbol)
                || Symbol.sp500.toString().equals(symbol)
                || Symbol.nasdaq.toString().equals(symbol)
                || Symbol.nikkei.toString().equals(symbol)
                || isBmnrClassSymbol(symbol);
    }
    // 表示モード（缩小）
    public static int ZOOM_IN;
    // 表示モード（放大）
    public static int ZOOM_OUT;

    public static final String KEY_STICK_WIDTH = "StickWidth";

    public static final String KEY_TIME_FRAME = "TimeFrame";

    public static final String KEY_MACD = "Macd";

    public static final String KEY_K_LINE = "K_Line";

    public static final String KEY_SYMBOL = "Symbol";

    public static final String KEY_RESULT = "result";

    public static final String KEY_EDIT_MODE = "eidt_mode";

    public static final String KEY_AVG_10_DISP = "isAvg10Disp";

    public static final String KEY_AVG_20_DISP = "isAvg20Disp";

    public static final String KEY_AVG_50_DISP = "isAvg50Disp";

    public static final String MESSAGE_1 = "銘柄定義ファイルの取得に失敗しました。";

    public static final String MESSAGE_2 = "DB初期データ定義ファイル取得失敗。";

    public static final String MESSAGE_4 = "没有网络连接";

    public static final String MESSAGE_6 = "アクセスURLが不正";

    public static final String SUCCESS = "成功";
    // 設定画面Activityの戻り値取得用
    public final static int REQUEST_CODE = 1;
    // 画面の右側からのスペース数（DP）
    public static final int DEFAULT_OFFSET = 8;

    public static final int STATUS_BAR_HEIGHT = 75;

    // 以该密度（480dpi实机）为基准的像素值，其他屏幕按密度等比缩放，使画面的dp尺寸保持一致
    public static final float REFERENCE_DENSITY = 3f;

    private static float uiScale = 1f;

    /* 由Application在启动时调用，设置各像素常量的缩放 */
    public static void applyDensity(float density) {
        uiScale = density / REFERENCE_DENSITY;
        MACD_BOTH_EXTRA_HEIGHT = scale(200);
        MACD_CHART_VERTICAL_INSET = scale(100);
        MACD_BOTH_OUTER_INSET = scale(80);
        FONT_SIZE = scale(40);
        FONT_SIZE_MIDDLE = scale(42);
        FONT_SIZE_HALF = FONT_SIZE_MIDDLE / 2;
        FONT_SIZE_LARGE = scale(48);
        FONT_SIZE_ARROW = scale(60);
        CHART_LINE_WIDTH = 6f * uiScale;
        TREND_LINE_WIDTH = CHART_LINE_WIDTH * 0.8f;
        EDIT_DISTANCE = scale(50);
        ZOOM_IN = scale(10);
        ZOOM_OUT = scale(18);
    }

    /* 将基准像素值按当前缩放比例换算 */
    public static int scale(int basePx) {
        return Math.round(basePx * uiScale);
    }

    static {
        applyDensity(REFERENCE_DENSITY);
    }
}
