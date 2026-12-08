package com.finance.model.net;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

final class BnbsMarketData {
    private static final String CONTRACT = "0xc07ef1c7af6112c34a110809c6c8efb343e63a64";
    private static final String CANDLES_URL = "https://dquery.sintral.io/u-kline/v1/k-line/candles"
            + "?address=" + CONTRACT + "&platform=bsc";

    private BnbsMarketData() {
    }

    static List<Candle> fetchCandles(String interval, int limit, Long endTime)
            throws IOException, JSONException {
        String providerInterval;
        switch (interval) {
            case "5m": providerInterval = "5min"; break;
            case "15m": providerInterval = "15min"; break;
            case "1h": case "4h": case "1d": providerInterval = interval; break;
            default: throw new IllegalArgumentException("Unsupported BNBs interval: " + interval);
        }
        String url = CANDLES_URL + "&interval=" + providerInterval + "&limit=" + limit;
        if (endTime != null) {
            url += "&to=" + endTime;
        }
        return parseCandles(fetchUrl(url), endTime);
    }

    static List<Candle> parseCandles(String json, Long endTime)
            throws IOException, JSONException {
        JSONObject response = new JSONObject(json);
        JSONObject status = response.getJSONObject("status");
        if (!"0".equals(status.getString("error_code"))) {
            throw new IOException("BNBs candle provider: " + status.getString("error_message"));
        }
        JSONArray rows = response.getJSONArray("data");
        List<Candle> candles = new ArrayList<>();
        long previous = -1;
        for (int i = 0; i < rows.length(); i++) {
            JSONArray row = rows.getJSONArray(i);
            if (row.length() < 6) {
                throw new IOException("Invalid BNBs candle");
            }
            long time = row.getLong(5);
            BigDecimal open = new BigDecimal(row.getString(0));
            BigDecimal high = new BigDecimal(row.getString(1));
            BigDecimal low = new BigDecimal(row.getString(2));
            BigDecimal close = new BigDecimal(row.getString(3));
            if (time <= previous || (endTime != null && time > endTime)
                    || open.signum() <= 0 || low.signum() <= 0
                    || high.compareTo(low) < 0 || close.compareTo(high) > 0
                    || close.compareTo(low) < 0) {
                throw new IOException("Invalid or unordered BNBs candle at " + time);
            }
            candles.add(new Candle(time, open, high.max(open), low.min(open), close));
            previous = time;
        }
        return candles;
    }

    static BigDecimal fetchPrice() throws IOException, JSONException {
        return BnbsSellMonitor.parseCurrentPrice(fetchUrl(BnbsSellMonitor.PRICE_URL));
    }

    static String currentRecord(String interval) throws IOException, JSONException {
        List<Candle> candles = fetchCandles(interval, 1, null);
        if (candles.isEmpty()) {
            throw new IOException("BNBs candle provider returned no data");
        }
        BigDecimal price = fetchPrice();
        Candle latest = candles.get(candles.size() - 1);
        long duration;
        switch (interval) {
            case "5m": duration = 5 * 60_000L; break;
            case "15m": duration = 15 * 60_000L; break;
            case "1h": duration = 60 * 60_000L; break;
            case "4h": duration = 4 * 60 * 60_000L; break;
            case "1d": duration = 24 * 60 * 60_000L; break;
            default: throw new IllegalArgumentException("Unsupported BNBs interval: " + interval);
        }
        long currentTime = Math.floorDiv(System.currentTimeMillis(), duration) * duration;
        if (latest.time > currentTime) {
            throw new IOException("BNBs candle timestamp is in the future");
        }
        if (latest.time < currentTime) {
            latest = new Candle(currentTime, latest.close, latest.close, latest.close, latest.close);
        }
        Candle current = new Candle(latest.time, latest.open, latest.high.max(price),
                latest.low.min(price), price);
        return "1d".equals(interval)
                ? current.formatDate("yyyyMMdd", "UTC") + current.values()
                : current.intradayRecord();
    }

    private static String fetchUrl(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("Market data HTTP " + status);
            }
            StringBuilder result = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    result.append(line);
                }
            }
            return result.toString();
        } finally {
            connection.disconnect();
        }
    }

    static final class Candle {
        final long time;
        final BigDecimal open;
        final BigDecimal high;
        final BigDecimal low;
        final BigDecimal close;

        Candle(long time, BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal close) {
            this.time = time;
            this.open = open;
            this.high = high;
            this.low = low;
            this.close = close;
        }

        String dailyRecord() {
            return formatDate("yyyy-MM-dd", "UTC") + values();
        }

        String intradayRecord() {
            return time + "," + formatDate("yyyy-MM-dd HH:mm", "Asia/Tokyo") + values();
        }

        private String values() {
            return "," + open.toPlainString() + "," + high.toPlainString()
                    + "," + low.toPlainString() + "," + close.toPlainString();
        }

        private String formatDate(String pattern, String zone) {
            SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.US);
            format.setTimeZone(TimeZone.getTimeZone(zone));
            return format.format(new Date(time));
        }
    }
}
