package com.finance.model.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;

import com.finance.common.Const;
import com.finance.common.LogWriter;
import com.finance.model.file.FileOperator;
import com.finance.view.ChartActivity;
import com.finance.view.component.trendline.TrendLine;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TimeZone;

/**
 * DB操作クラス
 */
public class DBOperator {

    private static DBHelper dbHelper;
    private static SQLiteDatabase dbWritable;
    private static SQLiteDatabase dbReadable;
    private static SimpleDateFormat sf = new SimpleDateFormat("yyyyMMdd");
    private static SimpleDateFormat sf2 = new SimpleDateFormat("MM/dd/yyyy");
    private static final String BMNR_CUTOFF_PREF = "bmnr_cutoff_20210501";
    private Context context;

    public DBOperator(Context context) {
        this.context = context;
        if (dbHelper == null) {
            dbHelper = new DBHelper(context);
        }
        if (dbWritable == null) {
            dbWritable = dbHelper.getWritableDatabase();
        }
        if (dbReadable == null) {
            dbReadable = dbHelper.getReadableDatabase();
        }
    }

    // 添加一个便捷方法用于日志记录
    private void log(String message) {
        if (context != null) {
            LogWriter.getInstance(context).log(message);
        }
    }

    private void logError(String message, Throwable throwable) {
        if (context != null) {
            LogWriter.getInstance(context).error(message, throwable);
        }
    }

    private void logError(String message) {
        if (context != null) {
            LogWriter.getInstance(context).error(message);
        }
    }

    public void enforceBmnrHistoryStart() {
        android.content.SharedPreferences preferences =
                context.getSharedPreferences("market_history", Context.MODE_PRIVATE);
        String earliest = getMinDBDate("bmnr");
        if (preferences.getBoolean(BMNR_CUTOFF_PREF, false)
                && (earliest == null || earliest.compareTo(Const.BMNR_HISTORY_START) >= 0)) {
            return;
        }
        trimBmnrHistory();
        if (!preferences.edit().putBoolean(BMNR_CUTOFF_PREF, true).commit()) {
            throw new IllegalStateException("Failed to save BMNR history cutoff status");
        }
    }

    void trimBmnrHistory() {
        dbWritable.beginTransactionNonExclusive();
        try {
            dbWritable.delete("bmnr_d", "Date < ?", new String[] {Const.BMNR_HISTORY_START});
            dbWritable.delete("bmnr_w", "Date <= ?", new String[] {"20210425"});
            dbWritable.delete("bmnr_m", "Date < ?", new String[] {Const.BMNR_HISTORY_START});
            dbWritable.delete("bmnr_q", "Date <= ?", new String[] {"20210630"});
            dbWritable.delete("bmnr_y", "Date <= ?", new String[] {"20211231"});
            calculateWMQY("bmnr", true);
            dbWritable.setTransactionSuccessful();
        } finally {
            dbWritable.endTransaction();
        }
    }

    // 日足、週足、月足のデータをファイルからロードする
    public void loadCsvData() {
        // DB行データオブジェクト
        ContentValues dbRecord = new ContentValues();
        // ファイル操作オブジェクト
        FileOperator fileOperator;
        // 初期データファイルの行データ
        String[] fileRow;
        // ロック中、他ユーザはデータの読み取りはでき、書き込みはできない
        dbWritable.beginTransactionNonExclusive();

        for (String tableName : FileOperator.getTableList()) {
            if (tableName.startsWith("bnbs_")) {
                continue;
            }
            // 没有初始数据文件的表（如新增的ETH/BTC、HYPE）由网络数据填充
            if (getRecCount(tableName) == 0
                    && DBOperator.class.getClassLoader().getResource(tableName + ".csv") != null) {
                fileOperator = new FileOperator(tableName);
                while ((fileRow = fileOperator.getFileRow()) != null) {
                    if (fileRow.length < 5) {
                        continue;
                    }
                    dbRecord.put("Date", fileRow[0]);
                    dbRecord.put("Open", fileRow[1]);
                    dbRecord.put("High", fileRow[2]);
                    dbRecord.put("Low", fileRow[3]);
                    dbRecord.put("Close", fileRow[4]);
                    dbWritable.insert(tableName, "", dbRecord);
                }
            }
        }
        // コミット
        dbWritable.setTransactionSuccessful();
        // トランザクション終了
        dbWritable.endTransaction();
    }

