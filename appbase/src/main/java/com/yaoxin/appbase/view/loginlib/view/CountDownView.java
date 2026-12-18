package com.yaoxin.appbase.view.loginlib.view;

import android.content.Context;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;

import com.yaoxin.appbase.view.loginlib.utils.LoginLoader;
import com.yaoxin.appbase.view.loginlib.utils.VerifyUserLogImpl;


public class CountDownView extends androidx.appcompat.widget.AppCompatButton implements View.OnClickListener {

    private MyCountTimer mMyCountTimer;
    private static int DEFAULT_COUNT_DOWN_TIME = 60;
    public boolean needVerify = true;
    private String defaultButtonLabel;

    public CountDownView(Context context) {
        this(context, null);
    }

    public CountDownView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CountDownView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOnClickListener(this);
    }

    private String mUser;

    public void setUserEdit(EditText edUser) {
        edUser.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {

            }

            @Override
            public void afterTextChanged(Editable s) {
                mUser = s.toString();
            }
        });
    }

    public static void setCountDownTime(int defaultCountDownTime) {
        DEFAULT_COUNT_DOWN_TIME = defaultCountDownTime;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (defaultButtonLabel == null) {
            CharSequence t = getText();
            defaultButtonLabel = t != null && t.length() > 0 ? t.toString() : "获取验证码";
        }
    }

    boolean flag = true;
    /** 正在请求/弹出验证，避免重复点击；失败或取消时必须清掉 */
    private boolean requesting = false;

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mMyCountTimer != null) {
            mMyCountTimer.cancel();
        }
    }

    @Override
    public void onClick(View v) {
        if (needVerify) {
            if (!checkUser()) return;
        }
        if (requesting) {
            return;
        }
        if (mMyCountTimer == null) {
            mMyCountTimer = new MyCountTimer(DEFAULT_COUNT_DOWN_TIME * 1000, 1000);
        }

        if (flag) {
            if (mCaptchaListener != null) {
                onPre();
            } else {
                mMyCountTimer.start();
                onPre();
            }
        }
    }

    /** 服务端确认已发短信后启动倒计时（与图形验证流程配合，避免未发短信就进入倒计时） */
    public void notifySmsSentSuccess() {
        requesting = false;
        if (mMyCountTimer != null) {
            mMyCountTimer.cancel();
        }
        mMyCountTimer = new MyCountTimer(DEFAULT_COUNT_DOWN_TIME * 1000, 1000);
        mMyCountTimer.start();
        flag = false;
        setEnabled(false);
    }

    /** 请求失败或用户取消图形验证时恢复按钮，可再次点击获取 */
    public void notifySmsRequestFailed() {
        requesting = false;
        if (mMyCountTimer != null) {
            mMyCountTimer.cancel();
        }
        flag = true;
        setEnabled(true);
        setText(defaultButtonLabel != null ? defaultButtonLabel : "获取验证码");
    }

    public boolean checkUser() {
        boolean isVerify = new VerifyUserLogImpl(getContext(), true).verifyPhoneOrEmail(mUser);
        return isVerify;

        /*if (TextUtils.isEmpty(mUser)) {
            ToastUtils.show(getContext(), "用户名不能为空");
            return true;
        }

        if (!Patterns.PHONE.matcher(mUser).matches()
                && !Patterns.EMAIL_ADDRESS.matcher(mUser).matches()) {
            ToastUtils.show(getContext(), "格式错误");
            return true;
        }
        return false;*/
    }

    class MyCountTimer extends CountDownTimer {

        public MyCountTimer(long millisInFuture, long countDownInterval) {
            super(millisInFuture, countDownInterval);
        }

        @Override
        public void onTick(long s) {
            flag = false;
            setText(s / 1000 + "秒");
        }

        @Override
        public void onFinish() {
            flag = true;
            setText("重新发送");
            CountDownView.this.onComplete(mUser);
        }
    }

    private LoginLoader.CaptchaListener mCaptchaListener;

    public void setCaptchaListener(LoginLoader.CaptchaListener captchaListener) {
        mCaptchaListener = captchaListener;
    }

    public void onPre() {
        requesting = true;
        setEnabled(false);
        if (mCaptchaListener != null) {
            mCaptchaListener.onPre();
        }
    }

    public void onComplete(String user) {
        requesting = false;
        if (mCaptchaListener != null) {
            mCaptchaListener.onComplete(user);
            setEnabled(true);
        }
    }

    public boolean isCounting() {
        return !flag;
    }

    public void startCountDown() {
        notifySmsSentSuccess();
    }

    public void resetCountDown() {
        notifySmsRequestFailed();
    }
}
