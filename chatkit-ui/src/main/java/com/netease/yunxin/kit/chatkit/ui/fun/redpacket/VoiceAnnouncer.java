package com.netease.yunxin.kit.chatkit.ui.fun.redpacket;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.os.Build;
import android.util.Log;

import com.yaoxin.appbase.utils.AppProxy;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 红包语音播报：内置 WAV 片段拼接（对齐 qiangbao QbVoiceAlert，不依赖系统 TTS）。
 * assets/qb_voice/ 下 qiangdao / lingzhuanshu / 数字等片段。
 */
public class VoiceAnnouncer {

    private static final String TAG = "VoiceAnnouncer";
    private static final String ASSET_DIR = "qb_voice";
    private static final int PACK = 3;
    private static final int SAMPLE_RATE = 22050;
    private static final float PLAYBACK_SPEED = 1.25f;

    /** 普通抢到 */
    public static final int KIND_LUCKY = 0;
    /** 私聊 */
    public static final int KIND_P2P = 22;
    /** 专属 */
    public static final int KIND_EXCLUSIVE = 23;

    private static VoiceAnnouncer instance;

    private final Object lock = new Object();
    private final AtomicInteger gen = new AtomicInteger(0);
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "rp-voice");
        t.setDaemon(true);
        return t;
    });

    private MediaPlayer player;
    private volatile boolean warmed;
    private Context appCtx;

    private VoiceAnnouncer() {
        Context ctx = AppProxy.getInstance().getContext();
        if (ctx != null) {
            appCtx = ctx.getApplicationContext();
            warmUp();
        }
    }

    public static synchronized VoiceAnnouncer get() {
        if (instance == null) {
            instance = new VoiceAnnouncer();
        }
        return instance;
    }

    public void warmUp() {
        if (appCtx == null || warmed) {
            return;
        }
        final Context app = appCtx;
        io.execute(() -> {
            synchronized (lock) {
                if (warmed) {
                    return;
                }
                ensureCache(app);
                warmed = true;
                Log.i(TAG, "warmUp ok");
            }
        });
    }

    /** 专属红包领取播报（金额单位：分） */
    public void announceExclusive(long amountCents) {
        announce(KIND_EXCLUSIVE, amountCents);
    }

    /**
     * @param kind {@link #KIND_LUCKY} / {@link #KIND_P2P} / {@link #KIND_EXCLUSIVE}
     * @param amountCents 领取金额（分）
     */
    public void announce(int kind, long amountCents) {
        RedPacketAutoConfig config = new RedPacketAutoConfig();
        if (!config.isVoiceAnnounceEnabled()) {
            return;
        }
        if (appCtx == null) {
            return;
        }
        final Context app = appCtx;
        final double yuan = amountCents > 0 ? amountCents / 100.0 : 0;
        if (yuan <= 0) {
            return;
        }
        final int myGen = gen.incrementAndGet();
        io.execute(() -> {
            try {
                playLocked(app, kind, yuan, myGen);
            } catch (Throwable t) {
                Log.w(TAG, "play fail: " + t.getMessage(), t);
            }
        });
    }

    private void playLocked(Context app, int kind, double yuan, int myGen) throws Exception {
        if (myGen != gen.get()) {
            return;
        }
        ensureCache(app);
        List<String> clips = buildClips(kind, yuan);
        if (clips.isEmpty()) {
            return;
        }
        ByteArrayOutputStream pcm = new ByteArrayOutputStream(64 * 1024);
        for (String name : clips) {
            if (myGen != gen.get()) {
                return;
            }
            byte[] bytes = loadPcm(app, name);
            if (bytes == null) {
                Log.w(TAG, "missing clip=" + name);
                return;
            }
            pcm.write(bytes);
        }
        File outFile = new File(cacheDir(app), "speak_" + myGen + ".wav");
        writeWav(outFile, pcm.toByteArray());
        if (myGen != gen.get()) {
            //noinspection ResultOfMethodCallIgnored
            outFile.delete();
            return;
        }
        playFile(app, outFile, myGen);
    }

    private static List<String> buildClips(int kind, double yuan) {
        String prefix;
        if (kind == KIND_P2P) {
            prefix = "lingsiliao";
        } else if (kind == KIND_EXCLUSIVE) {
            prefix = "lingzhuanshu";
        } else {
            prefix = "qiangdao";
        }
        String amount = String.format(Locale.US, "%.2f", yuan);
        List<String> out = new ArrayList<>(12);
        out.add(prefix);
        for (int i = 0; i < amount.length(); i++) {
            char ch = amount.charAt(i);
            if (ch == '.') {
                out.add("dian");
            } else if (ch >= '0' && ch <= '9') {
                out.add("d" + ch);
            }
        }
        out.add("yuan");
        return out;
    }

    private void playFile(Context app, File file, int myGen) {
        synchronized (lock) {
            stopPlayerLocked();
            if (myGen != gen.get()) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
                return;
            }
            MediaPlayer mp = new MediaPlayer();
            player = mp;
            try {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                mp.setAudioAttributes(attrs);
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
                    //noinspection deprecation
                    mp.setAudioStreamType(AudioManager.STREAM_NOTIFICATION);
                }
                mp.setDataSource(file.getAbsolutePath());
                mp.setOnCompletionListener(m -> {
                    synchronized (lock) {
                        if (player == m) {
                            try {
                                m.release();
                            } catch (Exception ignored) {
                            }
                            player = null;
                        }
                    }
                    //noinspection ResultOfMethodCallIgnored
                    file.delete();
                });
                mp.setOnErrorListener((m, what, extra) -> {
                    Log.w(TAG, "MediaPlayer error what=" + what + " extra=" + extra);
                    synchronized (lock) {
                        if (player == m) {
                            try {
                                m.release();
                            } catch (Exception ignored) {
                            }
                            player = null;
                        }
                    }
                    //noinspection ResultOfMethodCallIgnored
                    file.delete();
                    return true;
                });
                mp.prepare();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    try {
                        mp.setPlaybackParams(new PlaybackParams().setSpeed(PLAYBACK_SPEED));
                    } catch (Exception ignored) {
                    }
                }
                if (myGen != gen.get()) {
                    stopPlayerLocked();
                    //noinspection ResultOfMethodCallIgnored
                    file.delete();
                    return;
                }
                mp.start();
                Log.i(TAG, "playing " + file.getName() + " gen=" + myGen);
            } catch (Throwable t) {
                Log.w(TAG, "start fail: " + t.getMessage());
                try {
                    mp.release();
                } catch (Exception ignored) {
                }
                if (player == mp) {
                    player = null;
                }
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        }
    }

    private void stopPlayerLocked() {
        MediaPlayer p = player;
        if (p == null) {
            return;
        }
        player = null;
        try {
            if (p.isPlaying()) {
                p.stop();
            }
        } catch (Exception ignored) {
        }
        try {
            p.release();
        } catch (Exception ignored) {
        }
    }

    private static File cacheDir(Context app) {
        File dir = new File(app.getCacheDir(), "qb_voice_p" + PACK);
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return dir;
    }

    private void ensureCache(Context app) {
        File dir = cacheDir(app);
        String[] names = {
                "qiangdao", "lingsiliao", "lingzhuanshu", "lingzhuanzhang", "dian", "yuan",
                "d0", "d1", "d2", "d3", "d4", "d5", "d6", "d7", "d8", "d9",
        };
        for (String name : names) {
            File dest = new File(dir, name + ".wav");
            if (dest.length() > 44) {
                continue;
            }
            copyAsset(app, name, dest);
        }
        File[] old = app.getCacheDir().listFiles();
        if (old != null) {
            for (File f : old) {
                if (f.isDirectory() && f.getName().startsWith("qb_voice") && !f.getName().equals(dir.getName())) {
                    deleteRecursively(f);
                }
            }
        }
    }

    private static void copyAsset(Context app, String name, File dest) {
        String assetPath = ASSET_DIR + "/" + name + ".wav";
        try (InputStream input = app.getAssets().open(assetPath);
             FileOutputStream output = new FileOutputStream(dest)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = input.read(buf)) > 0) {
                output.write(buf, 0, n);
            }
        } catch (Throwable t) {
            Log.w(TAG, "asset missing " + assetPath);
        }
    }

    private byte[] loadPcm(Context app, String name) {
        File f = new File(cacheDir(app), name + ".wav");
        if (!f.isFile() || f.length() < 44) {
            copyAsset(app, name, f);
        }
        if (!f.isFile() || f.length() < 44) {
            return null;
        }
        try {
            byte[] all = readAll(f);
            Integer dataOffset = findDataOffset(all);
            if (dataOffset == null) {
                return null;
            }
            byte[] pcm = new byte[all.length - dataOffset];
            System.arraycopy(all, dataOffset, pcm, 0, pcm.length);
            return pcm;
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] readAll(File f) throws Exception {
        long len = f.length();
        byte[] all = new byte[(int) len];
        try (InputStream in = new java.io.FileInputStream(f)) {
            int off = 0;
            while (off < all.length) {
                int n = in.read(all, off, all.length - off);
                if (n < 0) {
                    break;
                }
                off += n;
            }
        }
        return all;
    }

    private static Integer findDataOffset(byte[] wav) {
        if (wav.length < 44) {
            return null;
        }
        int i = 12;
        while (i + 8 <= wav.length) {
            String id = new String(wav, i, 4, java.nio.charset.StandardCharsets.US_ASCII);
            int size = ByteBuffer.wrap(wav, i + 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
            if ("data".equals(id)) {
                return i + 8;
            }
            int next = i + 8 + size;
            if (next <= i || next > wav.length) {
                break;
            }
            i = next;
        }
        return wav.length > 44 ? 44 : null;
    }

    private static void writeWav(File file, byte[] pcm) throws Exception {
        int channels = 1;
        int bits = 16;
        int byteRate = SAMPLE_RATE * channels * bits / 8;
        int blockAlign = channels * bits / 8;
        int dataSize = pcm.length;
        int total = 36 + dataSize;
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write("RIFF".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            writeIntLE(out, total);
            out.write("WAVE".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            out.write("fmt ".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            writeIntLE(out, 16);
            writeShortLE(out, 1);
            writeShortLE(out, channels);
            writeIntLE(out, SAMPLE_RATE);
            writeIntLE(out, byteRate);
            writeShortLE(out, blockAlign);
            writeShortLE(out, bits);
            out.write("data".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            writeIntLE(out, dataSize);
            out.write(pcm);
        }
    }

    private static void writeIntLE(FileOutputStream out, int v) throws Exception {
        out.write(v & 0xff);
        out.write((v >> 8) & 0xff);
        out.write((v >> 16) & 0xff);
        out.write((v >> 24) & 0xff);
    }

    private static void writeShortLE(FileOutputStream out, int v) throws Exception {
        out.write(v & 0xff);
        out.write((v >> 8) & 0xff);
    }

    private static void deleteRecursively(File f) {
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) {
                    deleteRecursively(c);
                }
            }
        }
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
