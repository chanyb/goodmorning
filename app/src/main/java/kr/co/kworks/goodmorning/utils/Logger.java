package kr.co.kworks.goodmorning.utils;

import android.util.Log;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Locale;

import kr.co.kworks.goodmorning.BuildConfig;

public class Logger {
    private static Logger instance;

    private Logger() {
    }


    public static Logger getInstance() {
        if(instance == null) instance = new Logger();
        return instance;
    }

    public void debug(String tag, String str) {
        if (BuildConfig.DEBUG) {
            Log.d(tag, str);
        }
    }

    public void info(String tag, String str) {
        if (BuildConfig.DEBUG) {
            Log.i(tag, str);
        }
    }

    public void info(String str) {
        if (BuildConfig.DEBUG) {
            Log.i("this", str);
        }
    }

    public void error(String str, Exception e) {
        if (BuildConfig.DEBUG) {
            Log.e("error", str, e);
        }
    }

    public void error(String str, Throwable e) {
        if (BuildConfig.DEBUG) {
            Log.e("error", str, e);
        }
    }

    public void error(String tag, String str, Exception e) {
        if (BuildConfig.DEBUG) {
            Log.e(tag, str, e);
        }
    }

    public void error(String tag, String str, Throwable t) {
        if (BuildConfig.DEBUG) {
            Log.e(tag, str, t);
        }
    }

    public void error(String tag, String str) {
        if (BuildConfig.DEBUG) {
            Log.e(tag, str);
        }
    }
}
