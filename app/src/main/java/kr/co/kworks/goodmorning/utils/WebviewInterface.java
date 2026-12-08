package kr.co.kworks.goodmorning.utils;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.Toast;

import androidx.lifecycle.ViewModelProvider;
import androidx.lifecycle.ViewModelStoreOwner;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

import kr.co.kworks.goodmorning.BuildConfig;
import kr.co.kworks.goodmorning.activity.SinglePageActivity;
import kr.co.kworks.goodmorning.viewmodel.Event;
import kr.co.kworks.goodmorning.viewmodel.GlobalViewModel;
import kr.co.kworks.goodmorning.viewmodel.GlobalViewModel.ActionTrigger;
import kr.co.kworks.goodmorning.viewmodel.GlobalViewModel.LoginAction;
import kr.co.kworks.goodmorning.viewmodel.GlobalViewModel.Visibility;


public class WebviewInterface {
    private final Activity mActivity;
    private final WebView webView;
    private final GlobalViewModel global;
    private final Database db;
    private SecurityHandler securityHandler;


    public WebviewInterface(Activity activity, WebView webView, Database database) {
        this.webView = webView;
        mActivity = activity;
        db = database;
        global = new ViewModelProvider((ViewModelStoreOwner) activity).get(GlobalViewModel.class);
        securityHandler = new SecurityHandler();
    }

    // 1. Open Progress Dialog P
    @JavascriptInterface
    public void doOpenProgress(String msg) {
        runForTrustedPage(() -> handleDoOpenProgress(msg));
    }

    private void handleDoOpenProgress(String msg) {
        mActivity.runOnUiThread(() -> {
            global._progress.setValue(new Event<>(Visibility.VISIBLE));
            global._progressText1.setValue("");
            global._progressText2.setValue(msg);
        });
    }

    // 2. Close Progress Dialog P
    @JavascriptInterface
    public void doCloseProgress() {
        runForTrustedPage(() -> handleDoCloseProgress());
    }

    private void handleDoCloseProgress() {
        mActivity.runOnUiThread(() -> {
            global._progress.setValue(new Event<>(Visibility.GONE));
        });
    }

    // 3. 앱 버전정보 가져오기 P
    @JavascriptInterface
    public void doGetAppVersion() {
        runForTrustedPage(() -> handleDoGetAppVersion());
    }

    private void handleDoGetAppVersion() {
        Logger.getInstance().info("doGetAppVersion()");
        PackageInfo i = null;
        try {
            i = mActivity.getPackageManager().getPackageInfo(mActivity.getPackageName(), 0);
            PackageInfo finalI = i;
            mActivity.runOnUiThread(() -> {
                global._callFunction.setValue(new Event<>(
                    String.format(Locale.KOREA, "%s('%s')", "doGetAppVersionCallback", finalI.versionName)
                ));
            });
        } catch (PackageManager.NameNotFoundException e) {
            Logger.getInstance().error("Could not read app version", e);
        }
    }

    // 4. 외부 브라우저 사용 P
    @JavascriptInterface
    public void doNoticeUrl(String url) {
        runForTrustedPage(() -> handleDoNoticeUrl(url));
    }

    private void handleDoNoticeUrl(String url) {
        if(!isTrustedPage(url)) return;
        Intent siteLaunch = new Intent(Intent.ACTION_VIEW);
        siteLaunch.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        siteLaunch.setData(Uri.parse(url));
        mActivity.startActivity(siteLaunch);
    }

    // 5. toast 메시지 P
    @JavascriptInterface
    public void doOpenToast(String msg) {
        runForTrustedPage(() -> handleDoOpenToast(msg));
    }

    private void handleDoOpenToast(String msg) {
        Toast.makeText(mActivity, msg, Toast.LENGTH_SHORT).show();
    }

    // 6. Firebase Token 값 가져오기 P
    @JavascriptInterface
    public void doGetPushToken() {
        runForTrustedPage(() -> handleDoGetPushToken());
    }

