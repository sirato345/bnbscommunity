package com.finance.service;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;

import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.finance.R;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.math.BigDecimal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

@RunWith(AndroidJUnit4.class)
public class BnbsSellServiceTest {
    private static final String SENDER = "0x665bf685b7271f7ede7552a3441f2cf6968d04da";

    @Test
    public void sellNotificationShowsAmountAndCurrentPriceOrUnavailable() {
        Context context = ApplicationProvider.getApplicationContext();
        BigDecimal amount = new BigDecimal("30000.500");
        assertEquals("30000.5 BNBs 现价 0.00123 地址 d04da",
                BnbsSellService.formatSellMessage(context, SENDER, amount,
                        new BigDecimal("0.00123456789")));
        assertEquals("30000.5 BNBs 现价 0.00123 地址 d04da",
                BnbsSellService.formatSellMessage(context, SENDER, amount,
                        new BigDecimal("0.001235")));
        assertEquals("30000.5 BNBs 现价 暂不可用 地址 未知",
                BnbsSellService.formatSellMessage(context, null, amount, null));
    }

    @Test
    public void monitoringCanBeStoppedFromNotificationAndStartedAgain() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        assumeTrue("Enable notifications before running this test",
                NotificationManagerCompat.from(context).areNotificationsEnabled());
        Intent service = new Intent(context, BnbsSellService.class);
        try {
            ContextCompat.startForegroundService(context, service);
            assertTrue(waitForRunning(context, true));

            PendingIntent stop = findStopAction(context);
            assertNotNull("Monitoring notification must offer a stop action", stop);
            stop.send();
            assertTrue("Stop action must stop monitoring", waitForRunning(context, false));

            ContextCompat.startForegroundService(context, service);
            assertTrue("Monitoring must be able to start again", waitForRunning(context, true));
        } finally {
            context.stopService(service);
        }
    }

    private PendingIntent findStopAction(Context context) {
        long deadline = SystemClock.uptimeMillis() + 10000;
        do {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            for (StatusBarNotification notification : manager.getActiveNotifications()) {
                Notification.Action[] actions = notification.getNotification().actions;
                if (actions == null) continue;
                for (Notification.Action action : actions) {
                    if (context.getString(R.string.bnbs_monitor_stop).contentEquals(action.title)) {
                        return action.actionIntent;
                    }
                }
            }
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        return null;
    }

    private boolean waitForRunning(Context context, boolean expected) {
        long deadline = SystemClock.uptimeMillis() + 10000;
        do {
            ActivityManager manager = context.getSystemService(ActivityManager.class);
            boolean running = false;
            for (ActivityManager.RunningServiceInfo service :
                    manager.getRunningServices(Integer.MAX_VALUE)) {
                if (BnbsSellService.class.getName().equals(service.service.getClassName())
                        && service.foreground) {
                    running = true;
                }
            }
            if (running == expected) return true;
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        return false;
    }
}
