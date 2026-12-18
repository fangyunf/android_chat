// Copyright (c) 2022 NetEase, Inc. All rights reserved.
// Use of this source code is governed by a MIT license that can be
// found in the LICENSE file.

package com.netease.yunxin.kit.conversationkit.ui.page;

import static com.netease.yunxin.kit.conversationkit.ui.common.ConversationConstant.LIB_TAG;

import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;

import com.netease.nimlib.sdk.NIMClient;
import com.netease.nimlib.sdk.friend.model.MuteListChangedNotify;
import com.netease.nimlib.sdk.msg.MsgService;
import com.netease.nimlib.sdk.msg.constant.SessionTypeEnum;
import com.netease.nimlib.sdk.msg.model.RecentContact;
import com.netease.nimlib.sdk.msg.model.StickTopSessionInfo;
import com.netease.nimlib.sdk.team.model.Team;
import com.netease.yunxin.kit.alog.ALog;
import com.netease.yunxin.kit.chatkit.model.ConversationInfo;
import com.netease.yunxin.kit.common.ui.action.ActionItem;
import com.netease.yunxin.kit.common.ui.dialog.ListAlertDialog;
import com.netease.yunxin.kit.common.ui.fragments.BaseFragment;
import com.netease.yunxin.kit.common.ui.viewholder.BaseBean;
import com.netease.yunxin.kit.common.ui.viewholder.ViewHolderClickListener;
import com.netease.yunxin.kit.common.ui.viewmodel.FetchResult;
import com.netease.yunxin.kit.common.ui.viewmodel.LoadStatus;
import com.netease.yunxin.kit.common.ui.widgets.TitleBarView;
import com.netease.yunxin.kit.common.utils.NetworkUtils;
import com.netease.yunxin.kit.conversationkit.ui.ConversationKitClient;
import com.netease.yunxin.kit.conversationkit.ui.IConversationFactory;
import com.netease.yunxin.kit.conversationkit.ui.R;
import com.netease.yunxin.kit.conversationkit.ui.common.ConversationConstant;
import com.netease.yunxin.kit.conversationkit.ui.common.ConversationHelper;
import com.netease.yunxin.kit.conversationkit.ui.model.ConversationBean;
import com.netease.yunxin.kit.conversationkit.ui.page.interfaces.IConversationCallback;
import com.netease.yunxin.kit.conversationkit.ui.page.interfaces.ILoadListener;
import com.netease.yunxin.kit.conversationkit.ui.page.viewmodel.ConversationViewModel;
import com.netease.yunxin.kit.conversationkit.ui.view.ConversationView;
import com.netease.yunxin.kit.corekit.im.model.FriendInfo;
import com.netease.yunxin.kit.corekit.im.model.UserInfo;
import com.netease.yunxin.kit.corekit.route.XKitRouter;
import com.yaoxin.appbase.net.Constant;
import com.yaoxin.appbase.utils.DataUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * conversation list fragment show your recent conversation
 */
public abstract class ConversationBaseFragment extends BaseFragment implements ILoadListener {

    private final String TAG = "ConversationFragment";
    protected ConversationViewModel viewModel;
    private IConversationCallback conversationCallback;

    public int _type;
    /** 消息页筛选：0 全部 / 1 单聊 / 2 群聊（仅 _type==0 或 3 生效） */
    protected int listFilterMode = 0;
    protected List<ConversationBean> sourceConversationList = new ArrayList<>();
    private Observer<FetchResult<List<ConversationBean>>> changeObserver;
    private Observer<FetchResult<ConversationBean>> stickObserver;
    private Observer<FetchResult<List<UserInfo>>> userInfoObserver;
    private Observer<FetchResult<List<FriendInfo>>> friendInfoObserver;
    private Observer<FetchResult<List<Team>>> teamInfoObserver;
    private Observer<FetchResult<MuteListChangedNotify>> muteObserver;
    private Observer<FetchResult<String>> addRemoveStickObserver;
    private Observer<FetchResult<List<String>>> aitObserver;
    private Observer<FetchResult<List<Integer>>> unreadCountObserver;

