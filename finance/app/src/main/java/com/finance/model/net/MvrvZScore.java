package com.finance.model.net;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/*
 * 比特币MVRV Z-Score = (市值 - 已实现市值) / 市值的历史标准差。
 * 数据来自Coin Metrics社区接口（市值和MVRV），已实现市值 = 市值 / MVRV。
 */
public final class MvrvZScore {
    public interface Listener {
        /* records每行为 yyyyMMdd,z,z,z,z（与恐慌指数记录格式一致，取第5列），从旧到新 */
        void onUpdated(List<String> records);
    }

    private static final String FIRST_URL =
            "https://community-api.coinmetrics.io/v4/timeseries/asset-metrics"
                    + "?assets=btc&metrics=CapMrktCurUSD,CapMVRVCur&frequency=1d&page_size=10000";
    private static final String KLINE_URL =
            "https://api.binance.com/api/v3/klines?symbol=BTCUSDT&interval=1d&limit=30";
    // 文件名带版本：旧缓存没有补最近几天的数据，换名后强制重新获取一次
    private static final String CACHE_FILE = "mvrv_zscore_v2.csv";
    private static final long REFRESH_MS = 60L * 60L * 1000L;
    private static final int MAX_PAGES = 5;
    private static final double MAX_ABS_Z = 20;
    private static boolean loading;

    private MvrvZScore() {
    }

    /* 先回调缓存，缓存超过6小时（或不存在）再联网更新后回调一次；回调在后台线程 */
    public static void refreshIfDue(Context context, Listener listener) {
        synchronized (MvrvZScore.class) {
            if (loading) {
                return;
            }
            loading = true;
        }
        File cache = new File(context.getApplicationContext().getFilesDir(), CACHE_FILE);
        new Thread(() -> {
            try {
                boolean stale = !cache.exists()
                        || System.currentTimeMillis() - cache.lastModified() > REFRESH_MS;
                if (cache.exists()) {
                    List<String> cached = readCache(cache);
                    if (!cached.isEmpty()) {
                        listener.onUpdated(cached);
                    }
                }
                if (stale) {
                    List<String> records = fetchRecords();
                    if (!records.isEmpty()) {
                        writeCache(cache, records);
                        listener.onUpdated(records);
                    }
                }
            } catch (Exception ignored) {
                // 失败时保留缓存，下次进入画面再取
            } finally {
                synchronized (MvrvZScore.class) {
                    loading = false;
                }
            }
        }).start();
    }

    private static List<String> fetchRecords() throws IOException, JSONException {
        List<String> dates = new ArrayList<>();
        List<Double> marketCaps = new ArrayList<>();
        List<Double> mvrvs = new ArrayList<>();
        String url = FIRST_URL;
        for (int page = 0; page < MAX_PAGES && url != null; page++) {
            url = parsePage(request(url), dates, marketCaps, mvrvs);
        }
        try {
            fillRecentDays(dates, marketCaps, mvrvs);
        } catch (Exception ignored) {
            // 补最近几天失败时只用Coin Metrics已有的数据
        }
        return computeRecords(dates, marketCaps, mvrvs);
    }

