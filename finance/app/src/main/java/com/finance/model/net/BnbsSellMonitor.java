package com.finance.model.net;

import android.os.AsyncTask;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;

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
import java.util.ArrayList;
import java.util.List;

public class BnbsSellMonitor {
    private static final String POOL_URL = "https://api.geckoterminal.com/api/v2/networks/bsc/pools/"
            + "0x74716187c587866ec151990e2f22806a160493f4";
    private static final String PRICE_URL = "https://web3.binance.com/bapi/defi/v4/public/"
            + "wallet-direct/buw/wallet/market/token/dynamic/info?chainId=56&contractAddress="
            + "0xc07ef1c7af6112c34a110809c6c8efb343e63a64";
    private static final long INTERVAL_MS = 15000L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private BnbsSellTracker tracker;
    private int generation;
    private final Runnable refresh = this::request;

    public interface Listener {
        void onSell(BnbsSellTracker.Trade trade, @Nullable BigDecimal currentPriceUsd);
        void onPriceError(String error);
        void onError(String error);
        void onRecovered();
    }

    public interface PriceCallback {
        void onPrice(@Nullable BigDecimal currentPriceUsd);
    }

    private boolean failed;

    public BnbsSellMonitor(Listener listener) {
        this.listener = listener;
    }

    public void start() {
        generation++;
        tracker = new BnbsSellTracker();
        failed = false;
        handler.removeCallbacks(refresh);
        request();
    }

    public void stop() {
        generation++;
        handler.removeCallbacks(refresh);
    }

    private void request() {
        final int requestGeneration = generation;
        new AsyncTask<Void, Void, Result>() {
            @Override
            protected Result doInBackground(Void... unused) {
                try {
                    return new Result(fetch(), null);
                } catch (IOException | JSONException | IllegalArgumentException e) {
                    return new Result(null, e.toString());
                }
            }

            @Override
            protected void onPostExecute(Result result) {
                if (requestGeneration != generation) return;
                if (result.error != null) {
                    if (!failed) listener.onError(result.error);
                    failed = true;
                } else {
                    if (failed) listener.onRecovered();
                    failed = false;
                    List<BnbsSellTracker.Trade> alerts = tracker.accept(result.trades);
                    if (!alerts.isEmpty()) {
                        requestCurrentPrice(price -> {
                            for (BnbsSellTracker.Trade trade : alerts) {
                                listener.onSell(trade, price);
                            }
                        });
                    }
                }
                handler.postDelayed(refresh, INTERVAL_MS);
            }
        }.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
    }

    public void requestCurrentPrice(PriceCallback callback) {
        final int requestGeneration = generation;
        new AsyncTask<Void, Void, PriceResult>() {
            @Override
            protected PriceResult doInBackground(Void... unused) {
                try {
                    return new PriceResult(parseCurrentPrice(fetchUrl(PRICE_URL)), null);
                } catch (IOException | JSONException | IllegalArgumentException e) {
                    return new PriceResult(null, e.toString());
                }
            }

            @Override
            protected void onPostExecute(PriceResult result) {
                if (requestGeneration != generation) return;
                if (result.error != null) listener.onPriceError(result.error);
                callback.onPrice(result.price);
            }
        }.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
    }

    static BigDecimal parseCurrentPrice(String response) throws IOException, JSONException {
        BigDecimal price = new BigDecimal(new JSONObject(response)
                .getJSONObject("data").getString("price"));
        double numericPrice = price.doubleValue();
        if (price.signum() <= 0 || Double.isInfinite(numericPrice) || numericPrice == 0) {
            throw new IOException("Invalid BNBs Binance price");
        }
        return price;
    }

    private static List<BnbsSellTracker.Trade> fetch() throws IOException, JSONException {
        return parseTrades(fetchUrl(POOL_URL + "/trades"));
    }

    static List<BnbsSellTracker.Trade> parseTrades(String response) throws JSONException {
        JSONArray data = new JSONObject(response).getJSONArray("data");
        List<BnbsSellTracker.Trade> trades = new ArrayList<>();
        for (int i = 0; i < data.length(); i++) {
            JSONObject entry = data.getJSONObject(i);
            JSONObject attributes = entry.getJSONObject("attributes");
            trades.add(new BnbsSellTracker.Trade(entry.getString("id"),
                    attributes.getString("from_token_address"),
                    new BigDecimal(attributes.getString("from_token_amount")),
                    attributes.getString("tx_hash"),
                    attributes.optString("tx_from_address", null)));
        }
        return trades;
    }

    private static String fetchUrl(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setRequestProperty("Accept", "application/json, text/plain, */*");
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("Market data HTTP " + status);
            }
            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
            }
            return body.toString();
        } finally {
            connection.disconnect();
        }
    }

    private static class Result {
        final List<BnbsSellTracker.Trade> trades;
        final String error;

        Result(List<BnbsSellTracker.Trade> trades, String error) {
            this.trades = trades;
            this.error = error;
        }
    }

    private static class PriceResult {
        final BigDecimal price;
        final String error;

        PriceResult(BigDecimal price, String error) {
            this.price = price;
            this.error = error;
        }
    }
}
