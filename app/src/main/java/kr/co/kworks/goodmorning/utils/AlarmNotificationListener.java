package kr.co.kworks.goodmorning.utils;

import android.app.Notification;
import android.content.ContentValues;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;
import kr.co.kworks.goodmorning.model.business_logic.Unlock;

@AndroidEntryPoint
public class AlarmNotificationListener extends NotificationListenerService {

    @Inject Database database;

    private boolean isClockNotification;
    private final Map<String, Long> ringingMap = new HashMap<>();

    public AlarmNotificationListener() {
        isClockNotification = false;
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        String key = sbn.getKey();

        if (isClockAlarmNotification(sbn)) {
            ringingMap.put(key, System.currentTimeMillis());
            isClockNotification = true;
            // 알람 시작 추정
            Logger.getInstance().info("alarm started: " + key);
        } else {
            Logger.getInstance().info("another notification started: " + key);
        }
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        String key = sbn.getKey();

        if (ringingMap.containsKey(key)) {
            if (!isClockNotification) {
                return;
            }

            CalendarHandler calendarHandler = new CalendarHandler();
            Long startedAtValue = ringingMap.remove(key);
            if (startedAtValue == null) {
                return;
            }
            long startedAt = startedAtValue;
            long endedAt = System.currentTimeMillis();
            double duration = (endedAt - startedAt) / 1000f;

            // 알람 종료 추정
            Logger.getInstance().info("ALARM", "alarm ended: " + key + ", durationSec=" + duration);

            try {
                ContentValues cv = new ContentValues();
                cv.put(Column.UNLOCK_DATETIME, calendarHandler.getCurrentDatetimeString());
                cv.put(Column.UNLOCK_TYPE, Unlock.TYPE_ALARM);
                cv.put(Column.UNLOCK_ETC, String.format(Locale.KOREA, "%.3f", duration));
                database.insert(Column.UNLOCK, cv);
                Logger.getInstance().info(String.format(Locale.KOREA, "alarm end confirm: %.3f", duration));
            } catch(Exception e) {
                Logger.getInstance().error("onNotificationRemoved", e);
            }

        }
    }

    private boolean isClockAlarmNotification(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        if (pkg == null) return false;

        // 예시 패키지
        boolean knownClockApp =
            "com.google.android.deskclock".equals(pkg) ||
                "com.sec.android.app.clockpackage".equals(pkg);

        if (!knownClockApp) return false;

        Notification n = sbn.getNotification();
        Bundle extras = n.extras;
        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);

        String t1 = title == null ? "" : title.toString().toLowerCase();
        String t2 = text == null ? "" : text.toString().toLowerCase();

        if (t1.equals("곧 울릴 알람을 끌까요?")) return false;

        return t1.contains("alarm") || t2.contains("alarm")
            || t1.contains("알람") || t2.contains("알람");
    }
}
