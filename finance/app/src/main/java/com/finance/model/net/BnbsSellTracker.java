package com.finance.model.net;

import androidx.annotation.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BnbsSellTracker {
    private static final String TOKEN = "0xc07ef1c7af6112c34a110809c6c8efb343e63a64";
    private final Set<String> seen = new HashSet<>();
    private boolean initialized;

    public static class Trade {
        public final String id;
        public final String fromToken;
        public final BigDecimal amount;
        public final String transactionHash;
        @Nullable public final String transactionSender;

        public Trade(String id, String fromToken, BigDecimal amount, String transactionHash,
                     @Nullable String transactionSender) {
            this.id = id;
            this.fromToken = fromToken;
            this.amount = amount;
            this.transactionHash = transactionHash;
            this.transactionSender = transactionSender;
        }
    }

    public List<Trade> accept(List<Trade> trades) {
        List<Trade> alerts = new ArrayList<>();
        for (Trade trade : trades) {
            if (seen.add(trade.id) && initialized
                    && TOKEN.equalsIgnoreCase(trade.fromToken)
                    && trade.amount.compareTo(new BigDecimal("10000")) >= 0) {
                alerts.add(trade);
            }
        }
        initialized = true;
        return alerts;
    }
}
