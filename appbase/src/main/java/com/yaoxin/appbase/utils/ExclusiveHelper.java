package com.yaoxin.appbase.utils;

import android.text.TextUtils;

import com.orhanobut.hawk.Hawk;
import com.yaoxin.appbase.model.CustomMsgBean;

/**
 * 群专属红包可见控制：exclusive=0 仅相关人/管理可见；1 全员可见。
 */
public final class ExclusiveHelper {

    public static final int TYPE_EXCLUSIVE_SYNC = 530;
    private static final String KEY_PREFIX = "group_exclusive_";

    private ExclusiveHelper() {}

    public static void updateExclusive(String groupId, int exclusive) {
        if (TextUtils.isEmpty(groupId)) {
            return;
        }
        Hawk.put(KEY_PREFIX + groupId, exclusive == 1 ? 1 : 0);
    }

    /** 默认 0：仅群主管理员（及发送者/领取对象）可见 */
    public static int getExclusive(String groupId) {
        if (TextUtils.isEmpty(groupId)) {
            return 0;
        }
        Integer v = Hawk.get(KEY_PREFIX + groupId);
        return v != null && v == 1 ? 1 : 0;
    }

    public static boolean isAllVisible(String groupId) {
        return getExclusive(groupId) == 1;
    }

    /**
     * type=21 专属红包是否应对当前用户展示。
     * exclusive=1 全员可见；否则仅 from/to/adminIds/本地群主管理员。
     */
    public static boolean shouldShowExclusiveRedPacket(String groupId, CustomMsgBean result) {
        if (isAllVisible(groupId)) {
            return true;
        }
        if (result == null) {
            return false;
        }
        String uid = DataUtil.getUserid();
        if (TextUtils.isEmpty(uid)) {
            return false;
        }
        if (uid.equals(result.fromUserId) || uid.equals(result.toUserId)) {
            return true;
        }
        // 消息体携带的群主/管理员列表
        return result.adminIds != null && result.adminIds.contains(uid);
    }
}
