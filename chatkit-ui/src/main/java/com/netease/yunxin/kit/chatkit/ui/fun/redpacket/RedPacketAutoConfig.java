package com.netease.yunxin.kit.chatkit.ui.fun.redpacket;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import com.yaoxin.appbase.utils.AppProxy;
import com.yaoxin.appbase.utils.NumberUtil;

import java.util.Random;

public class RedPacketAutoConfig {

    private static final String SP_NAME = "red_packet_auto_config";
    private static final String KEY_SEND_INTERVAL = "sendInterval";
    private static final String KEY_AMOUNTS = "amounts";
    private static final String KEY_COUNTS = "counts";
    private static final String KEY_GREETINGS = "greetings";
    private static final String KEY_PAY_PASSWORD = "payPassword";
    private static final String KEY_GRAB_DELAY = "grabDelay";
    private static final String KEY_GRAB_EXCLUSIVE = "grabExclusiveEnabled";
    private static final String KEY_GRAB_LUCKY = "grabLuckyEnabled";
    private static final String KEY_VOICE = "voiceAnnounceEnabled";
    private static final String KEY_FAN_INTERVAL = "fanIntervalSec";
    private static final String KEY_ADD_PRECISE_CROWD = "addPreciseCrowdEnabled";

    private static final String KEY_AUTO_COMP = "autoCompensation";
    private static final String KEY_COMP_PWD = "compensationPassword";
    private static final String KEY_HIDE_BLESS = "hideCompensationBlessing";
    private static final String KEY_COMP_DELAY = "compensationDelaySec";
    private static final String KEY_MEMORY = "memoryTimeSec";
    private static final String KEY_SKIP_ABOVE = "skipAmountAbove";
    private static final String KEY_TITLE_ALL_MINE = "titleAllMine";
    private static final String KEY_SKIP_PKT = "skipPacketCount";
    private static final String KEY_COMP_MATRIX = "compensationMatrix";
    private static final String KEY_DISCOUNT_MATRIX = "discountMatrix";
    private static final String KEY_COMP_ARMED = "compensationArmedGroupIds";

    private static final Random RANDOM = new Random();

    private final SharedPreferences sp;

    public RedPacketAutoConfig() {
        Context ctx = AppProxy.getInstance().getContext();
        sp = ctx.getSharedPreferences(SP_NAME, Context.MODE_PRIVATE);
    }

    // —— 赔付设置 ——
    public boolean isAutoCompensation() {
        return sp.getBoolean(KEY_AUTO_COMP, false);
    }

    public void setAutoCompensation(boolean enabled) {
        sp.edit().putBoolean(KEY_AUTO_COMP, enabled).apply();
    }

    public String getCompensationPassword() {
        return sp.getString(KEY_COMP_PWD, "");
    }

    public void setCompensationPassword(String pwd) {
        sp.edit().putString(KEY_COMP_PWD, pwd == null ? "" : pwd).apply();
    }

    public boolean isHideCompensationBlessing() {
        return sp.getBoolean(KEY_HIDE_BLESS, false);
    }

    public void setHideCompensationBlessing(boolean hide) {
        sp.edit().putBoolean(KEY_HIDE_BLESS, hide).apply();
    }

    public int getCompensationDelaySec() {
        return Math.max(0, sp.getInt(KEY_COMP_DELAY, 0));
    }

    public void setCompensationDelaySec(int sec) {
        sp.edit().putInt(KEY_COMP_DELAY, Math.max(0, sec)).apply();
    }

    public int getMemoryTimeSec() {
        return Math.max(0, sp.getInt(KEY_MEMORY, 0));
    }

    public void setMemoryTimeSec(int sec) {
        sp.edit().putInt(KEY_MEMORY, Math.max(0, sec)).apply();
    }

    public String getSkipAmountAbove() {
        return sp.getString(KEY_SKIP_ABOVE, "");
    }

    public void setSkipAmountAbove(String value) {
        sp.edit().putString(KEY_SKIP_ABOVE, value == null ? "" : value).apply();
    }

    public boolean isTitleAllMine() {
        return sp.getBoolean(KEY_TITLE_ALL_MINE, false);
    }