    // テーブルにレコードがあるかどうかを判定する
    private long getRecCount(String tableName) {
        return DatabaseUtils.queryNumEntries(dbReadable, tableName);
    }

    public void updateDB(String symbol, String timeFrame, List<String> records) {
        updateDB(symbol, timeFrame, records, false);
    }

    public void updateDB(String symbol, String timeFrame, List<String> records,
                         boolean rebuildHistory) {
        if (records == null || records.isEmpty()) {
            return;
        }
        List<ContentValues> valuesList = new ArrayList<>();
        for (String record : records) {
            String[] fields = convertToRecord(record);
            if (fields == null) {
                throw new IllegalArgumentException("Invalid market data record: " + record);
            }
            if ("bmnr".equals(symbol) && "d".equals(timeFrame)
                    && fields[0].compareTo(Const.BMNR_HISTORY_START) < 0) {
                continue;
            }
            ContentValues values = new ContentValues();
            values.put("Date", fields[0]);
            values.put("Open", fields[1]);
            values.put("High", fields[2]);
            values.put("Low", fields[3]);
            values.put("Close", fields[4]);
            valuesList.add(values);
        }
        if (valuesList.isEmpty()) {
            return;
        }

        dbWritable.beginTransactionNonExclusive();
        try {
            String table = symbol + "_" + timeFrame;
            for (ContentValues values : valuesList) {
                if (rebuildHistory && "bmnr".equals(symbol)
                        && values.getAsString("Date").compareTo("20250605") < 0
                        && DatabaseUtils.queryNumEntries(dbWritable, table, "Date = ?",
                        new String[] {values.getAsString("Date")}) > 0) {
                    continue;
                }
                long rowId = dbWritable.insertWithOnConflict(
                        table, null, values, SQLiteDatabase.CONFLICT_REPLACE);
                if (rowId == -1) {
                    throw new IllegalStateException("Failed to save market data to " + table
                            + " for date " + values.getAsString("Date"));
                }
            }
            dbWritable.setTransactionSuccessful();
        } finally {
            dbWritable.endTransaction();
        }
        if ("d".equals(timeFrame)) {
            calculateWMQY(symbol, rebuildHistory);
        }
    }

    public void updateDB(String symbol, String timeFrame, String record) {
        if (record != null && !record.trim().isEmpty()) {
            updateDB(symbol, timeFrame, java.util.Collections.singletonList(record));
        }
    }

    // ネットからのデータをDBレコードに変更
    private String[] convertToRecord(String netData) {
        if (netData == null) {
            return null;
        }
        String[] record = new String[5];
        String[] temp = netData.split(",", -1);
        if (temp.length < 5) {
            logError("数据不整合:" + netData);
            return null;
        }
        if (temp[0].matches("\\d{4}-\\d{2}-\\d{2}")) {
            temp[0] = temp[0].replace("-", "");
        } else if (temp[0].indexOf("/") >= 0) {
            try {
                temp[0] = sf.format(sf2.parse(temp[0].replaceAll("\"","")));
            } catch (ParseException e) {
                return null;
            }
        }
        if (!temp[0].matches("\\d{8}")) {
            return null;
        }
        try {
            for (int i = 1; i <= 4; i++) {
                float value = Float.parseFloat(temp[i]);
                if (Float.isNaN(value) || Float.isInfinite(value)) {
                    return null;
                }
            }
        } catch (NumberFormatException e) {
            return null;
        }
        record[0] = temp[0];
        record[1] = temp[1];
        record[2] = temp[2];
        record[3] = temp[3];
        record[4] = temp[4];
        return record;
    }