    /* Coin Metrics要隔一两天才更新，最近几天用币安日K收盘价（当天为当前价）估算 */
    private static void fillRecentDays(List<String> dates, List<Double> marketCaps,
                                       List<Double> mvrvs) throws IOException, JSONException {
        int last = lastValidIndex(marketCaps, mvrvs);
        if (last < 0) {
            return;
        }
        SimpleDateFormat format = new SimpleDateFormat("yyyyMMdd", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        long start;
        try {
            start = format.parse(dates.get(last)).getTime();
        } catch (ParseException e) {
            return;
        }
        JSONArray klines = new JSONArray(request(KLINE_URL + "&startTime=" + start));
        List<String> priceDates = new ArrayList<>();
        List<Double> closes = new ArrayList<>();
        for (int i = 0; i < klines.length(); i++) {
            JSONArray kline = klines.getJSONArray(i);
            priceDates.add(format.format(new Date(kline.getLong(0))));
            closes.add(parseNumber(kline.getString(4)));
        }
        extendWithPrices(dates, marketCaps, mvrvs, priceDates, closes);
    }

    private static int lastValidIndex(List<Double> marketCaps, List<Double> mvrvs) {
        for (int i = marketCaps.size() - 1; i >= 0; i--) {
            double marketCap = marketCaps.get(i);
            double mvrv = mvrvs.get(i);
            if (marketCap > 0 && mvrv > 0 && !Double.isInfinite(marketCap)
                    && !Double.isInfinite(mvrv)) {
                return i;
            }
        }
        return -1;
    }

    /*
     * 对最后一个有效日期之后的价格日期补数据：市值按收盘价比例推算，已实现市值沿用最后一天
     * （它变化很慢），MVRV = 市值 / 已实现市值。
     */
    static void extendWithPrices(List<String> dates, List<Double> marketCaps, List<Double> mvrvs,
                                 List<String> priceDates, List<Double> closes) {
        int last = lastValidIndex(marketCaps, mvrvs);
        if (last < 0) {
            return;
        }
        String lastDate = dates.get(last);
        int basePriceIndex = priceDates.indexOf(lastDate);
        if (basePriceIndex < 0 || !(closes.get(basePriceIndex) > 0)) {
            return;
        }
        double basePrice = closes.get(basePriceIndex);
        double baseMarketCap = marketCaps.get(last);
        double realizedCap = baseMarketCap / mvrvs.get(last);
        for (int i = 0; i < priceDates.size(); i++) {
            double close = closes.get(i);
            if (priceDates.get(i).compareTo(lastDate) <= 0 || !(close > 0)
                    || Double.isInfinite(close)) {
                continue;
            }
            double marketCap = baseMarketCap * close / basePrice;
            dates.add(priceDates.get(i));
            marketCaps.add(marketCap);
            mvrvs.add(marketCap / realizedCap);
        }
    }

    private static String request(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(30000);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("Coin Metrics HTTP " + connection.getResponseCode());
            }
            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    body.append(line);
                }
            }
            return body.toString();
        } finally {
            connection.disconnect();
        }
    }

    /* 解析一页数据追加到列表，返回下一页地址（没有则null） */
    static String parsePage(String response, List<String> dates, List<Double> marketCaps,
                            List<Double> mvrvs) throws JSONException {
        JSONObject root = new JSONObject(response);
        JSONArray data = root.getJSONArray("data");
        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.getJSONObject(i);
            String time = item.optString("time", "");
            if (time.length() < 10) {
                continue;
            }
            dates.add(time.substring(0, 10).replace("-", ""));
            marketCaps.add(parseNumber(item.optString("CapMrktCurUSD", "")));
            mvrvs.add(parseNumber(item.optString("CapMVRVCur", "")));
        }
        String next = root.optString("next_page_url", "");
        return next.isEmpty() || "null".equals(next) ? null : next;
    }

    private static double parseNumber(String text) {
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /* 按时间从旧到新，用累计标准差计算每天的Z-Score；缺少或无效的数据跳过 */
    static List<String> computeRecords(List<String> dates, List<Double> marketCaps,
                                       List<Double> mvrvs) {
        List<String> records = new ArrayList<>();
        long count = 0;
        double mean = 0;
        double squares = 0;
        for (int i = 0; i < dates.size(); i++) {
            double marketCap = marketCaps.get(i);
            double mvrv = mvrvs.get(i);
            if (!(marketCap > 0) || !(mvrv > 0) || Double.isInfinite(marketCap)
                    || Double.isInfinite(mvrv)) {
                continue;
            }
            double realizedCap = marketCap / mvrv;
            count++;
            double delta = marketCap - mean;
            mean += delta / count;
            squares += delta * (marketCap - mean);
            double deviation = count > 1 ? Math.sqrt(squares / count) : 0;
            if (!(deviation > 0)) {
                continue;
            }
            double z = (marketCap - realizedCap) / deviation;
            z = Math.max(-MAX_ABS_Z, Math.min(MAX_ABS_Z, z));
            String value = String.format(Locale.US, "%.4f", z);
            records.add(dates.get(i) + "," + value + "," + value + "," + value + "," + value);
        }
        return records;
    }

    private static List<String> readCache(File file) throws IOException {
        List<String> records = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.split(",").length >= 5) {
                    records.add(line);
                }
            }
        }
        return records;
    }

    private static void writeCache(File file, List<String> records) throws IOException {
        File temp = new File(file.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            for (String record : records) {
                out.write((record + "\n").getBytes(StandardCharsets.UTF_8));
            }
        }
        if (!temp.renameTo(file)) {
            throw new IOException("Failed to save MVRV cache");
        }
    }
}
