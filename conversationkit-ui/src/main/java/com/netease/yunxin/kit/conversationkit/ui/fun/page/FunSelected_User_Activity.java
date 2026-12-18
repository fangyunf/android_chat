package com.netease.yunxin.kit.conversationkit.ui.fun.page;

import static com.netease.yunxin.kit.corekit.im.utils.RouterConstant.KEY_REQUEST_SELECTOR_NAME;
import static com.netease.yunxin.kit.corekit.im.utils.RouterConstant.KEY_TEAM_NAME;
import static com.netease.yunxin.kit.corekit.im.utils.RouterConstant.REQUEST_CONTACT_SELECTOR_KEY;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.chad.library.adapter4.BaseQuickAdapter;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.nanchen.wavesidebar.FirstLetterUtil;
import com.nanchen.wavesidebar.WaveSideBarView;
import com.netease.yunxin.kit.conversationkit.ui.databinding.ActivityFunSelectedUserBinding;
import com.netease.yunxin.kit.conversationkit.ui.fun.page.adapter.Fun_Selected_UserListAdapter;
import com.netease.yunxin.kit.corekit.im.utils.RouterConstant;
import com.netease.yunxin.kit.corekit.model.ErrorMsg;
import com.netease.yunxin.kit.corekit.model.ResultInfo;
import com.netease.yunxin.kit.corekit.route.XKitRouter;
import com.yaoxin.appbase.activity.BaseActivity;
import com.yaoxin.appbase.model.CustomMsgBean;
import com.yaoxin.appbase.model.GroupInfoBean;
import com.yaoxin.appbase.model.NetData;
import com.yaoxin.appbase.model.ParamsBean;
import com.yaoxin.appbase.model.RegisterBean;
import com.yaoxin.appbase.net.CommonCallback;
import com.yaoxin.appbase.net.HttpUtil;
import com.yaoxin.appbase.net.NetServerException;
import com.yaoxin.appbase.utils.AppProxy;
import com.yaoxin.appbase.utils.BaseEvent;
import com.yaoxin.appbase.utils.DataUtil;
import com.yaoxin.appbase.utils.DialogAlertUtil;
import com.yaoxin.appbase.utils.PinnedHeaderDecoration;
import com.yaoxin.appbase.utils.TeamIconUtils;
import com.yaoxin.appbase.utils.ToastUtils;

import org.greenrobot.eventbus.EventBus;

import java.io.Serializable;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

import retrofit2.Call;
import retrofit2.Response;

public class FunSelected_User_Activity extends BaseActivity implements View.OnClickListener {

    /** 拉人接口单次最多 50 人 */
    private static final int PULL_BATCH_SIZE = 50;

    ArrayList<GroupInfoBean> mContactModels = new ArrayList<>();
    private ActivityFunSelectedUserBinding binding;
    Fun_Selected_UserListAdapter adapter = new Fun_Selected_UserListAdapter();

    int page_type = 0;
    GroupInfoBean groupInfoBean;
    ArrayList ids = new ArrayList<>();
    private boolean submittingPull = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String type1 = getIntent().getStringExtra("type");
        String temp = DataUtil.getStringValue("groupInfo");

        if (temp != null) {
            groupInfoBean = new Gson().fromJson(temp, GroupInfoBean.class);
        }

        if (type1 != null) {
            page_type = Integer.parseInt(type1);
        }
        binding = ActivityFunSelectedUserBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.activityFunSelectedUserNav.addCloseImageButton().setOnClickListener(this);
        binding.activityFunSelectedUserConfirmTv.setOnClickListener(this);
        binding.activityFunSelectedUserSelectAllTv.setOnClickListener(this);

        // 创建群 / 邀请好友：搜索栏下显示全选
        if (page_type == 1 || page_type == 2) {
            binding.activityFunSelectedUserSelectAllTv.setVisibility(View.VISIBLE);
        }

