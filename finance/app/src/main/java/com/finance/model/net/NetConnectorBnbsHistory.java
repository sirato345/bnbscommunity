package com.finance.model.net;

import android.os.AsyncTask;

import com.finance.common.LogWriter;

import java.util.ArrayList;
import java.util.List;

final class NetConnectorBnbsHistory extends AsyncTask<Void, Void, String> {
    private static final int PAGE_SIZE = 500;
    private final NetOperatorYahoo operator;
    private final long startTime;
    private final boolean historical;
    private final List<String> records = new ArrayList<>();

    NetConnectorBnbsHistory(NetOperatorYahoo operator, long startTime, boolean historical) {
        this.operator = operator;
        this.startTime = startTime;
        this.historical = historical;
    }

    @Override
    protected String doInBackground(Void... params) {
        try {
            Long endTime = null;
            do {
                List<BnbsMarketData.Candle> page =
                        BnbsMarketData.fetchCandles("1d", PAGE_SIZE, endTime);
                if (page.isEmpty()) {
                    break;
                }
                for (BnbsMarketData.Candle candle : page) {
                    if (candle.time >= startTime) {
                        records.add(candle.dailyRecord());
                    }
                }
                long oldest = page.get(0).time;
                if (oldest <= startTime || page.size() < PAGE_SIZE) {
                    break;
                }
                if (endTime != null && oldest > endTime) {
                    throw new java.io.IOException("BNBs candle pagination did not advance");
                }
                endTime = oldest - 1;
            } while (true);
            if (records.isEmpty()) {
                throw new java.io.IOException("BNBs history returned no candles");
            }
            return null;
        } catch (java.io.IOException | org.json.JSONException | IllegalArgumentException e) {
            LogWriter.getWriter().error("BNBs history request failed: " + e);
            return e.toString();
        }
    }

    @Override
    protected void onPostExecute(String error) {
        if (error != null) {
            operator.notifyError("bnbs", error, historical);
        } else if (historical) {
            operator.updateHistory("bnbs", records);
        } else {
            operator.updateLatestData("bnbs", records);
        }
    }
}
