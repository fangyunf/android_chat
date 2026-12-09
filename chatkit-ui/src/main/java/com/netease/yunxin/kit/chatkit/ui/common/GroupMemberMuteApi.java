package com.netease.yunxin.kit.chatkit.ui.common;

import android.text.TextUtils;

import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;

import com.yaoxin.appbase.model.RegisterBean;
import com.yaoxin.appbase.net.CommonCallback;
import com.yaoxin.appbase.net.HttpUtil;
import com.yaoxin.appbase.model.NetData;
import com.yaoxin.appbase.utils.DataUtil;
import com.yaoxin.appbase.utils.DialogAlertUtil;
import com.yaoxin.appbase.utils.ToastUtils;

import java.util.ArrayList;

import retrofit2.Call;
import retrofit2.Response;

/**
 * 群禁言：统一走 /groupMember/invitationGroupMemberBanned
 */
public final class GroupMemberMuteApi {

    public interface Callback {
        void onDone(boolean muted);
    }

    private GroupMemberMuteApi() {}

    /** 弹出档位：1分钟 / 1小时 / 1天 / 7天 / 永久 */
    public static void showMuteDurationSheet(
            FragmentActivity activity, FragmentManager fm, String groupId, String memberId, @Nullable Callback cb) {
        if (activity == null || fm == null || TextUtils.isEmpty(groupId) || TextUtils.isEmpty(memberId)) {
            return;
        }
        String[] options = new String[] {"1分钟", "1小时", "1天", "7天", "永久"};
        DialogAlertUtil.showSheetView(
                activity,
                fm,
                options,
                type -> {
                    if (type <= 0 || type > options.length) {
                        return;
                    }
                    Object banTime;
                    switch (type) {
                        case 1:
                            banTime = 60;
                            break;
                        case 2:
                            banTime = 3600;
                            break;
                        case 3:
                            banTime = 86400;
                            break;
                        case 4:
                            banTime = 604800;
                            break;
                        default:
                            banTime = "";
                            break;
                    }
                    request(groupId, memberId, true, banTime, cb);
                });
    }

    public static void unmute(String groupId, String memberId, @Nullable Callback cb) {
        request(groupId, memberId, false, 0, cb);
    }

    public static void request(
            String groupId, String memberId, boolean mute, Object banTime, @Nullable Callback cb) {
        if (TextUtils.isEmpty(groupId) || TextUtils.isEmpty(memberId)) {
            return;
        }
        RegisterBean bean = new RegisterBean();
        bean.groupId = groupId;
        bean.userId = DataUtil.getUserid();
        ArrayList<String> members = new ArrayList<>();
        members.add(memberId);
        bean.members = members;
        bean.state = mute ? 1 : 0;
        bean.banTime = banTime;
        HttpUtil.apiW()
                .groupMember_invitationGroupMemberBanned(bean)
                .enqueue(
                        new CommonCallback<NetData>() {
                            @Override
                            public void Successful(
                                    Call<NetData> call, Response<NetData> response, NetData body) {
                                ToastUtils.toastMsg(
                                        body != null && !TextUtils.isEmpty(body.msg)
                                                ? body.msg
                                                : (mute ? "已禁言" : "已解除禁言"));
                                if (cb != null) {
                                    cb.onDone(mute);
                                }
                            }

                            @Override
                            public void Failure(Call<NetData> call, Throwable t) {
                                ToastUtils.toastMsg("操作失败");
                            }
                        });
    }
}
