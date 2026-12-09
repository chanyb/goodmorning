package kr.co.kworks.goodmorning.service;

import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentValues;
import android.content.Intent;
import android.database.sqlite.SQLiteException;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.telephony.TelephonyManager;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.lifecycle.LifecycleService;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;
import kr.co.kworks.goodmorning.R;
import kr.co.kworks.goodmorning.activity.IntroActivity;
import kr.co.kworks.goodmorning.model.business_logic.Unlock;
import kr.co.kworks.goodmorning.model.repository.ServerRepository;
import kr.co.kworks.goodmorning.model.request.ReportLocRequest;
import kr.co.kworks.goodmorning.model.request.UnlockRequest;
import kr.co.kworks.goodmorning.model.response.UnlockResponse;
import kr.co.kworks.goodmorning.utils.CalendarHandler;
import kr.co.kworks.goodmorning.utils.Column;
import kr.co.kworks.goodmorning.utils.Database;
import kr.co.kworks.goodmorning.utils.GoodmorningBroadcastReceiver;
import kr.co.kworks.goodmorning.utils.LocationManagerHandler;
import kr.co.kworks.goodmorning.utils.Logger;
import kr.co.kworks.goodmorning.utils.SecurityHandler;
import kr.co.kworks.goodmorning.utils.Utils;

@AndroidEntryPoint
public class GoodmorningService extends LifecycleService {
    private static final AtomicBoolean UNLOCK_IN_FLIGHT = new AtomicBoolean();
    private static final AtomicBoolean LOCATION_REPORT_IN_FLIGHT = new AtomicBoolean();

    private NotificationCompat.Builder builder;
    private CalendarHandler calendarHandler;

    private GoodmorningBroadcastReceiver goodmorningBroadcastReceiver;
    private ScheduledExecutorService executor;
    private ScheduledFuture<?> unLockDataScheduled, reportLocScheduled;
    private Handler mHandler;
    @Inject Database database;
    private SecurityHandler securityHandler;

    private LocationManagerHandler locationManagerHandler;

    private volatile Location lastLocation;

    private boolean receiverRegistered;

    @Inject
    ServerRepository serverRepository;

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        super.onStartCommand(intent, flags, startId);
        try {
            generateForegroundNotification();
        } catch (Exception e) {
            Logger.getInstance().error("Foreground service start was denied", e);
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        if (executor != null) return START_STICKY;

        try {
            database.getWritableDatabase();
        } catch (SQLiteException e) {
            Logger.getInstance().error("Database initialization failed", e);
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        try {
            init();
            registerBroadcastReceiver();
            startScheduled();
            return START_STICKY;
        } catch (RuntimeException e) {
            Logger.getInstance().error("Could not initialize foreground service", e);
            try {
                release();
            } finally {
                stopSelf(startId);
            }
            return START_NOT_STICKY;
        }
    }

    @Override
    public void onDestroy() {
        try {
            release();
        } finally {
            stopForeground(Service.STOP_FOREGROUND_REMOVE);
            super.onDestroy();
        }
    }


    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        super.onBind(intent);
        return null;
    }

    private void init() {
        mHandler = new Handler(Looper.getMainLooper());
        calendarHandler = new CalendarHandler();
        executor = Executors.newScheduledThreadPool(4);
        goodmorningBroadcastReceiver = new GoodmorningBroadcastReceiver();
        securityHandler = new SecurityHandler();
        locationManagerHandler = new LocationManagerHandler(this);
        locationManagerHandler.setLocationCallback(location -> lastLocation = new Location(location));
        locationManagerHandler.start();
    }

    /**
     * Foreground 알림 생성
     */
    private void generateForegroundNotification() {
        Intent intent = new Intent(this, IntroActivity.class);
        intent.setAction(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE);

        builder = new NotificationCompat.Builder(this, Utils.GOODMORNING_SERVICE_CHANNEL_ID)
            .setSmallIcon(R.drawable.icon)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentText(getString(R.string.service_foreground_message))
            .setContentIntent(pendingIntent);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(Utils.GOODMORNING_FOREGROUND_NOTIFICATION_ID, builder.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(Utils.GOODMORNING_FOREGROUND_NOTIFICATION_ID, builder.build());
        }
    }

    private void startScheduled() {
        stopUnLockDataScheduled();
        stopReportLocScheduled();
        unLockDataScheduled = executor.scheduleWithFixedDelay(
            this::submitNextUnlock, 1000, 1000, TimeUnit.MILLISECONDS);

        reportLocScheduled = executor.scheduleWithFixedDelay(() -> {
            Location location = lastLocation;
            if (location != null) reportLoc(location);
        },1000, 1000*60*5, TimeUnit.MILLISECONDS);
    }