    private void handleDoGetPushToken() {
        Logger.getInstance().info("doGetPushToken()");
        String token = "";
        try {
            token = db.getFcmToken();
        } catch (Exception e) {
            Logger.getInstance().error("Could not read FCM token", e);
        }
        String finalToken = token;
        mActivity.runOnUiThread(() -> {
            global._callFunction.setValue(new Event<>(
                String.format(Locale.KOREA, "%s('%s')", "doGetPushTokenCallback", finalToken)
            ));
        });
    }

    // 7. 주소록 가져오기 (연락처에서 선택한 사람의 저장 명칭과 번호) [암호화]
    @JavascriptInterface
    public void doGetContact() {
        runForTrustedPage(() -> handleDoGetContact());
    }

    private void handleDoGetContact() {
        global._callbackForContact = "doGetContactCallback";
        Logger.getInstance().info("doGetContact()");
        mActivity.runOnUiThread(() -> {
            global._launchGetContact.setValue(new Event<>(ActionTrigger.REQUESTED));
        });
    }

    // 8. 권한 요청 하기
    @JavascriptInterface
    public void doGetPermission() {
        runForTrustedPage(() -> handleDoGetPermission());
    }

    private void handleDoGetPermission() {
        Logger.getInstance().info("doGetPermission()");
        mActivity.runOnUiThread(() -> {
            global._permission.setValue(new Event<>(ActionTrigger.REQUESTED));
        });
    }

    // 9. 로그인 성공
    @JavascriptInterface
    public void doSetLogin(boolean bool) {
        runForTrustedPage(() -> handleDoSetLogin(bool));
    }

    private void handleDoSetLogin(boolean bool) {
        Logger.getInstance().info("loginSuccess()");
        mActivity.runOnUiThread(() -> {
            global._login.setValue(new Event<>(bool ? LoginAction.LOGIN : LoginAction.LOGOUT));
        });
    }

    // 10. 전화 앱 이동
    @JavascriptInterface
    public void doActionDial(String phoneNumber) {
        runForTrustedPage(() -> handleDoActionDial(phoneNumber));
    }