    // 初期化のためのデータを取得
    public List<Object[]> getData(String symbol, String timeFrame, int dataCount, int offset,
                                  int minDisplayCount) {
        String tableName = symbol + "_" + timeFrame;
        String query = "select * from " + tableName + " order by date desc limit " + dataCount;
        // 取得可能件数
        int count = getCount(tableName);
        // 判断是否可滑动
        if (count > minDisplayCount) {// 可滑动
            // The query starts DEFAULT_OFFSET candles before the visible offset.
            int maxOffset = count - minDisplayCount + Const.DEFAULT_OFFSET;
            if (offset > maxOffset) {
                offset = maxOffset;
            }
            int queryOffset = Math.max(0, offset - Const.DEFAULT_OFFSET);
            query = query + " offset " + queryOffset;
            // 实际滑动可能距离设置
            ((ChartActivity)context).setOffset(offset);
        } else if (count == minDisplayCount) {
            // 实际滑动可能距离设置
            ((ChartActivity)context).setOffset(offset);
        } else {
            int requested = offset;
            offset = count - ((ChartActivity)context).getComnInfo().getMinDispCount();
            // 实际取得数据数量少于最少表示数量时，偏移量设为0；保留向右拖出的未来空白
            if (requested < 0) {
                offset = requested;
            } else if (offset < 0) {
                offset = 0;
            }
            ((ChartActivity)context).setOffset(offset);
        }

        Cursor cursor = dbReadable.rawQuery(query, null);
        List<Object[]> dataList = new ArrayList<>();
        Object[] data = null;
        while (cursor.moveToNext()) {
            data = new Object[5];
            data[0] = cursor.getString(0);
            data[1] = cursor.getFloat(1);
            data[2] = cursor.getFloat(2);
            data[3] = cursor.getFloat(3);
            data[4] = cursor.getFloat(4);
            dataList.add(data);
        }
        cursor.close();
        return dataList;
    }

    // 初期化のためのデータを取得
    public List<Object[]> getData(String symbol, String timeFrame, int dataCount) {
        String tableName = symbol + "_" + timeFrame;
        String query = "select * from " + tableName + " order by date desc limit " + dataCount;

        Cursor cursor = dbReadable.rawQuery(query, null);
        List<Object[]> dataList = new ArrayList<>();
        Object[] data = null;
        while (cursor.moveToNext()) {
            data = new Object[5];
            data[0] = cursor.getString(0);
            data[1] = cursor.getFloat(1);
            data[2] = cursor.getFloat(2);
            data[3] = cursor.getFloat(3);
            data[4] = cursor.getFloat(4);
            dataList.add(data);
        }
        cursor.close();
        return dataList;
    }

    public List<String> getCandleDates(String symbol, String timeFrame) {
        String tableName = symbol + "_" + timeFrame;
        List<String> dates = new ArrayList<>();
        try (Cursor cursor = dbReadable.rawQuery(
                "select Date from " + tableName + " order by Date desc", null)) {
            while (cursor.moveToNext()) {
                dates.add(cursor.getString(0));
            }
        }
        return dates;
    }

    // タイムフレーム計算
    public void calculateWMQY(String symbol) {
        calculateWMQY(symbol, false);
    }

    private void calculateWMQY(String symbol, boolean rebuildHistory) {
        if (isCryptoSymbol(symbol)) {
            calculateThreeDay(symbol);
        }
        this.calculateWeek(symbol, rebuildHistory);
        this.calculateMonth(symbol, rebuildHistory);
        if (Const.isTwoMonthSymbol(symbol)) {
            this.calculateTwoMonth(symbol);
        }
        this.calculateQuarter(symbol, rebuildHistory);
        this.calculateYear(symbol, rebuildHistory);
    }

    private boolean isCryptoSymbol(String symbol) {
        return Const.Symbol.btc.toString().equals(symbol)
                || Const.Symbol.eth.toString().equals(symbol)
                || Const.Symbol.ethbtc.toString().equals(symbol)
                || Const.Symbol.hype.toString().equals(symbol)
                || Const.Symbol.xrp.toString().equals(symbol)
                || Const.Symbol.bnbs.toString().equals(symbol)
                || Const.Symbol.fng.toString().equals(symbol);
    }

