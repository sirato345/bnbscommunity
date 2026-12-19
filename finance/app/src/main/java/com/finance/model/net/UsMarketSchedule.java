package com.finance.model.net;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;

public final class UsMarketSchedule {
    private static final ZoneId MARKET_ZONE = ZoneId.of("America/New_York");
    // 23/5 trading (since 2026-12-06): each trade date's session starts at 21:00 ET the evening before,
    // and the market pauses 20:00-21:00 ET daily, so the next session start is what resumes trading.
    private static final LocalTime SESSION_START = LocalTime.of(21, 0);
    private static final LocalTime SESSION_END = LocalTime.of(20, 0);

    private UsMarketSchedule() {
    }

    public static boolean isSessionOpen(long nowSeconds) {
        return sessionTradeDate(nowSeconds) != null;
    }

    /** End of the session containing nowSeconds, or 0 when no session is open. */
    public static long sessionClose(long nowSeconds) {
        LocalDate tradeDate = sessionTradeDate(nowSeconds);
        return tradeDate == null ? 0
                : tradeDate.atTime(SESSION_END).atZone(MARKET_ZONE).toEpochSecond();
    }

    private static LocalDate sessionTradeDate(long nowSeconds) {
        ZonedDateTime now = Instant.ofEpochSecond(nowSeconds).atZone(MARKET_ZONE);
        LocalDate today = now.toLocalDate();
        if (now.toLocalTime().isBefore(SESSION_END) && isTradingDay(today)) {
            return today;
        }
        LocalDate tomorrow = today.plusDays(1);
        if (!now.toLocalTime().isBefore(SESSION_START) && isTradingDay(tomorrow)) {
            return tomorrow;
        }
        return null;
    }

    public static long nextOpen(long nowSeconds) {
        ZonedDateTime now = Instant.ofEpochSecond(nowSeconds).atZone(MARKET_ZONE);
        LocalDate tradeDate = now.toLocalDate();
        while (true) {
            ZonedDateTime start = tradeDate.minusDays(1).atTime(SESSION_START).atZone(MARKET_ZONE);
            if (start.isAfter(now) && isTradingDay(tradeDate)) {
                return start.toEpochSecond();
            }
            tradeDate = tradeDate.plusDays(1);
        }
    }

    private static boolean isTradingDay(LocalDate date) {
        DayOfWeek weekday = date.getDayOfWeek();
        if (weekday == DayOfWeek.SATURDAY || weekday == DayOfWeek.SUNDAY) {
            return false;
        }
        int year = date.getYear();
        LocalDate newYear = LocalDate.of(year, 1, 1);
        LocalDate observedNewYear = newYear.getDayOfWeek() == DayOfWeek.SUNDAY
                ? newYear.plusDays(1) : newYear;
        return !date.equals(observedNewYear)
                && !date.equals(nthWeekday(year, 1, DayOfWeek.MONDAY, 3))
                && !date.equals(nthWeekday(year, 2, DayOfWeek.MONDAY, 3))
                && !date.equals(easter(year).minusDays(2))
                && !date.equals(LocalDate.of(year, 5, 31)
                        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
                && !(year >= 2022 && date.equals(observed(LocalDate.of(year, 6, 19))))
                && !date.equals(observed(LocalDate.of(year, 7, 4)))
                && !date.equals(nthWeekday(year, 9, DayOfWeek.MONDAY, 1))
                && !date.equals(nthWeekday(year, 11, DayOfWeek.THURSDAY, 4))
                && !date.equals(observed(LocalDate.of(year, 12, 25)));
    }

    private static LocalDate observed(LocalDate holiday) {
        if (holiday.getDayOfWeek() == DayOfWeek.SATURDAY) {
            return holiday.minusDays(1);
        }
        if (holiday.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return holiday.plusDays(1);
        }
        return holiday;
    }

    private static LocalDate nthWeekday(int year, int month, DayOfWeek day, int ordinal) {
        return LocalDate.of(year, month, 1).with(TemporalAdjusters.dayOfWeekInMonth(ordinal, day));
    }

    private static LocalDate easter(int year) {
        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31;
        int day = (h + l - 7 * m + 114) % 31 + 1;
        return LocalDate.of(year, month, day);
    }
}
