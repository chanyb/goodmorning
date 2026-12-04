package kr.co.kworks.goodmorning.viewmodel;

import android.webkit.JsResult;

import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;
import kr.co.kworks.goodmorning.model.business_logic.Alert;
import kr.co.kworks.goodmorning.model.business_logic.Confirm;
import kr.co.kworks.goodmorning.model.business_logic.ProgressDialog;

@HiltViewModel
public class GlobalViewModel extends ViewModel {

    private final Executor io = Executors.newSingleThreadExecutor();

    public enum Visibility { VISIBLE, GONE }
    public enum ActionTrigger { REQUESTED }
    public enum LoginAction { LOGIN, LOGOUT }

    public MutableLiveData<Event<Visibility>> _webViewFragment, _confirm, _alert, _progress;
    public MutableLiveData<Event<ActionTrigger>> _popBackStack, _launchGetContact, _permission,
            _closeChildView, _naverLogin, _kakaoLogin, _googleLogin;
    public MutableLiveData<Event<LoginAction>> _login;
    public MutableLiveData<Event<String>> _callFunction;
    public JsResult jsResult;
    public ProgressDialog progressDialog;
    public MutableLiveData<Alert> alertContent;
    public MutableLiveData<Confirm> confirmContent;
    public MutableLiveData<String> _progressText1, _progressText2;
    public String _callbackForContact;
    public String _callbackForPhoto;
    public boolean _alertConfirmAppFinish;

    // liveUpdate
    public MutableLiveData<Integer> _downloadPercent;
    public MutableLiveData<Boolean> updateNeeded, updateNotNeed;
    public MutableLiveData<String> updateString;


    @Inject
    public GlobalViewModel(
    ) {
        init();
    }

    @NonNull
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        return sb.toString();
    }

    public void init() {
        _popBackStack = new MutableLiveData<>();
        _webViewFragment = new MutableLiveData<>();
        _confirm = new MutableLiveData<>();
        _alert = new MutableLiveData<>();
        _progress = new MutableLiveData<>();
        jsResult = null;
        progressDialog = new ProgressDialog();
        alertContent = new MutableLiveData<>(new Alert());
        confirmContent = new MutableLiveData<>(new Confirm());
        _progressText1 = new MutableLiveData<>();
        _progressText2 = new MutableLiveData<>();
        _callFunction = new MutableLiveData<>();
        _launchGetContact = new MutableLiveData<>();
        _permission = new MutableLiveData<>();
        _login = new MutableLiveData<>();
        _closeChildView = new MutableLiveData<>();
        _naverLogin = new MutableLiveData<>();
        _kakaoLogin = new MutableLiveData<>();
        _googleLogin = new MutableLiveData<>();
        _downloadPercent = new MutableLiveData<>();
        updateNeeded = new MutableLiveData<>();
        updateNotNeed = new MutableLiveData<>();
        updateString = new MutableLiveData<>();
        _alertConfirmAppFinish = false;
    }

    public void naverLogin() {
        _naverLogin.postValue(new Event<>(ActionTrigger.REQUESTED));
    }

    public void kakaoLogin() {
        _kakaoLogin.postValue(new Event<>(ActionTrigger.REQUESTED));
    }

    public void googleLogin() {
        _googleLogin.postValue(new Event<>(ActionTrigger.REQUESTED));
    }
}
