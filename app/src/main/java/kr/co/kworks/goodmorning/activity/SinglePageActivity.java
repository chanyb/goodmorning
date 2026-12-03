package kr.co.kworks.goodmorning.activity;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.database.Cursor;
import android.database.sqlite.SQLiteException;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.ContactsContract;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.databinding.DataBindingUtil;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.gif.GifDrawable;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.kakao.sdk.user.UserApiClient;
import com.navercorp.nid.NidOAuth;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import dagger.hilt.android.AndroidEntryPoint;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.schedulers.Schedulers;
import kr.co.kworks.goodmorning.BuildConfig;
import kr.co.kworks.goodmorning.R;
import kr.co.kworks.goodmorning.databinding.ActivitySinglePageBinding;
import kr.co.kworks.goodmorning.fragment.WebviewFragment;
import kr.co.kworks.goodmorning.model.business_logic.Alert;
import kr.co.kworks.goodmorning.model.business_logic.Confirm;
import kr.co.kworks.goodmorning.model.network.NetworkBroadcastReceiver;
import kr.co.kworks.goodmorning.service.GoodmorningService;
import kr.co.kworks.goodmorning.utils.ApiConstants;
import kr.co.kworks.goodmorning.utils.CalendarHandler;
import kr.co.kworks.goodmorning.utils.Database;
import kr.co.kworks.goodmorning.utils.GetFile;
import kr.co.kworks.goodmorning.utils.GlobalApplication;
import kr.co.kworks.goodmorning.utils.LiveUpdator;
import kr.co.kworks.goodmorning.utils.LocationManagerHandler;
import kr.co.kworks.goodmorning.utils.Logger;
import kr.co.kworks.goodmorning.utils.PermissionUtils;
import kr.co.kworks.goodmorning.utils.SecurityManager;
import kr.co.kworks.goodmorning.viewmodel.Event;
import kr.co.kworks.goodmorning.viewmodel.GlobalViewModel;

@AndroidEntryPoint
public class SinglePageActivity extends AppCompatActivity {
    private final CompositeDisposable compositeDisposable = new CompositeDisposable();

    private FragmentManager fragmentManager;
    private GlobalViewModel globalViewModel;
    private Handler mHandler;
    private ActivitySinglePageBinding binding;
    private SecurityManager securityManager;

    private WebviewFragment webViewFragment;

    private ScheduledExecutorService executor;
    private ScheduledFuture<?> startServiceScheduled, testScheduled;

    private CalendarHandler calendarHandler;

    private NetworkBroadcastReceiver networkBroadcastReceiver;

    private ActivityResultLauncher<Intent> getContactLauncher;
    private ActivityResultLauncher<PickVisualMediaRequest> pick1Media;

    private OnBackPressedCallback backPressedCallback;
    private LiveUpdator liveUpdator;
    private GetFile getFile;

    private LocationManagerHandler locationManagerHandler;

    public interface onBackPressedListener {
        public void onBack();
    }

    private onBackPressedListener mOnBackPressedListener;

    private Database database;