    private void calculateThreeDay(String symbol) {
        String query = "select * from " + symbol + "_d order by DATE";
        Cursor cursor = dbReadable.rawQuery(query, null);
        Map<String, Object[]> threeDayMap = new TreeMap<>();
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd");
        dateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
        while (cursor.moveToNext()) {
            String dailyDate = cursor.getString(0);
            try {
                long timestamp = dateFormat.parse(dailyDate).getTime();
                // Align three-day bars to Binance's UTC epoch-based interval boundaries.
                long bucketTimestamp = Math.floorDiv(timestamp, 3L * 24 * 60 * 60 * 1000)
                        * (3L * 24 * 60 * 60 * 1000);
                String bucketDate = dateFormat.format(new Date(bucketTimestamp));
                float open = cursor.getFloat(1);
                float high = cursor.getFloat(2);
                float low = cursor.getFloat(3);
                float close = cursor.getFloat(4);
                Object[] record = threeDayMap.get(bucketDate);
                if (record == null) {
                    threeDayMap.put(bucketDate,
                            new Object[] {bucketDate, open, high, low, close});
                } else {
                    record[2] = Math.max(high, (Float) record[2]);
                    record[3] = Math.min(low, (Float) record[3]);
                    record[4] = close;
                }
            } catch (ParseException e) {
                cursor.close();
                throw new IllegalArgumentException("Invalid daily candle date: " + dailyDate, e);
            }
        }
        cursor.close();
        updateDB2(symbol, "3d", new ArrayList<>(threeDayMap.values()));
    }

    // 计算取得可能数据件数
    private int getCount(String tableName) {
        String query = "select count(*) from " + tableName;
        Cursor cursor = dbReadable.rawQuery(query, null);
        int count = 0;
        while (cursor.moveToNext()) {
            count = cursor.getInt(0);
        }
        cursor.close();
        return count;
    }

    public int getDataCount(String symbol, String timeFrame) {
        return getCount(symbol + "_" + timeFrame);
    }

    // 周线计算
    private void calculateWeek(String symbol, boolean rebuildHistory) {
        String tableDaily = symbol + "_d";
        String tableWeek = symbol + "_w";
        normalizeWeekDates(symbol, tableWeek);
        String query = rebuildHistory ? "select * from " + tableDaily + " order by DATE"
                : "select * from " + tableDaily + " where DATE >= coalesce("
                + "(select strftime('%Y%m%d', date(substr(max(DATE),1,4) || '-' "
                + "|| substr(max(DATE),5,2) || '-' || substr(max(DATE),7,2),"
                + "'-6 day')) from " + tableWeek + "), '') order by DATE";
        Cursor cursor = dbReadable.rawQuery(query, null);
        List<Object[]> dataList = new ArrayList<>();
        Map<String, Object[]> weekMap = new TreeMap<>();
        Object[] data = null;
        while (cursor.moveToNext()) {
            String date = getWeekDate(cursor.getString(0));
            float open = cursor.getFloat(1);
            float high = cursor.getFloat(2);
            float low = cursor.getFloat(3);
            float close = cursor.getFloat(4);
            if (weekMap.containsKey(date)) {
                // 存在、更新
                data = weekMap.get(date);
                data[2] = Math.max(high, (Float) data[2]);
                data[3] = Math.min(low, (Float) data[3]);
                data[4] = close;
            } else {
                // 存在しない、登録
                data = new Object[] {date, open, high, low, close};
                weekMap.put(date, data);
            }
        }
        cursor.close();
        dataList.addAll(weekMap.values());
        updateDB2(symbol, "w", dataList);
    }

