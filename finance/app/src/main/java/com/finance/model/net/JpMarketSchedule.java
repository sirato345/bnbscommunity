package com.finance.model.net;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;

/* 东京证券交易所（日经指数）的开盘时间：每个交易日9:00，周末、日本节假日和年末年初休市 */
public final class JpMarketSchedule {
    private static final ZoneId MARKET_ZONE = ZoneId.of("Asia/Tokyo");
    private static final LocalTime OPEN = LocalTime.of(9, 0);

    private JpMarketSchedule() {
    }

    public static long nextOpen(long nowSeconds) {
        ZonedDateTime now = Instant.ofEpochSecond(nowSeconds).atZone(MARKET_ZONE);
        LocalDate date = now.toLocalDate();
        if (!date.atTime(OPEN).atZone(MARKET_ZONE).isAfter(now)) {
            date = date.plusDays(1);
        }
        while (!isTradingDay(date)) {
            date = date.plusDays(1);
        }
        return date.atTime(OPEN).atZone(MARKET_ZONE).toEpochSecond();
    }

    static boolean isTradingDay(LocalDate date) {
        DayOfWeek weekday = date.getDayOfWeek();
        if (weekday == DayOfWeek.SATURDAY || weekday == DayOfWeek.SUNDAY) {
            return false;
        }
        int month = date.getMonthValue();
        int day = date.getDayOfMonth();
        // 年末年初休市：12月31日、1月1~3日
        if ((month == 12 && day == 31) || (month == 1 && day <= 3)) {
            return false;
        }
        return !isHoliday(date);
    }

    private static boolean isHoliday(LocalDate date) {
        if (isNationalHoliday(date)) {
            return true;
        }
        // 振替休日：节日在周日时，顺延到之后第一个非节日
        LocalDate previous = date.minusDays(1);
        while (isNationalHoliday(previous)) {
            if (previous.getDayOfWeek() == DayOfWeek.SUNDAY) {
                return true;
            }
            previous = previous.minusDays(1);
        }
        // 国民の休日：前后两天都是节日的平日
        return isNationalHoliday(date.minusDays(1)) && isNationalHoliday(date.plusDays(1));
    }

    private static boolean isNationalHoliday(LocalDate date) {
        int year = date.getYear();
        int month = date.getMonthValue();
        int day = date.getDayOfMonth();
        switch (month) {
            case 1:
                return day == 1 || date.equals(nthMonday(year, 1, 2));
            case 2:
                return day == 11 || (year >= 2020 && day == 23);
            case 3:
                return day == vernalEquinox(year);
            case 4:
                return day == 29;
            case 5:
                return day >= 3 && day <= 5;
            case 7:
                return date.equals(nthMonday(year, 7, 3));
            case 8:
                return year >= 2016 && day == 11;
            case 9:
                return date.equals(nthMonday(year, 9, 3)) || day == autumnalEquinox(year);
            case 10:
                return date.equals(nthMonday(year, 10, 2));
            case 11:
                return day == 3 || day == 23;
            default:
                return false;
        }
    }

    private static LocalDate nthMonday(int year, int month, int ordinal) {
        return LocalDate.of(year, month, 1)
                .with(TemporalAdjusters.dayOfWeekInMonth(ordinal, DayOfWeek.MONDAY));
    }

    private static int vernalEquinox(int year) {
        return (int) Math.floor(20.8431 + 0.242194 * (year - 1980) - Math.floor((year - 1980) / 4.0));
    }

    private static int autumnalEquinox(int year) {
        return (int) Math.floor(23.2488 + 0.242194 * (year - 1980) - Math.floor((year - 1980) / 4.0));
    }
}