    protected IConversationFactory conversationFactory;

    protected ConversationView conversationView;

    protected TitleBarView titleBarView;

    protected View networkErrorView;

    protected View emptyView;

    private long msgUnreadCountTime = 0;

    public final long MSG_UNREAD_COUNT_INTERVAL = 1000;

    private Handler conversationHandler = new Handler();
    protected List<ConversationBean> conversationList = new ArrayList<>();

    public abstract View initViewAndGetRootView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState);

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return initViewAndGetRootView(inflater, container, savedInstanceState);
    }

    protected void finishLoadData() {

    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(ConversationViewModel.class);
        viewModel.setComparator(conversationComparator);
        if (conversationFactory != null) {
            viewModel.setConversationFactory(conversationFactory);
        }
        requestMsg();
        initObserver();
        bindView();
        if (networkErrorView != null) {
            NetworkUtils.registerNetworkStatusChangedListener(networkStateListener);
        }
        registerObserver();
        viewModel.fetchConversation();
    }

    /** 切换消息页筛选（全部/单聊/群聊），立即刷新列表。 */
    public void setListFilterMode(int mode) {
        if (listFilterMode == mode) {
            return;
        }
        listFilterMode = mode;
        if (conversationView != null) {
            conversationView.setListFilterMode(mode);
        }
        ArrayList<ConversationBean> tempList = filterConversations(sourceConversationList);
        conversationList = tempList;
        onConversationFilterApplied(tempList);
        if (conversationView != null) {
            conversationView.setData(tempList);
        }
        if (emptyView != null) {
            emptyView.setVisibility(tempList.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    /** 把实时变更合并进全量源列表，保证切换筛选时数据完整。 */
    protected void mergeIntoSource(List<ConversationBean> changed) {
        if (changed == null || changed.isEmpty()) {
            return;
        }
        if (sourceConversationList == null) {
            sourceConversationList = new ArrayList<>();
        }
        for (ConversationBean bean : changed) {
            if (bean == null) {
                continue;
            }
            int index = -1;
            for (int i = 0; i < sourceConversationList.size(); i++) {
                ConversationBean exist = sourceConversationList.get(i);
                if (exist != null && bean.equals(exist)) {
                    index = i;
                    break;
                }
            }
            if (index >= 0) {
                sourceConversationList.set(index, bean);
            } else {
                sourceConversationList.add(bean);
            }
        }
    }

    protected void removeFromSource(List<ConversationBean> removed) {
        if (sourceConversationList == null || removed == null) {
            return;
        }
        sourceConversationList.removeAll(removed);
    }

    protected void onConversationFilterApplied(List<ConversationBean> filtered) {
        // 子类可刷新筛选角标
    }

    protected int countUnreadByViewType(int viewType) {
        int sum = 0;
        if (sourceConversationList == null) {
            return 0;
        }
        String userid = DataUtil.getUserid();
        for (ConversationBean bean : sourceConversationList) {
            if (bean == null || bean.infoData == null) {
                continue;
            }
            if (viewType == 1) {
                if (bean.viewType != 1) {
                    continue;
                }
                String targetUserId = bean.param instanceof String ? (String) bean.param : null;
                if (userid != null && userid.equals(targetUserId)) {
                    continue;
                }
            } else if (viewType == 2) {
                if (bean.viewType != 2) {
                    continue;
                }
            }
            sum += Math.max(0, bean.infoData.getUnreadCount());
        }
        return sum;
    }

    protected ArrayList<ConversationBean> filterConversations(List<ConversationBean> source) {
        ArrayList<ConversationBean> tempList = new ArrayList<>();
        if (source == null) {
            return tempList;
        }
        String userid = DataUtil.getUserid();
        for (ConversationBean tempBean : source) {
            if (tempBean == null) {
                continue;
            }
            if (_type == 1) {
                // 底部「群聊」Tab：仅群
                if (tempBean.viewType == 2) {
                    tempList.add(tempBean);
                }
            } else if (_type == 0 || _type == 3) {
                // 消息页：按筛选 mode
                if (tempBean.viewType == 1) {
                    if (listFilterMode == 2) {
                        continue;
                    }
                    String targetUserId = tempBean.param instanceof String ? (String) tempBean.param : null;
                    if (userid != null && userid.equals(targetUserId)) {
                        continue;
                    }
                    tempList.add(tempBean);
                } else if (tempBean.viewType == 2) {
                    if (listFilterMode == 1) {
                        continue;
                    }
                    tempList.add(tempBean);
                }
            }
        }
        return tempList;
    }

    protected void requestMsg() {
        viewModel
                .getQueryLiveData()
                .observe(
                        this.getViewLifecycleOwner(),
                        result -> {
                            if (conversationView != null) {
//                conversationView._type = _type;
                                // Error 时仅结束刷新，不更新列表
                                if (result.getLoadStatus() == LoadStatus.Error) {
                                    finishLoadData();
                                    return;
                                }
                                List<ConversationBean> raw = result.getData();
                                sourceConversationList = raw != null ? new ArrayList<>(raw) : new ArrayList<>();
                                ArrayList<ConversationBean> tempList = filterConversations(sourceConversationList);
                                conversationList = tempList;
                                onConversationFilterApplied(tempList);
                                finishLoadData();
                                if (result.getLoadStatus() == LoadStatus.Success) {
                                    conversationView.setData(tempList);
                                } else if (result.getLoadStatus() == LoadStatus.Finish) {
                                    conversationView.addData(tempList);
                                }

                                if (emptyView != null) {
                                    if (conversationView.getDataSize() > 0) {
                                        emptyView.setVisibility(View.GONE);
                                    } else {
                                        emptyView.setVisibility(View.VISIBLE);
                                    }
                                }
                            }
                            doCallback();
                        });
    }

    public void bindView() {
        //设置会话排序Comparator，默认按照置顶和时间优先级进行排序
        if (conversationView != null) {
            conversationView.setComparator(conversationComparator);
            conversationView.setLoadMoreListener(this);
            conversationView.setItemClickListener(
                    new ViewHolderClickListener() {
                        @Override
                        public boolean onClick(View v, BaseBean data, int position) {

                            if (data.param != null) {
                                String targetId = (String) data.param;
                                if (targetId.equals(DataUtil.getXiaoZhuShouId())) {
                                    XKitRouter.withKey(Constant.XiaoZhuShouActivityKey)
                                            .withContext(ConversationBaseFragment.this.requireContext())
                                            .navigate();
                                    return true;
                                }
                            }
                            boolean result = false;
                            if (ConversationKitClient.getConversationUIConfig() != null
                                    && ConversationKitClient.getConversationUIConfig().itemClickListener != null
                                    && data instanceof ConversationBean) {
                                result =
                                        ConversationKitClient.getConversationUIConfig()
                                                .itemClickListener
                                                .onClick(
                                                        ConversationBaseFragment.this.getContext(),
                                                        (ConversationBean) data,
                                                        position);
                            }
                            if (!result) {
                                XKitRouter.withKey(data.router)
                                        .withParam(data.paramKey, data.param)
                                        .withContext(ConversationBaseFragment.this.requireContext())
                                        .navigate();
                            }
                            return true;
                        }

                        @Override
                        public boolean onAvatarClick(View v, BaseBean data, int position) {
                            if (data.param != null) {
                                String targetId = (String) data.param;
                                if (targetId.equals(DataUtil.getXiaoZhuShouId())) {
                                    XKitRouter.withKey(Constant.XiaoZhuShouActivityKey)
                                            .withContext(ConversationBaseFragment.this.requireContext())
                                            .navigate();
                                    return true;
                                }
                            }
                            boolean result = false;
                            if (ConversationKitClient.getConversationUIConfig() != null
                                    && ConversationKitClient.getConversationUIConfig().itemClickListener != null
                                    && data instanceof ConversationBean) {
                                result =
                                        ConversationKitClient.getConversationUIConfig()
                                                .itemClickListener
                                                .onAvatarClick(
                                                        ConversationBaseFragment.this.getContext(),
                                                        (ConversationBean) data,
                                                        position);
                            }
                            if (!result) {
                                XKitRouter.withKey(data.router)
                                        .withParam(data.paramKey, data.param)
                                        .withContext(ConversationBaseFragment.this.requireContext())
                                        .navigate();
                            }
                            return true;
                        }

                        @Override
                        public boolean onLongClick(View v, BaseBean data, int position) {
                            boolean result = false;
                            if (ConversationKitClient.getConversationUIConfig() != null
                                    && ConversationKitClient.getConversationUIConfig().itemClickListener != null
                                    && data instanceof ConversationBean) {
                                result =
                                        ConversationKitClient.getConversationUIConfig()
                                                .itemClickListener
                                                .onLongClick(
                                                        ConversationBaseFragment.this.getContext(),
                                                        (ConversationBean) data,
                                                        position);
                            }
                            if (!result) {
                                showStickDialog(data);
                            }
                            return true;
                        }

                        @Override
                        public boolean onAvatarLongClick(View v, BaseBean data, int position) {
                            boolean result = false;
                            if (ConversationKitClient.getConversationUIConfig() != null
                                    && ConversationKitClient.getConversationUIConfig().itemClickListener != null
                                    && data instanceof ConversationBean) {
                                result =
                                        ConversationKitClient.getConversationUIConfig()
                                                .itemClickListener
                                                .onAvatarLongClick(
                                                        ConversationBaseFragment.this.getContext(),
                                                        (ConversationBean) data,
                                                        position);
                            }
                            if (!result) {
                                showStickDialog(data);
                            }
                            return true;
                        }
                    });
        }
    }

    public void setViewHolderFactory(IConversationFactory factory) {
        conversationFactory = factory;
        if (viewModel != null) {
            viewModel.setConversationFactory(factory);
        }
        if (conversationView != null) {
            conversationView.setViewHolderFactory(factory);
        }
    }

    public void setComparator(Comparator<ConversationInfo> comparator) {
        if (comparator != null) {
            conversationComparator = comparator;
            if (viewModel != null) {
                viewModel.setComparator(
                        ConversationKitClient.getConversationUIConfig().conversationComparator);
            }

            if (conversationView != null) {
                conversationView.setComparator(
                        ConversationKitClient.getConversationUIConfig().conversationComparator);
            }
        }
    }

    private void initObserver() {
        changeObserver =
                result -> {
                    if (conversationView != null) {
                        if (result.getLoadStatus() == LoadStatus.Success) {
                            ALog.d(LIB_TAG, TAG, "ChangeLiveData, Success");
                            mergeIntoSource(result.getData());
                            conversationView.update(result.getData());
                            conversationList =
                                    conversationView.getAdapter() != null
                                            ? conversationView.getAdapter().optData()
                                            : conversationList;
                            onConversationFilterApplied(conversationList);
                        } else if (result.getLoadStatus() == LoadStatus.Finish
                                && result.getType() == FetchResult.FetchType.Remove) {
                            ALog.d(LIB_TAG, TAG, "DeleteLiveData, Success");
                            if (result.getData() == null || result.getData().size() < 1) {
                                if (sourceConversationList != null) {
                                    sourceConversationList.clear();
                                }
                                conversationView.removeAll();
                            } else {
                                removeFromSource(result.getData());
                                conversationView.remove(result.getData());
                            }
                            conversationList =
                                    conversationView.getAdapter() != null
                                            ? conversationView.getAdapter().optData()
                                            : conversationList;
                            onConversationFilterApplied(conversationList);
                        }
                        if (emptyView != null) {
                            if (conversationView.getDataSize() > 0) {
                                emptyView.setVisibility(View.GONE);
                            } else {
                                emptyView.setVisibility(View.VISIBLE);
                            }
                        }
                    }
                    doCallback();
                };

        stickObserver =
                result -> {
                    // 置顶变更后刷新置顶时间缓存，保证按置顶时间排序
                    stickTopTimeMapAt = 0L;
                    if (result.getLoadStatus() == LoadStatus.Success && conversationView != null) {
                        ALog.d(LIB_TAG, TAG, "StickLiveData, Success");
                        if (result.getData() != null) {
                            ArrayList<ConversationBean> one = new ArrayList<>();
                            one.add(result.getData());
                            mergeIntoSource(one);
                        }
                        conversationView.update(result.getData());
                    }
                    doCallback();
                };

        userInfoObserver =
                result -> {
                    if (result.getLoadStatus() == LoadStatus.Success && conversationView != null) {
                        ALog.d(LIB_TAG, TAG, "UserInfoLiveData, Success");
                        conversationView.updateUserInfo(result.getData());
                    }
                };

        friendInfoObserver =
                result -> {
                    if (result.getLoadStatus() == LoadStatus.Success && conversationView != null) {
                        ALog.d(LIB_TAG, TAG, "FriendInfoLiveData, Success");
                        conversationView.updateFriendInfo(result.getData());
                    }
                };

        teamInfoObserver =
                result -> {
                    if (result.getLoadStatus() == LoadStatus.Success && conversationView != null) {
                        ALog.d(LIB_TAG, TAG, "TeamInfoLiveData, Success");
                        conversationView.updateTeamInfo(result.getData());
                    }
                };

        muteObserver =
                result -> {
                    if (result.getLoadStatus() == LoadStatus.Success && conversationView != null) {
                        ALog.d(LIB_TAG, TAG, "MuteInfoLiveData, Success");
                        conversationView.updateMuteInfo(result.getData());
                    }
                };

        aitObserver =
                result -> {
                    if (result.getLoadStatus() == LoadStatus.Finish) {
                        if (result.getType() == FetchResult.FetchType.Add && conversationView != null) {
                            ALog.d(LIB_TAG, TAG, "AddStickLiveData, Success");
                            ConversationHelper.updateAitInfo(result.getData(), true);
                            conversationView.updateAit(result.getData());
                        } else if (result.getType() == FetchResult.FetchType.Remove
                                && conversationView != null) {
                            ALog.d(LIB_TAG, TAG, "RemoveStickLiveData, Success");
                            ConversationHelper.updateAitInfo(result.getData(), false);
                            conversationView.updateAit(result.getData());
                        }
                    }
                };

        addRemoveStickObserver =
                result -> {
                    stickTopTimeMapAt = 0L;
                    if (result.getLoadStatus() == LoadStatus.Finish) {
                        if (result.getType() == FetchResult.FetchType.Add && conversationView != null) {
                            ALog.d(LIB_TAG, TAG, "AddStickLiveData, Success");
                            conversationView.addStickTop(result.getData());
                        } else if (result.getType() == FetchResult.FetchType.Remove
                                && conversationView != null) {
                            ALog.d(LIB_TAG, TAG, "RemoveStickLiveData, Success");
                            conversationView.removeStickTop(result.getData());
                        }
                    }
                };

        unreadCountObserver =
                result -> {
                    if (result.getLoadStatus() == LoadStatus.Success) {
                        ALog.d(LIB_TAG, TAG, "unreadCount, Success");
                        if (conversationCallback != null) {
                            conversationCallback.updateUnreadCount(
                                    result.getData() == null ? null : result.getData());
                        }
                    }
                };
    }

    @Override
    public void onStop() {
        super.onStop();
        if (conversationView != null) {
            conversationView.setShowTag(false);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        if (conversationView != null) {
            conversationView.setShowTag(true);
        }
    }

    private void registerObserver() {
        viewModel.getChangeLiveData().observeForever(changeObserver);
        viewModel.getStickLiveData().observeForever(stickObserver);
        viewModel.getUserInfoLiveData().observeForever(userInfoObserver);
        viewModel.getFriendInfoLiveData().observeForever(friendInfoObserver);
        viewModel.getTeamInfoLiveData().observeForever(teamInfoObserver);
        viewModel.getMuteInfoLiveData().observeForever(muteObserver);
        viewModel.getAddRemoveStickLiveData().observeForever(addRemoveStickObserver);
        viewModel.getAitLiveData().observeForever(aitObserver);
        viewModel.getUnreadCountLiveData().observeForever(unreadCountObserver);
    }

    private void unregisterObserver() {
        viewModel.getChangeLiveData().removeObserver(changeObserver);
        viewModel.getStickLiveData().removeObserver(stickObserver);
        viewModel.getUserInfoLiveData().removeObserver(userInfoObserver);
        viewModel.getFriendInfoLiveData().removeObserver(friendInfoObserver);
        viewModel.getTeamInfoLiveData().removeObserver(teamInfoObserver);
        viewModel.getMuteInfoLiveData().removeObserver(muteObserver);
        viewModel.getAddRemoveStickLiveData().removeObserver(addRemoveStickObserver);
        viewModel.getAitLiveData().removeObserver(aitObserver);
        viewModel.getUnreadCountLiveData().removeObserver(unreadCountObserver);
    }

    public void setConversationCallback(IConversationCallback callback) {
        this.conversationCallback = callback;
        doCallback();
    }

    public ConversationViewModel getViewModel() {
        return viewModel;
    }

    private void showStickDialog(BaseBean data) {
        if (data.param != null && DataUtil.getKeFuId() != null) {
            String targetId = (String) data.param;
            if (targetId.equals(DataUtil.getKeFuId()) || targetId.equals(DataUtil.getXiaoZhuShouId())) {
                return;
            }
        }
        if (data instanceof ConversationBean) {
            ConversationBean dataBean = (ConversationBean) data;
            ListAlertDialog alertDialog = new ListAlertDialog();
            alertDialog.setContent(generateDialogContent(dataBean.infoData.isStickTop()));
            alertDialog.setTitleVisibility(View.GONE);
            alertDialog.setDialogWidth(getResources().getDimension(R.dimen.alert_dialog_width));
            alertDialog.setItemClickListener(
                    action -> {
                        if (TextUtils.equals(action, ConversationConstant.Action.ACTION_DELETE)) {
                            viewModel.deleteConversation(dataBean);
                        } else if (TextUtils.equals(action, ConversationConstant.Action.ACTION_STICK)) {
                            if (dataBean.infoData.isStickTop()) {
                                viewModel.removeStick((ConversationBean) data);
                            } else {
                                viewModel.addStickTop((ConversationBean) data);
                            }
                        }
                        alertDialog.dismiss();
                    });
            alertDialog.show(getParentFragmentManager());
        }
    }

    /** 置顶时间缓存，避免 comparator 频繁查 SDK */
    private Map<String, Long> stickTopTimeMap = new HashMap<>();
    private long stickTopTimeMapAt = 0L;

    private void refreshStickTopTimeMapIfNeeded() {
        long now = System.currentTimeMillis();
        if (now - stickTopTimeMapAt < 1500L && !stickTopTimeMap.isEmpty()) {
            return;
        }
        Map<String, Long> map = new HashMap<>();
        try {
            List<StickTopSessionInfo> list =
                    NIMClient.getService(MsgService.class).queryStickTopSessionBlock();
            if (list != null) {
                for (StickTopSessionInfo info : list) {
                    if (info == null || TextUtils.isEmpty(info.getSessionId())) {
                        continue;
                    }
                    long t = Math.max(info.getCreateTime(), info.getUpdateTime());
                    SessionTypeEnum type = info.getSessionType();
                    int typeValue = type != null ? type.getValue() : 0;
                    map.put(info.getSessionId() + "#" + typeValue, t);
                }
            }
        } catch (Throwable ignored) {
        }
        stickTopTimeMap = map;
        stickTopTimeMapAt = now;
    }

    private long stickTopOrderTime(ConversationInfo info) {
        if (info == null) {
            return 0L;
        }
        refreshStickTopTimeMapIfNeeded();
        SessionTypeEnum type = info.getSessionType();
        int typeValue = type != null ? type.getValue() : 0;
        Long t = stickTopTimeMap.get(info.getContactId() + "#" + typeValue);
        return t != null ? t : 0L;
    }

    private Comparator<ConversationInfo> conversationComparator =
            (bean1, bean2) -> {
                int result;
                if (bean1 == null) {
                    result = 1;
                } else if (bean2 == null) {
                    result = -1;
                } else if (bean1.isStickTop() && bean2.isStickTop()) {
                    // 置顶区：按置顶时间，后置顶的在前；新消息不改变彼此相对位置
                    long diff = stickTopOrderTime(bean1) - stickTopOrderTime(bean2);
                    result = diff == 0L ? 0 : (diff > 0 ? -1 : 1);
                } else if (bean1.isStickTop() == bean2.isStickTop()) {
                    // 未置顶：仍按最后一条消息时间
                    long time = bean1.getTime() - bean2.getTime();
                    result = time == 0L ? 0 : (time > 0 ? -1 : 1);
                } else {
                    result = bean1.isStickTop() ? -1 : 1;
                }
                ALog.d(LIB_TAG, TAG, "conversationComparator, result:" + result);
                return result;
            };

    protected List<ActionItem> generateDialogContent(boolean isStick) {
        List<ActionItem> contentList = new ArrayList<>();
        ActionItem stick =
                new ActionItem(
                        ConversationConstant.Action.ACTION_STICK,
                        0,
                        (isStick ? R.string.cancel_stick_title : R.string.stick_title));
        ActionItem delete =
                new ActionItem(ConversationConstant.Action.ACTION_DELETE, 0, R.string.delete_title);
        contentList.add(stick);
        contentList.add(delete);
        return contentList;
    }

    public void doCallback() {
        long currentTime = System.currentTimeMillis();
        ALog.d(LIB_TAG, TAG, "doCallback");
        if (viewModel != null && currentTime - msgUnreadCountTime > MSG_UNREAD_COUNT_INTERVAL) {
            msgUnreadCountTime = currentTime;
            conversationHandler.removeCallbacks(msgUnreadCountRunnable);
            viewModel.getUnreadCount();
            ALog.d(LIB_TAG, TAG, "doCallback:getUnreadCount");
        } else if (viewModel != null && conversationHandler != null) {
            ALog.d(LIB_TAG, TAG, "doCallback:conversationHandler");
            conversationHandler.removeCallbacks(msgUnreadCountRunnable);
            conversationHandler.postDelayed(msgUnreadCountRunnable, MSG_UNREAD_COUNT_INTERVAL);
        }
    }

    private Runnable msgUnreadCountRunnable =
            new Runnable() {
                @Override
                public void run() {
                    if (viewModel != null) {
                        viewModel.getUnreadCount();
                        ALog.d(LIB_TAG, TAG, "msgUnreadCountRunnable:getUnreadCount");
                    }
                }
            };

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (networkErrorView != null) {
            NetworkUtils.unregisterNetworkStatusChangedListener(networkStateListener);
        }
        unregisterObserver();
    }

    private final NetworkUtils.NetworkStateListener networkStateListener =
            new NetworkUtils.NetworkStateListener() {

                @Override
                public void onConnected(NetworkUtils.NetworkType networkType) {
                    if (networkErrorView == null) {
                        return;
                    }
                    networkErrorView.setVisibility(View.GONE);
                }

                @Override
                public void onDisconnected() {
                    if (networkErrorView == null) {
                        return;
                    }
                    networkErrorView.setVisibility(View.VISIBLE);
                }
            };

    @Override
    public boolean hasMore() {
        return viewModel.hasMore();
    }

    @Override
    public void loadMore(Object last) {
        if (last instanceof ConversationBean) {
            viewModel.loadMore((ConversationBean) last);
        }
    }

    public ConversationView getConversationView() {
        return conversationView;
    }
}
