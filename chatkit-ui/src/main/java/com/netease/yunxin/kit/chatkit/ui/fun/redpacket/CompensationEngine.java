package com.netease.yunxin.kit.chatkit.ui.fun.redpacket;

import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.yaoxin.appbase.model.CustomMsgBean;
import com.yaoxin.appbase.model.NetData;
import com.yaoxin.appbase.model.RegisterBean;
import com.yaoxin.appbase.net.HttpUtil;
import com.yaoxin.appbase.utils.AESUtil;
import com.yaoxin.appbase.utils.DataUtil;
import com.yaoxin.appbase.utils.ToastUtils;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 自动赔付：拼手气中雷后，等齐雷再发专属红包给发包人（对齐 qiangbao 主路径）。
 */
public class CompensationEngine {

    private static final String TAG = "CompensationEngine";
    private static final double CHUNK_YUAN = 200.0;
    private static final long POLL_GAP_MS = 1200L;
    private static final long CLAIM_LIST_GAP_MS = 800L;
    private static final int MAX_POLL = 90;
    private static final int MAX_CLAIM_LIST_POLL = 12;

    private final RedPacketAutoConfig config;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Gson gson = new Gson();
    private final Map<String, Track> tracks = new HashMap<>();
    private final Set<String> compensatedIds = new LinkedHashSet<>();

    public CompensationEngine(RedPacketAutoConfig config) {
        this.config = config;
    }

    private static final class Track {
        String redPacketId;
        String groupId;
        String title;
        String toUserId;
        String sendName;
        Set<Integer> mineDigits = new HashSet<>();
        int mineCount;
        double faceYuan;
        int packetCount;
        final Set<Integer> appeared = new HashSet<>();
        boolean iHit;
        boolean scheduled;
        long createdAtMs = System.currentTimeMillis();
        int pollAttempt;
        /** 详情确认已抢完：记忆超时不再清 track */
        boolean packetFullyClaimed;
        /** 抢成功但领取名单尚未出现本人 */
        boolean awaitingClaimList;
        /** 已确认本人中雷，正在等抢完→齐雷；仅此时记忆超时才 Toast */
        boolean memoryWatchActive;
        /** 记忆监视起点（确认中雷时刻）；0 表示仍用 createdAtMs */
        long memoryWatchStartedAtMs;
        boolean memoryExpireVerifying;
    }

    /**
     * @param receiveCents 本人领取额（分）；接口未返回时可传 0，随后用详情名单补判
     */
    public void onGrabSuccess(RedPacketAttachUtil.ParsedRedPacket parsed,
                              String groupId,
                              long receiveCents) {
        if (!RedPacketFeature.AUTO_COMPENSATION) {
            return;
        }
        if (parsed == null || TextUtils.isEmpty(groupId) || TextUtils.isEmpty(parsed.redpacketId)) {
            return;
        }
        if (parsed.type != 23 || !TextUtils.isEmpty(parsed.toUserId)) {
            return;
        }
        String title = parsed.title == null ? "" : parsed.title;
        if (MineTitleParser.isCompensationPacketTitle(title)) {
            return;
        }
        if (!config.canRunCompensation(groupId)) {
            return;
        }
        synchronized (compensatedIds) {
            if (compensatedIds.contains(parsed.redpacketId)) {
                return;
            }
        }

        double faceYuan = parsed.amountCents > 0 ? parsed.amountCents / 100.0 : 0;
        String hint = config.amountHint(faceYuan);
        if (!MineTitleParser.isCombinedGreeting(title, "", hint)) {
            return;
        }
        Set<Integer> mines = MineTitleParser.mineDigits(title, "", hint);
        if (mines == null || mines.isEmpty()) {
            return;
        }
        int mineCount = MineTitleParser.mineCount(title, "", hint);

        Track track;
        synchronized (tracks) {
            track = tracks.get(parsed.redpacketId);
            if (track == null) {
                track = new Track();
                track.redPacketId = parsed.redpacketId;
                tracks.put(parsed.redpacketId, track);
            }
            if (track.scheduled) {
                return;
            }
            track.groupId = groupId;
            track.title = title;
            track.toUserId = parsed.fromUserId;
            track.sendName = parsed.sendName;
            track.mineDigits = new HashSet<>(mines);
            track.mineCount = mineCount;
            if (faceYuan > 0) {
                track.faceYuan = faceYuan;
            }
            if (parsed.totalNum > 0) {
                track.packetCount = parsed.totalNum;
            }
        }

        if (receiveCents > 0) {
            double receiveYuan = receiveCents / 100.0;
            int last = MineTitleParser.lastDigitOfAmountYuan(receiveYuan);
            if (last >= 0 && track.mineDigits.contains(last)) {
                track.iHit = true;
                track.awaitingClaimList = false;
                track.appeared.add(last);
                activateMemoryWatchIfNeeded(track);
            } else {
                // 确认未中雷：丢掉
                Log.i(TAG, "self miss rid=" + parsed.redpacketId + " last=" + last);
                removeTrack(parsed.redpacketId, true);
                return;
            }
        } else {
            // 抢成功但尚未知是否中雷：等详情名单
            track.awaitingClaimList = true;
        }

        pollDetail(track, 0);
    }