        if (page_type == 2) {
            binding.activityFunSelectedUserNav.getTitleView().setText("邀请好友");
            if (groupInfoBean != null && groupInfoBean.userInfos != null) {
                for (GroupInfoBean tempBen : groupInfoBean.userInfos) {
                    ids.add(tempBen.userId);
                }
            }
        }
        if (page_type == 3) {
            binding.activityFunSelectedUserNav.getTitleView().setText("移除成员");
        }
        if (page_type == 4) {
            binding.activityFunSelectedUserNav.getTitleView().setText("赠送对象");
            binding.activityFunSelectedUserConfirmTv.setVisibility(View.GONE);
        }
        if (page_type == 5) {
            binding.activityFunSelectedUserNav.getTitleView().setText("发送名片");
            binding.activityFunSelectedUserConfirmTv.setVisibility(View.GONE);
        }
        if (page_type == 6) {
            binding.activityFunSelectedUserNav.getTitleView().setText("转发");
            binding.activityFunSelectedUserConfirmTv.setVisibility(View.GONE);
        }
        if (page_type == 7) {
            binding.activityFunSelectedUserNav.getTitleView().setText("推荐给好友");
            binding.activityFunSelectedUserConfirmTv.setVisibility(View.GONE);
        }
        _requestData1();
        _initView();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        DataUtil.setStringValue("", "groupInfo");
    }


    protected void _requestData1() {
        if (page_type == 3 || page_type == 4) {
            if (groupInfoBean == null) {
                return;
            }
            if (page_type == 4) {

                Iterator<GroupInfoBean> iterator = groupInfoBean.userInfos.iterator();
                while (iterator.hasNext()) {
                    GroupInfoBean userInfo = iterator.next();
                    if (DataUtil.getUserid().equals(userInfo.userId)) {
                        iterator.remove(); // 移除匹配的用户
                    }
                }
            }
            Collections.sort(groupInfoBean.userInfos, new Comparator<GroupInfoBean>() {
                @Override
                public int compare(GroupInfoBean o1, GroupInfoBean o2) {
                    // 获取name的首字母并忽略大小写比较
                    String firstLetter = FirstLetterUtil.getFirstLetter(o1.name);
                    String secondLetter = FirstLetterUtil.getFirstLetter(o2.name);
                    return firstLetter.compareTo(secondLetter);
                }
            });
            mContactModels.addAll(groupInfoBean.userInfos);
            adapter.contacts = mContactModels;
            adapter.setItems(mContactModels);
            adapter.notifyDataSetChanged();
            return;
        }
        _requestFriendListPage(1);
    }

    /**
     * 分页拉取好友（{@code friends_friendListPage}，每页 100 条），拉全后再排序并刷新列表。
     */
    private void _requestFriendListPage(int page) {
        ParamsBean registerBean = new ParamsBean();
        registerBean.page = page;
        HttpUtil.apiW()
                .friends_friendListPage(registerBean)
                .enqueue(
                        new CommonCallback<NetData>() {
                            @Override
                            public void Successful(
                                    Call<NetData> call,
                                    Response<NetData> response,
                                    NetData body) {
                                if (page == 1) {
                                    mContactModels.clear();
                                }
                                List<GroupInfoBean> batch =
                                        com.yaoxin.appbase.utils.ApiDataParseUtil.parseFriendPage(
                                                body == null ? null : body.data);
                                for (GroupInfoBean tempBean : batch) {
                                    if (tempBean != null
                                            && tempBean.userId != null
                                            && !tempBean.userId.equals(DataUtil.getKeFuId())) {
                                        mContactModels.add(tempBean);
                                    }
                                }
                                if (batch.size() == 100) {
                                    _requestFriendListPage(page + 1);
                                    return;
                                }
                                applyFriendListPagedComplete();
                            }

                            @Override
                            public void Failure(Call<NetData> call, Throwable t) {
                                if (page == 1) {
                                    mContactModels.clear();
                                    applyFriendListPagedComplete();
                                }
                            }
                        });
    }

    private void applyFriendListPagedComplete() {
        Collections.sort(
                mContactModels,
                new Comparator<GroupInfoBean>() {
                    @Override
                    public int compare(GroupInfoBean o1, GroupInfoBean o2) {
                        if (o1 == null || o2 == null) {
                            return 0;
                        }
                        String firstLetter = FirstLetterUtil.getFirstLetter(o1.name);
                        String secondLetter = FirstLetterUtil.getFirstLetter(o2.name);
                        return firstLetter.compareTo(secondLetter);
                    }
                });
        if (page_type == 2) {
            ArrayList<GroupInfoBean> tempArray = new ArrayList<>();
            for (GroupInfoBean tempBean : mContactModels) {
                if (tempBean != null
                        && tempBean.userId != null
                        && !ids.contains(tempBean.userId)) {
                    tempArray.add(tempBean);
                }
            }
            mContactModels = tempArray;
        }
        adapter.contacts = mContactModels;
        adapter.setItems(mContactModels);
        adapter.notifyDataSetChanged();
    }


    @Override
    protected void _initView() {
        RecyclerView mRecyclerView = binding.activityFunSelectedUserRv;
        mRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        final PinnedHeaderDecoration decoration = new PinnedHeaderDecoration();
        decoration.registerTypePinnedHeader(1, new PinnedHeaderDecoration.PinnedHeaderCreator() {
            @Override
            public boolean create(RecyclerView parent, int adapterPosition) {
                return true;
            }
        });
        mRecyclerView.addItemDecoration(decoration);
        mRecyclerView.setAdapter(adapter);


        Activity that = this;
        adapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener<GroupInfoBean>() {
            @Override
            public void onClick(@NonNull BaseQuickAdapter<GroupInfoBean, ?> baseQuickAdapter, @NonNull View view, int i) {
                if (page_type == 4) {

                    Intent resultIntent = new Intent();
                    GroupInfoBean groupInfoBean1 = baseQuickAdapter.getItem(i);
                    resultIntent.putExtra("userInfo", new Gson().toJson(groupInfoBean1));
                    that.setResult(Activity.RESULT_OK, resultIntent);
                    that.finish();
                    return;
                }
                if (page_type == 5) {
                    //发送名片

                    Intent resultIntent = new Intent();
                    GroupInfoBean groupInfoBean1 = baseQuickAdapter.getItem(i);
                    resultIntent.putExtra("userInfo", new Gson().toJson(groupInfoBean1));
                    that.setResult(Activity.RESULT_OK, resultIntent);
//                    that.finish();
                    finish();
                    return;
                }
                if (page_type == 6 || page_type == 7) {
                    // 转发 / 推荐给好友：回传选中的好友
                    Intent result = new Intent();
                    ArrayList<String> array = new ArrayList<>();
                    array.add(baseQuickAdapter.getItem(i).userId);
                    result.putExtra(REQUEST_CONTACT_SELECTOR_KEY, array);
                    setResult(RESULT_OK, result);
                    finish();
                    return;
                }

                baseQuickAdapter.getItem(i).isSelected = !baseQuickAdapter.getItem(i).isSelected;
                refreshConfirmAndSelectAllUi();
                adapter.notifyDataSetChanged();
            }
        });

        // 侧边设置相关
        WaveSideBarView mWaveSideBarView = binding.activityFunSelectedUserSideBar;
        mWaveSideBarView.setOnSelectIndexItemListener(new WaveSideBarView.OnSelectIndexItemListener() {
            @Override
            public void onSelectIndexItem(String letter) {
                for (int i = 0; i < mContactModels.size(); i++) {
                    if (mContactModels.get(i).getIndex().equals(letter)) {
                        ((LinearLayoutManager) mRecyclerView.getLayoutManager()).scrollToPositionWithOffset(i, 0);
                        return;
                    }
                }
            }
        });

        binding.activityFunSelectedUserSearchEt.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {

            }

            @Override
            public void afterTextChanged(Editable s) {
                String string = s.toString();
                if (string.isEmpty()) {
                    adapter.setItems(mContactModels);
                    adapter.notifyDataSetChanged();
                } else {
                    ArrayList<GroupInfoBean> tempArr = new ArrayList<>();
                    for (GroupInfoBean temp :
                            mContactModels) {
                        if (temp.name != null && temp.name.contains(string)) {
                            tempArr.add(temp);
                        }
                    }
                    adapter.setItems(tempArr);
                    adapter.notifyDataSetChanged();
                }
                refreshConfirmAndSelectAllUi();
            }
        });

    }

    private void refreshConfirmAndSelectAllUi() {
        int count = 0;
        for (GroupInfoBean tempInfoBean : mContactModels) {
            if (tempInfoBean != null && tempInfoBean.isSelected) {
                count++;
            }
        }
        if (count > 0) {
            binding.activityFunSelectedUserConfirmTv.setText("确定  " + count);
        } else {
            binding.activityFunSelectedUserConfirmTv.setText("确定");
        }
        if (binding.activityFunSelectedUserSelectAllTv.getVisibility() == View.VISIBLE) {
            binding.activityFunSelectedUserSelectAllTv.setText(
                    isCurrentListAllSelected() ? "取消全选" : "全选");
        }
    }

    private boolean isCurrentListAllSelected() {
        List<GroupInfoBean> items = adapter.getItems();
        if (items == null || items.isEmpty()) {
            return false;
        }
        for (GroupInfoBean bean : items) {
            if (bean == null || !bean.isSelected) {
                return false;
            }
        }
        return true;
    }

    /** 全选只作用于当前列表（含搜索结果），不把已在群里的人勾上（邀请页已过滤） */
    private void toggleSelectAll() {
        List<GroupInfoBean> items = adapter.getItems();
        if (items == null || items.isEmpty()) {
            return;
        }
        boolean select = !isCurrentListAllSelected();
        for (GroupInfoBean bean : items) {
            if (bean != null) {
                bean.isSelected = select;
            }
        }
        adapter.notifyDataSetChanged();
        refreshConfirmAndSelectAllUi();
    }

    private void submitPullPeopleBatches(final String groupId, final ArrayList<String> members, final int batchIndex) {
        if (TextUtils.isEmpty(groupId) || members == null || members.isEmpty()) {
            submittingPull = false;
            return;
        }
        int totalBatches = (members.size() + PULL_BATCH_SIZE - 1) / PULL_BATCH_SIZE;
        int from = batchIndex * PULL_BATCH_SIZE;
        if (from >= members.size()) {
            submittingPull = false;
            ToastUtils.toastMsg("邀请成功");
            EventBus.getDefault().post(new BaseEvent("reloadTeamSettingData"));
            finish();
            return;
        }
        int to = Math.min(from + PULL_BATCH_SIZE, members.size());
        ArrayList<String> batch = new ArrayList<>(members.subList(from, to));
        if (members.size() > PULL_BATCH_SIZE) {
            ToastUtils.toastMsg("正在邀请 " + (batchIndex + 1) + "/" + totalBatches);
        }
        RegisterBean bean = new RegisterBean();
        bean.groupId = groupId;
        bean.members = batch;
        HttpUtil.apiW()
                .group_pullPeopleGroup(bean)
                .enqueue(
                        new CommonCallback<NetData>() {
                            @Override
                            public void Successful(
                                    Call<NetData> call,
                                    Response<NetData> response,
                                    NetData body) {
                                int next = batchIndex + 1;
                                if (next * PULL_BATCH_SIZE < members.size()) {
                                    submitPullPeopleBatches(groupId, members, next);
                                } else {
                                    submittingPull = false;
                                    ToastUtils.toastMsg(
                                            body != null && body.msg != null && !body.msg.isEmpty()
                                                    ? body.msg
                                                    : "邀请成功");
                                    EventBus.getDefault().post(new BaseEvent("reloadTeamSettingData"));
                                    finish();
                                }
                            }

                            @Override
                            public void Failure(Call<NetData> call, Throwable t) {
                                submittingPull = false;
                                // 前面批次已成功：先刷新群成员
                                if (batchIndex > 0) {
                                    EventBus.getDefault().post(new BaseEvent("reloadTeamSettingData"));
                                }
                                if (t instanceof NetServerException
                                        && ((NetServerException) t).getErrCode() == 588) {
                                    // 群人数上限：走升级提示，不再继续下一批
                                    XKitRouter.withKey("BuyGroupFeatureActivity")
                                            .withParam("type", 0)
                                            .withParam("groupId", groupId)
                                            .withContext(FunSelected_User_Activity.this)
                                            .navigate();
                                }
                            }
                        });
    }

    @Override
    public void onClick(View view) {
        if (view == binding.activityFunSelectedUserNav.addCloseImageButton()) {
            finish();
        } else if (view == binding.activityFunSelectedUserSelectAllTv) {
            toggleSelectAll();
        } else if (view == binding.activityFunSelectedUserConfirmTv) {

            ArrayList list = new ArrayList();
            ArrayList nameList = new ArrayList();
            for (GroupInfoBean tempBen : mContactModels) {
                if (tempBen.isSelected) {
                    list.add(tempBen.userId);
                    if (nameList.size() < 3) {
                        nameList.add(tempBen.name);
                    }
                }
            }
            if (page_type == 1) {

                if (list.size() == 0) {
                    ToastUtils.toastMsg("请选择好友");
                    return;
                }

                DialogAlertUtil.showInputAlert(this, "温馨提示", "请输入群聊名称", new DialogAlertUtil.InputAlertCallBack() {
                    @Override
                    public void inputText(String text) {
                        RegisterBean bean = new RegisterBean();
                        bean.members = list;
                        bean.groupName = text;
                        bean.groupHead = TeamIconUtils.getDefaultRandomIconUrl(true);
                        HttpUtil.apiW().group_createGroup(bean)
                                .enqueue(new CommonCallback<NetData>() {
                                    @Override
                                    public void Successful(Call<NetData> call, Response<NetData> response, NetData body) {
                                        finish();
                                        CustomMsgBean bean1 = new Gson().fromJson(body.data.toString(), CustomMsgBean.class);
                                        XKitRouter.withKey(RouterConstant.PATH_FUN_CHAT_TEAM_PAGE)
                                                .withParam(RouterConstant.CHAT_ID_KRY, bean1.groupId)
                                                .withContext(AppProxy.getInstance().getContext())
                                                .navigate();
                                    }

                                    @Override
                                    public void Failure(Call<NetData> call, Throwable t) {
                                    }
                                });
                    }
                });

            } else if (page_type == 2) {
                if (submittingPull) {
                    return;
                }
                if (groupInfoBean == null || TextUtils.isEmpty(groupInfoBean.groupId)) {
                    ToastUtils.toastMsg("群信息无效");
                    return;
                }
                if (list.isEmpty()) {
                    ToastUtils.toastMsg("请选择好友");
                    return;
                }
                // 过滤空成员 ID
                ArrayList<String> members = new ArrayList<>();
                for (Object idObj : list) {
                    if (idObj != null) {
                        String id = String.valueOf(idObj);
                        if (!TextUtils.isEmpty(id)) {
                            members.add(id);
                        }
                    }
                }
                if (members.isEmpty()) {
                    ToastUtils.toastMsg("请选择好友");
                    return;
                }
                submittingPull = true;
                submitPullPeopleBatches(groupInfoBean.groupId, members, 0);
            } else if (page_type == 3) {
                RegisterBean registerBean = new RegisterBean();
                registerBean.groupId = groupInfoBean.groupId;
                registerBean.members = list;
                HttpUtil.apiW().group_outGroup(registerBean)
                        .enqueue(new CommonCallback<NetData>() {
                            @Override
                            public void Successful(Call<NetData> call, Response<NetData> response, NetData body) {

                                ToastUtils.toastMsg(body.msg);

                                EventBus.getDefault().post(new BaseEvent("reloadTeamSettingData"));
                                finish();
                            }

                            @Override
                            public void Failure(Call<NetData> call, Throwable t) {

                            }
                        });
            }
        }
    }
}
