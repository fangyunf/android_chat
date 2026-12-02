package com.netease.yunxin.kit.chatkit.ui.fun.redpacket;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.netease.yunxin.kit.chatkit.ui.R;
import com.netease.yunxin.kit.chatkit.ui.fun.auth.AuthHelper;
import com.yaoxin.appbase.utils.BaseEvent;
import com.yaoxin.appbase.utils.ToastUtils;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

/**
 * 群聊自带打包机：金色胶囊 + 图标按钮，默认贴右，可全屏拖动。
 * 展开/收起不强制复位 X。
 */
public class RedPacketToolbarView extends FrameLayout {

    private final RedPacketAutoManager manager = RedPacketAutoManager.get();
    private final String groupId;

    private View expandedLayout;
    private View collapsedLayout;
    private TextView btnExclusive;
    private TextView btnLucky;
    private TextView btnSend;
    private TextView btnComp;
    private ImageView btnSetting;
    private ImageView btnClose;

    private float lastX;
    private float lastY;
    private float downX;
    private float downY;
    private boolean dragging;
    private boolean expanded = true;
    private boolean positioned;

    public RedPacketToolbarView(Context context, String groupId) {
        super(context);
        this.groupId = groupId;
        init();
    }

    private void init() {
        LayoutInflater.from(getContext()).inflate(R.layout.view_red_packet_toolbar, this, true);
        expandedLayout = findViewById(R.id.red_packet_toolbar_expanded);
        collapsedLayout = findViewById(R.id.red_packet_toolbar_collapsed);
        btnExclusive = findViewById(R.id.red_packet_btn_exclusive);
        btnLucky = findViewById(R.id.red_packet_btn_lucky);
        btnSend = findViewById(R.id.red_packet_btn_send);
        btnComp = findViewById(R.id.red_packet_btn_comp);
        btnSetting = findViewById(R.id.red_packet_btn_setting);
        btnClose = findViewById(R.id.red_packet_btn_close);

        btnExclusive.setOnClickListener(v -> onExclusiveClick());
        btnLucky.setOnClickListener(v -> onLuckyClick());
        btnSend.setOnClickListener(v -> onSendClick());
        btnComp.setOnClickListener(v -> onCompClick());
        btnSetting.setOnClickListener(v -> RedPacketSettingActivity.start(getContext()));
        btnClose.setOnClickListener(v -> setExpanded(false));
        collapsedLayout.setOnClickListener(v -> setExpanded(true));

        if (!RedPacketFeature.AUTO_COMPENSATION) {
            btnComp.setVisibility(GONE);
        }

        View.OnTouchListener dragListener = this::handleDragTouch;
        expandedLayout.setOnTouchListener(dragListener);
        collapsedLayout.setOnTouchListener(dragListener);
        // 按钮上也挂拖动，避免只能拖空白处
        btnExclusive.setOnTouchListener(dragListener);
        btnLucky.setOnTouchListener(dragListener);
        btnSend.setOnTouchListener(dragListener);
        btnComp.setOnTouchListener(dragListener);
        btnSetting.setOnTouchListener(dragListener);
        btnClose.setOnTouchListener(dragListener);

        refreshState();
    }

    private boolean handleDragTouch(View v, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                ensureAbsoluteLayout();
                downX = event.getRawX();
                downY = event.getRawY();
                lastX = downX;
                lastY = downY;
                dragging = false;
                return false;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getRawX() - lastX;
                float dy = event.getRawY() - lastY;
                if (!dragging && (Math.abs(event.getRawX() - downX) > 12
                        || Math.abs(event.getRawY() - downY) > 12)) {
                    dragging = true;
                }
                if (dragging) {
                    moveBy(dx, dy);
                    lastX = event.getRawX();
                    lastY = event.getRawY();
                    return true;
                }
                return false;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                boolean wasDragging = dragging;
                dragging = false;
                return wasDragging;
            default:
                return false;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!EventBus.getDefault().isRegistered(this)) {
            EventBus.getDefault().register(this);
        }
        post(this::ensureAbsoluteLayout);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (EventBus.getDefault().isRegistered(this)) {
            EventBus.getDefault().unregister(this);
        }
        super.onDetachedFromWindow();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onStateChanged(BaseEvent event) {
        if (RedPacketAutoManager.ACTION_STATE_CHANGED.equals(event.getTag())) {
            refreshState();
        }
    }

    private boolean ensureAuth() {
        if (getContext() instanceof Activity) {
            return AuthHelper.requireAuth((Activity) getContext());
        }
        if (!AuthHelper.canUse()) {
            ToastUtils.toastMsg("请先激活并打开总开关");
            return false;
        }
        return true;
    }

    private void onExclusiveClick() {
        if (!ensureAuth()) {
            return;
        }
        if (!manager.getConfig().isGrabExclusiveEnabled()) {
            ToastUtils.toastMsg("请先去设置抢专属红包");
            return;
        }
        manager.toggleGrabExclusive();
        refreshState();
    }

    private void onLuckyClick() {
        if (!ensureAuth()) {
            return;
        }
        if (!manager.getConfig().isGrabLuckyEnabled()) {
            ToastUtils.toastMsg("请先去设置抢拼手气红包");
            return;
        }
        manager.toggleGrabLucky(groupId);
        refreshState();
    }

