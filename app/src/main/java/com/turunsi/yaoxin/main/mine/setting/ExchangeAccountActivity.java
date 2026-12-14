// Copyright (c) 2022 NetEase, Inc. All rights reserved.
// Use of this source code is governed by a MIT license that can be
// found in the LICENSE file.

package com.turunsi.yaoxin.main.mine.setting;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.chad.library.adapter4.BaseQuickAdapter;
import com.google.gson.Gson;
import com.netease.nimlib.sdk.misc.DirCacheFileType;
import com.netease.yunxin.kit.common.ui.dialog.ChoiceListener;
import com.netease.yunxin.kit.common.ui.dialog.CommonChoiceDialog;
import com.netease.yunxin.kit.common.utils.SizeUtils;
import com.netease.yunxin.kit.corekit.im.IMKitClient;
import com.netease.yunxin.kit.corekit.im.provider.FetchCallback;
import com.netease.yunxin.kit.corekit.im.repo.MiscRepo;
import com.turunsi.yaoxin.IMApplication;
import com.turunsi.yaoxin.R;
import com.turunsi.yaoxin.databinding.ActivityExchangeAccountBinding;
import com.turunsi.yaoxin.databinding.ActivityMineSetNewBinding;
import com.turunsi.yaoxin.login.LoginActivity;
import com.turunsi.yaoxin.login.WelcomeLoginActivity;
import com.turunsi.yaoxin.main.mine.purse.bankcard.bean.BankCardListBean;
import com.turunsi.yaoxin.main.mine.setting.adapter.ExchangeAccountAdapter;
import com.turunsi.yaoxin.register.ForgetPwdActivity;
import com.turunsi.yaoxin.utils.DataUtils;
import com.turunsi.yaoxin.utils.IMUtil;
import com.yaoxin.appbase.activity.BaseActivity;
import com.yaoxin.appbase.model.NetData;
import com.yaoxin.appbase.model.UserBean;
import com.yaoxin.appbase.net.CommonCallback;
import com.yaoxin.appbase.net.HttpUtil;
import com.yaoxin.appbase.utils.DataUtil;
import com.yaoxin.appbase.utils.DialogAlertUtil;
import com.yaoxin.appbase.utils.ToastUtils;
import com.yaoxin.appbase.view.CommonGridSpacingItemDecoration;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Response;

public class ExchangeAccountActivity extends BaseActivity implements View.OnClickListener {

    private ActivityExchangeAccountBinding viewBinding;
    ExchangeAccountAdapter adapter = new ExchangeAccountAdapter();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingLoginRunnable;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        viewBinding = ActivityExchangeAccountBinding.inflate(getLayoutInflater());
        setContentView(viewBinding.getRoot());
        initView();
        viewBinding.activityExchangeAccountNav.addCloseImageButton().setOnClickListener(this);

        viewBinding.activityExchangeAccountRv.setLayoutManager(new LinearLayoutManager(this));
        viewBinding.activityExchangeAccountRv.setAdapter(adapter);

        viewBinding.activityExchangeAccountTuichuTv.setVisibility(View.VISIBLE);
        viewBinding.activityExchangeAccountTuichuTv.setOnClickListener(this);
        viewBinding.activityExchangeAccountZhuxiaoTv.setOnClickListener(this);