    private void pollDetail(Track track, int attempt) {
        if (track == null || track.scheduled) {
            return;
        }
        if (!track.iHit && !track.awaitingClaimList) {
            return;
        }
        if (isMemoryExpired(track)) {
            if (track.memoryWatchActive && track.iHit) {
                expireTrackAfterVerify(track);
            } else {
                Log.i(TAG, "memory expired rid=" + track.redPacketId);
                removeTrack(track.redPacketId, true);
            }
            return;
        }
        if (track.iHit && isComplete(track) && track.faceYuan > 0 && track.packetCount > 0) {
            if (trySchedule(track)) {
                return;
            }
        }
        if (!track.iHit && track.awaitingClaimList && attempt >= MAX_CLAIM_LIST_POLL) {
            Log.i(TAG, "claimList poll give up rid=" + track.redPacketId);
            removeTrack(track.redPacketId, true);
            return;
        }
        if (attempt > MAX_POLL) {
            removeTrack(track.redPacketId, true);
            return;
        }
        RegisterBean bean = new RegisterBean();
        bean.redpacketId = track.redPacketId;
        HttpUtil.apiW().red_redpacketDetail(bean).enqueue(new Callback<NetData>() {
            @Override
            public void onResponse(@NonNull Call<NetData> call, @NonNull Response<NetData> response) {
                if (!response.isSuccessful() || response.body() == null || response.body().code != 200) {
                    scheduleNextPoll(track, attempt);
                    return;
                }
                String raw = response.body().data == null ? null : response.body().data.toString();
                try {
                    if (raw != null) {
                        raw = AESUtil.aseDecrypt(raw);
                    }
                } catch (Exception e) {
                    scheduleNextPoll(track, attempt);
                    return;
                }
                CustomMsgBean detail;
                JsonObject detailJson = null;
                try {
                    detail = gson.fromJson(raw, CustomMsgBean.class);
                    if (raw != null) {
                        JsonElement el = JsonParser.parseString(raw);
                        if (el != null && el.isJsonObject()) {
                            detailJson = el.getAsJsonObject();
                        }
                    }
                } catch (Exception e) {
                    scheduleNextPoll(track, attempt);
                    return;
                }
                boolean confirmed = applyDetail(track, detail, detailJson);
                if (trySchedule(track)) {
                    return;
                }
                // 仅在详情名单已出现本人、且确认未中雷时丢弃；名单未写入时继续轮询
                if (confirmed && !track.iHit) {
                    removeTrack(track.redPacketId, true);
                    return;
                }
                scheduleNextPoll(track, attempt);
            }

            @Override
            public void onFailure(@NonNull Call<NetData> call, @NonNull Throwable t) {
                scheduleNextPoll(track, attempt);
            }
        });
    }