    private void normalizeWeekDates(String symbol, String tableWeek) {
        Cursor cursor = dbReadable.rawQuery("select * from " + tableWeek + " order by DATE", null);
        Map<String, Object[]> weekMap = new TreeMap<>();
        boolean needsNormalization = false;
        while (cursor.moveToNext()) {
            String oldDate = cursor.getString(0);
            String weekDate = getWeekDate(oldDate);
            needsNormalization |= !oldDate.equals(weekDate);
            weekMap.put(weekDate, new Object[] {
                    weekDate,
                    cursor.getFloat(1),
                    cursor.getFloat(2),
                    cursor.getFloat(3),
                    cursor.getFloat(4)
            });
        }
        cursor.close();
        if (!needsNormalization) {
            return;
        }

        dbWritable.beginTransactionNonExclusive();
        try {
            dbWritable.delete(tableWeek, null, null);
            for (Object[] record : weekMap.values()) {
                ContentValues values = new ContentValues();
                values.put("Date", (String)record[0]);
                values.put("Open", (Float)record[1]);
                values.put("High", (Float)record[2]);
                values.put("Low", (Float)record[3]);
                values.put("Close", (Float)record[4]);
                long rowId = dbWritable.insert(tableWeek, null, values);
                if (rowId == -1) {
                    throw new IllegalStateException("Failed to normalize weekly data for "
                            + symbol + " on " + record[0]);
                }
            }
            dbWritable.setTransactionSuccessful();
        } finally {
            dbWritable.endTransaction();
        }
    }

    // 月线计算
    private void calculateMonth(String symbol, boolean rebuildHistory) {
        String tableDaily = symbol + "_d";
        String tableMonth = symbol + "_m";
        String query = rebuildHistory ? "select * from " + tableDaily + " order by DATE"
                : "select * from " + tableDaily + " where DATE >= coalesce(" +
                "(select substr(max(DATE),1,4) || substr(max(DATE),5,2) from "
                + tableMonth + "), '') order by DATE";
        Cursor cursor = dbReadable.rawQuery(query, null);
        List<Object[]> dataList = new ArrayList<>();
        Map<String, Object[]> monthMap = new TreeMap<>();
        Object[] data = null;
        while (cursor.moveToNext()) {
            String date = getLastDayOfMonth(cursor.getString(0));
            float open = cursor.getFloat(1);
            float high = cursor.getFloat(2);
            float low = cursor.getFloat(3);
            float close = cursor.getFloat(4);
            if (monthMap.containsKey(date)) {
                // 存在、更新
                data = monthMap.get(date);
                data[2] = Math.max(high, (Float) data[2]);
                data[3] = Math.min(low, (Float) data[3]);
                data[4] = close;
            } else {
                // 存在しない、登録
                data = new Object[] {date, open, high, low, close};
                monthMap.put(date, data);
            }
        }
        cursor.close();
        dataList.addAll(monthMap.values());
        updateDB2(symbol, "m", dataList);
    }

    // 2M（两个月）线计算：由月线合成，奇偶月配对（1-2月、3-4月…），键为配对第二个月的月末
    private void calculateTwoMonth(String symbol) {
        Cursor cursor = dbReadable.rawQuery("select * from " + symbol + "_m order by DATE", null);
        Map<String, Object[]> twoMonthMap = new TreeMap<>();
        while (cursor.moveToNext()) {
            String monthDate = cursor.getString(0);
            int year = Integer.parseInt(monthDate.substring(0, 4));
            int month = Integer.parseInt(monthDate.substring(4, 6));
            int pairEndMonth = ((month - 1) / 2) * 2 + 2;
            String date = getLastDayOfMonth(String.format(Locale.US, "%04d%02d", year, pairEndMonth));
            float open = cursor.getFloat(1);
            float high = cursor.getFloat(2);
            float low = cursor.getFloat(3);
            float close = cursor.getFloat(4);
            Object[] data = twoMonthMap.get(date);
            if (data != null) {
                data[2] = Math.max(high, (Float) data[2]);
                data[3] = Math.min(low, (Float) data[3]);
                data[4] = close;
            } else {
                twoMonthMap.put(date, new Object[] {date, open, high, low, close});
            }
        }
        cursor.close();
        updateDB2(symbol, "2M", new ArrayList<>(twoMonthMap.values()));
    }