    private ActivityResultLauncher<Intent> naverLoginLauncher;
    private CredentialManager credentialManager;

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == PermissionUtils.REQUEST_CODE_RUNTIME_PERMISSIONS) {
            if (!PermissionUtils.requestBackgroundLocation(this)) {
                // background location already setting
                if (!PermissionUtils.requestNotificationListenerPermission(this)) {
                    // notification listener already setting
                }
            }
        } else if (requestCode == PermissionUtils.REQUEST_CODE_BACKGROUND_PERMISSION) {
            if (!PermissionUtils.requestNotificationListenerPermission(this)) {
                // Notification Listener already setting
            }
        }
    }


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = DataBindingUtil.setContentView(this, R.layout.activity_single_page);
        database = new Database();
        try {
            database.getWritableDatabase();
        } catch (SQLiteException e) {
            Logger.getInstance().error("Database initialization failed", e);
            database.close();
            database = null;
            Toast.makeText(this, R.string.database_initialization_failed, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        init();
        observerInit();
        initClickListener();
        initProgressDialog();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (database == null) return;
        registerBroadcastReceiver();
        startAllScheduled();
        if (database.isLogin()) {
            startForeground();
        }
        updateFileVersionCheck();
//        test();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (database == null) return;
        unregisterBroadcastReceiver();
        release();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Logger.getInstance().info("SinglePageActivity - onDestroy");
    }

    private void init() {
        calendarHandler = new CalendarHandler();
        mHandler = new Handler(Looper.getMainLooper());
        globalViewModel = new ViewModelProvider(this).get(GlobalViewModel.class);
        fragmentManager = getSupportFragmentManager();
        executor = Executors.newSingleThreadScheduledExecutor();
        webViewFragment = WebviewFragment.newInstance(ApiConstants.MAIN_URL, null);
        securityManager = new SecurityManager(this);
        liveUpdator = new LiveUpdator(this, globalViewModel);
        getFile = new GetFile();

        networkBroadcastReceiver = new NetworkBroadcastReceiver(bool -> {
        });

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); // keep screen on
        setFirstFragment();


        backPressedCallback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (mOnBackPressedListener != null) {
                    mOnBackPressedListener.onBack();
                } else {

                }
            }
        };

