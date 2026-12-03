package kr.co.kworks.goodmorning.activity;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;


import kr.co.kworks.goodmorning.utils.GoogleLoginCallback;

public class LoginCallbackActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent callback = getIntent();
        if (callback == null || !Intent.ACTION_VIEW.equals(callback.getAction())
                || !GoogleLoginCallback.accept(callback.getData())) {
            finish();
            return;
        }

        Intent intent = new Intent(this, SinglePageActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);

        finish();
    }
}