    // 季度线计算
    private void calculateQuarter(String symbol, boolean rebuildHistory) {
        String tableMonthly = symbol + "_m";
        String tableQuarter = symbol + "_q";
        String query = rebuildHistory ? "select * from " + tableMonthly + " order by DATE"
                : "select * from " + tableMonthly + " where DATE >= coalesce(" +
                " (select substr(max(DATE),1,4) || CASE " +
                " WHEN cast(substr(max(DATE),5,2) as integer) BETWEEN 1 AND 3 THEN '01'" +
                " WHEN cast(substr(max(DATE),5,2) as integer) BETWEEN 4 and 6 THEN '04'" +
                " WHEN cast(substr(max(DATE),5,2) as integer) BETWEEN 7 and 9 THEN '07'" +
                " ELSE '10' END from "
                + tableQuarter + "), '') order by DATE";
        Cursor cursor = dbReadable.rawQuery(query, null);
        List<Object[]> dataList = new ArrayList<>();
        Map<String, Object[]> quarterMap = new TreeMap<>();
        Object[] data = null;
        while (cursor.moveToNext()) {
            String date = getLastDayOfQuarter(symbol, cursor.getString(0));
            float open = cursor.getFloat(1);
            float high = cursor.getFloat(2);
            float low = cursor.getFloat(3);
            float close = cursor.getFloat(4);
            if (quarterMap.containsKey(date)) {
                // 存在、更新
                data = quarterMap.get(date);
                data[2] = Math.max(high, (Float) data[2]);
                data[3] = Math.min(low, (Float) data[3]);
                data[4] = close;
            } else {
                // 存在しない、登録
                data = new Object[] {date, open, high, low, close};
                quarterMap.put(date, data);
            }
        }
        cursor.close();
        dataList.addAll(quarterMap.values());
        updateDB2(symbol, "q", dataList);
    }

    // 年线计算
    private void calculateYear(String symbol, boolean rebuildHistory) {
        String tableDaily = symbol + "_d";
        String tableYear = symbol + "_y";
        String query = rebuildHistory ? "select * from " + tableDaily + " order by DATE"
                : "select * from " + tableDaily + " where DATE >= coalesce(" +
                "(select substr(max(DATE),1,4) from "
                + tableYear + "), '') order by DATE";
        Cursor cursor = dbReadable.rawQuery(query, null);
        List<Object[]> dataList = new ArrayList<>();
        Map<String, Object[]> yearMap = new TreeMap<>();
        Object[] data = null;
        while (cursor.moveToNext()) {
            String date = getLastDayOfYear(cursor.getString(0));
            float open = cursor.getFloat(1);
            float high = cursor.getFloat(2);
            float low = cursor.getFloat(3);
            float close = cursor.getFloat(4);
            if (yearMap.containsKey(date)) {
                // 存在、更新
                data = yearMap.get(date);
                data[2] = Math.max(high, (Float) data[2]);
                data[3] = Math.min(low, (Float) data[3]);
                data[4] = close;
            } else {
                // 存在しない、登録
                data = new Object[] {date, open, high, low, close};
                yearMap.put(date, data);
            }
        }
        cursor.close();
        dataList.addAll(yearMap.values());
        updateDB2(symbol, "y", dataList);
    }

    // Weekly data uses Sunday as the week label.
    private String getWeekDate(String date) {
        Calendar calc = Calendar.getInstance();
        calc.set(Calendar.YEAR, Integer.parseInt(date.substring(0, 4)));
        calc.set(Calendar.DATE, 1);// 先初期化日期，以防在31日设置月，导致增加一个月
        calc.set(Calendar.MONTH, Integer.parseInt(date.substring(4, 6)) - 1);
        calc.set(Calendar.DATE, Integer.parseInt(date.substring(6, 8)));
        calc.add(Calendar.DATE, Calendar.SUNDAY - calc.get(Calendar.DAY_OF_WEEK));
        return sf.format(calc.getTime());
    }

    // 指定した日付の月のラストディを算出
    private String getLastDayOfMonth(String date) {
        Calendar calc = Calendar.getInstance();
        calc.set(Calendar.YEAR, Integer.parseInt(date.substring(0, 4)));
        calc.set(Calendar.DATE, 1);// 先初期化日期，以防在31日设置月，导致增加一个月
        calc.set(Calendar.MONTH, Integer.parseInt(date.substring(4, 6)) - 1);
        calc.set(Calendar.DATE, calc.getActualMaximum(Calendar.DAY_OF_MONTH));
        for(int i = 1; i <=2; i++) {
            int day = calc.get(Calendar.DAY_OF_WEEK);
            if (day == Calendar.SUNDAY || day == Calendar.SATURDAY) {
                calc.set(Calendar.DATE, calc.getActualMaximum(Calendar.DAY_OF_MONTH) - i);
            } else {
                break;
            }
        }
        return sf.format(calc.getTime());
    }