//        getOnBackPressedDispatcher().addCallback(this, backPressedCallback);

        getContactLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                Log.i("this", "result");
                if (result.getResultCode() == Activity.RESULT_OK) {
                    handleContact(result.getData());
                } else if (result.getResultCode() == Activity.RESULT_CANCELED) {
                }
            }
        );

        // pick 1 media
        pick1Media = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::sendImage);

        naverLoginLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            switch (result.getResultCode()) {
                case RESULT_OK -> {
                    try {
                        String accessToken = securityManager.encAES(NidOAuth.INSTANCE.getAccessToken());
                        globalViewModel._callFunction.setValue(new Event<>(
                            String.format(Locale.KOREA, "naverLogin(true, '%s')", accessToken)
                        ));
                    } catch(Exception e) {
                        Logger.getInstance().error("securityManager", "encrypt error", e);
                    }

//                    NidOAuth.INSTANCE.getUserProfile(new NidProfileCallback<NidProfile>() {
//                        @Override
//                        public void onSuccess(NidProfile nidProfile) {
//                            String id = nidProfile.getProfile().getId();
//                            Logger.getInstance().info("social_login", "naver-id: " + id);
//                        }
//
//                        @Override
//                        public void onFailure(@NonNull String s, @NonNull String s1) {
//
//                        }
//                    });

                }
                case RESULT_CANCELED -> {

                }
            }
        });

        credentialManager = CredentialManager.create(this);
    }

    private void launchContactLauncher() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setData(ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
        getContactLauncher.launch(intent);
    }

    private void handleContact(Intent data) {
        if(data == null || data.getData() == null) return;

        try (Cursor cursor = getContentResolver().query(data.getData(), new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null)) {
            if (cursor.moveToNext()) {
                String name = cursor.getString(0);
                String phone = cursor.getString(1);
                phone = phone.replace("-", "");

                try {
                    name = securityManager.encAES(name);
                    phone = securityManager.encAES(phone);
                } catch (Exception e) {
                    Logger.getInstance().error("securityManager", "encryptAES error", e);
                    return ;
                }

                String finalName = name;
                String finalPhone = phone;
                mHandler.post(() -> {
                    globalViewModel._callFunction.setValue(new Event<>(
                        String.format(Locale.KOREA, "%s('%s', '%s')", globalViewModel._callbackForContact, finalName, finalPhone)
                    ));
                });
            }
        }
    }

    public static void hideKeyboard(View anyView) {
        InputMethodManager imm = (InputMethodManager) anyView.getContext()
            .getSystemService(Context.INPUT_METHOD_SERVICE);
        View v = anyView;
        if (v == null) return;

        IBinder token = v.getWindowToken();
        if (token == null && v.getRootView() != null) {
            token = v.getRootView().getWindowToken();
        }
        if (imm != null && token != null) {
            imm.hideSoftInputFromWindow(token, 0);
        }
    }

    private void replaceFragment(Fragment fragment, String backStackName) {
        FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
        fragmentTransaction.replace(binding.fragmentMain.getId(), fragment);
        fragmentTransaction.addToBackStack(backStackName);
        fragmentTransaction.commit();
    }

    private void replaceFragment(int id, Fragment fragment, String backStackName) {
        FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
        fragmentTransaction.replace(id, fragment);
        fragmentTransaction.addToBackStack(backStackName);
        fragmentTransaction.commit();
    }

    private void observerInit() {
        globalViewModel._popBackStack.observe(this, event -> {
            if (event==null) return;
            String isHandled = event.getContentIfNotHandled();
            if (isHandled == null) {
                Logger.getInstance().info("handled");
            } else {
                if (isHandled.equals("back")) {
                    if(fragmentManager.getBackStackEntryCount() == 1) {
                        finish();
                    }
                    fragmentManager.popBackStack();

                }
            }
        });

        globalViewModel._webViewFragment.observe(this, event -> {
            if (event==null) return;
            String isHandled = event.getContentIfNotHandled();
            if (isHandled == null) {
            } else {
                if (isHandled.equals("visible")) {
                    replaceFragment(webViewFragment, "webview");
                }
            }
        });

        globalViewModel._confirm.observe(this, event -> {
            if (event==null) return;
            String isHandled = event.getContentIfNotHandled();
            if (isHandled == null) {
            } else {
                if (isHandled.equals("visible")) {
                    binding.confirmDialog.loDialog.setVisibility(View.VISIBLE);
                }
            }
        });

        globalViewModel._alert.observe(this, event -> {
            if (event==null) return;
            String isHandled = event.getContentIfNotHandled();
            if (isHandled == null) {
            } else {
                if (isHandled.equals("visible")) {
                    binding.alertDialog.loDialog.setVisibility(View.VISIBLE);
                }
            }
        });

        globalViewModel._progress.observe(this, event -> {
            if (event==null) return;
            String isHandled = event.getContentIfNotHandled();
            if (isHandled == null) {
            } else {
                if (isHandled.equals("visible")) {
                    binding.progressDialog.loDialog.setVisibility(View.VISIBLE);
                } else if (isHandled.equals("gone")) {
                    binding.progressDialog.loDialog.setVisibility(View.GONE);
                    globalViewModel.progressDialog.progress = 0;
                }
            }
        });

        globalViewModel.confirmContent.observe(this, o -> {
            if (o == null) return;
            setConfirmContent(o);
        });

        globalViewModel.alertContent.observe(this, o -> {
            if (o == null) return;
            setAlertContent(o);
        });

        globalViewModel._progressText1.observe(this, o -> {
            if (o == null) return;
            binding.progressDialog.text1.setText(o);
        });

        globalViewModel._progressText2.observe(this, o -> {
            if (o == null) return;
            binding.progressDialog.text2.setText(o);
        });

        globalViewModel._launchGetContact.observe(this, event -> {
            if (event==null) return;
            String isHandled = event.getContentIfNotHandled();
            if (isHandled == null) return;
            launchContactLauncher();
        });

        globalViewModel._permission.observe(this, event -> {
            if (event==null) return;
            String isHandled = event.getContentIfNotHandled();
            if (isHandled == null) return;

            if (isHandled.equals("start")) {
                if (!PermissionUtils.requestRuntimePermissions(this)) {
                    if (!PermissionUtils.requestBackgroundLocation(this)) {
                        if (!PermissionUtils.requestNotificationListenerPermission(this)) {
                            // nothing to do
                        }
                    }
                }
            } else if (isHandled.equals("done")) {

            }
        });

        globalViewModel._login.observe(this, event -> {
            if (event==null) return;
            String isHandled = event.getContentIfNotHandled();
            if (isHandled == null) return;

            if (isHandled.equals("login")) {
                database.setLogin(true);
                startForeground();
            } else if (isHandled.equals("logout")) {
                database.setLogin(false);
                if (isServiceRunning(this)) {
                    Intent serviceIntent = new Intent(this, GoodmorningService.class);
                    stopService(serviceIntent);
                }
            }

        });

        globalViewModel._naverLogin.observe(this, event -> {
            if (event == null) return;
            String isHandled = event.getContentIfNotHandled();
            if (isHandled == null) return;

            if (isHandled.equals("start")) {
                naverLogin();
            }
        });

        globalViewModel._kakaoLogin.observe(this, event -> {
            if (event == null) {
                Logger.getInstance().info("social_login", "_kakao_login event is null");
                return;
            }
            String isHandled = event.getContentIfNotHandled();
            if (isHandled == null) return;

            if (isHandled.equals("start")) {
                kakaoLogin();
            }
        });
        globalViewModel._googleLogin.observe(this, event -> {
            if (event == null) {
                Logger.getInstance().info("social_login", "googleLogin event is null");
                return;
            }
            String isHandled = event.getContentIfNotHandled();
            if (isHandled == null) return;

            if (isHandled.equals("start")) {
                googleLogin();
            }
        });

        globalViewModel.updateString.observe(this, o -> {
            if (o==null || o.isEmpty()) return;
            binding.updateDialog.txtBody.setText(
                String.format(Locale.KOREA, "앱 업데이트가 필요합니다.\n%s", o)
            );
        });

        globalViewModel.updateNeeded.observe(this, o -> {
            if (o == null || !o) return;
            binding.updateDialog.loDialog.setVisibility(View.VISIBLE);
        });

        globalViewModel.updateNotNeed.observe(this, o -> {
            if (o == null || !o) return;
            binding.updateDialog.loDialog.setVisibility(View.GONE);
        });

        globalViewModel._downloadPercent.observe(this, o -> {
            binding.updateDialog.progressView.animateFill(o/100f);
            if (o == 100) {
                liveUpdator.executeApk("gm.apk",getFilesDir().getAbsolutePath());
            }
        });

    }

    private void popAllBackStack() {
        while (fragmentManager.getBackStackEntryCount() != 0) {
            fragmentManager.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
    }

    private void setAlertContent(@NonNull Alert alertContent) {
        binding.alertDialog.txtTitle.setText(alertContent.title);
        binding.alertDialog.txtBody.setText(alertContent.body);
    }

    private void setConfirmContent(@NonNull Confirm confirmContent) {
        binding.confirmDialog.txtTitle.setText(confirmContent.title);
        binding.confirmDialog.txtBody.setText(confirmContent.body);
        binding.confirmDialog.btnLeft.setText(confirmContent.leftBtnName);
        binding.confirmDialog.btnRight.setText(confirmContent.rightBtnName);
    }

    private void initClickListener() {
        binding.confirmDialog.btnLeft.setOnClickListener(v -> {
            if (globalViewModel.jsResult != null) {
                globalViewModel.jsResult.cancel();
                globalViewModel.jsResult = null;
            }
            binding.confirmDialog.loDialog.setVisibility(View.GONE);
        });
        binding.confirmDialog.btnRight.setOnClickListener(v -> {
            if (globalViewModel.jsResult != null) {
                globalViewModel.jsResult.confirm();
                globalViewModel.jsResult = null;
            }
            binding.confirmDialog.loDialog.setVisibility(View.GONE);
        });
        binding.alertDialog.btn.setOnClickListener(v -> {
            if (globalViewModel.jsResult != null) {
                globalViewModel.jsResult.confirm();
                globalViewModel.jsResult = null;
            }
            binding.alertDialog.loDialog.setVisibility(View.GONE);
            if (isPassAppError(binding.alertDialog.txtBody.getText().toString())) {
                // WebviewFragment로 알림 필요
                globalViewModel._closeChildView.postValue(new Event<>("close"));
            }

            if (globalViewModel._alertConfirmAppFinish) finish();
        });
        binding.confirmDialog.loDialog.setOnClickListener(v -> {});
        binding.alertDialog.loDialog.setOnClickListener(v -> {});
        binding.progressDialog.loDialog.setOnClickListener(v -> {});

        binding.updateDialog.loDialog.setOnClickListener(v -> {});
        binding.updateDialog.btn.setOnClickListener(v -> {
            v.setVisibility(View.GONE);
            binding.updateDialog.loUpdateStatus.setVisibility(View.VISIBLE);
            liveUpdator.downloadApk("gm.apk", getFilesDir().getAbsolutePath());
        });
    }

    private boolean isOnline(Context context) {
        ConnectivityManager connMgr = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo networkInfo = connMgr.getActiveNetworkInfo();
        return (networkInfo != null && networkInfo.isConnected());
    }

    private void registerBroadcastReceiver() {
        IntentFilter intentFilter = new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION);
        registerReceiver(networkBroadcastReceiver, intentFilter);
    }

    private void unregisterBroadcastReceiver() {
        unregisterReceiver(networkBroadcastReceiver);
    }

    private void setFirstFragment() {
        globalViewModel._webViewFragment.postValue(new Event<>("visible"));
    }

    public void setOnKeyBackPressedListener(onBackPressedListener listener) {
        mOnBackPressedListener = listener;
    }

    private void startAllScheduled() {
    }

    private void release() {
    }

    private void initProgressDialog() {
        Glide.with(this)
            .asGif()
            .load(R.drawable.loading)
            .into(new CustomTarget<GifDrawable>() {
                @Override
                public void onResourceReady(@NonNull GifDrawable resource, Transition<? super GifDrawable> transition) {
                    binding.progressDialog.gif.setImageDrawable(resource);
                    resource.setLoopCount(GifDrawable.LOOP_FOREVER);
                    resource.start();
                }

                @Override
                public void onLoadCleared(Drawable placeholder) {}
            });

    }

    private void startForeground() {
        if (isServiceRunning(this)) return;

        Intent serviceIntent = new Intent(this, GoodmorningService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent);
        } else {
            startService(serviceIntent);
        }
    }

    private boolean isServiceRunning (Context context) {
        ActivityManager am = (ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);

        for (ActivityManager.RunningServiceInfo rsi : am.getRunningServices(Integer.MAX_VALUE)) {
            if (GoodmorningService.class.getName().equals(rsi.service.getClassName())) return true;
        }

        return false;
    }

    private void test() {
        testScheduled = executor.schedule(() -> {
            globalViewModel._permission.postValue(new Event<>("start"));
        }, 10_000, TimeUnit.MILLISECONDS);
    }

    private void sendImage(Uri uri) {
        if (uri == null) return;
        Bitmap image = GlobalApplication.getContext().getBitmapFromUri(uri);
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        image.compress(Bitmap.CompressFormat.JPEG, 100, byteArrayOutputStream);
        byte[] byteArr = byteArrayOutputStream.toByteArray();
        final BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(byteArr, 0, byteArr.length, options);

        options.inSampleSize = calculateInSampleSize(options, 640, 640);
        options.inJustDecodeBounds = false;
        Bitmap resized = BitmapFactory.decodeByteArray(byteArr, 0, byteArr.length, options);
        byteArrayOutputStream = new ByteArrayOutputStream();
        resized.compress(Bitmap.CompressFormat.JPEG, 65, byteArrayOutputStream);
        byteArr = byteArrayOutputStream.toByteArray();
        // The payload is passed as a JavaScript string literal.
        String base64String = Base64.encodeToString(byteArr, Base64.NO_WRAP);

        mHandler.post(() -> {
            globalViewModel._callFunction.setValue(new Event<>(
                String.format(Locale.KOREA, "%s('%s')", globalViewModel._callbackForPhoto, base64String)
            ));
        });

    }

    public int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 2;

        try {
            if (height > reqHeight || width > reqWidth) {
                final int halfHeight = height / 2;
                final int halfWidth = width / 2;
                while ((halfHeight / inSampleSize) >= reqHeight
                    && (halfWidth / inSampleSize) >= reqWidth) {
                    inSampleSize *= 2;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return inSampleSize;
    }

    public void pickMedia() {
        pick1Media.launch(new PickVisualMediaRequest.Builder().setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
    }

    private boolean isPassAppError(String msg) {

        if (msg.contains("T994")) return true;
        else if (msg.contains("B131")) return true;
        else if (msg.contains("B123")) return true;
        else if (msg.contains("B124")) return true;
        else if (msg.contains("B128")) return true;
        else if (msg.contains("B133")) return true;
        else if (msg.contains("B132")) return true;
        else if (msg.contains("B121")) return true;
        else if (msg.contains("B138")) return true;
        else if (msg.contains("B139")) return true;
        else if (msg.contains("B140")) return true;

        return false;
    }

    private void naverLogin() {
        NidOAuth.INSTANCE.requestLogin(this, naverLoginLauncher);
    }

    private void kakaoLogin() {
        if (UserApiClient.getInstance().isKakaoTalkLoginAvailable(this)) {
            UserApiClient.getInstance().loginWithKakaoTalk(this, (token, error) -> {
                if (error != null) {
                    Logger.getInstance().info("social_login", "kakaoTalk Login Error:" + error);

                    // 카카오톡 로그인 실패 시 카카오계정 로그인으로 재시도
                    loginWithKakaoAccount();
                    return null;
                }

                if (token != null) {
                    Logger.getInstance().info("social_login", "kakaoLogin token: " + token.getAccessToken());
                }
                
                try {
                    String accessToken = securityManager.encAES(token.getAccessToken());
                    globalViewModel._callFunction.setValue(new Event<>(
                        String.format(Locale.KOREA, "kakaoLogin(true, '%s')", accessToken)
                    ));
                } catch(Exception e) {
                    Logger.getInstance().error("securityManager", "encrypt error", e);
                }



                return null;
            });
        } else {
            loginWithKakaoAccount();
        }
    }

    private void loginWithKakaoAccount() {
        UserApiClient.getInstance().loginWithKakaoAccount(this, (oAuthToken, throwable) -> {
            if (throwable != null) {
                Logger.getInstance().info("social_login", "kakaoAccount Login Error:" + throwable);
                return null;
            }

            if (oAuthToken == null) {
                Logger.getInstance().info("social_login", "kakaoAccount token is null");
                return null;
            }

            globalViewModel._callFunction.setValue(new Event<>(
                String.format(Locale.KOREA, "kakaoLogin(true, '%s')", oAuthToken.getAccessToken())
            ));

//            getKakaoUserId();

            return null;
        });
    }

    private void getKakaoUserId() {
        UserApiClient.getInstance().me((user, error) -> {
            if (error != null) {
                Logger.getInstance().info("social_login", error.toString());
                return null;
            }

            if (user != null) {
                Long kakaoUserId = user.getId();
                Logger.getInstance().info("social_login", "Kakao User ID = " + kakaoUserId);
            }

            return null;
        });
    }

    private void updateFileVersionCheck() {
        Disposable disposable = Single.fromCallable(() -> {
                String directoryPath = getFilesDir().getAbsolutePath();
                String fileName = "gm.txt";

                boolean downloaded = getFile.textDownload(
                    "https://apk-link14.kworks.co.kr/apk/gm/",
                    fileName,
                    directoryPath
                );

                if (!downloaded) {
                    return null;
                }

                List<String> lines = getFile.readFileToLineList(
                    directoryPath + "/" + fileName
                );

                return lines;
            })
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(
                result -> {
                    if (result == null) {
                        Logger.getInstance().error("liveupdate", "download fail");
                        return;
                    }
                    List<String> lines = result;

                    if (lines.size() < 3) {
                        return ;
                    }

                    String[] values = lines.get(1).split(",");
                    String updateText = String.join("\n", lines.subList(2, lines.size()));
                    globalViewModel.updateString.postValue(updateText);
                    if (values.length < 2) {
                        return ;
                    }

                    String serverVersion = values[1].trim();

                    PackageInfo packageInfo = getPackageManager().getPackageInfo(getPackageName(), 0);

                    boolean updateNeeded = !isRecent(
                        packageInfo.versionName,
                        serverVersion
                    );

                    if(updateNeeded) globalViewModel.updateNeeded.postValue(true);
                    else globalViewModel.updateNotNeed.postValue(true);
                },
                throwable -> Logger.getInstance().error(
                    "VersionCheck",
                    "앱 버전 확인 중 오류가 발생했습니다.",
                    throwable
                )
            );

        compositeDisposable.add(disposable);
    }

    private enum VersionCheckResult {
        UPDATE_NEEDED,
        UPDATE_NOT_NEEDED,
        DOWNLOAD_FAILED,
        INVALID_FILE
    }

    public boolean isRecent(String localVersion, String serverVersion) {
        String[] serverVersionSplit = serverVersion.split("\\.");
        if (serverVersionSplit.length == 3) {
            // 유의적 버전 명세
            int serverMajor = Integer.parseInt(serverVersionSplit[0]);
            int serverMinor = Integer.parseInt(serverVersionSplit[1]);
            int serverPatch = Integer.parseInt(serverVersionSplit[2]);
            String[] localVersionSplit = localVersion.split("\\.");
            int localMajor = Integer.parseInt(localVersionSplit[0]);
            int localMinor = Integer.parseInt(localVersionSplit[1]);
            int localPatch = Integer.parseInt(localVersionSplit[2]);

            if (serverMajor < localMajor) {
                return true;
            }
            if (serverMajor == localMajor && serverMinor < localMinor) {
                return true;
            }
            if (serverMajor == localMajor && serverMinor == localMinor && serverPatch <= localPatch) {
                return true;
            }
            return false;
        } else {
            // 소수점 버전체크
            double dCurrent = Double.parseDouble(localVersion);
            double dRecent = Double.parseDouble(serverVersion);
            if (dRecent <= dCurrent) {
                return false;
            }

            return true;
        }
    }

    private void googleLogin() {

        String webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID;

        GetSignInWithGoogleOption googleOption =
            new GetSignInWithGoogleOption.Builder(webClientId)
                .build();

        GetCredentialRequest request =
            new GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build();

        credentialManager.getCredentialAsync(
            this,
            request,
            new CancellationSignal(),
            ContextCompat.getMainExecutor(this),
            new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {

                @Override
                public void onResult(@NonNull GetCredentialResponse result) {
                    handleGoogleLogin(result);
                }

                @Override
                public void onError(@NonNull GetCredentialException e) {
                    Logger.getInstance().error("google", "Google login failed", e);
                    globalViewModel._callFunction.setValue(new Event<>(
                        String.format(Locale.KOREA, "googleLogin(false, '')")
                    ));
                }
            }
        );
    }

    private void handleGoogleLogin(GetCredentialResponse result) {

        Credential credential = result.getCredential();

        if (!(credential instanceof CustomCredential)) {
            Logger.getInstance().error("google", "Unsupported credential");
            return;
        }

        CustomCredential customCredential = (CustomCredential) credential;

        if (!GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            .equals(customCredential.getType())) {
            Logger.getInstance().error("google", "Unknown credential type: " + customCredential.getType());
            return;
        }

        GoogleIdTokenCredential googleCredential =
            GoogleIdTokenCredential.createFrom(
                customCredential.getData()
            );

        String idToken = googleCredential.getIdToken();
        String email = googleCredential.getEmail();
        String uniqueId = googleCredential.getUniqueId();
        String name = googleCredential.getDisplayName();
        String pictureUri = String.valueOf(googleCredential.getProfilePictureUri());

        String encIdToken = null;
        try {
            encIdToken = securityManager.encAES(idToken);
        } catch (Exception e) {
            encIdToken = "encAES Error";
        }

        globalViewModel._callFunction.setValue(new Event<>(
            String.format(Locale.KOREA, "googleLogin(true,'%s')", encIdToken)
        ));

    }
}
