package kr.co.kworks.goodmorning.utils;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.webkit.JavascriptInterface;
import android.widget.Toast;

import androidx.lifecycle.ViewModelProvider;
import androidx.lifecycle.ViewModelStoreOwner;

import java.util.Locale;

import kr.co.kworks.goodmorning.activity.SinglePageActivity;
import kr.co.kworks.goodmorning.viewmodel.Event;
import kr.co.kworks.goodmorning.viewmodel.GlobalViewModel;


public class WebviewInterface {
    private final Activity mActivity;
    private final GlobalViewModel global;
    private final Database db;
    private SecurityManager securityManager;


    public WebviewInterface(Activity activity) {
        mActivity = activity;
        db = new Database();
        global = new ViewModelProvider((ViewModelStoreOwner) activity).get(GlobalViewModel.class);
        securityManager = new SecurityManager(activity);
    }

    // 1. Open Progress Dialog P
    @JavascriptInterface
    public void doOpenProgress(String msg) {
        mActivity.runOnUiThread(() -> {
            global._progress.setValue(new Event<>("visible"));
            global._progressText1.setValue("");
            global._progressText2.setValue(msg);
        });
    }

    // 2. Close Progress Dialog P
    @JavascriptInterface
    public void doCloseProgress() {
        mActivity.runOnUiThread(() -> {
            global._progress.setValue(new Event<>("gone"));
        });
    }

    // 3. 앱 버전정보 가져오기 P
    @JavascriptInterface
    public void doGetAppVersion(String callback) {
        Logger.getInstance().info("doGetAppVersion()");
        PackageInfo i = null;
        try {
            i = mActivity.getPackageManager().getPackageInfo(mActivity.getPackageName(), 0);
            PackageInfo finalI = i;
            mActivity.runOnUiThread(() -> {
                global._callFunction.setValue(new Event<>(
                    String.format(Locale.KOREA, "%s('%s')", callback, finalI.versionName)
                ));
            });
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
        }
    }

    // 4. 외부 브라우저 사용 P
    @JavascriptInterface
    public void doNoticeUrl(String url) {
        Intent siteLaunch = new Intent(Intent.ACTION_VIEW);
        siteLaunch.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        siteLaunch.setData(Uri.parse(url));
        mActivity.startActivity(siteLaunch);
    }

    // 5. toast 메시지 P
    @JavascriptInterface
    public void doOpenToast(String msg) {
        Toast.makeText(mActivity, msg, Toast.LENGTH_SHORT).show();
    }

    // 6. Firebase Token 값 가져오기 P
    @JavascriptInterface
    public void doGetPushToken(String callback) {
        Logger.getInstance().info("doGetPushToken()");
        String token = "";
        try {
            token = db.getFcmToken();
        } catch (Exception e) {
        }
        String finalToken = token;
        mActivity.runOnUiThread(() -> {
            global._callFunction.setValue(new Event<>(
                String.format(Locale.KOREA, "%s('%s')", callback, finalToken)
            ));
        });
    }

    // 7. 주소록 가져오기 (연락처에서 선택한 사람의 저장 명칭과 번호) [암호화]
    @JavascriptInterface
    public void doGetContact(String callback) {
        global._callbackForContact = callback;
        Logger.getInstance().info("doGetContact()");
        mActivity.runOnUiThread(() -> {
            global._launchGetContact.setValue(new Event<>("launch"));
        });
    }

    // 8. 권한 요청 하기
    @JavascriptInterface
    public void doGetPermission() {
        Logger.getInstance().info("doGetPermission()");
        mActivity.runOnUiThread(() -> {
            global._permission.setValue(new Event<>("start"));
        });
    }

    // 9. 로그인 성공
    @JavascriptInterface
    public void doSetLogin(boolean bool) {
        Logger.getInstance().info("loginSuccess()");
        mActivity.runOnUiThread(() -> {
            global._login.setValue(new Event<>(bool ? "login":"logout"));
        });
    }

