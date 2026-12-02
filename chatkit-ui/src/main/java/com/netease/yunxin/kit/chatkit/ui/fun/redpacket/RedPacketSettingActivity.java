package com.netease.yunxin.kit.chatkit.ui.fun.redpacket;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;

import com.netease.yunxin.kit.chatkit.ui.R;
import com.yaoxin.appbase.activity.BaseActivity;
import com.yaoxin.appbase.utils.BarUtils;
import com.yaoxin.appbase.utils.StatusBarUtils;
import com.yaoxin.appbase.utils.ToastUtils;

import java.util.ArrayList;
import java.util.List;

public class RedPacketSettingActivity extends BaseActivity implements View.OnClickListener {

    private static final int COLOR_GREEN = Color.parseColor("#58BE6B");
    private static final int COLOR_TAB_UNSELECTED = Color.parseColor("#CCFFFFFF");

    private RedPacketAutoConfig config;
    private RedPacketAutoManager manager;

    private TextView tabSend;
    private TextView tabGrab;
    private TextView tabComp;
    private View tabSendIndicator;
    private View tabGrabIndicator;
    private View tabCompIndicator;
    private LinearLayout sendPanel;
    private LinearLayout grabPanel;
    private LinearLayout compPanel;

    private EditText sendIntervalEt;
    private EditText amountsEt;
    private EditText countsEt;
    private EditText greetingsEt;
    private EditText payPasswordEt;
    private EditText grabDelayEt;
    private SwitchCompat grabExclusiveSw;
    private SwitchCompat grabLuckySw;
    private SwitchCompat voiceSw;

    private SwitchCompat compAutoSw;
    private EditText compPwdEt;
    private SwitchCompat compHideBlessSw;
    private EditText compDelayEt;
    private EditText compMemoryEt;
    private EditText compSkipAboveEt;
    private SwitchCompat compTitleAllMineSw;
    private EditText compSkipPktEt;
    private LinearLayout compGridLl;
    private LinearLayout compDiscountLl;
    private final List<EditText> gridCells = new ArrayList<>();
    private final List<EditText> discountLefts = new ArrayList<>();
    private final List<EditText> discountRights = new ArrayList<>();

    private int currentTab = 0;

    public static void start(Context context) {
        Intent intent = new Intent(context, RedPacketSettingActivity.class);
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_red_packet_setting);
        config = RedPacketAutoManager.get().getConfig();
        manager = RedPacketAutoManager.get();

        View header = findViewById(R.id.red_packet_setting_header);
        header.setPadding(0, BarUtils.getStatusBarHeight(), 0, 0);
        getWindow().setStatusBarColor(COLOR_GREEN);
        StatusBarUtils.setStatusBarLightMode(this, false, false);
        findViewById(R.id.red_packet_setting_back).setOnClickListener(v -> finish());

        tabSend = findViewById(R.id.red_packet_tab_send);
        tabGrab = findViewById(R.id.red_packet_tab_grab);
        tabComp = findViewById(R.id.red_packet_tab_comp);
        tabSendIndicator = findViewById(R.id.red_packet_tab_send_indicator);
        tabGrabIndicator = findViewById(R.id.red_packet_tab_grab_indicator);
        tabCompIndicator = findViewById(R.id.red_packet_tab_comp_indicator);
        sendPanel = findViewById(R.id.red_packet_send_panel);
        grabPanel = findViewById(R.id.red_packet_grab_panel);
        compPanel = findViewById(R.id.red_packet_comp_panel);

        sendIntervalEt = findViewById(R.id.red_packet_send_interval_et);
        amountsEt = findViewById(R.id.red_packet_amounts_et);
        countsEt = findViewById(R.id.red_packet_counts_et);
        greetingsEt = findViewById(R.id.red_packet_greetings_et);
        payPasswordEt = findViewById(R.id.red_packet_pay_password_et);
        grabDelayEt = findViewById(R.id.red_packet_grab_delay_et);
        grabExclusiveSw = findViewById(R.id.red_packet_grab_exclusive_sw);
        grabLuckySw = findViewById(R.id.red_packet_grab_lucky_sw);
        voiceSw = findViewById(R.id.red_packet_voice_sw);

        compAutoSw = findViewById(R.id.red_packet_comp_auto_sw);
        compPwdEt = findViewById(R.id.red_packet_comp_pwd_et);
        compHideBlessSw = findViewById(R.id.red_packet_comp_hide_bless_sw);
        compDelayEt = findViewById(R.id.red_packet_comp_delay_et);
        compMemoryEt = findViewById(R.id.red_packet_comp_memory_et);
        compSkipAboveEt = findViewById(R.id.red_packet_comp_skip_above_et);
        compTitleAllMineSw = findViewById(R.id.red_packet_comp_title_all_mine_sw);
        compSkipPktEt = findViewById(R.id.red_packet_comp_skip_pkt_et);
        compGridLl = findViewById(R.id.red_packet_comp_grid_ll);
        compDiscountLl = findViewById(R.id.red_packet_comp_discount_ll);

