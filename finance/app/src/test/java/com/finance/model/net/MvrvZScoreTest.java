package com.finance.model.net;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class MvrvZScoreTest {
    @Test
    public void computesZScoreWithExpandingPopulationDeviation() {
        List<String> dates = Arrays.asList("20240101", "20240102", "20240103");
        List<Double> caps = Arrays.asList(100.0, 200.0, 300.0);
        // 已实现市值 = 市值 / MVRV = 100, 100, 200
        List<Double> mvrvs = Arrays.asList(1.0, 2.0, 1.5);
        List<String> records = MvrvZScore.computeRecords(dates, caps, mvrvs);
        // 第一天只有一个样本，标准差为0，不输出
        assertEquals(2, records.size());
        assertEquals("20240102,2.0000,2.0000,2.0000,2.0000", records.get(0));
        assertEquals("20240103,1.2247,1.2247,1.2247,1.2247", records.get(1));
    }

    @Test
    public void skipsDaysWithMissingMarketCapOrMvrv() {
        List<String> dates = Arrays.asList("20240101", "20240102", "20240103", "20240104");
        List<Double> caps = Arrays.asList(100.0, Double.NaN, 200.0, 300.0);
        List<Double> mvrvs = Arrays.asList(1.0, 1.0, 0.0, 1.5);
        List<String> records = MvrvZScore.computeRecords(dates, caps, mvrvs);
        // 只有第1、4天有效：两个样本(100,300)，均值200，标准差100，realized=200，z=(300-200)/100
        assertEquals(1, records.size());
        assertEquals("20240104,1.0000,1.0000,1.0000,1.0000", records.get(0));
    }
}
