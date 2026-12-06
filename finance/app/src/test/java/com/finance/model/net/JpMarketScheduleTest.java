package com.finance.model.net;

import org.junit.Test;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class JpMarketScheduleTest {
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");

    private static long at(int year, int month, int day, int hour, int minute) {
        return LocalDate.of(year, month, day).atTime(hour, minute).atZone(TOKYO).toEpochSecond();
    }

    @Test
    public void nextOpenIsTodayBeforeOpenAndNextTradingDayAfter() {
        // 2025-03-12 是周三
        assertEquals(at(2025, 3, 12, 9, 0), JpMarketSchedule.nextOpen(at(2025, 3, 12, 8, 0)));
        assertEquals(at(2025, 3, 13, 9, 0), JpMarketSchedule.nextOpen(at(2025, 3, 12, 9, 0)));
        assertEquals(at(2025, 3, 13, 9, 0), JpMarketSchedule.nextOpen(at(2025, 3, 12, 16, 0)));
    }

    @Test
    public void skipsWeekendsAndJapaneseHolidays() {
        // 周五收盘后 → 下周一
        assertEquals(at(2025, 3, 17, 9, 0), JpMarketSchedule.nextOpen(at(2025, 3, 14, 16, 0)));
        // 2025-05-02（周五）收盘后：5月3~6日连休（含振替休日）→ 5月7日
        assertEquals(at(2025, 5, 7, 9, 0), JpMarketSchedule.nextOpen(at(2025, 5, 2, 16, 0)));
        // 2024-12-30（周一）收盘后：年末年初休市 → 2025-01-06
        assertEquals(at(2025, 1, 6, 9, 0), JpMarketSchedule.nextOpen(at(2024, 12, 30, 16, 0)));
    }

    @Test
    public void recognizesSubstituteAndEquinoxHolidays() {
        // 2024-02-12 是2月11日（周日）的振替休日
        assertFalse(JpMarketSchedule.isTradingDay(LocalDate.of(2024, 2, 12)));
        // 2025-03-20 春分日、2025-09-23 秋分日
        assertFalse(JpMarketSchedule.isTradingDay(LocalDate.of(2025, 3, 20)));
        assertFalse(JpMarketSchedule.isTradingDay(LocalDate.of(2025, 9, 23)));
        // 平常的平日
        assertTrue(JpMarketSchedule.isTradingDay(LocalDate.of(2025, 3, 19)));
    }
}