    public void setTitleAllMine(boolean enabled) {
        sp.edit().putBoolean(KEY_TITLE_ALL_MINE, enabled).apply();
    }

    public String getSkipPacketCount() {
        return sp.getString(KEY_SKIP_PKT, "");
    }

    public void setSkipPacketCount(String value) {
        sp.edit().putString(KEY_SKIP_PKT, value == null ? "" : value).apply();
    }

    public String getCompensationMultiplier(int packetCount, int mineCount) {
        String raw = sp.getString(KEY_COMP_MATRIX, "");
        if (TextUtils.isEmpty(raw)) {
            return "";
        }
        String key = (packetCount - 4) + "-" + mineCount;
        String legacy = packetCount + "_" + mineCount;
        for (String part : raw.split(";")) {
            int eq = part.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String k = part.substring(0, eq);
            if (key.equals(k) || legacy.equals(k)) {
                return part.substring(eq + 1);
            }
        }
        return "";
    }

    /** 打折 A=B：index 0..11，left/right 字符串金额 */
    public String getDiscountLeft(int index) {
        return getDiscountPart(index, true);
    }

    public String getDiscountRight(int index) {
        return getDiscountPart(index, false);
    }

    private String getDiscountPart(int index, boolean left) {
        String raw = sp.getString(KEY_DISCOUNT_MATRIX, "");
        if (TextUtils.isEmpty(raw)) {
            return "";
        }
        String prefix = index + ":";
        for (String part : raw.split(";")) {
            if (!part.startsWith(prefix)) {
                continue;
            }
            String body = part.substring(prefix.length());
            int eq = body.indexOf('=');
            if (eq < 0) {
                return "";
            }
            return left ? body.substring(0, eq) : body.substring(eq + 1);
        }
        return "";
    }

