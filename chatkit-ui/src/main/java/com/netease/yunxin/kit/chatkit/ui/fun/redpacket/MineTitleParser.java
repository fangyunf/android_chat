package com.netease.yunxin.kit.chatkit.ui.fun.redpacket;

import android.text.TextUtils;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 标题拆雷（对齐 qiangbao / iOS MSMineHelper）。Java 实现，避免 Kotlin 包名 fun 关键字问题。
 */
public final class MineTitleParser {

    private static final List<String> DEFAULT_SEPS = Arrays.asList(
            "-", "/", "\\", "：", "；", "¥", "@", "。", "，", "、",
            "？", "！", ".", "【", "】", "｛", "｝", "#", "%", "^",
            "*", "+", "=", "＝", "_", "—", "｜", "～", "$", "·"
    );
    private static final Set<String> DEFAULT_SEP_SET = new HashSet<>(DEFAULT_SEPS);
    private static final Set<String> PLACEHOLDER_TITLES = new HashSet<>(Arrays.asList(
            "[红包]", "红包", "[专属红包]", "[专属欧币]"
    ));

    private MineTitleParser() {}

    private static boolean titleAllMineEnabled() {
        try {
            return new RedPacketAutoConfig().isTitleAllMine();
        } catch (Exception e) {
            return false;
        }
    }

    public static String digitsOnly(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    public static int separatedIndex(String title, String userSep) {
        if (title == null || title.length() < 2) {
            return -1;
        }
        Set<String> set = new HashSet<>(DEFAULT_SEP_SET);
        if (!TextUtils.isEmpty(userSep)) {
            set.add(userSep);
        }
        for (int i = 0; i < title.length() - 1; i++) {
            if (set.contains(String.valueOf(title.charAt(i)))) {
                return i;
            }
        }
        return -1;
    }

    public static String collapseConsecutiveDuplicateDigits(String digits) {
        if (digits == null || digits.length() <= 1) {
            return digits == null ? "" : digits;
        }
        StringBuilder out = new StringBuilder(digits.length());
        char prev = 0;
        boolean has = false;
        for (int i = 0; i < digits.length(); i++) {
            char ch = digits.charAt(i);
            if (!has || ch != prev) {
                out.append(ch);
                prev = ch;
                has = true;
            }
        }
        return out.toString();
    }

    public static String mineDigitsByStrippingAmountPrefix(String titleDigits, String amountHint) {
        if (TextUtils.isEmpty(titleDigits)) {
            return null;
        }
        String amtDigits = digitsOnly(amountHint);
        if (amtDigits.isEmpty()) {
            return null;
        }
        String amtNorm = amtDigits;
        while (amtNorm.length() > 1 && amtNorm.startsWith("0")) {
            amtNorm = amtNorm.substring(1);
        }
        String[] candidates = (!amtNorm.isEmpty() && !amtNorm.equals(amtDigits))
                ? new String[]{amtDigits, amtNorm}
                : new String[]{amtDigits};
        for (String amt : candidates) {
            if (amt.isEmpty()) {
                continue;
            }
            if (titleDigits.length() > amt.length() && titleDigits.startsWith(amt)) {
                return titleDigits.substring(amt.length());
            }
        }
        return null;
    }

    public static String mineSegment(String title, String userSep, String amountHint) {
        if (TextUtils.isEmpty(title) || containsChinese(title)) {
            return null;
        }
        String titleDigits = digitsOnly(title);
        if (titleDigits.isEmpty()) {
            return null;
        }
        if (titleAllMineEnabled()) {
            return titleDigits;
        }
        String collapsedAll = collapseConsecutiveDuplicateDigits(titleDigits);
        int sepIdx = separatedIndex(title, userSep == null ? "" : userSep);
        if (sepIdx > 0) {
            String before = title.substring(0, sepIdx);
            String after = title.substring(sepIdx + 1);
            if (!digitsOnly(before).isEmpty() && !digitsOnly(after).isEmpty()) {
                return digitsOnly(after);
            }
        }
        String amtDigits = digitsOnly(amountHint);
        String stripped = mineDigitsByStrippingAmountPrefix(titleDigits, amountHint);
        if (!TextUtils.isEmpty(stripped)) {
            if (amtDigits.length() == 1 && titleDigits.length() >= 4) {
                return collapsedAll.isEmpty() ? titleDigits : collapsedAll;
            }
            String strippedCollapsed = collapseConsecutiveDuplicateDigits(stripped);
            if (stripped.length() >= 2 && strippedCollapsed.length() == 1
                    && collapsedAll.length() >= 2 && collapsedAll.length() <= 5) {
                return collapsedAll;
            }
            return stripped;
        }
        return collapsedAll.isEmpty() ? titleDigits : collapsedAll;
    }

    public static int mineCount(String title, String userSep, String amountHint) {
        return digitsOnly(nullToEmpty(mineSegment(title, userSep, amountHint))).length();
    }

    public static Set<Integer> mineDigits(String title, String userSep, String amountHint) {
        String digits = digitsOnly(nullToEmpty(mineSegment(title, userSep, amountHint)));
        Set<Integer> set = new LinkedHashSet<>();
        for (int i = 0; i < digits.length(); i++) {
            set.add(digits.charAt(i) - '0');
        }
        return set;
    }

    public static boolean isCombinedGreeting(String title, String userSep, String amountHint) {
        if (TextUtils.isEmpty(title) || containsChinese(title)) {
            return false;
        }
        if (PLACEHOLDER_TITLES.contains(title.trim())) {
            return false;
        }
        return !digitsOnly(title).isEmpty();
    }

    public static boolean containsChinese(String title) {
        if (title == null) {
            return false;
        }
        for (int i = 0; i < title.length(); i++) {
            int code = title.charAt(i);
            if (code >= 0x4E00 && code <= 0x9FFF) {
                return true;
            }
        }
        return false;
    }

    public static boolean isCompensationPacketTitle(String title) {
        return containsChinese(title);
    }

    public static int lastDigitOfAmountYuan(double yuan) {
        if (yuan < 0) {
            return -1;
        }
        long fen = Math.round(yuan * 100.0);
        return (int) (fen % 10);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
