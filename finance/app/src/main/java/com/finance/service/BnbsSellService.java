package com.finance.service;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.annotation.Nullable;

import com.finance.R;
import com.finance.common.LogWriter;
import com.finance.model.net.BnbsSellMonitor;
import com.finance.model.net.BnbsSellTracker;
import com.finance.view.ChartActivity;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class BnbsSellService extends Service {
    private static final String ACTION_STOP = "com.finance.bnbs.STOP";
    private static final String MONITOR_CHANNEL = "bnbs_monitor_no_badge";
    private static final String ALERT_CHANNEL = "bnbs_sell_alerts_v2";
    private static final int MONITOR_ID = 101;

    private BnbsSellMonitor monitor;
    private boolean started;
    private boolean networkFailed;
    private String status;

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager notifications = getSystemService(NotificationManager.class);
        NotificationChannel monitoring = new NotificationChannel(MONITOR_CHANNEL,
                getString(R.string.bnbs_monitor_channel), NotificationManager.IMPORTANCE_LOW);
        monitoring.setShowBadge(false);
        notifications.createNotificationChannel(monitoring);
        NotificationChannel alerts = new NotificationChannel(ALERT_CHANNEL,
                getString(R.string.bnbs_sell_channel), NotificationManager.IMPORTANCE_HIGH);
        alerts.enableVibration(true);
        alerts.setVibrationPattern(new long[]{0, 400, 200, 400});
        notifications.createNotificationChannel(alerts);
        status = getString(R.string.bnbs_monitor_running);
        monitor = new BnbsSellMonitor(new BnbsSellMonitor.Listener() {
            @Override
            public void onSell(BnbsSellTracker.Trade trade, @Nullable BigDecimal currentPriceUsd) {
                if (!isValidAddress(trade.transactionSender)) {
                    LogWriter.getWriter().error("BNBs transaction sender is missing or invalid: "
                            + trade.transactionHash);
                }
                String message = formatSellMessage(BnbsSellService.this, trade.transactionSender,
                        trade.amount,
                        currentPriceUsd);
                Intent transaction = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://bscscan.com/tx/" + trade.transactionHash));
                sendAlert(trade.id, message, transaction);
            }

            @Override
            public void onPriceError(String error) {
                LogWriter.getWriter().error("BNBs current price unavailable: " + error);
            }

            @Override
            public void onError(String error) {
                LogWriter.getWriter().error("BNBs sell monitoring failed: " + error);
                networkFailed = true;
                updateStatus();
            }

            @Override
            public void onRecovered() {
                networkFailed = false;
                updateStatus();
            }
        });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        // startForegroundService 启动的服务必须先调用 startForeground，包括停止指令
        startForeground(MONITOR_ID, monitorNotification());
        if (ACTION_STOP.equals(action)) {
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!started) {
            started = true;
            monitor.start();
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        monitor.stop();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private Notification monitorNotification() {
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, ChartActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 0,
                new Intent(this, BnbsSellService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, MONITOR_CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(getString(R.string.bnbs_sell_channel))
                .setContentText(status)
                .setContentIntent(open)
                .setOngoing(true)
                .addAction(0, getString(R.string.bnbs_monitor_stop), stop)
                .build();
    }

    private void updateStatus() {
        int resource = networkFailed ? R.string.bnbs_sell_error : R.string.bnbs_monitor_running;
        status = getString(resource);
        startForeground(MONITOR_ID, monitorNotification());
    }

    static String formatSellMessage(Context context, @Nullable String sender, BigDecimal amount,
                                    @Nullable BigDecimal priceUsd) {
        String price = priceUsd == null ? context.getString(R.string.bnbs_price_unavailable)
                : new BigDecimal(priceUsd.doubleValue())
                        .setScale(5, RoundingMode.HALF_UP).toPlainString();
        String address = sender != null && isValidAddress(sender)
                ? sender.substring(sender.length() - 5)
                : context.getString(R.string.bnbs_sender_unavailable);
        String amountInt = amount == null
            ? "0"
            : amount.setScale(0, RoundingMode.HALF_UP).toPlainString();
        return context.getString(R.string.bnbs_sell_message,
                address, amountInt, price);
    }
    
    private static boolean isValidAddress(@Nullable String address) {
        return address != null && address.matches("(?i)0x[0-9a-f]{40}");
    }

    @SuppressLint("MissingPermission")
    private void sendAlert(String tag, String message, @Nullable Intent destination) {
        NotificationManagerCompat manager = NotificationManagerCompat.from(this);
        if (!manager.areNotificationsEnabled()
                || (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED)) {
            LogWriter.getWriter().error("BNBs system notification is disabled");
            return;
        }
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, ALERT_CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle(getString(R.string.bnbs_sell_channel))
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setAutoCancel(true);
        if (destination != null) {
            builder.setContentIntent(PendingIntent.getActivity(this, 0, destination,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        manager.notify(tag, 0, builder.build());
    }

}
