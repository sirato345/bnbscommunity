package com.finance.model.net;

import android.os.AsyncTask;

import com.finance.common.LogWriter;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Downloads HYPE daily candles from Hyperliquid.
 */
final class NetConnectorHyperliquid extends AsyncTask<Void, Void, String> {
    private static final String INFO_URL = "https://api.hyperliquid.xyz/info";
    private final NetOperatorYahoo operator;
    private final String symbol = "hype";
    private final long startTime;
    private final boolean historical;
    private final List<String> records = new ArrayList<>();

    NetConnectorHyperliquid(NetOperatorYahoo operator, long startTime, boolean historical) {
        this.operator = operator;
        this.startTime = startTime;
        this.historical = historical;
    }

    @Override
    protected String doInBackground(Void... params) {
        try {
            long endTime = System.currentTimeMillis();
            parseCandles(postCandleSnapshot("1d", startTime, endTime));
            if (records.isEmpty()) {
                throw new java.io.IOException("Hyperliquid HYPE history returned no candles");
            }
            return null;
        } catch (Exception e) {
            LogWriter.getWriter().error("Hyperliquid HYPE request failed: " + e);
            return e.getMessage() == null ? e.toString() : e.getMessage();
        }
    }

    /**
     * Returns the newest {@code count} HYPE candles in Binance kline shape
     * [openTime, open, high, low, close, volume], oldest first.
     */
    static String fetchCurrentKlines(String interval, int count) throws Exception {
        long endTime = System.currentTimeMillis();
        long startTime = endTime - (count + 1) * intervalMillis(interval);
        JSONArray candles = new JSONArray(postCandleSnapshot(interval, startTime, endTime));
        int from = Math.max(0, candles.length() - count);
        JSONArray klines = new JSONArray();
        for (int i = from; i < candles.length(); i++) {
            JSONObject candle = candles.getJSONObject(i);
            JSONArray kline = new JSONArray();
            kline.put(candle.getLong("t"));
            kline.put(candle.getString("o"));
            kline.put(candle.getString("h"));
            kline.put(candle.getString("l"));
            kline.put(candle.getString("c"));
            kline.put(candle.getString("v"));
            klines.put(kline);
        }
        if (klines.length() == 0) {
            throw new java.io.IOException("Hyperliquid returned no current HYPE candle");
        }
        return klines.toString();
    }

    private static String postCandleSnapshot(String interval, long startTime, long endTime)
            throws Exception {
        HttpURLConnection connection = null;
        try {
            String body = "{\"type\":\"candleSnapshot\",\"req\":{\"coin\":\"HYPE\","
                    + "\"interval\":\"" + interval + "\",\"startTime\":" + startTime
                    + ",\"endTime\":" + endTime + "}}";
            connection = (HttpURLConnection)new URL(INFO_URL).openConnection();
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new java.io.IOException("Hyperliquid HTTP " + responseCode);
            }
            StringBuilder response = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }
            return response.toString();
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static long intervalMillis(String interval) {
        switch (interval) {
            case "1m": return 60_000L;
            case "5m": return 5 * 60_000L;
            case "15m": return 15 * 60_000L;
            case "1h": return 60 * 60_000L;
            case "4h": return 4 * 60 * 60_000L;
            case "1d": return 24 * 60 * 60_000L;
            default: throw new IllegalArgumentException("Unsupported Hyperliquid interval: " + interval);
        }
    }

    private void parseCandles(String response) throws Exception {
        JSONArray candles = new JSONArray(response);
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        dateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
        for (int i = 0; i < candles.length(); i++) {
            JSONObject candle = candles.getJSONObject(i);
            String date = dateFormat.format(new Date(candle.getLong("t")));
            records.add(date + "," + candle.getString("o") + "," + candle.getString("h")
                    + "," + candle.getString("l") + "," + candle.getString("c"));
        }
    }

    @Override
    protected void onPostExecute(String error) {
        if (error != null) {
            operator.notifyError(symbol, error, historical);
        } else if (historical) {
            operator.updateHistory(symbol, records);
        } else {
            operator.updateLatestData(symbol, records);
        }
    }
}