    // 指定した日付の四半期のラストディを算出
    private String getLastDayOfQuarter(String symbol, String date) {
        Calendar calc = Calendar.getInstance();
        int month = Integer.parseInt(date.substring(4, 6));
        if (month >= 1 && month <= 3) {
            month = 3;
        } else if (month >= 4 && month <= 6) {
            month = 6;
        } else if (month >= 7 && month <= 9) {
            month = 9;
        } else {
            month = 12;
        }
        calc.set(Calendar.YEAR, Integer.parseInt(date.substring(0, 4)));
        calc.set(Calendar.DATE, 1);// 先初期化日期，以防在31日设置月，导致增加一个月
        calc.set(Calendar.MONTH, month - 1);
        calc.set(Calendar.DATE, calc.getActualMaximum(Calendar.DAY_OF_MONTH));
        for (int i = 1; i <= 2; i++) {
            int day = calc.get(Calendar.DAY_OF_WEEK);
            if (day == Calendar.SUNDAY || day == Calendar.SATURDAY) {
                calc.set(Calendar.DATE, calc.getActualMaximum(Calendar.DAY_OF_MONTH) - i);
            } else {
                break;
            }
        }
        return sf.format(calc.getTime());
    }

    // 指定した日付の年のラストディを算出
    private String getLastDayOfYear(String date) {
        Calendar calc = Calendar.getInstance();
        calc.set(Calendar.YEAR, Integer.parseInt(date.substring(0, 4)));
        calc.set(Calendar.DATE, 1);// 先初期化日期，以防在31日设置月，导致增加一个月
        calc.set(Calendar.MONTH, 11);
        calc.set(Calendar.DATE, calc.getActualMaximum(Calendar.DAY_OF_MONTH));
        for(int i = 1; i <=2; i++) {
            int day = calc.get(Calendar.DAY_OF_WEEK);
            if (day == Calendar.SUNDAY || day == Calendar.SATURDAY) {
                calc.set(Calendar.DATE, calc.getActualMaximum(Calendar.DAY_OF_MONTH) - i);
            } else {
                break;
            }
        }
        return sf.format(calc.getTime());
    }

    // ネットからのデータをDBにインサート
    private void updateDB2(String symbol, String timeFrame, List<Object[]> dataList) {
        if (dataList.size() == 0) {
            return;
        }
        dbWritable.beginTransactionNonExclusive();
        try {
            String table = symbol + "_" + timeFrame;
            for (Object[] record : dataList) {
                ContentValues values = new ContentValues();
                values.put("Date", (String)record[0]);
                values.put("Open", (Float)record[1]);
                values.put("High", (Float)record[2]);
                values.put("Low", (Float)record[3]);
                values.put("Close", (Float)record[4]);
                long rowId = dbWritable.insertWithOnConflict(
                        table, null, values, SQLiteDatabase.CONFLICT_REPLACE);
                if (rowId == -1) {
                    throw new IllegalStateException("Failed to save calculated market data to "
                            + table + " for date " + record[0]);
                }
            }
            dbWritable.setTransactionSuccessful();
        } finally {
            dbWritable.endTransaction();
        }
    }

    /* 取得数据库内指定銘柄数据的最大日期 */
    public String getMaxDBDate(String symbol) {
        String tableDaily = symbol + "_d";
        String query = "select max(date) from " + tableDaily;
        Cursor cursor = dbReadable.rawQuery(query, null);
        String maxDate = null;
        while (cursor.moveToNext()) {
            maxDate = cursor.getString(0);
        }

        cursor.close();
        return maxDate;
    }

    public String getMinDBDate(String symbol) {
        try (Cursor cursor = dbReadable.rawQuery(
                "select min(date) from " + symbol + "_d", null)) {
            return cursor.moveToFirst() ? cursor.getString(0) : null;
        }
    }

