// Copyright (c) 2022 NetEase, Inc. All rights reserved.
// Use of this source code is governed by a MIT license that can be
// found in the LICENSE file.

package com.turunsi.yaoxin.main.mine.setting;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.netease.yunxin.kit.common.ui.dialog.ChoiceListener;
import com.netease.yunxin.kit.common.ui.dialog.CommonChoiceDialog;
import com.netease.yunxin.kit.corekit.im.IMKitClient;
import com.netease.yunxin.kit.corekit.route.XKitRouter;
import com.turunsi.yaoxin.IMApplication;
import com.turunsi.yaoxin.databinding.ActivityMineAboutUsNewBinding;
import com.turunsi.yaoxin.databinding.ActivityMineSetNewBinding;
import com.turunsi.yaoxin.login.LoginActivity;
import com.turunsi.yaoxin.main.mine.DownLoadBean;
import com.turunsi.yaoxin.register.ForgetPwdActivity;
import com.yaoxin.appbase.activity.BaseActivity;
import com.yaoxin.appbase.model.NetData;
import com.yaoxin.appbase.model.RegisterBean;
import com.yaoxin.appbase.net.CommonCallback;
import com.yaoxin.appbase.net.Constant;
import com.yaoxin.appbase.net.HttpUtil;
import com.yaoxin.appbase.utils.DataUtil;
import com.yaoxin.appbase.utils.ToastUtils;

import retrofit2.Call;
import retrofit2.Response;

public class AboutUsNewActivity extends BaseActivity implements View.OnClickListener {

  private ActivityMineAboutUsNewBinding viewBinding;
  private String iosDownloadUrl = "";
  private String androidDownloadUrl = "";

  @Override
  protected void onCreate(@Nullable Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
//    changeStatusBarColor(R.color.color_e9eff5);
    viewBinding = ActivityMineAboutUsNewBinding.inflate(getLayoutInflater());
    setContentView(viewBinding.getRoot());
    initView();
  }

  private void initView() {

    viewBinding.activityMineAboutUsNewNav.addCloseImageButton().setOnClickListener(this);
    viewBinding.activityMineAboutUsNewFuwuXieyi.viewTitleArrowLl.setOnClickListener(this);
    viewBinding.activityMineAboutUsNewYinsiZhengce.viewTitleArrowLl.setOnClickListener(this);


    viewBinding.activityMineAboutUsNewFuwuXieyi.viewTitleArrowTv.setText("服务协议");
    viewBinding.activityMineAboutUsNewYinsiZhengce.viewTitleArrowTv.setText("隐私政策");
    viewBinding.activityMineAboutUsNewAppNumber.viewTitleArrowTv.setText("版本号");
    viewBinding.activityMineAboutUsNewAppNumber.viewTitleArrowRightTv.setVisibility(View.VISIBLE);
    viewBinding.activityMineAboutUsNewAppNumber.viewTitleArrowRightTv.setText(getAppVersionName());

    viewBinding.activityMineAboutUsNewAppNumber.viewTitleArrowArrowIv.setVisibility(View.GONE);

    // 橙信：iOS / 安卓下载地址，从 /customer/about 加载，点击行复制
    viewBinding.activityMineAboutUsNewIosDownload.viewTitleArrowTv.setText("iOS下载地址");
    viewBinding.activityMineAboutUsNewAndroidDownload.viewTitleArrowTv.setText("安卓下载地址");
    viewBinding.activityMineAboutUsNewIosDownload.viewTitleArrowRightTv.setVisibility(View.VISIBLE);
    viewBinding.activityMineAboutUsNewAndroidDownload.viewTitleArrowRightTv.setVisibility(View.VISIBLE);
    viewBinding.activityMineAboutUsNewIosDownload.viewTitleArrowArrowIv.setVisibility(View.GONE);
    viewBinding.activityMineAboutUsNewAndroidDownload.viewTitleArrowArrowIv.setVisibility(View.GONE);
    viewBinding.activityMineAboutUsNewIosDownload.viewTitleArrowRightTv.setText("暂未配置");
    viewBinding.activityMineAboutUsNewAndroidDownload.viewTitleArrowRightTv.setText("暂未配置");
    viewBinding.activityMineAboutUsNewIosDownload.viewTitleArrowLl.setOnClickListener(this);
    viewBinding.activityMineAboutUsNewAndroidDownload.viewTitleArrowLl.setOnClickListener(this);

    requestAbout();
  }

  private void requestAbout() {
    HttpUtil.apiW().customer_about(new RegisterBean())
            .enqueue(new CommonCallback<NetData>() {
              @Override
              public void Successful(Call<NetData> call, Response<NetData> response, NetData body) {
                if (body == null || body.data == null) {
                  return;
                }
                DownLoadBean downLoadBean =
                        new Gson().fromJson(body.data.toString(), DownLoadBean.class);
                if (downLoadBean == null || downLoadBean.linkUrl == null) {
                  return;
                }
                for (DownLoadBean tempBean : downLoadBean.linkUrl) {
                  if (tempBean.appType == null) {
                    continue;
                  }
                  String url = tempBean.downloadUrl;
                  if (tempBean.appType.equals("IOS")) {
                    iosDownloadUrl = url == null ? "" : url;
                    viewBinding.activityMineAboutUsNewIosDownload.viewTitleArrowRightTv.setText(
                            iosDownloadUrl.isEmpty() ? "暂未配置" : iosDownloadUrl);
                  } else if (tempBean.appType.equals("ANDROID")) {
                    androidDownloadUrl = url == null ? "" : url;
                    viewBinding.activityMineAboutUsNewAndroidDownload.viewTitleArrowRightTv.setText(
                            androidDownloadUrl.isEmpty() ? "暂未配置" : androidDownloadUrl);
                  }
                }
              }

              @Override
              public void Failure(Call<NetData> call, Throwable t) {
              }
            });
  }

  private void copyUrl(String url, String emptyTip) {
    if (url == null || url.isEmpty()) {
      ToastUtils.toastMsg(emptyTip);
      return;
    }
    ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
    if (clipboard != null) {
      clipboard.setPrimaryClip(ClipData.newPlainText("download_url", url));
    }
    ToastUtils.toastMsg("复制成功");
  }
  private String getAppVersionName() {
    String versionName = "";
    try {
      PackageInfo packageInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
      versionName = packageInfo.versionName;
    } catch (PackageManager.NameNotFoundException e) {
      e.printStackTrace();
    }
    return versionName;
  }
  @Override
  public void onClick(View v) {
    if (v == viewBinding.activityMineAboutUsNewFuwuXieyi.viewTitleArrowLl) {

      XKitRouter.withKey(Constant.BaseWebViewActivityKey)
              .withParam("type","2")
              .withParam("title","服务协议")
              .withContext(this)
              .navigate();
    } else if (v == viewBinding.activityMineAboutUsNewYinsiZhengce.viewTitleArrowLl) {
      XKitRouter.withKey(Constant.BaseWebViewActivityKey)
              .withParam("type","1")
              .withParam("title","隐私政策")
              .withContext(this)
              .navigate();
    } else if (v == viewBinding.activityMineAboutUsNewIosDownload.viewTitleArrowLl) {
      copyUrl(iosDownloadUrl, "iOS下载地址未配置");
    } else if (v == viewBinding.activityMineAboutUsNewAndroidDownload.viewTitleArrowLl) {
      copyUrl(androidDownloadUrl, "安卓下载地址未配置");
    } else if (v == viewBinding.activityMineAboutUsNewNav.addCloseImageButton()) {
      finish();

    }
  }

}