    private void scheduleNextPoll(Track track, int attempt) {
        if (track.scheduled) {
            return;
        }
        long gap = (!track.iHit && track.awaitingClaimList) ? CLAIM_LIST_GAP_MS : POLL_GAP_MS;
        mainHandler.postDelayed(() -> {
            Track t;
            synchronized (tracks) {
                t = tracks.get(track.redPacketId);
            }
            if (t == null || t.scheduled) {
                return;
            }
            if (!t.iHit && !t.awaitingClaimList) {
                return;
            }
            if (isMemoryExpired(t)) {
                if (t.memoryWatchActive && t.iHit) {
                    expireTrackAfterVerify(t);
                } else {
                    removeTrack(t.redPacketId, true);
                }
                return;
            }
            pollDetail(t, attempt + 1);
        }, gap);
    }

    /** @return true 详情领取名单里已出现本人 */
    private boolean applyDetail(Track track, CustomMsgBean detail, @Nullable JsonObject detailJson) {
        if (detail == null) {
            return false;
        }
        // 本金：优先 sendAmount（分）
        long faceCents = parseFen(firstNonEmpty(detail.sendAmount, detail.amount));
        if (faceCents > 0) {
            track.faceYuan = faceCents / 100.0;
        }
        int pkt = 0;
        try {
            if (!TextUtils.isEmpty(detail.totalNum)) {
                pkt = Integer.parseInt(detail.totalNum.trim());
            }
        } catch (Exception ignored) {
        }
        if (pkt <= 0 && detail.num > 0) {
            pkt = detail.num;
        }
        if (pkt > 0) {
            track.packetCount = pkt;
        }
        if (TextUtils.isEmpty(track.toUserId)) {
            track.toUserId = firstNonEmpty(detail.fromUserId, detail.sendId);
        }
        if (TextUtils.isEmpty(track.sendName)) {
            track.sendName = detail.sendName;
        }

        List<CustomMsgBean> vos = detail.vos;
        int listCount = vos == null ? 0 : vos.size();
        if (!track.packetFullyClaimed
                && isPacketFullyClaimed(detail, detailJson, listCount, track.packetCount)) {
            track.packetFullyClaimed = true;
            Log.i(TAG, "packetFullyClaimed rid=" + track.redPacketId
                    + " pkt=" + track.packetCount + " list=" + listCount);
        }

        if (vos == null || vos.isEmpty()) {
            return false;
        }
        String myId = DataUtil.getUserid();
        boolean selfInList = false;
        boolean selfHit = false;
        Set<Integer> nextAppeared = new HashSet<>();
        for (CustomMsgBean row : vos) {
            if (row == null) {
                continue;
            }
            long rowFen = parseFen(firstNonEmpty(row.reciveAmount, row.amount));
            if (rowFen <= 0) {
                continue;
            }
            int last = MineTitleParser.lastDigitOfAmountYuan(rowFen / 100.0);
            if (last >= 0 && track.mineDigits.contains(last)) {
                nextAppeared.add(last);
            }
            if (!TextUtils.isEmpty(myId) && myId.equals(row.userId)) {
                selfInList = true;
                if (last >= 0 && track.mineDigits.contains(last)) {
                    selfHit = true;
                }
            }
        }
        // 合并已出现的雷点，避免名单尚未写入本人时把抢包瞬间记下的尾数清掉
        track.appeared.addAll(nextAppeared);
        if (selfInList) {
            track.awaitingClaimList = false;
            track.iHit = selfHit;
            if (selfHit) {
                activateMemoryWatchIfNeeded(track);
            }
        }
        return selfInList;
    }

