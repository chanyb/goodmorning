package kr.co.kworks.goodmorning.utils;

import android.net.Uri;
import android.os.SystemClock;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.List;
import java.util.concurrent.TimeUnit;

public final class GoogleLoginCallback {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long VALIDITY_MS = TimeUnit.MINUTES.toMillis(10);
    private static final String RESULT_JOIN = "JOIN";
    private static final String RESULT_LOGIN = "LOGIN";
    private static final String RESULT_REVOKE = "REVOKE";

    private GoogleLoginCallback() {}

    // All access is on the main thread. The pending request and accepted result
    // are kept in memory so neither survives a process restart or a backup.
    private static String pendingState;
    private static long expiresAt;
    private static Uri destination;

    public static String begin() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        pendingState = Base64.encodeToString(bytes, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        expiresAt = SystemClock.elapsedRealtime() + VALIDITY_MS;
        destination = null;
        return pendingState;
    }

    public static boolean accept(Uri uri) {
        if (uri == null || !"goodmorning".equals(uri.getScheme())
                || !"oauth".equals(uri.getEncodedAuthority())
                || !"/google".equals(uri.getEncodedPath()) || uri.getFragment() != null) {
            return false;
        }

        String state = singleParameter(uri, "state");
        if (pendingState == null || state == null || state.length() != pendingState.length()
                || SystemClock.elapsedRealtime() >= expiresAt
                || !MessageDigest.isEqual(pendingState.getBytes(StandardCharsets.US_ASCII),
                        state.getBytes(StandardCharsets.UTF_8))) {
            return false;
        }

        String result = singleParameter(uri, "result");
        if (result == null) return false;
        String url;
        String tokenParam = "login_token";
        switch (result) {
            case RESULT_JOIN:
                url = ApiConstants.TERMS_URL;
                tokenParam = "join_token";
                break;
            case RESULT_LOGIN:
                url = ApiConstants.LOGIN_COMPLETE_URL;
                break;
            case RESULT_REVOKE:
                url = ApiConstants.WITHDRAW_COMPLETE_URL;
                break;
            default:
                return false;
        }
        String token = singleParameter(uri, tokenParam);
        if (token == null || token.trim().isEmpty()) return false;

        pendingState = null;
        destination = Uri.parse(url).buildUpon().appendQueryParameter(tokenParam, token).build();
        return true;
    }

    public static Uri takeDestination() {
        Uri acceptedDestination = destination;
        destination = null;
        return acceptedDestination;
    }

    private static String singleParameter(Uri uri, String name) {
        List<String> values = uri.getQueryParameters(name);
        return values.size() == 1 ? values.get(0) : null;
    }
}
