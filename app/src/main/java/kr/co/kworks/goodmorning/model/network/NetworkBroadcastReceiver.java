package kr.co.kworks.goodmorning.model.network;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;

import java.util.function.Consumer;
import kr.co.kworks.goodmorning.utils.Logger;


public class NetworkBroadcastReceiver extends BroadcastReceiver {
    private static final String TAG = "NetworkBroadcastReceiver";
    private Consumer<Boolean> callback;

    public NetworkBroadcastReceiver(Consumer<Boolean> _callback) {
        this.callback = _callback;
    }

    @Override
    public void onReceive(Context mContext, Intent intent) {
        ConnectivityManager connectivityManager = (ConnectivityManager) mContext.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager.getActiveNetworkInfo()==null) {
            Logger.getInstance().info(TAG, "Network disconnected");
            callback.accept(false);
        } else if (connectivityManager.getActiveNetworkInfo()!= null && connectivityManager.getActiveNetworkInfo().isConnected()) {
            Logger.getInstance().info(TAG, "Network connected");
            callback.accept(true);
        } else {
            Logger.getInstance().info(TAG, "UNKNOWN");
        }
    }
}