    /** @return true 已排程赔付 */
    private boolean trySchedule(Track track) {
        if (track.scheduled || !track.iHit) {
            return false;
        }
        if (track.faceYuan <= 0) {
            Log.i(TAG, "wait face rid=" + track.redPacketId);
            return false;
        }
        if (track.packetCount <= 0) {
            Log.i(TAG, "wait pkt rid=" + track.redPacketId);
            return false;
        }
        if (isMemoryExpired(track)) {
            if (track.memoryWatchActive && track.iHit) {
                expireTrackAfterVerify(track);
            } else {
                removeTrack(track.redPacketId, true);
            }
            return false;
        }
        if (!isComplete(track)) {
            Log.i(TAG, "wait 齐雷 appeared=" + track.appeared + " mines=" + track.mineDigits);
            return false;
        }

        int pkt = track.packetCount;
        if (pkt < 5 || pkt > 11) {
            Log.i(TAG, "pkt out of matrix range pkt=" + pkt);
            mainHandler.post(() -> ToastUtils.toastMsg("红包数不符合雷包"));
            removeTrack(track.redPacketId, true);
            return true;
        }
        if (shouldSkipPacketCount(pkt)) {
            removeTrack(track.redPacketId, true);
            return true;
        }
        // A=B 打折后再判「不赔金额以上」
        double face = config.mapDiscount(track.faceYuan);
        String skipAbove = config.getSkipAmountAbove();
        if (!TextUtils.isEmpty(skipAbove)) {
            try {
                if (face > Double.parseDouble(skipAbove.trim())) {
                    removeTrack(track.redPacketId, true);
                    return true;
                }
            } catch (Exception ignored) {
            }
        }

        double factor = 1.0;
        if (track.mineCount >= 1) {
            String multi = config.getCompensationMultiplier(
                    pkt, Math.min(track.mineCount, 5));
            if (!TextUtils.isEmpty(multi)) {
                try {
                    double m = Double.parseDouble(multi);
                    if (m <= 0) {
                        removeTrack(track.redPacketId, true);
                        return true;
                    }
                    factor = m;
                } catch (Exception ignored) {
                }
            }
        }

        if (TextUtils.isEmpty(track.toUserId) || TextUtils.isEmpty(track.groupId)) {
            removeTrack(track.redPacketId, true);
            return true;
        }

        synchronized (compensatedIds) {
            if (compensatedIds.contains(track.redPacketId)) {
                removeTrack(track.redPacketId, false);
                return true;
            }
            compensatedIds.add(track.redPacketId);
            while (compensatedIds.size() > 500) {
                compensatedIds.remove(compensatedIds.iterator().next());
            }
        }
        track.scheduled = true;
        double pay = face * factor;
        String bless = buildTitle(track);
        long delayMs = config.getCompensationDelaySec() * 1000L;
        Log.i(TAG, "READY pay=" + pay + " rid=" + track.redPacketId + " pkt=" + track.packetCount);
        String rid = track.redPacketId;
        String gid = track.groupId;
        String to = track.toUserId;
        mainHandler.postDelayed(
                () -> sendExclusive(pay, gid, to, bless, config.getCompensationPassword(), rid),
                Math.max(0, delayMs));
        synchronized (tracks) {
            tracks.remove(rid);
        }
        return true;
    }

    private boolean isComplete(Track track) {
        return track.mineDigits.isEmpty() || track.appeared.containsAll(track.mineDigits);
    }

    private void activateMemoryWatchIfNeeded(Track track) {
        if (track.memoryWatchActive || !track.iHit) {
            return;
        }
        track.memoryWatchActive = true;
        track.memoryWatchStartedAtMs = System.currentTimeMillis();
        Log.i(TAG, "memoryWatch start rid=" + track.redPacketId
                + " sec=" + config.getMemoryTimeSec());
    }

    private boolean isMemoryExpired(Track track) {
        int sec = config.getMemoryTimeSec();
        if (sec <= 0) {
            return false;
        }
        // 已抢完：不再受记忆时间限制（抢完后继续齐雷赔付）
        if (track.packetFullyClaimed) {
            return false;
        }
        return memoryAgeMs(track) > sec * 1000L;
    }

    private long memoryAgeMs(Track track) {
        long start = track.memoryWatchStartedAtMs > 0
                ? track.memoryWatchStartedAtMs
                : track.createdAtMs;
        return System.currentTimeMillis() - start;
    }

