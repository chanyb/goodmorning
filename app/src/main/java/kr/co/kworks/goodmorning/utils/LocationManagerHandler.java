package kr.co.kworks.goodmorning.utils;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Looper;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.lifecycle.MutableLiveData;

public class LocationManagerHandler {
    private LocationManager locationManager;
    public final MutableLiveData<Location> liveLocation = new MutableLiveData<>();
    public final MutableLiveData<Location> networkLocation = new MutableLiveData<>();
    private Context mContext;
    private LocationListener gpsListener, networkListener;
    private boolean updating;
    private boolean gpsRegistered;
    private boolean networkRegistered;
    private LocationCallback locationCallback;


    public interface LocationCallback {
        void callback(Location location);
    }


    public LocationManagerHandler(Context context) {
        mContext = context;
        locationManager = (LocationManager) mContext.getSystemService(Context.LOCATION_SERVICE);
        gpsListener = new LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                liveLocation.postValue(location);
                if (locationCallback != null) {
                    locationCallback.callback(location);
                }
            }
        };

        networkListener = new LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                networkLocation.postValue(location);
                if (locationCallback != null) {
                    locationCallback.callback(location);
                }
            }
        };

    }


    public void start() {
        if (updating) return;
        if (gpsRegistered || networkRegistered) {
            stop();
            if (gpsRegistered || networkRegistered) return;
        }
        try {
            if(!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) || !locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                Logger.getInstance().error("LocationManagerHandler","-start-PROVIDER-disable");
                return;
            }
            if (ActivityCompat.checkSelfPermission(mContext, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(mContext, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                // TODO: Consider calling
                //    ActivityCompat#requestPermissions
                // here to request the missing permissions, and then overriding
                //   public void onRequestPermissionsResult(int requestCode, String[] permissions,
                //                                          int[] grantResults)
                // to handle the case where the user grants the permission. See the documentation
                // for ActivityCompat#requestPermissions for more details.
                Toast.makeText(mContext, "위치 권한이 없습니다.", Toast.LENGTH_SHORT).show();
                return;
            }
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 60_000, 0, gpsListener, Looper.getMainLooper());
            gpsRegistered = true;
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 60_000, 0, networkListener, Looper.getMainLooper());
            networkRegistered = true;
            updating = true;
            Logger.getInstance().info("LocationManagerHandler - start()");
        } catch (Exception e) {
            stop();
            Logger.getInstance().error("LocationManagerHandler-start", e);
        }
    }

    public void stop() {
        updating = false;
        if (gpsRegistered) gpsRegistered = !removeListener(gpsListener);
        if (networkRegistered) networkRegistered = !removeListener(networkListener);
    }

    private boolean removeListener(LocationListener listener) {
        try {
            locationManager.removeUpdates(listener);
            return true;
        } catch (RuntimeException e) {
            Logger.getInstance().error("Could not remove location listener", e);
            return false;
        }
    }

    public MutableLiveData<Location> getLiveLocation() {
        return this.liveLocation;
    }

    public boolean canUse() {
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) && locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
    }

    public void setLocationCallback(LocationCallback callback) {
        this.locationCallback = callback;
    }
}
