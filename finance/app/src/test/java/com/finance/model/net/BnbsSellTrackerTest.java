package com.finance.model.net;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;

public class BnbsSellTrackerTest {
    private static final String BNBS = "0xc07ef1c7af6112c34a110809c6c8efb343e63a64";

    @Test
    public void minimumSellAmountIncludesBoundaryButNotSmallerFraction() {
        BnbsSellTracker tracker = new BnbsSellTracker();
        tracker.accept(Collections.emptyList());
        BnbsSellTracker.Trade below = trade("below", BNBS, "9999.999");
        BnbsSellTracker.Trade minimum = trade("minimum", BNBS, "10000");
        assertEquals(Collections.singletonList(minimum),
                tracker.accept(Arrays.asList(below, minimum)));
    }

    @Test
    public void ignoresHistoryBuysAndDuplicatesButReportsNewLargeSells() {
        BnbsSellTracker tracker = new BnbsSellTracker();
        BnbsSellTracker.Trade old = trade("old", BNBS, "80000");
        BnbsSellTracker.Trade sell = trade("sell", BNBS, "30000.1");
        BnbsSellTracker.Trade buy = trade("buy", "0xother", "90000");
        BnbsSellTracker.Trade small = trade("small", BNBS, "9999");
        assertEquals(0, tracker.accept(Collections.singletonList(old)).size());
        assertEquals(Collections.singletonList(sell),
                tracker.accept(Arrays.asList(old, sell, sell, buy, small)));
        assertEquals(0, tracker.accept(Arrays.asList(sell, buy, small)).size());
    }

    private BnbsSellTracker.Trade trade(String id, String token, String amount) {
        return new BnbsSellTracker.Trade(id, token, new BigDecimal(amount), "0xhash", null);
    }
}