    public void setDiscountPair(int index, String left, String right) {
        String l = left == null ? "" : left.trim();
        String r = right == null ? "" : right.trim();
        String raw = sp.getString(KEY_DISCOUNT_MATRIX, "");
        java.util.LinkedHashMap<Integer, String> map = new java.util.LinkedHashMap<>();
        if (!TextUtils.isEmpty(raw)) {
            for (String part : raw.split(";")) {
                int colon = part.indexOf(':');
                if (colon <= 0) {
                    continue;
                }
                try {
                    int idx = Integer.parseInt(part.substring(0, colon));
                    map.put(idx, part.substring(colon + 1));
                } catch (Exception ignored) {
                }
            }
        }
        if (TextUtils.isEmpty(l) && TextUtils.isEmpty(r)) {
            map.remove(index);
        } else {
            map.put(index, l + "=" + r);
        }
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<Integer, String> e : map.entrySet()) {
            if (sb.length() > 0) {
                sb.append(';');
            }
            sb.append(e.getKey()).append(':').append(e.getValue());
        }
        sp.edit().putString(KEY_DISCOUNT_MATRIX, sb.toString()).apply();
    }

    /**
     * A=B 打折：左命中本金则取右；否则返回原面额。
     */
    public double mapDiscount(double faceYuan) {
        if (faceYuan <= 0) {
            return faceYuan;
        }
        long faceFen = Math.round(faceYuan * 100.0);
        String faceKey = String.format(java.util.Locale.US, "%.0f", faceYuan);
        for (int i = 0; i < 12; i++) {
            String left = getDiscountLeft(i);
            String right = getDiscountRight(i);
            if (TextUtils.isEmpty(left) || TextUtils.isEmpty(right)) {
                continue;
            }
            boolean hit = left.equals(faceKey);
            if (!hit) {
                try {
                    double leftNum = Double.parseDouble(left);
                    hit = Math.abs(leftNum - faceYuan) < 0.009
                            || Math.round(leftNum * 100.0) == faceFen;
                } catch (Exception ignored) {
                }
            }
            if (!hit) {
                continue;
            }
            try {
                double mapped = Double.parseDouble(right);
                if (mapped > 0) {
                    return mapped;
                }
            } catch (Exception ignored) {
            }
        }
        return faceYuan;
    }

    public void setCompensationMultiplier(int packetCount, int mineCount, String value) {
        String key = (packetCount - 4) + "-" + mineCount;
        String legacy = packetCount + "_" + mineCount;
        String raw = sp.getString(KEY_COMP_MATRIX, "");
        java.util.LinkedHashMap<String, String> map = new java.util.LinkedHashMap<>();
        if (!TextUtils.isEmpty(raw)) {
            for (String part : raw.split(";")) {
                int eq = part.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String k = part.substring(0, eq);
                if (legacy.equals(k)) {
                    continue;
                }
                map.put(k, part.substring(eq + 1));
            }
        }
        if (TextUtils.isEmpty(value)) {
            map.remove(key);
        } else {
            map.put(key, value.trim());
        }
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : map.entrySet()) {
            if (sb.length() > 0) {
                sb.append(';');
            }
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        sp.edit().putString(KEY_COMP_MATRIX, sb.toString()).apply();
    }

    public boolean isCompensationArmed(String groupId) {
        if (TextUtils.isEmpty(groupId)) {
            return false;
        }
        String raw = sp.getString(KEY_COMP_ARMED, "");
        if (TextUtils.isEmpty(raw)) {
            return false;
        }
        for (String id : raw.split(",")) {
            if (groupId.equals(id)) {
                return true;
            }
        }
        return false;
    }

    public void setCompensationArmed(String groupId, boolean armed) {
        if (TextUtils.isEmpty(groupId)) {
            return;
        }
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>();
        String raw = sp.getString(KEY_COMP_ARMED, "");
        if (!TextUtils.isEmpty(raw)) {
            for (String id : raw.split(",")) {
                if (!TextUtils.isEmpty(id)) {
                    set.add(id);
                }
            }
        }
        if (armed) {
            set.add(groupId);
        } else {
            set.remove(groupId);
        }
        sp.edit().putString(KEY_COMP_ARMED, TextUtils.join(",", set)).apply();
    }

    public boolean canRunCompensation(String groupId) {
        return RedPacketFeature.AUTO_COMPENSATION
                && isAutoCompensation()
                && isCompensationArmed(groupId)
                && getCompensationPassword() != null
                && getCompensationPassword().length() == 6;
    }

    public String amountHint(double faceYuan) {
        if (isTitleAllMine() || faceYuan <= 0) {
            return "";
        }
        if (Math.abs(faceYuan - Math.rint(faceYuan)) < 0.001) {
            return String.valueOf((long) Math.rint(faceYuan));
        }
        return String.format(java.util.Locale.US, "%.2f", faceYuan);
    }

    public double getSendInterval() {
        float v = sp.getFloat(KEY_SEND_INTERVAL, 1f);
        return Math.max(0.5, v);
    }

    public void setSendInterval(double seconds) {
        sp.edit().putFloat(KEY_SEND_INTERVAL, (float) Math.max(0.5, seconds)).apply();
    }

    public String getAmounts() {
        return sp.getString(KEY_AMOUNTS, "");
    }

    public void setAmounts(String amounts) {
        sp.edit().putString(KEY_AMOUNTS, amounts == null ? "" : amounts).apply();
    }

    public String getCounts() {
        return sp.getString(KEY_COUNTS, "");
    }

    public void setCounts(String counts) {
        sp.edit().putString(KEY_COUNTS, counts == null ? "" : counts).apply();
    }

    public String getGreetings() {
        return sp.getString(KEY_GREETINGS, "");
    }

    public void setGreetings(String greetings) {
        sp.edit().putString(KEY_GREETINGS, greetings == null ? "" : greetings).apply();
    }

    public String getPayPassword() {
        return sp.getString(KEY_PAY_PASSWORD, "");
    }

    public void setPayPassword(String pwd) {
        sp.edit().putString(KEY_PAY_PASSWORD, pwd == null ? "" : pwd).apply();
    }

    public double getGrabDelay() {
        return sp.getFloat(KEY_GRAB_DELAY, 0f);
    }

    public void setGrabDelay(double seconds) {
        sp.edit().putFloat(KEY_GRAB_DELAY, (float) Math.max(0, seconds)).apply();
    }

    public boolean isGrabExclusiveEnabled() {
        return sp.getBoolean(KEY_GRAB_EXCLUSIVE, false);
    }

    public void setGrabExclusiveEnabled(boolean enabled) {
        sp.edit().putBoolean(KEY_GRAB_EXCLUSIVE, enabled).apply();
    }

    public boolean isGrabLuckyEnabled() {
        return sp.getBoolean(KEY_GRAB_LUCKY, false);
    }

    public void setGrabLuckyEnabled(boolean enabled) {
        sp.edit().putBoolean(KEY_GRAB_LUCKY, enabled).apply();
    }

    public boolean isVoiceAnnounceEnabled() {
        if (!sp.contains(KEY_VOICE)) {
            return true;
        }
        return sp.getBoolean(KEY_VOICE, true);
    }

    public void setVoiceAnnounceEnabled(boolean enabled) {
        sp.edit().putBoolean(KEY_VOICE, enabled).apply();
    }

    public int getFanIntervalSec() {
        return Math.max(5, sp.getInt(KEY_FAN_INTERVAL, 5));
    }

    public void setFanIntervalSec(int seconds) {
        sp.edit().putInt(KEY_FAN_INTERVAL, Math.max(5, seconds)).apply();
    }

    public boolean isAddPreciseCrowdEnabled() {
        return sp.getBoolean(KEY_ADD_PRECISE_CROWD, false);
    }

    public void setAddPreciseCrowdEnabled(boolean enabled) {
        sp.edit().putBoolean(KEY_ADD_PRECISE_CROWD, enabled).apply();
    }

    public boolean isSendConfigured() {
        String pwd = getPayPassword();
        return hasValidAmount()
                && hasValidCount()
                && pwd != null
                && pwd.length() == 6;
    }

    /** 金额配置里至少有一项能解析出 >0 分 */
    public boolean hasValidAmount() {
        for (String item : splitSlashItems(getAmounts())) {
            if (NumberUtil.formartUploadMoney(item) > 0) {
                return true;
            }
        }
        return false;
    }

    /** 个数配置里至少有一项能解析出 >0 */
    public boolean hasValidCount() {
        for (String item : splitSlashItems(getCounts())) {
            try {
                if (Integer.parseInt(item) > 0) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    public int randomAmountCents() {
        String[] parts = splitSlashItems(getAmounts());
        if (parts.length == 0) {
            return 0;
        }
        int start = RANDOM.nextInt(parts.length);
        for (int i = 0; i < parts.length; i++) {
            int cents = NumberUtil.formartUploadMoney(parts[(start + i) % parts.length]);
            if (cents > 0) {
                return cents;
            }
        }
        return 0;
    }

    public int randomCount() {
        String[] parts = splitSlashItems(getCounts());
        if (parts.length == 0) {
            return 0;
        }
        int start = RANDOM.nextInt(parts.length);
        for (int i = 0; i < parts.length; i++) {
            try {
                int count = Integer.parseInt(parts[(start + i) % parts.length]);
                if (count > 0) {
                    return count;
                }
            } catch (Exception ignored) {
            }
        }
        return 0;
    }

    public String randomGreeting() {
        String[] parts = splitSlashItems(getGreetings());
        if (parts.length == 0) {
            return "恭喜发财,大吉大利";
        }
        return parts[RANDOM.nextInt(parts.length)];
    }

    /** 支持 / 、 ， , 全角斜杠 分隔，并去掉空项 */
    private static String[] splitSlashItems(String value) {
        if (TextUtils.isEmpty(value)) {
            return new String[0];
        }
        String normalized = value
                .replace('／', '/')
                .replace('、', '/')
                .replace('，', '/')
                .replace(',', '/');
        String[] raw = normalized.split("/");
        java.util.ArrayList<String> list = new java.util.ArrayList<>();
        for (String part : raw) {
            if (part == null) {
                continue;
            }
            String item = part.trim();
            if (!item.isEmpty()) {
                list.add(item);
            }
        }
        return list.toArray(new String[0]);
    }

    public static class SendSnapshot {
        public final double intervalSeconds;
        public final String payPassword;

        public SendSnapshot(double intervalSeconds, String payPassword) {
            this.intervalSeconds = intervalSeconds;
            this.payPassword = payPassword;
        }
    }

    public SendSnapshot createSendSnapshot() {
        return new SendSnapshot(getSendInterval(), getPayPassword());
    }
}
