package kr.co.kworks.goodmorning.activity;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteException;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.WindowManager;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.app.ActivityCompat;
import androidx.databinding.DataBindingUtil;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;


import com.navercorp.nid.NidOAuth;
import com.navercorp.nid.core.data.datastore.NidOAuthInitializingCallback;

import java.util.ArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;
import kr.co.kworks.goodmorning.BuildConfig;
import kr.co.kworks.goodmorning.R;
import kr.co.kworks.goodmorning.databinding.ActivityIntroBinding;
import kr.co.kworks.goodmorning.utils.CalendarHandler;
import kr.co.kworks.goodmorning.utils.Database;
import kr.co.kworks.goodmorning.utils.FCMManager;
import kr.co.kworks.goodmorning.utils.GlobalApplication;
import kr.co.kworks.goodmorning.utils.Utils;
import kr.co.kworks.goodmorning.utils.Logger;


/**
 * 채널생성 -> nextPage
 */
@AndroidEntryPoint
public class IntroActivity extends AppCompatActivity {
    @Inject Database database;
    private AtomicBoolean out;
    private Context mContext;
    private Handler mHandler;
    private ActivityIntroBinding binding;
    private ActivityResultLauncher<Intent> mManageAppAllFiles;
    private ScheduledExecutorService executor;
    private ScheduledFuture<?> nextPageScheduled;
    private CalendarHandler calendarHandler;
    private FragmentManager fragmentManager;


    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = DataBindingUtil.setContentView(this, R.layout.activity_intro);
        GlobalApplication.currentActivity = this;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); // keep screen on
        NidOAuth.INSTANCE.initialize(this, BuildConfig.NAVER_CLIENT_ID, BuildConfig.NAVER_CLIENT_SECRET, "굿모닝서비스", null);
        init();
    }


    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == 2424) {
            if (Boolean.FALSE.equals(getNeededPermissions().isEmpty())) {
                Toast.makeText(this, "허용되지 않은 권한이 있습니다.\n앱을 종료합니다.", Toast.LENGTH_SHORT).show();
                mHandler.postDelayed(this::finish, 2000);
            } else {
                // (1차) 권한 요청 끝난 경우
                requestDetailPermission();
            }
        }

        if (requestCode == 2425) {
            if (Boolean.FALSE.equals(getNeededDetailPermission().isEmpty())) {
                Toast.makeText(this, "허용되지 않은 권한이 있습니다.\n앱을 종료합니다.", Toast.LENGTH_SHORT).show();
                mHandler.postDelayed(this::finish, 2000);
            } else {
                // (2차) 권한 요청 끝난 경우
                nextPage();
            }
        }


    }

    private void init() {
        this.mContext = this;
        mHandler = new Handler(Looper.getMainLooper());
        executor = Executors.newScheduledThreadPool(1);
        out = new AtomicBoolean(false);
        calendarHandler = new CalendarHandler();
        fragmentManager = getSupportFragmentManager();

        getOnBackPressedDispatcher().addCallback(
            this,
            new OnBackPressedCallback(true) {
                @Override
                public void handleOnBackPressed() {

                }
            }
        );

        initFragment();
        initObserver();
        try {
            initDatabase();
        } catch (SQLiteException e) {
            Logger.getInstance().error("IntroActivity", "Database initialization failed", e);
            Toast.makeText(this, R.string.database_initialization_failed, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        FCMManager.getToken(database);
    }

    private void initFragment() {
    }

    private void initObserver() {
    }

    private void initDatabase() {
        database.getWritableDatabase();
    }

    @Override
    protected void onStart() {
        super.onStart();
        createChannels();
        if (!isFinishing()) startNextPageSchedule();
    }

    @Override
    protected void onResume() {
        super.onResume();
                // 브로드캐스트 등록
    }

    private void nextPage() {
        Intent intent = new Intent(mContext, SinglePageActivity.class);
        mHandler.post(() -> startActivity(intent));
        finish();
    }

    @Override
    protected void onDestroy() {
        stopNextPageSchedule();
        if (executor != null) executor.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onPause() {
        super.onPause();
    }

    private ArrayList<String> getNeededPermissions() {
        ArrayList<String> neededPermissions = new ArrayList<>();
        return neededPermissions;
    }

    private void createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            createNotificationChannel(FCMManager.CHANNEL_ID, NotificationManager.IMPORTANCE_MAX);
            createNotificationChannel(Utils.GOODMORNING_SERVICE_CHANNEL_ID, NotificationManager.IMPORTANCE_DEFAULT);
        } else {
            createNotificationChannel(FCMManager.CHANNEL_ID, 1);
            createNotificationChannel(Utils.GOODMORNING_SERVICE_CHANNEL_ID, 1);
        }
//        requestPermissions();
    }
    private void createNotificationChannel(String channelId, int importance) {
        // Create the NotificationChannel, but only on API 26+ because
        // the NotificationChannel class is new and not in the support library
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (!GlobalApplication.getContext().isNotificationChannelEnabled(channelId)) ;
            GlobalApplication.getContext().createNotificationChannel(channelId, importance);
        }
    }

    private void requestPermissions() {
        ArrayList<String> list = getNeededPermissions();
        if(list.isEmpty()) {
            // 권한 요청 끝남
            requestDetailPermission();
            return;
        }
        String[] permissions = list.toArray(new String[0]);
        ActivityCompat.requestPermissions(this, permissions, 2424);
    }

    @NonNull
    @Override
    public OnBackInvokedDispatcher getOnBackInvokedDispatcher() {
        return super.getOnBackInvokedDispatcher();
    }

    private void replaceFragment(Fragment fragment, String backStackName) {
        FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
        fragmentTransaction.replace(binding.loMain.getId(), fragment);
        fragmentTransaction.addToBackStack(backStackName);
        fragmentTransaction.commit();
    }

    private void replaceFragment(ConstraintLayout layout, Fragment fragment, String backStackName) {
        FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
        fragmentTransaction.replace(layout.getId(), fragment);
        fragmentTransaction.addToBackStack(backStackName);
        fragmentTransaction.commit();
    }

    private ArrayList<String> getNeededDetailPermission() {
        ArrayList<String> neededDetailPermissions = new ArrayList<>();
        return neededDetailPermissions;
    }
    private void requestDetailPermission() {
        ArrayList<String> list = getNeededDetailPermission();
        if(list.isEmpty()) {
            // 권한 요청 끝남
            requestOverlayPermission();
            return;
        }
        String[] permissions = list.toArray(new String[0]);
        ActivityCompat.requestPermissions(this, permissions, 2425);
    }

    private void requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
                );
                startActivity(intent);
            } else {
                // 이미 허용됨
                startOverlayWork();
            }
        } else {
            // Android 6 미만은 별도 체크 없이 진행
            startOverlayWork();
        }
    }

    private void startOverlayWork() {
        // 오버레이 관련 작업 시작
        if (!isFinishing()) startNextPageSchedule();
    }

    private void stopNextPageSchedule() {
        if (nextPageScheduled != null && !nextPageScheduled.isCancelled()) nextPageScheduled.cancel(true);
    }

    private void startNextPageSchedule() {
        stopNextPageSchedule();
        nextPageScheduled = executor.schedule(() -> {
            mHandler.post(this::nextPage);
        }, 2_000, TimeUnit.MILLISECONDS);

    }
}
