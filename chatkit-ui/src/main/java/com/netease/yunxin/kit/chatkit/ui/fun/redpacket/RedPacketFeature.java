package com.netease.yunxin.kit.chatkit.ui.fun.redpacket;

/**
 * 内置「秒」能力开关。
 * {@code false} 时不挂载群聊悬浮球等 UI，自动发抢引擎也不初始化。
 * <p>
 * 愉悦：自带秒 + 语音播报 + 自动赔付。
 */
public final class RedPacketFeature {

    /**
     * 改这里控制是否启用内置秒 / 浮动相关功能
     */
    public static final boolean ENABLE = true;

    /** 是否启用自动赔付能力（设置页「赔付」Tab + 悬浮球「赔」） */
    public static final boolean AUTO_COMPENSATION = true;

    /** 是否启用爆粉（成员详情浮动条 / 爆粉列表 / 精准采集） */
    public static final boolean ENABLE_FAN = false;

    private RedPacketFeature() {
    }
}