    private void handleDoActionDial(String phoneNumber) {
        Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phoneNumber));
        mActivity.startActivity(intent);
    }

    // 11. 사진 가져오기
    @JavascriptInterface
    public void doGetPhoto() {
        runForTrustedPage(() -> handleDoGetPhoto());
    }

    private void handleDoGetPhoto() {
        global._callbackForPhoto = "doGetPhotoCallback";
        mActivity.runOnUiThread(() -> {
            ((SinglePageActivity)mActivity).pickMedia();
        });
    }

    // 13. app token 저장 (암호화)
    @JavascriptInterface
    public void doSetToken(String token) {
        runForTrustedPage(() -> handleDoSetToken(token));
    }

    private void handleDoSetToken(String token) {
        try {
            if (token.length() != 88) {
                Logger.getInstance().error("handleDoSetToken", "token length violation");
                return;
            }

            if (!token.endsWith("==")) {
                Logger.getInstance().error("handleDoSetToken", "token end rule violation");
                return ;
            }

            token = securityHandler.decAES_legacy(token);
        } catch (Exception e) {
            Logger.getInstance().error("securityManager", "decryptAES error", e);
            return;
        }
        if (db.setAppToken(token) > 0) {
            Logger.getInstance().info("doSetToken succeeded");
        } else {
            Logger.getInstance().info("doSetToken FAIL");
        }
    }

    // 14. 앱 설치 유무 확인
    @JavascriptInterface
    public void isInstalled(String name) {
        runForTrustedPage(() -> handleIsInstalled(name));
    }

    private void handleIsInstalled(String name) {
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
        } else {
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
    public void doGetPermissionStatus() {
        runForTrustedPage(() -> handleDoGetPermissionStatus());
    }

    private void handleDoGetPermissionStatus() {
        int[] permissionStatus = PermissionUtils.getPermissionStatus(mActivity);
        mActivity.runOnUiThread(() -> {
            global._callFunction.setValue(new Event<>(
                String.format(Locale.KOREA, "%s(%s,%s,%s,%s,%s)", "doGetPermissionStatusCallback",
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
    public void doGetKeyGuardLocked() {
        runForTrustedPage(() -> handleDoGetKeyGuardLocked());
    }

    private void handleDoGetKeyGuardLocked() {
        boolean isLocked = isDeviceLocked(mActivity);
        mActivity.runOnUiThread(() -> {
            global._callFunction.setValue(new Event<>(
                String.format(Locale.KOREA, "%s(%s)", "doGetKeyGuardLockedCallback", isLocked)
            ));
        });
    }

    // 17. 알림(PostNotification) 권한 요청
    @JavascriptInterface
    public void doRequestPostNotificationsPermission() {
        runForTrustedPage(() -> handleDoRequestPostNotificationsPermission());
    }

    private void handleDoRequestPostNotificationsPermission() {
        mActivity.runOnUiThread(() -> PermissionUtils.requestPostNotificationsPermission(mActivity));
    }

    // 18. 전화 권한 요청
    @JavascriptInterface
    public void doRequestReadPhoneStatePermission() {
        runForTrustedPage(() -> handleDoRequestReadPhoneStatePermission());
    }

    private void handleDoRequestReadPhoneStatePermission() {
        mActivity.runOnUiThread(() -> PermissionUtils.requestReadPhoneStatePermission(mActivity));
    }

    // 19. 백그라운드 위치 권한 요청
    @JavascriptInterface
    public void doRequestBackgroundLocationPermission() {
        runForTrustedPage(() -> handleDoRequestBackgroundLocationPermission());
    }

    private void handleDoRequestBackgroundLocationPermission() {
        mActivity.runOnUiThread(() -> PermissionUtils.requestBackgroundLocationPermission(mActivity));
    }

    // 20. 알람 감지 권한 요청(NotificationListener)
    @JavascriptInterface
    public void doRequestNotificationListenerPermission() {
        runForTrustedPage(() -> handleDoRequestNotificationListenerPermission());
    }

    private void handleDoRequestNotificationListenerPermission() {
        mActivity.runOnUiThread(() -> PermissionUtils.requestNotificationListenerPermission(mActivity));
    }

    // 21. 자바스크립트 구글 로그인 시 안드로이드 state 요청
    @JavascriptInterface
    public void beginGoogleWebLogin() {
        String begin = GoogleLoginCallback.begin();
        runForTrustedPage(() -> webView.evaluateJavascript(
            "beginGoogleWebLoginCallback('" + begin + "')", null));
    }

    // 22. 오픈소스 고지화면 열기
    @JavascriptInterface
    public void doOpenOssActivity() {
        String begin = GoogleLoginCallback.begin();
        runForTrustedPage(() -> {
            ((SinglePageActivity)mActivity).showOpenOssLicensesActivity();
        });
    }

    private void runForTrustedPage(Runnable action) {
        mActivity.runOnUiThread(() -> {
            if (!mActivity.isDestroyed() && webView.isAttachedToWindow()
                    && isTrustedPage(webView.getUrl())) {
                action.run();
            }
        });
    }

    public static boolean isTrustedPage(String url) {
        if (url == null) return false;
        try {
            URI page = new URI(url);
            URI allowed = new URI(ApiConstants.SERVER_BASE_URL);
            String scheme = allowed.getScheme();
            return allowed.getHost() != null
                && ("https".equalsIgnoreCase(scheme) || (BuildConfig.DEBUG && "http".equalsIgnoreCase(scheme)))
                && scheme.equalsIgnoreCase(page.getScheme())
                && allowed.getHost().equalsIgnoreCase(page.getHost())
                && effectivePort(allowed) == effectivePort(page)
                && page.getRawUserInfo() == null;
        } catch (URISyntaxException e) {
            Logger.getInstance().error("WebviewInterface", "Invalid URI in trusted-page check");
            return false;
        }
    }

    private static int effectivePort(URI uri) {
        if (uri.getPort() != -1) return uri.getPort();
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    private boolean isInstalled(Context context, String packageName) {
        try {
            context.getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            Logger.getInstance().error("Could not find package during installation check", e);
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