    /** 过期前再拉一次详情：时限内其实已抢完 → 继续齐雷；仍未抢完才 Toast */
    private void expireTrackAfterVerify(Track track) {
        if (TextUtils.isEmpty(track.redPacketId)) {
            return;
        }
        if (track.packetFullyClaimed || track.memoryExpireVerifying) {
            return;
        }
        track.memoryExpireVerifying = true;
        String rid = track.redPacketId;
        RegisterBean bean = new RegisterBean();
        bean.redpacketId = rid;
        HttpUtil.apiW().red_redpacketDetail(bean).enqueue(new Callback<NetData>() {
            @Override
            public void onResponse(@NonNull Call<NetData> call, @NonNull Response<NetData> response) {
                Track t;
                synchronized (tracks) {
                    t = tracks.get(rid);
                }
                if (t == null) {
                    return;
                }
                t.memoryExpireVerifying = false;
                if (response.isSuccessful() && response.body() != null && response.body().code == 200) {
                    String raw = response.body().data == null ? null : response.body().data.toString();
                    try {
                        if (raw != null) {
                            raw = AESUtil.aseDecrypt(raw);
                        }
                        CustomMsgBean detail = gson.fromJson(raw, CustomMsgBean.class);
                        JsonObject detailJson = null;
                        if (raw != null) {
                            JsonElement el = JsonParser.parseString(raw);
                            if (el != null && el.isJsonObject()) {
                                detailJson = el.getAsJsonObject();
                            }
                        }
                        applyDetail(t, detail, detailJson);
                    } catch (Exception ignored) {
                    }
                }
                if (t.packetFullyClaimed) {
                    Log.i(TAG, "memoryExpire abort 复核已抢完 rid=" + rid);
                    if (!trySchedule(t)) {
                        pollDetail(t, 0);
                    }
                    return;
                }
                expireTrack(t);
            }

            @Override
            public void onFailure(@NonNull Call<NetData> call, @NonNull Throwable th) {
                Track t;
                synchronized (tracks) {
                    t = tracks.get(rid);
                }
                if (t == null) {
                    return;
                }
                t.memoryExpireVerifying = false;
                expireTrack(t);
            }
        });
    }

    private void expireTrack(Track track) {
        boolean toast = track.memoryWatchActive && track.iHit && !track.packetFullyClaimed;
        String rid = track.redPacketId;
        removeTrack(rid, true);
        if (toast) {
            Log.i(TAG, "memoryExpire toast 未抢完 rid=" + rid);
            mainHandler.post(() -> ToastUtils.toastMsg("已过记忆时间"));
        } else {
            Log.i(TAG, "memoryExpire silent rid=" + rid);
        }
    }

    private boolean isPacketFullyClaimed(@Nullable CustomMsgBean detail,
                                         @Nullable JsonObject data,
                                         int listCount,
                                         int packetCount) {
        if (detail != null && !TextUtils.isEmpty(detail.lootAll)) {
            return true;
        }
        if (data != null) {
            String[] remainKeys = {
                    "remain", "remainNum", "remainCount", "leftNum", "leftCount",
                    "surplus", "unclaimedNum", "unReceiveNum", "residueCount", "residue"
            };
            for (String k : remainKeys) {
                Integer v = optInt(data, k);
                if (v != null && v == 0 && (listCount > 0 || packetCount > 0)) {
                    return true;
                }
            }
            String[] recvKeys = {
                    "receiveNum", "reciveNum", "receiveCount", "reciveCount",
                    "grabbedNum", "grabCount", "receivedCount", "alreadyCount"
            };
            int recv = -1;
            for (String k : recvKeys) {
                Integer v = optInt(data, k);
                if (v != null) {
                    recv = v;
                    break;
                }
            }
            int total = packetCount;
            if (total <= 0 && detail != null && !TextUtils.isEmpty(detail.totalNum)) {
                try {
                    total = Integer.parseInt(detail.totalNum.trim());
                } catch (Exception ignored) {
                }
            }
            if (total > 0 && recv >= total) {
                return true;
            }
            if (total > 0 && listCount >= total) {
                return true;
            }
        } else if (packetCount > 0 && listCount >= packetCount) {
            return true;
        }
        return false;
    }