    // 10. 전화 앱 이동
    @JavascriptInterface
    public void doActionDial(String phoneNumber) {
        Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phoneNumber));
        mActivity.startActivity(intent);
    }

    // 11. 사진 가져오기
    @JavascriptInterface
    public void doGetPhoto(String callback) {
        global._callbackForPhoto = callback;
        mActivity.runOnUiThread(() -> {
            ((SinglePageActivity)mActivity).pickMedia();
        });
    }

    // 13. app token 저장 (암호화)
    @JavascriptInterface
    public void doSetToken(String token) {
        try {
            token = securityManager.decAES(token);
        } catch (Exception e) {
            Logger.getInstance().error("securityManager", "decryptAES error", e);
            return;
        }
        if (db.setAppToken(token) > 0) {
            Logger.getInstance().info("doSetToken: " + token);
        } else {
            Logger.getInstance().info("doSetToken FAIL");
        }
    }

    // 14. 앱 설치 유무 확인
    @JavascriptInterface
    public void isInstalled(String name) {
        // name : naver, kakao, google
        boolean isInstalled = false;
        if ("naver".equals(name)) {
            isInstalled = isInstalled(mActivity, "com.nhn.android.search");
            if (isInstalled) {
                mActivity.runOnUiThread(global::naverLogin);

            }
        } else if ("kakao".equals(name)) {
            isInstalled = isInstalled(mActivity, "com.kakao.talk");
            if (isInstalled) {
                mActivity.runOnUiThread(global::kakaoLogin);
            }
        } else if ("google".equals(name)) {
            mActivity.runOnUiThread(global::googleLogin);
            return ;
        }

        if (!isInstalled) {
            mActivity.runOnUiThread(() -> {
                global._callFunction.setValue(new Event<>(
                    String.format(Locale.KOREA, "%sLogin(false)", name)
                ));
            });
        }
    }

    // 15. 권한 상태 확인
    @JavascriptInterface
    public void doGetPermissionStatus(String callback) {
        int[] permissionStatus = PermissionUtils.getPermissionStatus(mActivity);
        mActivity.runOnUiThread(() -> {
            global._callFunction.setValue(new Event<>(
                String.format(Locale.KOREA, "%s(%s,%s,%s,%s,%s)", callback,
                    permissionStatus[0] == 1,
                    permissionStatus[1] == 1,
                    permissionStatus[2] == 1,
                    permissionStatus[3] == 1,
                    permissionStatus[4] == 1
                )
            ));
        });
    }

    // 16. 디바이스 잠금 설정 사용 여부
    @JavascriptInterface
    public void doGetKeyGuardLocked(String callback) {
        boolean isLocked = isDeviceLocked(mActivity);
        mActivity.runOnUiThread(() -> {
            global._callFunction.setValue(new Event<>(
                String.format(Locale.KOREA, "%s(%s)", callback, isLocked)
            ));
        });
    }

    // 17. 알림(PostNotification) 권한 요청
    @JavascriptInterface
    public void doRequestPostNotificationsPermission() {
        mActivity.runOnUiThread(() -> PermissionUtils.requestPostNotificationsPermission(mActivity));
    }

    // 18. 전화 권한 요청
    @JavascriptInterface
    public void doRequestReadPhoneStatePermission() {
        mActivity.runOnUiThread(() -> PermissionUtils.requestReadPhoneStatePermission(mActivity));
    }

    // 19. 백그라운드 위치 권한 요청
    @JavascriptInterface
    public void doRequestBackgroundLocationPermission() {
        mActivity.runOnUiThread(() -> PermissionUtils.requestBackgroundLocationPermission(mActivity));
    }

    // 20. 알람 감지 권한 요청(NotificationListener)
    @JavascriptInterface
    public void doRequestNotificationListenerPermission() {
        mActivity.runOnUiThread(() -> PermissionUtils.requestNotificationListenerPermission(mActivity));
    }



    private boolean isInstalled(Context context, String packageName) {
        try {
            context.getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private boolean isDeviceLocked(Context context) {
        boolean isLocked = false;
        KeyguardManager keyguardManager = (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
        isLocked = keyguardManager.isKeyguardLocked();

        return isLocked;
    }
}