    /* 取得小于指定日期的数据数量作为偏移量 */
    public int[] getOffset(String symbol, String timeFrame, String date) {
        int[] offset = new int[2];
        String tableName = symbol + "_" + timeFrame;
        String query = "select count(*) from " + tableName +
                " where date > '" + date + "'";
        Cursor cursor = dbReadable.rawQuery(query, null);
        while (cursor.moveToNext()) {
            offset[0] = cursor.getInt(0);
        }
        cursor.close();
        offset[1] = getCount(tableName);
        return offset;
    }

    public List<Object[]> loadTrendLines(String symbol, String timeFrame) {
        String query = "select Id, Symbol, Timeframe, Date1, Price1, Date2, Price2,                 Type, Color, Offset, Points, XOffsets from "
                + Const.TREND_LINE_TABLE + " where Symbol = ? and Timeframe = ? order by Id";
        List<Object[]> dataList = new ArrayList<>();
        try (Cursor cursor = dbReadable.rawQuery(query, new String[] {symbol, timeFrame})) {
            while (cursor.moveToNext()) {
                                Object[] data = new Object[12];
                        data[9] = cursor.getFloat(9);
                                data[10] = cursor.getString(10);
                data[11] = cursor.getString(11);
                data[0] = cursor.getInt(0);
                data[1] = cursor.getString(1);
                data[2] = cursor.getString(2);
                data[3] = cursor.getString(3);
                data[4] = cursor.getFloat(4);
                data[5] = cursor.getString(5);
                data[6] = cursor.getFloat(6);
                data[7] = cursor.getInt(7);
                data[8] = cursor.getInt(8);
                dataList.add(data);
            }
        }
        return dataList;
    }

    public void saveTrendLine(TrendLine trendLine) {
        android.content.ContentValues values = new android.content.ContentValues();
        values.put("Symbol", trendLine.getSymbol());
        values.put("Timeframe", trendLine.getTimeFrame());
        values.put("Date1", trendLine.getDate1());
        values.put("Price1", trendLine.getPrice1());
        values.put("Date2", trendLine.getDate2());
        values.put("Price2", trendLine.getPrice2());
        values.put("Type", trendLine.getType());
        values.put("Color", trendLine.getColor());
        values.put("Offset", trendLine.getOffset());
        values.put("Points", trendLine.getExtraPoints());
        values.put("XOffsets", trendLine.getXOffsets());
        int savedId = trendLine.getId();
        dbWritable.beginTransactionNonExclusive();
        try {
            if (trendLine.getId() > 0) {
                int updated = dbWritable.update(Const.TREND_LINE_TABLE, values, "Id = ?",
                        new String[] {String.valueOf(trendLine.getId())});
                if (updated != 1) {
                    throw new IllegalStateException("Trend line not found: " + trendLine.getId());
                }
            } else {
                savedId = Math.toIntExact(dbWritable.insertOrThrow(Const.TREND_LINE_TABLE, null, values));
            }
            log("趋势线保存:" + trendLine.getSymbol() + " " + trendLine.getTimeFrame());
            dbWritable.setTransactionSuccessful();
        } finally {
            dbWritable.endTransaction();
        }
        trendLine.setId(savedId);
    }

    public void deleteTrendLine(int id) {
        dbWritable.beginTransactionNonExclusive();
        try {
            dbWritable.delete(Const.TREND_LINE_TABLE, "Id = ?",
                    new String[] {String.valueOf(id)});
            log("趋势线删除:" + id);
            dbWritable.setTransactionSuccessful();
        } finally {
            dbWritable.endTransaction();
        }
    }

    public void deleteCandleTrendLines(String symbol, String timeFrame) {
        dbWritable.beginTransactionNonExclusive();
        try {
            int deleted = deleteCandleTrendLines(dbWritable, symbol, timeFrame);
            log("K线画线清除:" + symbol + " " + timeFrame + " " + deleted);
            dbWritable.setTransactionSuccessful();
        } finally {
            dbWritable.endTransaction();
        }
    }

    static int deleteCandleTrendLines(SQLiteDatabase db, String symbol, String timeFrame) {
        return db.delete(Const.TREND_LINE_TABLE, "Symbol = ? AND Timeframe = ?",
                new String[] {symbol, timeFrame});
    }

}