    @Nullable
    private static Integer optInt(JsonObject data, String key) {
        if (data == null || !data.has(key) || data.get(key).isJsonNull()) {
            return null;
        }
        try {
            JsonElement el = data.get(key);
            if (el.isJsonPrimitive()) {
                if (el.getAsJsonPrimitive().isNumber()) {
                    return el.getAsInt();
                }
                String s = el.getAsString();
                if (!TextUtils.isEmpty(s)) {
                    return Integer.parseInt(s.trim());
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private boolean shouldSkipPacketCount(int pkt) {
        String raw = config.getSkipPacketCount();
        if (TextUtils.isEmpty(raw)) {
            return false;
        }
        for (String part : raw.replace('，', ',').split("[,/\\s]+")) {
            if (TextUtils.isEmpty(part)) {
                continue;
            }
            try {
                if (Integer.parseInt(part.trim()) == pkt) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    private String buildTitle(Track track) {
        if (config.isHideCompensationBlessing()) {
            return "";
        }
        String hint = config.amountHint(track.faceYuan);
        String mine = MineTitleParser.mineSegment(track.title, "", hint);
        String digits = mine == null ? "" : MineTitleParser.digitsOnly(mine);
        if (!TextUtils.isEmpty(digits)) {
            return "赔付" + digits;
        }
        if (!TextUtils.isEmpty(track.sendName) && !track.sendName.matches("\\d+")) {
            return "赔付" + track.sendName;
        }
        return "赔付";
    }

    private void sendExclusive(double amountYuan, String groupId, String toUserId,
                               String title, String password, String trackId) {
        if (!config.canRunCompensation(groupId)) {
            // 发失败允许同 rid 再排（清锁）
            synchronized (compensatedIds) {
                compensatedIds.remove(trackId);
            }
            return;
        }
        if (amountYuan <= 0.0001 || TextUtils.isEmpty(toUserId) || TextUtils.isEmpty(password)) {
            synchronized (compensatedIds) {
                compensatedIds.remove(trackId);
            }
            return;
        }
        double sendYuan = Math.min(amountYuan, CHUNK_YUAN);
        double remain = amountYuan > CHUNK_YUAN ? amountYuan - CHUNK_YUAN : 0;
        int amountCents = (int) Math.round(sendYuan * 100);

        RegisterBean bean = new RegisterBean();
        bean.groupId = groupId;
        bean.toUserId = toUserId;
        bean.amount = amountCents;
        bean.title = title;
        bean.password = password;
        bean.tradePassword = password;
        bean.num = 1;

        Log.i(TAG, "POST exclusive money=" + sendYuan + " remain=" + remain);
        HttpUtil.apiW().red_sendExclusiveRedPacket(bean).enqueue(new Callback<NetData>() {
            @Override
            public void onResponse(@NonNull Call<NetData> call, @NonNull Response<NetData> response) {
                if (!response.isSuccessful() || response.body() == null || response.body().code != 200) {
                    Log.w(TAG, "compensation FAIL");
                    synchronized (compensatedIds) {
                        compensatedIds.remove(trackId);
                    }
                    return;
                }
                if (remain > 0.0001) {
                    mainHandler.postDelayed(
                            () -> sendExclusive(remain, groupId, toUserId, title, password, trackId),
                            1000);
                }
            }

            @Override
            public void onFailure(@NonNull Call<NetData> call, @NonNull Throwable t) {
                Log.w(TAG, "compensation FAIL net");
                synchronized (compensatedIds) {
                    compensatedIds.remove(trackId);
                }
            }
        });
    }

    /**
     * @param releaseLock true=未成功发出，允许同一 rid 再排程
     */
    private void removeTrack(String rid, boolean releaseLock) {
        synchronized (tracks) {
            tracks.remove(rid);
        }
        if (releaseLock) {
            synchronized (compensatedIds) {
                compensatedIds.remove(rid);
            }
        }
    }

    private static long parseFen(String s) {
        if (TextUtils.isEmpty(s)) {
            return 0;
        }
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            try {
                return Math.round(Double.parseDouble(s.trim()) * 100);
            } catch (Exception ignored) {
                return 0;
            }
        }
    }

    private static String firstNonEmpty(String... values) {
        if (values == null) {
            return "";
        }
        for (String v : values) {
            if (!TextUtils.isEmpty(v)) {
                return v;
            }
        }
        return "";
    }
}
