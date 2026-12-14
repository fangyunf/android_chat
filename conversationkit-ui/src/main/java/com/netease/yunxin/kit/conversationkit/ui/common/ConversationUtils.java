// Copyright (c) 2022 NetEase, Inc. All rights reserved.
// Use of this source code is governed by a MIT license that can be
// found in the LICENSE file.

package com.netease.yunxin.kit.conversationkit.ui.common;

import static com.netease.yunxin.kit.conversationkit.ui.common.ConversationConstant.LIB_TAG;

import android.content.Context;
import android.text.SpannableString;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import com.google.gson.Gson;
import com.netease.nimlib.sdk.NIMClient;
import com.netease.nimlib.sdk.msg.MsgService;
import com.netease.nimlib.sdk.msg.attachment.NotificationAttachment;
import com.netease.nimlib.sdk.msg.constant.NotificationType;
import com.netease.nimlib.sdk.msg.constant.SessionTypeEnum;
import com.netease.nimlib.sdk.msg.model.IMMessage;
import com.netease.yunxin.kit.alog.ALog;
import com.netease.yunxin.kit.chatkit.model.ConversationInfo;
import com.netease.yunxin.kit.conversationkit.ui.ConversationCustom;
import com.netease.yunxin.kit.conversationkit.ui.ConversationKitClient;
import com.netease.yunxin.kit.conversationkit.ui.R;
import com.netease.yunxin.kit.corekit.im.model.FriendInfo;
import com.netease.yunxin.kit.corekit.im.model.UserInfo;
import com.netease.yunxin.kit.corekit.im.provider.FriendProvider;
import com.netease.yunxin.kit.corekit.im.provider.UserInfoProvider;
import com.netease.yunxin.kit.corekit.im.provider.TeamProvider;
import com.yaoxin.appbase.model.CustomMsgBean;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ConversationUtils {

  private static final String TAG = "ConversationUtils";
  private static final Gson GSON = new Gson();

  /** 按 messageId 缓存红包解析结果，避免会话列表 bind 时反复查库。 */
  private static final int PARSE_CACHE_MAX = 128;
  private static final Map<String, CustomMsgBean> RED_PACKET_CACHE =
      new LinkedHashMap<String, CustomMsgBean>(PARSE_CACHE_MAX, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, CustomMsgBean> eldest) {
          return size() > PARSE_CACHE_MAX;
        }
      };

  private static ConversationCustom custom = new ConversationCustom();

  public static boolean isMineLeave(ConversationInfo conversationInfo) {
    ALog.d(LIB_TAG, TAG, "isMineLeave");
    if (conversationInfo.getAttachment() instanceof NotificationAttachment) {
      NotificationAttachment notify = (NotificationAttachment) conversationInfo.getAttachment();
      ALog.d(LIB_TAG, TAG, "isMineLeave,notificationType=" + notify.getType());
      if (notify.getType() == NotificationType.DismissTeam) {
        return true;
      }
      return (notify.getType() == NotificationType.KickMember
              || notify.getType() == NotificationType.LeaveTeam)
          && conversationInfo.getTeamInfo() != null
          && !conversationInfo.getTeamInfo().isMyTeam();
    }

    return false;
  }

  public static String getConversationText(Context context, ConversationInfo conversationInfo) {
    if (ConversationKitClient.getConversationUIConfig() != null
        && ConversationKitClient.getConversationUIConfig().conversationCustom != null) {
      return ConversationKitClient.getConversationUIConfig()
          .conversationCustom
          .customContentText(context, conversationInfo);
    }
    return custom.customContentText(context, conversationInfo);
  }

  /**
   * 会话列表最后一条预览文案。红包/转账按 iOS 对齐：群会话显示「发包人: [类型]祝福语」，
   * 单聊只显示「[类型]祝福语」，并把类型标记染成红色。其余消息沿用原始文案。
   */
  public static CharSequence getConversationTextSpanned(
      Context context, ConversationInfo conversationInfo) {
    if (context == null || conversationInfo == null) {
      return "";
    }
    IMMessage lastMessage = findLastMessage(conversationInfo);
    CustomMsgBean bean = parseRedPacketBean(conversationInfo, lastMessage);
    String mark = bean == null ? null : redPacketMark(bean.type);
    if (bean != null && mark != null) {
      String blessing = safe(bean.title);
      String text;
      SessionTypeEnum sessionType = conversationInfo.getSessionType();
      boolean isGroup =
          sessionType == SessionTypeEnum.Team || sessionType == SessionTypeEnum.SUPER_TEAM;
      if (isGroup) {
        String sender = resolveSenderName(conversationInfo, bean);
        text = (TextUtils.isEmpty(sender) ? "" : sender + ": ") + mark + blessing;
      } else {
        text = mark + blessing;
      }

      SpannableString spannable = new SpannableString(text);
      int markStart = text.indexOf(mark);
      if (markStart >= 0) {
        int color = context.getResources().getColor(R.color.color_red_packet_mark);
        spannable.setSpan(
            new ForegroundColorSpan(color),
            markStart,
            markStart + mark.length(),
            SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
      }
      return spannable;
    }

    String fallback = getConversationText(context, conversationInfo);
    if (!TextUtils.isEmpty(fallback)) {
      return fallback;
    }
    // 最近会话本身没有内容（漫游消息刚同步下来、RecentContact 还没更新）时，
    // 直接用本地最后一条消息的内容兜底，保证"最新一条"不为空。
    if (lastMessage != null) {
      String content = lastMessage.getContent();
      if (!TextUtils.isEmpty(content)) {
        return content;
      }
    }
    return "";
  }

  /** 取该会话本地最后一条消息：先按 recentMessageId 反查，查不到再用 queryLastMessage。 */
  private static IMMessage findLastMessage(ConversationInfo conversationInfo) {
    try {
      MsgService msgService = NIMClient.getService(MsgService.class);
      String messageId = conversationInfo.getRecentMessageId();
      if (!TextUtils.isEmpty(messageId)) {
        List<IMMessage> messages =
            msgService.queryMessageListByUuidBlock(Collections.singletonList(messageId));
        if (messages != null && !messages.isEmpty()) {
          return messages.get(0);
        }
      }
      // 换端登录后漫游消息是后落库的，最近会话的 messageId 可能指向本地不存在的旧消息。
      return msgService.queryLastMessage(
          conversationInfo.getContactId(), conversationInfo.getSessionType());
    } catch (Exception e) {
      ALog.e(LIB_TAG, TAG, "findLastMessage:" + e.getMessage());
      return null;
    }
  }

  /**
   * 解析红包/转账消息。会话列表里 conversationInfo.getContent() 被 SDK 改写成「[自定义消息]」，
   * 拿不到原始 JSON；必须用最后一条 IMMessage 的 attachStr，与聊天气泡
   * （ChatRedPacketMessageViewHolder）同源。外层 type ∈ {21,22,23,28} 才算。
   */
  private static CustomMsgBean parseRedPacketBean(
      ConversationInfo conversationInfo, IMMessage lastMessage) {
    if (lastMessage == null) {
      ALog.d(
          LIB_TAG,
          TAG,
          "parseRedPacketBean:no local message, contact="
              + conversationInfo.getContactId()
              + ", recentId="
              + conversationInfo.getRecentMessageId());
      return null;
    }
    String cacheKey = lastMessage.getUuid();
    if (TextUtils.isEmpty(cacheKey)) {
      cacheKey = conversationInfo.getRecentMessageId();
    }
    if (!TextUtils.isEmpty(cacheKey)) {
      CustomMsgBean cached = RED_PACKET_CACHE.get(cacheKey);
      if (cached != null) {
        // 空 bean（type=0）是"非红包"哨兵
        return cached.type == 0 ? null : cached;
      }
    }

    CustomMsgBean bean = null;
    try {
      String attach = lastMessage.getAttachStr();
      if (!TextUtils.isEmpty(attach) && attach.trim().startsWith("{")) {
        bean = GSON.fromJson(attach, CustomMsgBean.class);
      }
    } catch (Exception e) {
      bean = null;
    }

    if (bean == null || (bean.type != 21 && bean.type != 22 && bean.type != 23 && bean.type != 28)) {
      if (!TextUtils.isEmpty(cacheKey)) {
        RED_PACKET_CACHE.put(cacheKey, new CustomMsgBean()); // 哨兵
      }
      return null;
    }
    // 祝福语/发包人在内层 data 里（与聊天气泡一致：bean.result = fromJson(bean.data)）
    if (!TextUtils.isEmpty(bean.data)) {
      try {
        CustomMsgBean inner = GSON.fromJson(bean.data, CustomMsgBean.class);
        if (inner != null) {
          if (TextUtils.isEmpty(bean.title)) {
            bean.title = inner.title;
          }
          if (TextUtils.isEmpty(bean.sendName)) {
            bean.sendName = inner.sendName;
          }
          if (TextUtils.isEmpty(bean.sendUserName)) {
            bean.sendUserName = inner.sendUserName;
          }
          if (TextUtils.isEmpty(bean.sendUserId)) {
            bean.sendUserId = inner.sendUserId;
          }
          if (TextUtils.isEmpty(bean.fromUserId)) {
            bean.fromUserId = inner.fromUserId;
          }
        }
      } catch (Exception ignored) {
      }
    }
    if (!TextUtils.isEmpty(cacheKey)) {
      RED_PACKET_CACHE.put(cacheKey, bean);
    }
    return bean;
  }

  private static String redPacketMark(int type) {
    switch (type) {
      case 21:
        return "[专属红包]";
      case 22:
        return "[个人红包]";
      case 23:
        return "[红包]";
      case 28:
        return "[转账]";
      default:
        return null;
    }
  }

  /** 发包人名字：sendName → 好友备注 → 好友昵称 → 云信昵称 → 群内展示名。 */
  private static String resolveSenderName(ConversationInfo conversationInfo, CustomMsgBean bean) {
    // 1) 红包消息自带 sendName
    String name = firstNonEmpty(bean.sendName, bean.sendUserName);

    String account = firstNonEmpty(bean.sendUserId, bean.fromUserId, conversationInfo.getFromAccount());

    // 2) 好友备注 / 3) 好友昵称
    if (TextUtils.isEmpty(name) && !TextUtils.isEmpty(account)) {
      FriendInfo friend = FriendProvider.INSTANCE.getFriendInfo(account);
      if (friend != null) {
        name = firstNonEmpty(friend.getAlias());
        if (TextUtils.isEmpty(name)) {
          name = firstNonEmpty(friend.getName());
        }
      }
    }

    // 4) 云信用户昵称
    if (TextUtils.isEmpty(name) && !TextUtils.isEmpty(account)) {
      UserInfo userInfo = UserInfoProvider.getUserInfo(account, false);
      if (userInfo != null) {
        name = firstNonEmpty(userInfo.getName());
      }
    }

    // 5) 群内展示名（群昵称）；展示名等于账号视为没取到
    if (TextUtils.isEmpty(name) && !TextUtils.isEmpty(account)) {
      String teamId = conversationInfo.getContactId();
      if (!TextUtils.isEmpty(teamId)) {
        try {
          com.netease.nimlib.sdk.team.model.TeamMember member =
              TeamProvider.INSTANCE.getTeamMember(teamId, account);
          if (member != null) {
            String nick = firstNonEmpty(member.getTeamNick());
            if (!TextUtils.isEmpty(nick) && !nick.equals(account)) {
              name = nick;
            }
          }
        } catch (Exception ignored) {
        }
      }
    }

    if (!TextUtils.isEmpty(name) && name.equals(account)) {
      name = "";
    }
    return safe(name);
  }

  private static String firstNonEmpty(String... values) {
    if (values == null) {
      return "";
    }
    for (String value : values) {
      if (!TextUtils.isEmpty(value)) {
        return value.trim();
      }
    }
    return "";
  }

  private static String safe(String value) {
    return value == null ? "" : value.trim();
  }
}