    private void submitNextUnlock() {
        if (!UNLOCK_IN_FLIGHT.compareAndSet(false, true)) return;

        boolean requestEnqueued = false;
        try {
            Unlock unlock = database.getUnlockInfo();
            if (unlock == null) return;

            String token = database.getAppToken();
            if (token == null || token.isEmpty()) return;

            UnlockRequest request = new UnlockRequest();
            request.token = securityHandler.encAES_legacy(token);
            request.datetime = unlock.datetime;
            request.etc = unlock.type == Unlock.TYPE_UNLOCK ? unlock.datetime : unlock.etc;
            request.type = String.valueOf(unlock.type);

            serverRepository.unlock(
                request,
                response -> {
                    try {
                        if (response.isSuccessful() && response.body() != null
                                && UnlockResponse.RESULT_CODE_SUCCESS.equals(response.body().result)) {
                            ContentValues where = new ContentValues();
                            where.put(Column.UNLOCK_DATETIME, unlock.datetime);
                            unlock.submit = 1;
                            database.update(Column.UNLOCK, unlock.getContentValues(), where);
                        }
                    } catch (Exception e) {
                        Logger.getInstance().error("Could not mark unlock as submitted", e);
                    } finally {
                        UNLOCK_IN_FLIGHT.set(false);
                    }
                },
                throwable -> {
                    try {
                        Logger.getInstance().error("unlockRequest", throwable);
                    } finally {
                        UNLOCK_IN_FLIGHT.set(false);
                    }
                }
            );
            requestEnqueued = true;
        } catch (Exception e) {
            Logger.getInstance().error("Could not start unlock request", e);
        } finally {
            if (!requestEnqueued) UNLOCK_IN_FLIGHT.set(false);
        }
    }

    private void registerBroadcastReceiver() {
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction(Intent.ACTION_SCREEN_ON);
        intentFilter.addAction(Intent.ACTION_SCREEN_OFF);
        intentFilter.addAction(Intent.ACTION_BATTERY_CHANGED);
        intentFilter.addAction(Intent.ACTION_USER_PRESENT);
        intentFilter.addAction(TelephonyManager.ACTION_PHONE_STATE_CHANGED);
        registerReceiver(goodmorningBroadcastReceiver, intentFilter);
        receiverRegistered = true;
    }

    private void unregisterBroadcastReceiver() {
        if (!receiverRegistered) return;
        unregisterReceiver(goodmorningBroadcastReceiver);
        receiverRegistered = false;
    }


    private void release() {
        stopUnLockDataScheduled();
        stopReportLocScheduled();
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        try {
            if (locationManagerHandler != null) locationManagerHandler.stop();
        } finally {
            unregisterBroadcastReceiver();
        }
    }

    private void stopUnLockDataScheduled() {
        if (unLockDataScheduled != null && !unLockDataScheduled.isCancelled()) {
            unLockDataScheduled.cancel(true);
        }
    }

    private void stopReportLocScheduled() {
        if (reportLocScheduled != null && !reportLocScheduled.isCancelled()) {
            reportLocScheduled.cancel(true);
        }
    }

    private void reportLoc(Location location) {
        if (!LOCATION_REPORT_IN_FLIGHT.compareAndSet(false, true)) return;

        boolean requestEnqueued = false;
        try {
            String token = database.getAppToken();
            if (token == null || token.isEmpty()) return;

            ReportLocRequest request = new ReportLocRequest();
            request.token = securityHandler.encAES_legacy(token);
            request.locLat = securityHandler.encAES_legacy(String.valueOf(location.getLatitude()));
            request.locLon = securityHandler.encAES_legacy(String.valueOf(location.getLongitude()));
            request.locDatetime = calendarHandler.getDatetimeStringFromTimeMillis(location.getTime());
            request.locAcc = location.getAccuracy();

            serverRepository.reportLoc(request, response -> {
                try {
                    if (response.isSuccessful() && response.body() != null) {
                        Logger.getInstance().info("reportLoc", "result: " + response.body().result);
                    }
                } finally {
                    LOCATION_REPORT_IN_FLIGHT.set(false);
                }
            }, throwable -> {
                try {
                    Logger.getInstance().error("reportLoc", throwable);
                } finally {
                    LOCATION_REPORT_IN_FLIGHT.set(false);
                }
            });
            requestEnqueued = true;
        } catch (Exception e) {
            Logger.getInstance().error("Could not start location report", e);
        } finally {
            if (!requestEnqueued) LOCATION_REPORT_IN_FLIGHT.set(false);
        }
    }


}
