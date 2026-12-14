// Copyright (c) 2022 NetEase, Inc. All rights reserved.
// Use of this source code is governed by a MIT license that can be
// found in the LICENSE file.

package com.netease.yunxin.kit.chatkit.ui.fun.view.message.viewholder;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;

import com.google.gson.Gson;
import com.netease.yunxin.kit.chatkit.ui.R;
import com.netease.yunxin.kit.chatkit.ui.databinding.ChatBaseMessageViewHolderBinding;
import com.netease.yunxin.kit.chatkit.ui.databinding.FunChatMessageRedPacketViewHolderBinding;
import com.netease.yunxin.kit.chatkit.ui.model.ChatMessageBean;
import com.yaoxin.appbase.model.CustomMsgBean;
import com.yaoxin.appbase.utils.DataUtil;
import com.yaoxin.appbase.utils.NumberUtil;
import com.yaoxin.appbase.utils.TimeUtil;

import java.util.Map;

public class ChatRedPacketMessageViewHolder extends FunChatBaseMessageViewHolder {

    protected FunChatMessageRedPacketViewHolderBinding viewBinding;

    public ChatRedPacketMessageViewHolder(
            @NonNull ChatBaseMessageViewHolderBinding parent, int viewType) {
        super(parent, viewType);
    }

    @Override
    protected void addViewToMessageContainer() {
        viewBinding =
                FunChatMessageRedPacketViewHolderBinding.inflate(
                        LayoutInflater.from(parent.getContext()), getMessageContainer(), true);
    }

    @Override
    public void bindData(ChatMessageBean message, ChatMessageBean lastMessage) {
        super.bindData(message, lastMessage);
        if (message == null
                || message.getMessageData() == null
                || message.getMessageData().getMessage().getAttachStr() == null
                || message.getMessageData().getMessage().getAttachStr().isEmpty()) {
            return;
        }
        Map<String, Object> localExtension = message.getMessageData().getMessage().getLocalExtension();
        boolean hasDraw = false;
        if (localExtension != null && DataUtil.getUserid().equals(localExtension.get("userId"))) {
            hasDraw = true;
        }

        CustomMsgBean bean =
                new Gson().fromJson(message.getMessageData().getMessage().getAttachStr(), CustomMsgBean.class);
        bean.result = new Gson().fromJson(bean.data, CustomMsgBean.class);

        boolean exclusive = bean.type == 21;
        int bgRes;
        if (exclusive) {
            bgRes = hasDraw ? R.drawable.bg_lianxun_rp_exclusive_seen : R.drawable.bg_lianxun_rp_exclusive;
        } else {
            bgRes = hasDraw ? R.drawable.bg_lianxun_rp_lucky_seen : R.drawable.bg_lianxun_rp_lucky;
        }
        viewBinding.funChatMessageRedPacketViewHolderBgColor.setBackgroundResource(bgRes);
        viewBinding.funChatMessageRedPacketViewHolderBadgeIv.setAlpha(hasDraw ? 0.55f : 1f);

        String money = "¥" + NumberUtil.formartMoney(bean.result.amount);
        viewBinding.funChatMessageRedPacketViewHolderMoneyTv.setVisibility(View.VISIBLE);
        viewBinding.funChatMessageRedPacketViewHolderMoneyTv.setText(money);

        if (exclusive) {
            viewBinding.funChatMessageRedPacketViewHolderGreetingTv.setText(
                    bean.result.toUserName != null ? bean.result.toUserName : bean.result.title);
            viewBinding.funChatMessageRedPacketViewHolderTypeTv.setText("专属红包");
        } else if (bean.type == 22) {
            viewBinding.funChatMessageRedPacketViewHolderGreetingTv.setText(bean.result.title);
            viewBinding.funChatMessageRedPacketViewHolderTypeTv.setText("普通红包");
        } else {
            viewBinding.funChatMessageRedPacketViewHolderGreetingTv.setText(bean.result.title);
            viewBinding.funChatMessageRedPacketViewHolderTypeTv.setText("拼手气红包");
        }
        viewBinding.funChatMessageRedPacketViewHolderTimeTv.setText(
                TimeUtil.stampToDate(bean.result.createTime));
    }

    @Override
    protected void onLayoutConfig(ChatMessageBean messageBean) {
        super.onLayoutConfig(messageBean);
        if (viewBinding == null) {
            return;
        }
        View rootView = viewBinding.getRoot();
        float density = parent.getContext().getResources().getDisplayMetrics().density;
        int idealRedPacketWidth = dp(230, density);

        // 消息容器在 bindData 阶段尚未测量，getWidth/getMeasuredWidth 常为 0（或复用旧值），
        // 不能作为可用宽度依据。改用屏幕宽度扣除头像与边距的固定开销，得到可靠的可用宽度，
        // 避免窄屏上红包气泡超出右侧被裁剪。
        int screenWidth = parent.getContext().getResources().getDisplayMetrics().widthPixels;
        // 头像 32dp + 头像 margin 16dp + 对侧 goneMargin 60dp = 108dp
        // 红包布局自身 layout_marginHorizontal 5dp*2 = 10dp
        int availableWidth = screenWidth - dp(108, density) - dp(10, density);
        int containerWidth = baseViewBinding.messageContainer.getWidth();
        if (containerWidth <= 0) {
            containerWidth = baseViewBinding.messageContainer.getMeasuredWidth();
        }
        if (containerWidth > 0) {
            availableWidth = Math.min(availableWidth, containerWidth);
        }
        // 留一个下限，避免极窄屏上被压得过扁
        int targetWidth = Math.min(Math.max(availableWidth, dp(160, density)), idealRedPacketWidth);

        ViewGroup.LayoutParams redPacketLayoutParams = rootView.getLayoutParams();
        if (redPacketLayoutParams != null && redPacketLayoutParams.width != targetWidth) {
            redPacketLayoutParams.width = targetWidth;
            rootView.setLayoutParams(redPacketLayoutParams);
        }
    }

    private static int dp(float value, float density) {
        return (int) (value * density + 0.5f);
    }

    @Override
    protected void onMessageBackgroundConfig(ChatMessageBean messageBean) {
        super.onMessageBackgroundConfig(messageBean);
        viewBinding.getRoot().setBackgroundResource(R.color.title_transfer);
    }
}
