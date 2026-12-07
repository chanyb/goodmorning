package kr.co.kworks.goodmorning.utils;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteException;

import dagger.hilt.EntryPoint;
import dagger.hilt.InstallIn;
import dagger.hilt.android.EntryPointAccessors;
import dagger.hilt.components.SingletonComponent;
import kr.co.kworks.goodmorning.service.GoodmorningService;

public class BootCompletedReceiver extends BroadcastReceiver {
    @EntryPoint
    @InstallIn(SingletonComponent.class)
    public interface DatabaseEntryPoint {
        Database database();
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;

        try (Database database = EntryPointAccessors.fromApplication(context, DatabaseEntryPoint.class).database()) {
            try {
                if (database.isLogin()) {
                    context.startForegroundService(new Intent(context, GoodmorningService.class));
                }
            } catch (SQLiteException e) {
                Logger.getInstance().error("Database initialization failed", e);
            }
        }
    }
}