        findViewById(R.id.red_packet_tab_send_wrap).setOnClickListener(this);
        findViewById(R.id.red_packet_tab_grab_wrap).setOnClickListener(this);
        findViewById(R.id.red_packet_tab_comp_wrap).setOnClickListener(this);
        findViewById(R.id.red_packet_setting_save_tv).setOnClickListener(this);

        if (!RedPacketFeature.AUTO_COMPENSATION) {
            findViewById(R.id.red_packet_tab_comp_wrap).setVisibility(View.GONE);
        }

        buildCompensationGrid();
        buildDiscountGrid();
        loadConfig();
        showTab(0);
    }

    private void buildCompensationGrid() {
        compGridLl.removeAllViews();
        gridCells.clear();
        String[] cols = {"单雷", "双雷", "三雷", "四雷", "五雷"};
        int cellW = dp(48);
        int labelW = dp(36);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.addView(spacer(labelW));
        for (String c : cols) {
            TextView tv = new TextView(this);
            tv.setText(c);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(11);
            tv.setTextColor(Color.parseColor("#333333"));
            header.addView(tv, new LinearLayout.LayoutParams(cellW, dp(24)));
        }
        compGridLl.addView(header);

        for (int pkt = 5; pkt <= 11; pkt++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(4), 0, 0);
            TextView lab = new TextView(this);
            lab.setText(pkt + "包");
            lab.setGravity(Gravity.CENTER_VERTICAL);
            lab.setTextSize(12);
            lab.setTextColor(Color.parseColor("#333333"));
            row.addView(lab, new LinearLayout.LayoutParams(labelW, dp(32)));
            for (int mine = 1; mine <= 5; mine++) {
                EditText et = new EditText(this);
                et.setGravity(Gravity.CENTER);
                et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                et.setSingleLine(true);
                et.setPadding(dp(2), 0, dp(2), 0);
                GradientDrawable bg = new GradientDrawable();
                bg.setCornerRadius(dp(4));
                bg.setColor(Color.parseColor("#F5F5F5"));
                et.setBackground(bg);
                et.setTag(pkt + ":" + mine);
                String val = config.getCompensationMultiplier(pkt, mine);
                if (!TextUtils.isEmpty(val)) {
                    et.setText(val);
                }
                gridCells.add(et);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cellW, dp(32));
                lp.setMargins(dp(2), 0, dp(2), 0);
                row.addView(et, lp);
            }
            compGridLl.addView(row);
        }
    }

    private void buildDiscountGrid() {
        compDiscountLl.removeAllViews();
        discountLefts.clear();
        discountRights.clear();
        for (int row = 0; row < 6; row++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setPadding(0, dp(6), 0, 0);
            for (int col = 0; col < 2; col++) {
                int index = row * 2 + col;
                LinearLayout group = new LinearLayout(this);
                group.setOrientation(LinearLayout.HORIZONTAL);
                group.setGravity(Gravity.CENTER_VERTICAL);

                EditText left = discountCell(config.getDiscountLeft(index), "A");
                EditText right = discountCell(config.getDiscountRight(index), "B");
                discountLefts.add(left);
                discountRights.add(right);

                group.addView(left, new LinearLayout.LayoutParams(0, dp(36), 1f));
                TextView eq = new TextView(this);
                eq.setText("=");
                eq.setGravity(Gravity.CENTER);
                eq.setTextColor(Color.parseColor("#333333"));
                group.addView(eq, new LinearLayout.LayoutParams(dp(20), LinearLayout.LayoutParams.WRAP_CONTENT));
                group.addView(right, new LinearLayout.LayoutParams(0, dp(36), 1f));

                LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (col == 1) {
                    glp.setMargins(dp(8), 0, 0, 0);
                }
                line.addView(group, glp);
            }
            compDiscountLl.addView(line);
        }
    }

    private EditText discountCell(String initial, String hint) {
        EditText et = new EditText(this);
        et.setGravity(Gravity.CENTER);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        et.setHint(hint);
        et.setHintTextColor(Color.parseColor("#BBBBBB"));
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(4));
        bg.setColor(Color.parseColor("#F5F5F5"));
        et.setBackground(bg);
        et.setPadding(dp(4), 0, dp(4), 0);
        if (!TextUtils.isEmpty(initial)) {
            et.setText(initial);
        }
        return et;
    }

    private View spacer(int w) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(w, LinearLayout.LayoutParams.MATCH_PARENT));
        return v;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private void loadConfig() {
        sendIntervalEt.setText(String.valueOf(config.getSendInterval()));
        amountsEt.setText(config.getAmounts());
        countsEt.setText(config.getCounts());
        greetingsEt.setText(config.getGreetings());
        payPasswordEt.setText(config.getPayPassword());
        grabDelayEt.setText(String.valueOf(config.getGrabDelay()));
        grabExclusiveSw.setChecked(config.isGrabExclusiveEnabled());
        grabLuckySw.setChecked(config.isGrabLuckyEnabled());
        voiceSw.setChecked(config.isVoiceAnnounceEnabled());

        compAutoSw.setChecked(config.isAutoCompensation());
        compPwdEt.setText(config.getCompensationPassword());
        compHideBlessSw.setChecked(config.isHideCompensationBlessing());
        compDelayEt.setText(String.valueOf(config.getCompensationDelaySec()));
        compMemoryEt.setText(String.valueOf(config.getMemoryTimeSec()));
        compSkipAboveEt.setText(config.getSkipAmountAbove());
        compTitleAllMineSw.setChecked(config.isTitleAllMine());
        compSkipPktEt.setText(config.getSkipPacketCount());
    }

    private void showTab(int tab) {
        currentTab = tab;
        sendPanel.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        grabPanel.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        compPanel.setVisibility(tab == 2 ? View.VISIBLE : View.GONE);

        styleTab(tabSend, tabSendIndicator, tab == 0);
        styleTab(tabGrab, tabGrabIndicator, tab == 1);
        styleTab(tabComp, tabCompIndicator, tab == 2);
    }

    private void styleTab(TextView title, View indicator, boolean selected) {
        title.setTextColor(selected ? Color.WHITE : COLOR_TAB_UNSELECTED);
        title.getPaint().setFakeBoldText(selected);
        indicator.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        if (id == R.id.red_packet_tab_send_wrap) {
            showTab(0);
        } else if (id == R.id.red_packet_tab_grab_wrap) {
            showTab(1);
        } else if (id == R.id.red_packet_tab_comp_wrap) {
            showTab(2);
        } else if (id == R.id.red_packet_setting_save_tv) {
            saveCurrentTab();
        }
    }

    private void saveCurrentTab() {
        if (currentTab == 0) {
            String intervalStr = sendIntervalEt.getText().toString().trim();
            double interval = 1;
            if (!TextUtils.isEmpty(intervalStr)) {
                try {
                    interval = Double.parseDouble(intervalStr);
                } catch (Exception ignored) {
                }
            }
            String amounts = amountsEt.getText().toString().trim();
            String counts = countsEt.getText().toString().trim();
            String pwd = payPasswordEt.getText().toString().trim();
            config.setSendInterval(interval);
            config.setAmounts(amounts);
            config.setCounts(counts);
            config.setGreetings(greetingsEt.getText().toString().trim());
            config.setPayPassword(pwd);
            if (pwd.length() != 6) {
                ToastUtils.toastMsg("支付密码需6位，已保存草稿");
            } else if (!config.hasValidAmount() || !config.hasValidCount()) {
                ToastUtils.toastMsg("金额/个数请用 / 分隔，如 1/2/5");
            } else {
                ToastUtils.toastMsg("发红包设置已保存");
            }
        } else if (currentTab == 1) {
            String delayStr = grabDelayEt.getText().toString().trim();
            double delay = 0;
            if (!TextUtils.isEmpty(delayStr)) {
                try {
                    delay = Double.parseDouble(delayStr);
                } catch (Exception ignored) {
                }
            }
            config.setGrabDelay(delay);
            config.setGrabExclusiveEnabled(grabExclusiveSw.isChecked());
            config.setGrabLuckyEnabled(grabLuckySw.isChecked());
            config.setVoiceAnnounceEnabled(voiceSw.isChecked());
            manager.onGrabSettingsSaved();
            ToastUtils.toastMsg("抢红包设置已保存");
        } else {
            config.setAutoCompensation(compAutoSw.isChecked());
            String pwd = compPwdEt.getText().toString().trim();
            config.setCompensationPassword(pwd);
            config.setHideCompensationBlessing(compHideBlessSw.isChecked());
            int delay = 0;
            try {
                delay = Integer.parseInt(compDelayEt.getText().toString().trim());
            } catch (Exception ignored) {
            }
            config.setCompensationDelaySec(delay);
            int memory = 0;
            try {
                memory = Integer.parseInt(compMemoryEt.getText().toString().trim());
            } catch (Exception ignored) {
            }
            config.setMemoryTimeSec(memory);
            config.setSkipAmountAbove(compSkipAboveEt.getText().toString().trim());
            config.setTitleAllMine(compTitleAllMineSw.isChecked());
            config.setSkipPacketCount(compSkipPktEt.getText().toString().trim());
            for (EditText et : gridCells) {
                Object tag = et.getTag();
                if (!(tag instanceof String)) {
                    continue;
                }
                String[] parts = ((String) tag).split(":");
                if (parts.length != 2) {
                    continue;
                }
                try {
                    int pkt = Integer.parseInt(parts[0]);
                    int mine = Integer.parseInt(parts[1]);
                    config.setCompensationMultiplier(pkt, mine, et.getText().toString().trim());
                } catch (Exception ignored) {
                }
            }
            int n = Math.min(discountLefts.size(), discountRights.size());
            for (int i = 0; i < n; i++) {
                config.setDiscountPair(
                        i,
                        discountLefts.get(i).getText().toString(),
                        discountRights.get(i).getText().toString());
            }
            if (compAutoSw.isChecked() && pwd.length() != 6) {
                ToastUtils.toastMsg("赔付密码需6位，已保存草稿");
            } else {
                ToastUtils.toastMsg("赔付设置已保存");
            }
        }
    }
}