    private void onSendClick() {
        if (!ensureAuth()) {
            return;
        }
        if (!manager.getConfig().isSendConfigured()) {
            ToastUtils.toastMsg("请先去设置发红包");
            return;
        }
        manager.toggleAutoSend(groupId);
        refreshState();
    }

    private void onCompClick() {
        if (!ensureAuth()) {
            return;
        }
        if (!manager.getConfig().isAutoCompensation()) {
            ToastUtils.toastMsg("请先去设置开启自动赔付");
            return;
        }
        String pwd = manager.getConfig().getCompensationPassword();
        if (pwd == null || pwd.length() != 6) {
            ToastUtils.toastMsg("请先去设置赔付密码");
            return;
        }
        manager.toggleCompensation(groupId);
        refreshState();
    }

    private void refreshState() {
        setTextActive(btnExclusive, manager.isGrabExclusiveActive(),
                "#A855E0", R.drawable.bg_auto_btn_exclusive);
        setTextActive(btnLucky, manager.isGrabLuckyActive(),
                "#E85D4C", R.drawable.bg_auto_btn_lucky);
        if (manager.isAutoSendActive()) {
            btnSend.setText("停");
            setTextActive(btnSend, true, "#C9A227", R.drawable.bg_auto_btn_send);
        } else {
            btnSend.setText("发");
            setTextActive(btnSend, false, "#C9A227", R.drawable.bg_auto_btn_send);
        }
        setTextActive(btnComp, manager.isCompensationArmed(groupId),
                "#2F80ED", R.drawable.bg_auto_btn_lucky);
        btnSetting.setImageResource(R.drawable.ic_auto_setting);
        btnSetting.setBackgroundResource(R.drawable.bg_auto_btn_idle);
        btnClose.setImageResource(R.drawable.ic_auto_collapse);
        btnClose.setBackgroundResource(R.drawable.bg_auto_btn_idle);
    }

    private void setTextActive(TextView view, boolean active, String idleColor, int activeBg) {
        if (active) {
            view.setBackgroundResource(activeBg);
            view.setTextColor(Color.WHITE);
        } else {
            view.setBackgroundResource(R.drawable.bg_auto_btn_idle);
            view.setTextColor(Color.parseColor(idleColor));
        }
    }

    private void setExpanded(boolean value) {
        expanded = value;
        expandedLayout.setVisibility(value ? VISIBLE : GONE);
        collapsedLayout.setVisibility(value ? GONE : VISIBLE);
        // 展开/收起保持当前位置，不强制贴回右侧
        post(this::clampToBounds);
    }

    /** 将 END gravity 转为绝对 left/top，便于拖动且展开不复位。 */
    private void ensureAbsoluteLayout() {
        ViewGroup parent = (ViewGroup) getParent();
        if (parent == null) {
            return;
        }
        FrameLayout.LayoutParams lp = (LayoutParams) getLayoutParams();
        if (lp == null) {
            return;
        }
        if (!positioned || (lp.gravity & Gravity.END) == Gravity.END) {
            int left = getLeft();
            int top = getTop();
            if (left == 0 && top == 0 && !positioned) {
                // 首次：按 iOS 贴右、输入栏上方
                int margin = dp(10);
                int contentH = Math.max(getHeight(), dp(220));
                left = parent.getWidth() - Math.max(getWidth(), dp(52)) - margin;
                top = parent.getHeight() - contentH - dp(180);
                if (top < dp(80)) {
                    top = dp(80);
                }
            }
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.leftMargin = left;
            lp.topMargin = top;
            lp.rightMargin = 0;
            lp.bottomMargin = 0;
            setLayoutParams(lp);
            positioned = true;
            clampToBounds();
        }
    }

    private void moveBy(float dx, float dy) {
        ensureAbsoluteLayout();
        FrameLayout.LayoutParams lp = (LayoutParams) getLayoutParams();
        if (lp == null) {
            return;
        }
        lp.leftMargin += (int) dx;
        lp.topMargin += (int) dy;
        setLayoutParams(lp);
        clampToBounds();
    }

    private void clampToBounds() {
        ViewGroup parent = (ViewGroup) getParent();
        if (parent == null) {
            return;
        }
        FrameLayout.LayoutParams lp = (LayoutParams) getLayoutParams();
        if (lp == null) {
            return;
        }
        int marginH = dp(10);
        int marginTop = dp(8);
        int marginBottom = dp(80);
        int w = Math.max(getWidth(), dp(52));
        int h = Math.max(getHeight(), dp(44));
        int maxLeft = Math.max(marginH, parent.getWidth() - w - marginH);
        int maxTop = Math.max(marginTop, parent.getHeight() - h - marginBottom);
        lp.leftMargin = Math.max(marginH, Math.min(lp.leftMargin, maxLeft));
        lp.topMargin = Math.max(marginTop, Math.min(lp.topMargin, maxTop));
        setLayoutParams(lp);
    }

    private int dp(float value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }

    public static RedPacketToolbarView attach(FrameLayout parent, String groupId) {
        if (!RedPacketFeature.ENABLE || parent == null) {
            return null;
        }
        RedPacketToolbarView toolbar = new RedPacketToolbarView(parent.getContext(), groupId);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        // 初始贴右；首次 layout 后转为绝对坐标
        lp.gravity = Gravity.END | Gravity.TOP;
        lp.topMargin = (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 180, parent.getResources().getDisplayMetrics());
        lp.rightMargin = (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 10, parent.getResources().getDisplayMetrics());
        parent.addView(toolbar, lp);
        return toolbar;
    }
}
