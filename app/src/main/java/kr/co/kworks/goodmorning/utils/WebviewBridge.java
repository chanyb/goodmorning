package kr.co.kworks.goodmorning.utils;

import android.net.Uri;
import android.webkit.WebView;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import androidx.webkit.WebMessageCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.net.URI;
import java.util.Collections;
import java.util.Locale;

/**
 * 웹의 HybridApp 호출 → 호환 스크립트 → 메시지 채널 → 출처 확인 → dispatch → Android 기능 실행
 */
public final class WebviewBridge {
    private static final String CHANNEL = "HybridAppNative";
    private static final String COMPATIBILITY_SCRIPT =
        "(function () {" +
        "  if (window !== window.top) return;" +
        "  const nativeBridge = window.HybridAppNative;" +
        "  const postMessage = nativeBridge.postMessage.bind(nativeBridge);" +
        "  const bridge = {};" +
        "  for (const method of [" +
        "    'doOpenProgress'," +
        "    'doCloseProgress'," +
        "    'doGetAppVersion'," +
        "    'doNoticeUrl'," +
        "    'doOpenToast'," +
        "    'doGetPushToken'," +
        "    'doGetContact'," +
        "    'doGetPermission'," +
        "    'doSetLogin'," +
        "    'doActionDial'," +
        "    'doGetPhoto'," +
        "    'doSetToken'," +
        "    'isInstalled'," +
        "    'doGetPermissionStatus'," +
        "    'doGetKeyGuardLocked'," +
        "    'doRequestPostNotificationsPermission'," +
        "    'doRequestReadPhoneStatePermission'," +
        "    'doRequestBackgroundLocationPermission'," +
        "    'doRequestNotificationListenerPermission'" +
        "  ]) {" +
        "    bridge[method] = function (...args) {" +
        "      postMessage(JSON.stringify([method, ...args]));" +
        "    };" +
        "  }" +
        "  window.HybridApp = bridge;" +
        "})();";

    private final String trustedOrigin;

    public WebviewBridge(String serviceUrl) {
        trustedOrigin = httpsOrigin(serviceUrl);
    }

    public void install(WebView webView, WebviewInterface actions) {
        if (trustedOrigin == null ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            Logger.getInstance().info("HybridApp bridge unavailable");
            return;
        }

        WebViewCompat.addWebMessageListener(webView, CHANNEL, Collections.singleton(trustedOrigin),
            (view, message, sourceOrigin, isMainFrame, reply) -> {
                if (isMainFrame && sourceOrigin != null && isTrusted(sourceOrigin) &&
                    message.getType() == WebMessageCompat.TYPE_STRING) {
                    dispatch(actions, message.getData());
                }
            });
        WebViewCompat.addDocumentStartJavaScript(
            webView, COMPATIBILITY_SCRIPT, Collections.singleton(trustedOrigin));
    }

    public void evaluateCallback(WebView webView, String script) {
        String url = webView.getUrl();
        if (url == null || !isTrusted(Uri.parse(url))) return;

        // Check again in the renderer in case the page changes before execution.
        webView.evaluateJavascript("if (window.location.origin === " + JSONObject.quote(trustedOrigin) +
            ") {\n" + script + "\n}", null);
    }

    private boolean isTrusted(Uri uri) {
        return trustedOrigin != null && trustedOrigin.equals(httpsOrigin(uri.toString()));
    }

    private static String httpsOrigin(String url) {
        try {
            URI uri = URI.create(url);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null ||
                uri.getRawUserInfo() != null || uri.getPort() > 65535) {
                return null;
            }
            int port = uri.getPort();
            return "https://" + uri.getHost().toLowerCase(Locale.ROOT) +
                (port == -1 || port == 443 ? "" : ":" + port);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static void dispatch(WebviewInterface actions, String data) {
        if (data == null) return;
        try {
            JSONArray request = new JSONArray(data);
            switch (request.getString(0)) {
                case "doOpenProgress":
                    actions.doOpenProgress(request.getString(1));
                    break;
                case "doCloseProgress":
                    actions.doCloseProgress();
                    break;
                case "doGetAppVersion":
                    actions.doGetAppVersion(request.getString(1));
                    break;
                case "doNoticeUrl":
                    actions.doNoticeUrl(request.getString(1));
                    break;
                case "doOpenToast":
                    actions.doOpenToast(request.getString(1));
                    break;
                case "doGetPushToken":
                    actions.doGetPushToken(request.getString(1));
                    break;
                case "doGetContact":
                    actions.doGetContact(request.getString(1));
                    break;
                case "doGetPermission":
                    actions.doGetPermission();
                    break;
                case "doSetLogin":
                    actions.doSetLogin(request.getBoolean(1));
                    break;
                case "doActionDial":
                    actions.doActionDial(request.getString(1));
                    break;
                case "doGetPhoto":
                    actions.doGetPhoto(request.getString(1));
                    break;
                case "doSetToken":
                    actions.doSetToken(request.getString(1));
                    break;
                case "isInstalled":
                    actions.isInstalled(request.getString(1));
                    break;
                case "doGetPermissionStatus":
                    actions.doGetPermissionStatus(request.getString(1));
                    break;
                case "doGetKeyGuardLocked":
                    actions.doGetKeyGuardLocked(request.getString(1));
                    break;
                case "doRequestPostNotificationsPermission":
                    actions.doRequestPostNotificationsPermission();
                    break;
                case "doRequestReadPhoneStatePermission":
                    actions.doRequestReadPhoneStatePermission();
                    break;
                case "doRequestBackgroundLocationPermission":
                    actions.doRequestBackgroundLocationPermission();
                    break;
                case "doRequestNotificationListenerPermission":
                    actions.doRequestNotificationListenerPermission();
                    break;
            }
        } catch (JSONException e) {
            Logger.getInstance().info("Invalid HybridApp bridge message");
        }
    }
}