        _requastData();
        adapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener<UserBean>() {
            @Override
            public void onClick(@NonNull BaseQuickAdapter<UserBean, ?> baseQuickAdapter, @NonNull View view, int i) {
                if (baseQuickAdapter.getItemViewType(i) == ExchangeAccountAdapter.TYPE_ITEM) {
                    UserBean item = baseQuickAdapter.getItem(i);
                    if (item != null
                            && item.userId != null
                            && !item.userId.equals(DataUtil.getUserid())) {
                        DialogAlertUtil.showAlert("确认切换账号吗？", new DialogAlertUtil.DialogAlertUtilCallBack() {
                            @Override
                            public void clickType(int type) {
                                if (type == 1) {
                                    exchangeLogin(item);
                                }
                            }
                        }, getSupportFragmentManager());
                    }
                } else {
                    // 底部「添加账号」：只退出当前会话，保留账号列表，再去登录页加号
                    goLoginToAddAccount();
                }
            }
        });
        adapter.addOnItemChildClickListener(R.id.item_set_exchange_account_list_cell_delete_tv,
                new BaseQuickAdapter.OnItemChildClickListener<UserBean>() {
                    @Override
                    public void onItemClick(@NonNull BaseQuickAdapter<UserBean, ?> baseQuickAdapter,
                                           @NonNull View view, int i) {
                        UserBean item = baseQuickAdapter.getItem(i);
                        if (item == null
                                || TextUtils.isEmpty(item.userId)
                                || TextUtils.equals(item.userId, DataUtil.getUserid())) {
                            return;
                        }
                        DialogAlertUtil.showAlert("确定删除该账号吗？", type -> {
                            if (type == 1) {
                                DataUtil.deleteLoginUserInfoList(item);
                                _requastData();
                            }
                        }, getSupportFragmentManager());
                    }
                });
    }

    @Override
    protected void onDestroy() {
        if (pendingLoginRunnable != null) {
            mainHandler.removeCallbacks(pendingLoginRunnable);
        }
        super.onDestroy();
    }

    void _requastData() {

        List<UserBean> loginUserInfoList = DataUtil.getLoginUserInfoList();
        adapter.setItems(loginUserInfoList == null ? new ArrayList<>() : loginUserInfoList);
        adapter.notifyDataSetChanged();
    }

    private void initView() {

        viewBinding.activityExchangeAccountNav.addCloseImageButton().setOnClickListener(this);
    }

    @Override
    public void onClick(View v) {
        if (v == viewBinding.activityExchangeAccountNav.addCloseImageButton()) {
            finish();
        } else if (v == viewBinding.activityExchangeAccountTuichuTv) {
            DialogAlertUtil.showAlert(
                    "确定退出登录吗？",
                    type -> {
                        if (type == 1) {
                            showLogin();
                        }
                    },
                    getSupportFragmentManager());
        } else if (v == viewBinding.activityExchangeAccountZhuxiaoTv) {
            // 有零钱时拦截注销
            HttpUtil.apiW()
                    .home_balance()
                    .enqueue(
                            new CommonCallback<NetData>() {
                                @Override
                                public void Successful(
                                        Call<NetData> call, Response<NetData> response, NetData body) {
                                    try {
                                        UserBean bean =
                                                new Gson().fromJson(body.data.toString(), UserBean.class);
                                        double balance = 0;
                                        if (bean != null && bean.balance != null && !bean.balance.isEmpty()) {
                                            balance = Double.parseDouble(bean.balance);
                                        }
                                        if (balance > 0) {
                                            ToastUtils.toastMsg("账户仍有零钱，请先提现后再注销");
                                            return;
                                        }
                                    } catch (Exception ignore) {
                                    }
                                    ZhuXiaoConfrimActivity.start(
                                            ZhuXiaoConfrimActivity.class,
                                            ExchangeAccountActivity.this,
                                            null);
                                }

                                @Override
                                public void Failure(Call<NetData> call, Throwable t) {
                                    ZhuXiaoConfrimActivity.start(
                                            ZhuXiaoConfrimActivity.class,
                                            ExchangeAccountActivity.this,
                                            null);
                                }
                            });
        }
    }

    void showLogin() {
        IMKitClient.logoutIM(
                new com.netease.yunxin.kit.corekit.im.login.LoginCallback<Void>() {
                    @Override
                    public void onError(int errorCode, @NonNull String errorMsg) {
                        Toast.makeText(
                                        ExchangeAccountActivity.this,
                                        "error code is " + errorCode + ", message is " + errorMsg,
                                        Toast.LENGTH_SHORT)
                                .show();
                    }

                    @Override
                    public void onSuccess(@Nullable Void data) {
                        if (getApplicationContext() instanceof IMApplication) {
                            ((IMApplication) getApplicationContext())
                                    .clearActivity(ExchangeAccountActivity.this);
                        }
                        // 退出登录：从账号列表移除当前号，并清会话
                        DataUtil.deleteLoginUserInfoList(DataUtil.getUserInfo());
                        DataUtil.deleteData();
                        startActivity(new Intent(ExchangeAccountActivity.this, WelcomeLoginActivity.class));
                        finish();
                    }
                });
    }

    /** 添加账号：退出当前 IM 会话，但保留本地多账号列表 */
    void goLoginToAddAccount() {
        IMKitClient.logoutIM(
                new com.netease.yunxin.kit.corekit.im.login.LoginCallback<Void>() {
                    @Override
                    public void onError(int errorCode, @NonNull String errorMsg) {
                        Toast.makeText(
                                        ExchangeAccountActivity.this,
                                        "error code is " + errorCode + ", message is " + errorMsg,
                                        Toast.LENGTH_SHORT)
                                .show();
                    }

                    @Override
                    public void onSuccess(@Nullable Void data) {
                        if (getApplicationContext() instanceof IMApplication) {
                            ((IMApplication) getApplicationContext())
                                    .clearActivity(ExchangeAccountActivity.this);
                        }
                        DataUtil.deleteData();
                        startActivity(new Intent(ExchangeAccountActivity.this, LoginActivity.class));
                        finish();
                    }
                });
    }

    void exchangeLogin(UserBean userBean) {
        if (userBean == null
                || userBean.userId == null
                || userBean.userId.isEmpty()
                || userBean.imToken == null
                || userBean.imToken.isEmpty()) {
            ToastUtils.toastMsg("账号凭证失效，请重新登录该账号");
            return;
        }
        Activity that = this;
        IMKitClient.logoutIM(
                new com.netease.yunxin.kit.corekit.im.login.LoginCallback<Void>() {
                    @Override
                    public void onError(int errorCode, @NonNull String errorMsg) {
                        Toast.makeText(
                                        ExchangeAccountActivity.this,
                                        "error code is " + errorCode + ", message is " + errorMsg,
                                        Toast.LENGTH_SHORT)
                                .show();
                    }

                    @Override
                    public void onSuccess(@Nullable Void data) {
                        if (getApplicationContext() instanceof IMApplication) {
                            ((IMApplication) getApplicationContext())
                                    .clearActivity(ExchangeAccountActivity.this);
                        }
                        // 立刻恢复新账号凭证，避免切换期间出现「无 token / 无用户信息」的空窗，
                        // 否则后台网络请求会在 TokenInterceptor 里空指针导致整进程闪退
                        DataUtil.putUserInfo(userBean);
                        if (userBean.token != null) {
                            DataUtil.putToken(userBean.token);
                        }
                        DataUtil.addLoginUserInfoList(userBean);
                        // 不再调用 deleteData()：切换账号不清除本地历史记录
                        // 延迟再登录，避免 SDK 未清理完旧连接导致切换失败被踢回登录页
                        pendingLoginRunnable = () -> {
                            if (that.isFinishing() || that.isDestroyed()) {
                                return;
                            }
                            IMUtil.loginIM(that, userBean.userId, userBean.imToken);
                        };
                        mainHandler.postDelayed(pendingLoginRunnable, 450);
                    }
                });
    }

}
