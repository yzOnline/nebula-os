package com.nebula.nebulaos;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.media.MediaPlayer;
import android.net.Uri;
import android.view.Surface;
import android.view.TextureView;
import android.widget.VideoView;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.view.WindowManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class MainActivity extends Activity {
    private NebulaView desk;
    private EditText note;
    private EditText search;
    private EditText accName, accPass, pw;
    private EditText card;
    private WebView web;
    private VideoView animVideo;
    private TextureView wallTexture;
    private MediaPlayer wallPlayer;
    private int pendingWallEngine = -1;
    private boolean wallSurfaceReady = false;
    private int wallVideoW = 1280, wallVideoH = 720;
    private BootOverlay animOverlay;
    private boolean animPlaying = false;
    private boolean skipVideoThisBoot = false;
    private int animMode = 0;
    private long animDuration = 7000;
    private final Handler animHandler = new Handler(Looper.getMainLooper());
    private final Runnable animWatchdog = () -> { if (animPlaying) endAnim(false); };


    static final int REQ_CAMERA = 77;
    static boolean nativeReady = false;
    static {
        try { System.loadLibrary("nebula"); nativeReady = true; }
        catch (Throwable t) { nativeReady = false; }
    }
    public static native String nativeInfo();
    public static native String nativeAbi();
    public static native long nativeBench(int n);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root = new FrameLayout(this);
        try {
            android.content.SharedPreferences guard = getSharedPreferences("nebula_boot", 0);
            skipVideoThisBoot = guard.getBoolean("boot_in_progress", false);
            guard.edit().putBoolean("boot_in_progress", false).apply();
        } catch (Throwable ignored) {}
        desk = new NebulaView(this);
        root.addView(desk, new FrameLayout.LayoutParams(-1, -1));
        new Thread(() -> {
            try {
                PythonBridge.init(getApplicationContext());
            } catch (Throwable t) {
                android.util.Log.w("NebulaPython", "Python 初始化失败", t);
            }
            runOnUiThread(() -> {
                if (desk != null) desk.refreshPython();
            });
        }, "NebulaPythonInit").start();

        wallTexture = new TextureView(this);
        wallTexture.setOpaque(false);
        wallTexture.setClickable(false);
        root.addView(wallTexture, 0, new FrameLayout.LayoutParams(-1, -1));
        wallTexture.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            public void onSurfaceTextureAvailable(android.graphics.SurfaceTexture st, int w, int h) {
                wallSurfaceReady = true;
                updateWallTransform();
                if (pendingWallEngine >= 0) {
                    int e = pendingWallEngine; pendingWallEngine = -1;
                    applyEngine(e);
                }
            }
            public void onSurfaceTextureSizeChanged(android.graphics.SurfaceTexture st, int w, int h) {}
            public boolean onSurfaceTextureDestroyed(android.graphics.SurfaceTexture st) {
                wallSurfaceReady = false;
                stopWallVideo();
                return true;
            }
            public void onSurfaceTextureUpdated(android.graphics.SurfaceTexture st) {}
        });

        animVideo = new VideoView(this);
        animVideo.setBackgroundColor(Color.TRANSPARENT);
        animVideo.setVisibility(View.GONE);
        root.addView(animVideo, new FrameLayout.LayoutParams(-1, -1));

        animOverlay = new BootOverlay(this);
        animOverlay.setVisibility(View.GONE);
        animOverlay.setClickable(true);
        animOverlay.setOnClickListener(v -> { if (animPlaying && animMode == 0) skipAnim(); });
        root.addView(animOverlay, new FrameLayout.LayoutParams(-1, -1));

        note = new EditText(this);
        note.setBackgroundColor(0xFF0C1420);
        note.setTextColor(0xFFE7ECF4);
        note.setHintTextColor(0xFF7C8798);
        note.setHint("在此输入笔记…");
        note.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        note.setTextSize(15f);
        note.setPadding(18, 18, 18, 18);
        note.setVisibility(View.GONE);
        root.addView(note, new FrameLayout.LayoutParams(1, 1));

        search = new EditText(this);
        search.setBackgroundColor(0xFF0E1A2C);
        search.setTextColor(0xFFEAF2FF);
        search.setHintTextColor(0xFF7C8798);
        search.setHint("搜索应用与文件…");
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        search.setSingleLine(true);
        search.setTextSize(14f);
        search.setPadding(16, 10, 16, 10);
        search.setVisibility(View.GONE);
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void afterTextChanged(android.text.Editable e) { desk.setSearchQuery(e.toString()); }
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {}
        });
        root.addView(search, new FrameLayout.LayoutParams(1, 1));

        accName = new EditText(this);
        accName.setBackgroundColor(0xFF0E1A2C);
        accName.setTextColor(0xFFEAF2FF);
        accName.setHintTextColor(0xFF7C8798);
        accName.setHint("用户名");
        accName.setInputType(InputType.TYPE_CLASS_TEXT);
        accName.setSingleLine(true);
        accName.setTextSize(14f);
        accName.setPadding(16, 10, 16, 10);
        accName.setVisibility(View.GONE);
        root.addView(accName, new FrameLayout.LayoutParams(1, 1));

        accPass = new EditText(this);
        accPass.setBackgroundColor(0xFF0E1A2C);
        accPass.setTextColor(0xFFEAF2FF);
        accPass.setHintTextColor(0xFF7C8798);
        accPass.setHint("密码（留空表示不修改）");
        accPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        accPass.setSingleLine(true);
        accPass.setTextSize(14f);
        accPass.setPadding(16, 10, 16, 10);
        accPass.setVisibility(View.GONE);
        root.addView(accPass, new FrameLayout.LayoutParams(1, 1));

        pw = new EditText(this);
        pw.setBackgroundColor(0xCC0E1A2C);
        pw.setTextColor(0xFFEAF2FF);
        pw.setHintTextColor(0xFF7C8798);
        pw.setHint("输入登录密码");
        pw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pw.setSingleLine(true);
        pw.setTextSize(14f);
        pw.setPadding(16, 10, 16, 10);
        pw.setVisibility(View.GONE);
        root.addView(pw, new FrameLayout.LayoutParams(1, 1));

        card = new EditText(this);
        card.setBackgroundColor(0xFF0B1526);
        card.setTextColor(0xFFEAF2FF);
        card.setHintTextColor(0xFF7C8798);
        card.setHint("输入卡密，如 NEB-APP-MUSIC");
        card.setInputType(InputType.TYPE_CLASS_TEXT);
        card.setTextSize(13f);
        card.setSingleLine(true);
        card.setPadding(16, 10, 16, 10);
        card.setVisibility(View.GONE);
        root.addView(card, new FrameLayout.LayoutParams(1, 1));

        web = new WebView(this);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                if (url == null) return true;
                if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("about:")) return false;
                return true; // 拦截 baiduboxapp://、intent:// 等唤起 App 的 scheme
            }
        });
        web.setBackgroundColor(0xFF0C1420);
        web.setVerticalScrollBarEnabled(true);
        web.setHorizontalScrollBarEnabled(false);
        web.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        web.setVisibility(View.GONE);
        web.loadUrl("https://www.bing.com/");
        root.addView(web, new FrameLayout.LayoutParams(1, 1));

        desk.attachNote(note);
        desk.attachSearch(search);
        desk.attachAccount(accName, accPass);
        desk.attachPassword(pw);
        desk.attachCard(card);
        desk.attachWeb(web);
        desk.setCameraLauncher(this::fireCamera);
        desk.setAvatarLauncher(this::pickAvatar);
        desk.setAnimPlayers(this::playBootAnim, this::playShutAnim);
        desk.setAnimSkip(this::skipAnim);
        desk.setDeskEntered(() -> applyEngine(desk.engineIndex()));
        setContentView(root);
        hideSystemUi();
    }

    private int wallRawFor(int engine) {
        if (engine == 1) return R.raw.engine_mid_a;
        if (engine == 2) return R.raw.engine_mid_b;
        if (engine == 3) return R.raw.engine_high_a;
        if (engine == 4) return R.raw.engine_high_b;
        return 0;
    }

    void applyEngine(int engine) {
        if (desk == null) return;
        boolean dynamic = engine >= 1 && engine <= 4;
        desk.setWallpaperVideoMode(dynamic);
        if (!dynamic) {
            pendingWallEngine = -1;
            stopWallVideo();
            desk.ensureStaticWall();
            return;
        }
        scheduleIconArt(engine);
        if (desk.state != NebulaView.ST_DESK) { pendingWallEngine = engine; return; }
        if (wallTexture == null || !wallSurfaceReady || wallTexture.getSurfaceTexture() == null) {
            pendingWallEngine = engine;
            return;
        }
        startWallVideo(engine);
    }

    private void scheduleIconArt(int engine) {
        if (desk == null || engine < 3) return;
        desk.postDelayed(() -> {
            if (desk.engineIndex() == engine) {
                try { desk.loadIconArt(); } catch (Throwable ignored) {}
                desk.invalidate();
            }
        }, 220);
    }

    private void startWallVideo(int engine) {
        stopWallVideo();
        int raw = wallRawFor(engine);
        if (raw == 0) return;
        MediaPlayer mp = null;
        try {
            mp = MediaPlayer.create(this, raw);
            if (mp == null) throw new IllegalStateException("MediaPlayer.create null");
            mp.setLooping(true);
            mp.setVolume(0f, 0f);
            mp.setSurface(new Surface(wallTexture.getSurfaceTexture()));
            final MediaPlayer fmp = mp;
            mp.setOnVideoSizeChangedListener((m, vw, vh) -> {
                if (vw > 0 && vh > 0) {
                    wallVideoW = vw; wallVideoH = vh;
                    updateWallTransform();
                }
            });
            mp.setOnErrorListener((m, what, extra) -> {
                fallbackWall(engine, "动态壁纸解码失败");
                return true;
            });
            mp.start();
            wallPlayer = mp;
            pendingWallEngine = -1;
        } catch (Throwable t) {
            if (mp != null) { try { mp.release(); } catch (Throwable ignored) {} }
            fallbackWall(engine, "动态壁纸启动失败");
        }
    }

    private void updateWallTransform() {
        if (wallTexture == null || wallVideoW <= 0 || wallVideoH <= 0) return;
        int vw = wallTexture.getWidth(), vh = wallTexture.getHeight();
        if (vw <= 0 || vh <= 0) return;
        float scale = Math.max((float) vw / wallVideoW, (float) vh / wallVideoH);
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        m.postTranslate((vw - wallVideoW * scale) / 2f, (vh - wallVideoH * scale) / 2f);
        wallTexture.setTransform(m);
    }

    private void stopWallVideo() {
        MediaPlayer old = wallPlayer;
        wallPlayer = null;
        if (old != null) {
            try { old.stop(); } catch (Throwable ignored) {}
            try { old.release(); } catch (Throwable ignored) {}
        }
    }

    private void fallbackWall(int engine, String why) {
        stopWallVideo();
        if (desk != null) {
            desk.setWallpaperVideoMode(false);
            desk.ensureStaticWall();
            desk.toast(why + " · 已回退静态壁纸");
        }
    }

    private void playBootAnim() {
        if (skipVideoThisBoot) {
            skipVideoThisBoot = false;
            desk.skipExternalBoot();
            return;
        }
        try {
            getSharedPreferences("nebula_boot", 0).edit().putBoolean("boot_in_progress", true).apply();
        } catch (Throwable ignored) {}
        playAnim(R.raw.boot_anim, 0, 7000);
    }

    private void playShutAnim() { playAnim(R.raw.shut_anim, 1, 5000); }

    private void skipAnim() { endAnim(true); }

    private void playAnim(int raw, int mode, long durationMs) {
        if (animVideo == null || animOverlay == null || animPlaying) return;
        animMode = mode;
        animDuration = durationMs;
        animPlaying = true;
        animOverlay.start(mode, durationMs);
        animHandler.removeCallbacks(animWatchdog);
        animHandler.postDelayed(animWatchdog, durationMs + 900);
        animVideo.setVisibility(View.VISIBLE);
        animOverlay.setVisibility(View.VISIBLE);
        try {
            animVideo.setVideoURI(Uri.parse("android.resource://" + getPackageName() + "/" + raw));
            animVideo.setOnPreparedListener(mp -> {
                if (!animPlaying) return;
                mp.setLooping(false);
                mp.setVolume(1f, 1f);
                // 视频准备好了再隐藏桌面：SurfaceView 在窗口底层，桌面不隐藏会盖住画面
                if (mode == 0) desk.setExternalBoot(true);
                else desk.setExternalShut(true);
                desk.setVisibility(View.INVISIBLE);
                fitVideo(mp.getVideoWidth(), mp.getVideoHeight());
                animVideo.post(() -> {
                    if (!animPlaying) return;
                    try { animVideo.start(); } catch (Throwable t) { endAnim(false); }
                });
            });
            animVideo.setOnCompletionListener(mp -> endAnim(true));
            animVideo.setOnErrorListener((mp, what, extra) -> {
                endAnim(false);
                return true;
            });
            animVideo.requestFocus();
        } catch (Throwable t) {
            endAnim(false);
        }
    }

    private void fitVideo(int vw, int vh) {
        if (vw <= 0 || vh <= 0) return;
        int sw = 0, sh = 0;
        View parent = (View) animVideo.getParent();
        if (parent != null) { sw = parent.getWidth(); sh = parent.getHeight(); }
        if (sw <= 0 || sh <= 0) {
            sw = getResources().getDisplayMetrics().widthPixels;
            sh = getResources().getDisplayMetrics().heightPixels;
        }
        float scale = Math.min(sw / (float) vw, sh / (float) vh);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Math.round(vw * scale), Math.round(vh * scale), android.view.Gravity.CENTER);
        animVideo.setLayoutParams(lp);
    }

    private void endAnim(boolean ok) {
        if (!animPlaying) return;
        animPlaying = false;
        animHandler.removeCallbacks(animWatchdog);
        try { animVideo.stopPlayback(); } catch (Throwable ignored) {}
        animVideo.setVisibility(View.GONE);
        if (animOverlay != null) {
            animOverlay.stop();
            animOverlay.setVisibility(View.GONE);
        }
        desk.setVisibility(View.VISIBLE);
        if (ok) {
            if (animMode == 0) {
                try { getSharedPreferences("nebula_boot", 0).edit().putBoolean("boot_in_progress", false).apply(); } catch (Throwable ignored) {}
                desk.completeBootAnim();
            } else desk.completeShutAnim();
        } else {
            desk.videoFailed(animMode);
        }
    }

    private void pickAvatar() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            startActivityForResult(i, 88);
        } catch (Throwable t) { desk.toast("没有可用的图片选择器"); }
    }

    private void fireCamera() {
        try {
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            startActivityForResult(i, REQ_CAMERA);
        } catch (Throwable t) {
            desk.toast("没有可用的相机应用");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 88 && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                java.io.InputStream in = getContentResolver().openInputStream(data.getData());
                Bitmap bm = android.graphics.BitmapFactory.decodeStream(in);
                if (in != null) in.close();
                if (bm != null) {
                    java.io.File f = new java.io.File(getFilesDir(), "avatar.png");
                    java.io.FileOutputStream out = new java.io.FileOutputStream(f);
                    Bitmap scaled = bm;
                    int max = 512;
                    if (bm.getWidth() > max || bm.getHeight() > max) {
                        float sc = max / (float) Math.max(bm.getWidth(), bm.getHeight());
                        scaled = Bitmap.createScaledBitmap(bm, (int) (bm.getWidth() * sc), (int) (bm.getHeight() * sc), true);
                    }
                    scaled.compress(Bitmap.CompressFormat.PNG, 92, out);
                    out.close();
                    desk.setAvatarBitmap(scaled);
                    desk.toast("头像已更新");
                }
            } catch (Throwable t) { desk.toast("读取图片失败"); }
        }
        if (req == REQ_CAMERA && res == RESULT_OK && data != null) {
            Object o = data.getExtras() != null ? data.getExtras().get("data") : null;
            if (o instanceof Bitmap) desk.setCameraBitmap((Bitmap) o);
            else if (data.getData() != null) {
                try {
                    Bitmap bm = MediaStore.Images.Media.getBitmap(getContentResolver(), data.getData());
                    desk.setCameraBitmap(bm);
                } catch (Throwable ignored) { }
            }
        }
    }

    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN |
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        if (f) hideSystemUi();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (animVideo != null) {
            try { if (animVideo.isPlaying()) animVideo.pause(); } catch (Throwable ignored) {}
        }
        if (wallPlayer != null) {
            try { if (wallPlayer.isPlaying()) wallPlayer.pause(); } catch (Throwable ignored) {}
        }
        if (desk != null && desk.lastWin(desk.W_GAME) != null) {
            desk.gamePaused = true; desk.gLastFrame = 0;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        if (desk != null) {
            desk.syncGuardApp();
            desk.invalidate();
        }
        if (animPlaying && animVideo != null) {
            try { if (!animVideo.isPlaying()) animVideo.start(); } catch (Throwable ignored) {}
        }
        if (desk != null && desk.state == NebulaView.ST_DESK && desk.engineIndex() >= 1) {
            if (wallPlayer != null) {
                try { if (!wallPlayer.isPlaying()) wallPlayer.start(); } catch (Throwable ignored) {}
            } else applyEngine(desk.engineIndex());
        }
    }

    @Override
    protected void onDestroy() {
        if (animVideo != null) {
            try { animVideo.stopPlayback(); } catch (Throwable ignored) {}
        }
        stopWallVideo();
        if (desk != null) desk.saveNote();
        if (web != null) web.destroy();
        super.onDestroy();
    }

    public static class BootOverlay extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int mode = 0;
        private long startedAt = 0, durationMs = 1;
        private boolean active = false;

        public BootOverlay(Context c) { super(c); setBackgroundColor(Color.TRANSPARENT); }

        public void start(int m, long dur) {
            mode = m; durationMs = Math.max(1, dur);
            startedAt = System.currentTimeMillis(); active = true;
            setVisibility(VISIBLE); invalidate();
        }

        public void stop() { active = false; invalidate(); }

        @Override
        protected void onDraw(Canvas c) {
            if (!active) return;
            float w = getWidth(), h = getHeight();
            float d = getResources().getDisplayMetrics().density;
            long now = System.currentTimeMillis();
            float t = Math.min(1f, (now - startedAt) / (float) durationMs);

            Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
            g.setShader(new LinearGradient(0, h * 0.62f, 0, h,
                    new int[]{0x0004070D, 0x9904070D, 0xE604070D},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, h * 0.62f, w, h, g);
            g.setShader(new LinearGradient(0, 0, 0, h * 0.18f,
                    new int[]{0xB804070D, 0x0004070D}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h * 0.18f, g);

            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            p.setColor(0xFFF4F9FF);
            p.setTextSize(26 * d);
            c.drawText("NEBULA OS", w / 2f, h - 92 * d, p);
            p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            p.setColor(0xFF8FA2BC);
            p.setTextSize(10.5f * d);
            c.drawText(mode == 0 ? "星云 OS · 正在加载内核与桌面" : "星云 OS · 正在保存会话并安全关机",
                    w / 2f, h - 68 * d, p);

            float bw = Math.min(300 * d, w * 0.42f), bh = 4 * d;
            float bx = w / 2f - bw / 2f, by = h - 44 * d;
            p.setColor(0x33FFFFFF);
            c.drawRoundRect(new RectF(bx, by, bx + bw, by + bh), bh / 2, bh / 2, p);
            p.setShader(new LinearGradient(bx, 0, bx + bw, 0,
                    new int[]{0xFF4A8DFF, 0xFF7FD3FF}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(bx, by, bx + Math.max(bh, bw * t), by + bh), bh / 2, bh / 2, p);
            p.setShader(null);

            p.setColor(mode == 0 ? 0xFF5CE1A0 : 0xFF9FB0C8);
            p.setTextSize(9 * d);
            c.drawText((mode == 0 ? "启动中 " : "关机中 ") + Math.round(t * 100) + "%  ·  RELEASE 4.0.0",
                    w / 2f, h - 22 * d, p);
            if (mode == 0) {
                p.setTextAlign(Paint.Align.RIGHT);
                p.setColor(0x99C2D2E6);
                p.setTextSize(9 * d);
                c.drawText("点按屏幕跳过 ›", w - 22 * d, h - 42 * d, p);
                p.setTextAlign(Paint.Align.CENTER);
            }
            postInvalidateDelayed(24);
        }
    }

    // ---------------------------------------------------------------- model

    public static class AppInfo {
        String name; int kind;
        AppInfo(String n, int k) { name = n; kind = k; }
    }

    public static class Win {
        int x, y, w, h, kind;
        boolean minimized, maximized;
        int rx, ry, rw, rh;
        int snapSide = 0;
        String title;
        Win(int x, int y, int w, int h, int kind, String t) {
            this.x = x; this.y = y; this.w = w; this.h = h; this.kind = kind; this.title = t;
        }
        boolean inside(float px, float py) { return px >= x && px <= x + w && py >= y && py <= y + h; }
    }

    public static class NebulaView extends View {
        static final int K_MONITOR = 0, K_GRID = 1, K_MINE = 2, K_BAG = 3, K_CAL = 4,
                K_NOTE = 5, K_PAINT = 6, K_GEAR = 7, K_TRASH = 8, K_CAM = 9, K_WEB = 10, K_MUSIC = 11, K_VIDEO = 12, K_WEATHER = 13, K_GAME = 14, K_INFO = 15, K_DRIVE = 16, K_ACCOUNT = 17, K_GUARD = 18;
        static final int W_INFO = 1, W_CALC = 2, W_NOTE = 3, W_MINE = 4, W_PAINT = 5,
                W_SETTINGS = 6, W_CAM = 7, W_WEB = 8, W_STORE = 9, W_TRASH = 10, W_APPS = 11,
                W_COMPUTER = 12, W_SHOP = 13, W_TASKS = 14, W_GAME = 15, W_ABOUT = 16, W_MUSICAPP = 17, W_VIDEOAPP = 18, W_WEATHERAPP = 19, W_DRIVE = 20, W_DEV = 21, W_SEARCH = 22, W_ACCOUNT = 23, W_ENGINE = 24, W_EXPLORER = 25, W_DEVMODE = 26, W_UPDATE = 27;

        final List<AppInfo> apps = new ArrayList<>();
        final List<Win> wins = new ArrayList<>();
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();

        Bitmap wall, wallSrc;
        float density;
        int W, H;
        float taskY, taskH, taskX, taskW;
        boolean menuOpen = false;
        float menuX, menuY, menuW, menuH;
        float[][] iconPos = new float[24][2];
        float iconTile, iconGapX, iconGapY, iconLabelH;
        int pressed = -1, dragWin = -1;
        int snapHint = 0;
        long lastTitleTapAt = 0;
        int lastTitleTapKind = -1;
        float dragDX, dragDY, downX, downY;
        long pressStart = 0L;
        boolean updateChecked = false;
        String updateTag = "";
        String updateUrl = "https://github.com/yzOnline/nebula-os/releases";
        String updateNotes = "";
        long downTime;
        EditText noteView;
        EditText searchView;
        EditText accNameView, accPassView, pwView;
        String searchQuery = "";
        String userName = "YZ", userPass = "", passHash = "";
        // Lv.1–Lv.5 可由用户设置；Lv.6 是系统保留级，用户不可设置。
        int userLevel = 5;
        static final int MAX_USER_LEVEL = 5, SYSTEM_LEVEL = 6;
        static final String[] USER_LEVEL_NAMES = {"访客", "标准用户", "信任用户", "管理员", "超级管理员", "系统级"};
        static final String[] USER_LEVEL_SHORT = {"访客", "标准", "信任", "管理", "超级", "系统"};
        int avatarIndex = 0;
        Bitmap avatarBmp;
        final int[] AVATAR_COLORS = {0xFF3D6FA8, 0xFF7C4DFF, 0xFF2E9E7E, 0xFFE08A3C, 0xFFC24B6A, 0xFF4B5AC2};
        android.content.SharedPreferences prefs;
        EditText cardView;
        WebView webView;
        static final int ST_BOOT = 0, ST_LOCK = 1, ST_DESK = 2, ST_SHUTTING = 3, ST_OFF = 4;
        int state = ST_BOOT;
        long stateAt = System.currentTimeMillis();
        int storeTab = 0;
        boolean cardOpen = false;
        String cardItemName = "", cardItemCode = "", cardItemType = "";
        int themeIndex = 0;
        boolean browserExt = false, systemExt = false;
        boolean wallpaperVideoMode = false;
        Runnable deskEntered;
        final Bitmap[] iconArt = new Bitmap[7];
        int iconArtEngine = -1;
        final Bitmap[] enginePreview = new Bitmap[5];
        static final int[] ART_A = {R.drawable.icon_a1, R.drawable.icon_a2, R.drawable.icon_a3,
                R.drawable.icon_a4, R.drawable.icon_a5, R.drawable.icon_a6, R.drawable.icon_a7};
        static final int[] ART_B = {R.drawable.icon_b1, R.drawable.icon_b2, R.drawable.icon_b3,
                R.drawable.icon_b4, R.drawable.icon_b5, R.drawable.icon_b6, R.drawable.icon_b7};
        static final int[] PREVIEWS = {R.drawable.engine_preview_0, R.drawable.engine_preview_1,
                R.drawable.engine_preview_2, R.drawable.engine_preview_3, R.drawable.engine_preview_4};
        final List<String> unlocked = new ArrayList<>();
        Runnable cameraLauncher, avatarLauncher;
        Bitmap camShot;
        String noteText = "";
        String calcExpr = "0";
        String[] toastMsg = {null};
        long toastUntil = 0;

        // scrolling / drag / context menu
        final Map<Integer, Float> scroll = new HashMap<>();
        final List<AppInfo> trashApps = new ArrayList<>();
        int dragIconIdx = -1;
        float dragCurX = 0, dragCurY = 0;
        boolean iconDrag = false, ctxShown = false;
        float scrollStartY = 0;
        boolean scrolling = false;
        Win scrollWin = null;
        Win wheelWin = null;
        boolean wheelDrag = false;
        float wheelStartY = 0, wheelStartOff = 0;
        Win tapWin = null;
        float tapContentY = 0;
        int pendingTap = -1;
        final Handler ui = new Handler(Looper.getMainLooper());
        long lpToken = 0;
        CtxMenu ctx = null;

        static class CtxMenu {
            float x, y, w, h, itemH;
            int target;
            String[] items;
        }

        boolean showLabels = true, dimWall = true;
        boolean developerMode = false, devShowBounds = false, devTouch = false;
        int devTapCount = 0;
        long devTapAt = 0;
        float lastTouchX = -1, lastTouchY = -1;
        String explorerPath = "此电脑";
        int engineIndex = 0;
        long engineTapAt = 0;
        String nativeText = "原生核心未加载";
        boolean nativeOk = false;
        String pythonText = "Python 初始化中";
        final int[] engineScores = {-1, -1, -1, -1, -1};
        static final String[] ENGINE_NAMES = {
                "NebulaCore 轻核引擎",
                "NebulaCore 流光引擎",
                "NebulaCore 静海引擎",
                "NebulaCore 极光引擎",
                "NebulaCore 星云引擎"};
        static final String[] ENGINE_TIER = {"低级", "中级", "中级", "高级", "高级"};
        static final String[] ENGINE_SHORT = {"NG 轻核", "NG 流光", "NG 静海", "NG 极光", "NG 星云"};
        static final String[] ENGINE_DESC = {
                "静态壁纸 · 精简渲染 · 2GB 设备",
                "桌面动态背景 · 流光风格 · 3GB 设备",
                "桌面动态背景 · 静海风格 · 3GB 设备",
                "动态壁纸 + 图片图标 · 极光夜城 · 4GB+",
                "动态壁纸 + 图片图标 · 暖光列车 · 4GB+"};
        static final float[] ENGINE_SPEED = {0.92f, 1f, 1.04f, 1.16f, 1.22f};
        int gameIdx = 0, gameScore = 0;
        boolean musicPlaying = false; int musicTrack = 0; long musicStart = 0;
        int videoIdx = 0; boolean videoPlaying = false; long videoStart = 0;
        static final String[][] TRACKS = {
                {"星云夜航", "Nebula · 4:12", "Sythwave"},
                {"极光之下", "Aurora · 3:48", "Ambient"},
                {"深海回声", "Deep Echo · 5:06", "Piano"}};
        static final String[][] VIDEOS = {
                {"星云纪元 · 预告", "02:14", "科幻短片"},
                {"城市夜景 4K", "08:32", "旅拍"},
                {"深空纪录", "12:05", "纪录片"}};
        static final String[][] WEATHER_7 = {
                {"今天", "晴", "-8° / 3°"}, {"明天", "多云", "-10° / 1°"}, {"周三", "小雪", "-13° / -2°"},
                {"周四", "晴", "-12° / 0°"}, {"周五", "阴", "-9° / 2°"}, {"周六", "晴", "-7° / 4°"}, {"周日", "多云", "-8° / 3°"}};
        static final String[][] DRIVE_FILES = {
                {"星云OS-0.5.0-beta.apk", "62.4 MB · 已同步"}, {"壁纸-横版.jpg", "18.2 MB · 已同步"},
                {"设计稿.sketch", "9.8 MB · 同步中"}, {"聊天记录备份.zip", "1.2 GB · 已同步"}};
        float gameT = 0, gx = 0, gy = 0, gvy = 0, gLastFrame = 0, gSpawn = 0;
        boolean gameOver = false, gamePaused = false, gameStarted = false, gameLoop = false;
        int gameLoopToken = 0;
        long bootAt = 0;
        Runnable bootPlayer, shutPlayer, animSkip;
        boolean externalBoot = false, externalShut = false;
        boolean bootStarted = false, shutStarted = false;
        boolean qsOpen = false, qsWifi = true, qsBt = false, qsAir = false, qsDnd = false;
        float qsBright = 0.8f; int qsVol = 55;
        String launchName = "";
        long launchUntil = 0;
        int gameCoins = 0, gameJumps = 0;
        float gameDist = 0;
        final int[] gameBest = {0, 0, 0, 0};
        int gameLives = 3, laneIdx = 1;
        float pY = 0, pTarget = 0, shootT = 0, spawnT2 = 0, cellSpawnT = 0;
        final boolean[] bBricks = new boolean[15];
        final int[] bBrickHp = new int[15];
        final List<float[]> bDrops = new ArrayList<>();
        int bBrickCount = 15, bLevel = 1;
        float bPaddle = 0.5f, bPaddleTarget = 0.5f, bBallX = 0.5f, bBallY = 0.64f, bVX = 0.36f, bVY = 0.56f;
        float bPaddleW = 0.16f, bWideT = 0;
        int gameCombo = 0, gameLevel = 1;
        float gameComboT = 0, gameInvuln = 0, gamePower = 0;
        final int[][] cellType = new int[3][3];
        long hintUntil = 0;
        final List<float[]> bullets = new ArrayList<>();
        final List<float[]> enemies = new ArrayList<>();
        final float[][] cellTimer = new float[3][3];
        final List<float[]> gObs = new ArrayList<>();
        final List<float[]> gCoin = new ArrayList<>();
        final List<float[]> gParts = new ArrayList<>();
        java.util.Random rnd = new java.util.Random();

        final int MROWS = 9, MCOLS = 12;
        int[][] mineCount = new int[MROWS][MCOLS];
        boolean[][] opened = new boolean[MROWS][MCOLS];
        boolean[][] flagged = new boolean[MROWS][MCOLS];
        boolean mineInit = false, mineDead = false, mineWin = false;

        final List<float[]> strokes = new ArrayList<>();
        int paintColor = 0xFF7FD3FF;

        static final String[] CALC_KEYS = {"C", "±", "%", "÷", "7", "8", "9", "×", "4", "5", "6", "−", "1", "2", "3", "+", "0", ".", "⌫", "="};

        public NebulaView(Context c) {
            super(c);
            density = c.getResources().getDisplayMetrics().density;
            prefs = c.getSharedPreferences("nebula_os", Context.MODE_PRIVATE);
            userName = prefs.getString("username", "YZ");
            userLevel = Math.max(1, Math.min(MAX_USER_LEVEL, prefs.getInt("user_level", 5)));
            passHash = prefs.getString("password_hash", prefs.getString("password", ""));
            userPass = passHash.isEmpty() ? "" : "set";
            avatarIndex = prefs.getInt("avatar", 0);
            themeIndex = Math.max(0, Math.min(3, prefs.getInt("theme", 0)));
            engineIndex = Math.max(0, Math.min(4, prefs.getInt("engine", 0)));
            developerMode = prefs.getBoolean("developer_mode", false);
            devShowBounds = prefs.getBoolean("dev_show_bounds", false);
            devTouch = prefs.getBoolean("dev_touch", false);
            for (int gi = 0; gi < gameBest.length; gi++) gameBest[gi] = prefs.getInt("best_" + gi, 0);
            try {
                java.io.File af = new java.io.File(c.getFilesDir(), "avatar.png");
                if (af.exists()) avatarBmp = android.graphics.BitmapFactory.decodeFile(af.getAbsolutePath());
            } catch (Throwable ignored) {}
            try {
                if (MainActivity.nativeReady) { nativeText = MainActivity.nativeInfo(); nativeOk = true; }
            } catch (Throwable t) { nativeOk = false; }
            apps.add(new AppInfo("此电脑", K_MONITOR));
            apps.add(new AppInfo("应用商店", K_BAG));
            apps.add(new AppInfo("个性化中心", K_GRID));
            apps.add(new AppInfo("关于系统", K_INFO));
            apps.add(new AppInfo("扫雷", K_MINE));
            apps.add(new AppInfo("计算器", K_CAL));
            apps.add(new AppInfo("记事本", K_NOTE));
            apps.add(new AppInfo("画板", K_PAINT));
            apps.add(new AppInfo("设置", K_GEAR));
            apps.add(new AppInfo("账户设置", K_ACCOUNT));
            apps.add(new AppInfo("回收站", K_TRASH));
            apps.add(new AppInfo("相机", K_CAM));
            apps.add(new AppInfo("浏览器", K_WEB));
            syncGuardApp();
            txt.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            setFocusable(true);
            setFocusableInTouchMode(true);
        }

        void attachNote(EditText e) { noteView = e; }
        void attachSearch(EditText e) { searchView = e; }
        void attachAccount(EditText n, EditText p) { accNameView = n; accPassView = p; }
        void attachPassword(EditText e) { pwView = e; }

        int currentLoad() {
            try {
                Runtime rt = Runtime.getRuntime();
                long max = rt.maxMemory();
                if (max <= 0) return 35;
                long used = rt.totalMemory() - rt.freeMemory();
                return (int) Math.max(0, Math.min(100, used * 100 / max));
            } catch (Throwable t) {
                return 35;
            }
        }

        static final String GUARD_PKG = "com.nebula.guard";

        boolean guardInstalled() {
            try {
                return getContext().getPackageManager().getLaunchIntentForPackage(GUARD_PKG) != null;
            } catch (Throwable ignored) {
                return false;
            }
        }

        /** 星云安全管家只在已安装 com.nebula.guard 时出现在桌面。 */
        void syncGuardApp() {
            boolean installed = guardInstalled();
            int existing = -1;
            for (int i = 0; i < apps.size(); i++) {
                if (apps.get(i).kind == K_GUARD) { existing = i; break; }
            }
            if (installed && existing < 0) {
                apps.add(Math.min(1, apps.size()), new AppInfo("星云安全管家", K_GUARD));
            } else if (!installed && existing >= 0) {
                apps.remove(existing);
            }
        }

        void launchGuard() {
            try {
                Intent i = getContext().getPackageManager().getLaunchIntentForPackage(GUARD_PKG);
                if (i != null) {
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getContext().startActivity(i);
                    return;
                }
            } catch (Throwable ignored) {}
            syncGuardApp();
            toast("未检测到星云安全，请先安装星云安全 APK");
            invalidate();
        }

        void refreshPython() {
            pythonText = PythonBridge.info();
            int load = currentLoad();
            for (int i = 0; i < engineScores.length; i++) {
                engineScores[i] = PythonBridge.score(i, load);
            }
            invalidate();
        }
        void setAnimPlayers(Runnable boot, Runnable shut) { bootPlayer = boot; shutPlayer = shut; }
        void setAnimSkip(Runnable r) { animSkip = r; }
        void setExternalBoot(boolean v) { externalBoot = v; invalidate(); }
        void setExternalShut(boolean v) { externalShut = v; invalidate(); }
        void completeBootAnim() {
            externalBoot = false; bootStarted = false; bootAt = 0;
            state = ST_LOCK; stateAt = System.currentTimeMillis();
            syncChildren(); invalidate();
        }
        void completeShutAnim() {
            externalShut = false; shutStarted = false;
            state = ST_OFF; stateAt = System.currentTimeMillis();
            syncChildren(); invalidate();
        }
        void videoFailed(int mode) {
            long now = System.currentTimeMillis();
            if (mode == 0) {
                // 只回退一次，不能把 bootStarted 置回 false，否则会反复重播视频
                externalBoot = false;
                bootStarted = true;
                bootAt = now;
                state = ST_BOOT;
                stateAt = now;
            } else {
                externalShut = false;
                shutStarted = true;
                state = ST_SHUTTING;
                stateAt = now;
            }
            syncChildren(); invalidate();
        }
        void skipExternalBoot() {
            externalBoot = false;
            bootStarted = true;
            bootAt = System.currentTimeMillis();
            state = ST_BOOT;
            stateAt = bootAt;
            syncChildren();
            invalidate();
        }
        void beginBoot() {
            state = ST_BOOT; stateAt = System.currentTimeMillis();
            bootAt = 0; bootStarted = false; externalBoot = false;
            syncChildren(); invalidate();
        }
        void beginShutdown() {
            state = ST_SHUTTING; stateAt = System.currentTimeMillis();
            shutStarted = false; externalShut = false;
            syncChildren(); invalidate();
        }

        void setAvatarLauncher(Runnable r) { avatarLauncher = r; }

        void drawUserAvatar(Canvas c, float cx, float cy, float rad) {
            if (avatarBmp != null) {
                c.save();
                Path clip = new Path();
                clip.addCircle(cx, cy, rad, Path.Direction.CW);
                c.clipPath(clip);
                float sc = Math.max(rad * 2 / avatarBmp.getWidth(), rad * 2 / avatarBmp.getHeight());
                float bw = avatarBmp.getWidth() * sc, bh = avatarBmp.getHeight() * sc;
                c.drawBitmap(avatarBmp, cx - bw / 2f, cy - bh / 2f, null);
                c.restore();
            } else {
                p.setColor(AVATAR_COLORS[avatarIndex % AVATAR_COLORS.length]);
                c.drawCircle(cx, cy, rad, p);
                txt.setColor(0xFFF2F7FF);
                txt.setTextSize(rad * 0.9f);
                txt.setTextAlign(Paint.Align.CENTER);
                String ini = userName.isEmpty() ? "Y" : userName.substring(0, 1).toUpperCase(Locale.CHINA);
                c.drawText(ini, cx, cy + rad * 0.32f, txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1.5f));
            p.setColor(0x55FFFFFF);
            c.drawCircle(cx, cy, rad, p);
            p.setStyle(Paint.Style.FILL);
        }
        void setAvatarBitmap(Bitmap b) { avatarBmp = b; avatarIndex = 0; prefs.edit().putInt("avatar", 0).apply(); invalidate(); }

        void loadAccountFields() {
            if (accNameView != null) accNameView.setText(userName);
            if (accPassView != null) accPassView.setText("");
        }

        String hashPass(String p) {
            try {
                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
                byte[] d = md.digest((p + "::nebula-os").getBytes("UTF-8"));
                StringBuilder sb = new StringBuilder();
                for (byte b : d) sb.append(String.format("%02x", b));
                return sb.toString();
            } catch (Throwable t) { return p; }
        }

        void setUserLevel(int lv) {
            if (lv >= SYSTEM_LEVEL) {
                toast("Lv.6 系统级由系统保留，用户不可设置");
                return;
            }
            userLevel = Math.max(1, Math.min(MAX_USER_LEVEL, lv));
            prefs.edit().putInt("user_level", userLevel).apply();
            toast("权限等级已切换为 Lv." + userLevel + " · " + USER_LEVEL_NAMES[userLevel - 1]);
            invalidate();
        }

        boolean hasLevel(int need) { return userLevel >= need; }

        void saveAccount() {
            String n = accNameView == null ? userName : accNameView.getText().toString().trim();
            String p = accPassView == null ? "" : accPassView.getText().toString();
            if (n.isEmpty()) n = "YZ";
            userName = n;
            if (!p.isEmpty()) passHash = hashPass(p);
            userPass = passHash.isEmpty() ? "" : "set";
            prefs.edit().putString("username", userName).putString("password_hash", passHash).remove("password").apply();
            if (pwView != null) pwView.setText("");
            toast("账户已保存");
            invalidate();
        }
        void setSearchQuery(String q) { searchQuery = q == null ? "" : q; invalidate(); }
        void attachCard(EditText e) { cardView = e; }
        void attachWeb(WebView w) { webView = w; }
        void setCameraLauncher(Runnable r) { cameraLauncher = r; }
        void saveNote() { if (noteView != null) noteText = noteView.getText().toString(); }
        void toast(String s) { toastMsg[0] = s; toastUntil = System.currentTimeMillis() + 2200; invalidate(); }
        void setCameraBitmap(Bitmap b) { camShot = b; invalidate(); }

        float dp(float v) { return v * density; }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            W = w; H = h;
            layoutChrome();
            if (wallSrc == null) {
                try { wallSrc = BitmapFactory.decodeResource(getResources(), R.drawable.engine_low_wall); }
                catch (Throwable t) {
                    try { wallSrc = BitmapFactory.decodeResource(getResources(), R.drawable.wall); }
                    catch (Throwable t2) { wallSrc = null; }
                }
            }
            if (!wallpaperVideoMode) buildWall();
            syncChildren();
        }

        void layoutChrome() {
            taskH = dp(56);
            taskX = dp(10);
            taskW = W - 2 * taskX;
            taskY = H - taskH - dp(10);
            menuW = Math.min(dp(760), W * 0.72f);
            menuH = Math.min(dp(430), H * 0.64f);
            menuX = taskX + dp(8);
            menuY = taskY - menuH - dp(8);
            iconTile = dp(56);
            iconGapX = dp(22);
            iconGapY = dp(18);
            iconLabelH = dp(24);
            float cellW = iconTile + iconGapX;
            float cellH = iconTile + iconLabelH + iconGapY;
            float top = dp(26);
            int rows = Math.max(1, (int) Math.floor(((taskY - dp(12)) - top) / cellH));
            for (int i = 0; i < apps.size(); i++) {
                int col = i / rows, row = i % rows;
                iconPos[i][0] = dp(26) + col * cellW;
                iconPos[i][1] = top + row * cellH;
            }
        }

        int engineIndex() { return engineIndex; }

        void setDeskEntered(Runnable r) { deskEntered = r; }

        void setWallpaperVideoMode(boolean v) {
            wallpaperVideoMode = v;
            if (v) {
                Bitmap old = wall;
                wall = null;
                if (old != null && !old.isRecycled()) old.recycle();
            } else {
                ensureStaticWall();
            }
            invalidate();
        }

        void ensureStaticWall() {
            if (wall == null && !wallpaperVideoMode) buildWall();
        }

        void loadIconArt() {
            int want = engineIndex == 3 ? 3 : engineIndex == 4 ? 4 : -1;
            if (iconArtEngine == want) return;
            for (int i = 0; i < iconArt.length; i++) {
                if (iconArt[i] != null && !iconArt[i].isRecycled()) iconArt[i].recycle();
                iconArt[i] = null;
            }
            iconArtEngine = want;
            if (want < 0) return;
            int[] res = want == 3 ? ART_A : ART_B;
            for (int i = 0; i < res.length; i++) {
                try { iconArt[i] = BitmapFactory.decodeResource(getResources(), res[i]); }
                catch (Throwable ignored) { iconArt[i] = null; }
            }
        }

        Bitmap iconArtFor(int appIdx) {
            if (engineIndex != 3 && engineIndex != 4) return null;
            if (iconArtEngine != engineIndex) return null;
            return iconArt[appIdx % iconArt.length];
        }

        void loadEnginePreviews() {
            for (int i = 0; i < enginePreview.length; i++) {
                if (enginePreview[i] != null && !enginePreview[i].isRecycled()) continue;
                try { enginePreview[i] = BitmapFactory.decodeResource(getResources(), PREVIEWS[i]); }
                catch (Throwable ignored) { enginePreview[i] = null; }
            }
        }

        void buildWall() {
            if (wallSrc == null || W <= 0 || H <= 0) return;
            Bitmap next = null;
            try {
                next = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(next);
                float scale = Math.max((float) W / wallSrc.getWidth(), (float) H / wallSrc.getHeight());
                float dw = wallSrc.getWidth() * scale, dh = wallSrc.getHeight() * scale;
                RectF dst = new RectF((W - dw) / 2f, (H - dh) / 2f, (W + dw) / 2f, (H + dh) / 2f);
                Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
                c.drawBitmap(wallSrc, null, dst, bmpPaint);

                Paint g = new Paint();
                g.setShader(new LinearGradient(0, 0, 0, H,
                        new int[]{0x22000A18, 0x00000000, 0x00000000, 0x55000818},
                        new float[]{0f, 0.25f, 0.7f, 1f}, Shader.TileMode.CLAMP));
                if (dimWall) c.drawRect(0, 0, W, H, g);
                if (themeIndex > 0) {
                    int tint = themeIndex == 1 ? 0x332E6BFF : themeIndex == 2 ? 0x3320B7C8 : 0x66000000;
                    c.drawColor(tint);
                }
            } catch (Throwable t) {
                if (next != null && !next.isRecycled()) next.recycle();
                next = null;
            }
            Bitmap old = wall;
            wall = next;
            if (old != null && old != wall && !old.isRecycled()) old.recycle();
        }

        // ------------------------------------------------------------ draw

        @Override
        protected void onDraw(Canvas c) {
            if (state != ST_DESK) {
                drawSystemScreen(c);
                return;
            }
            if (!wallpaperVideoMode) {
                if (wall != null) c.drawBitmap(wall, 0, 0, null);
                else c.drawColor(0xFF0A0F1A);
            }
            if (engineIndex >= 3) {
                p.setColor(engineIndex == 3 ? 0x227FD3FF : 0x22FFC27F);
                c.drawCircle(W * 0.82f, H * 0.22f, dp(120), p);
                p.setColor(engineIndex == 3 ? 0x147FD3FF : 0x14FFC27F);
                c.drawCircle(W * 0.72f, H * 0.14f, dp(70), p);
            }
            drawIcons(c);
            if (qsBright < 1f) {
                p.setColor((int) ((1f - qsBright) * 0x5A) << 24);
                c.drawRect(0, 0, W, H, p);
            }
            if (menuOpen && !hasMaximized()) drawStartMenu(c);
            if (!hasMaximized()) drawTaskbar(c);
            drawWindows(c);
            if (developerMode) drawDebugOverlay(c);
            if (snapHint > 0) drawSnapHint(c);
            if (qsOpen && !hasMaximized()) drawQuickPanel(c);
            if (dragIconIdx >= 0 && dragIconIdx < apps.size() && iconDrag) {
                p.setColor(0x66FFFFFF);
                rr(c, dragCurX - iconTile / 2, dragCurY - iconTile / 2, iconTile, iconTile, dp(10), p);
                drawGlyph(c, apps.get(dragIconIdx).kind, dragCurX - iconTile / 2, dragCurY - iconTile / 2, iconTile);
            }
            if (ctx != null) drawCtx(c);
            if (cardOpen) drawCardDialog(c);
            if (toastMsg[0] != null && System.currentTimeMillis() < toastUntil) {
                float tw = txt.measureText(toastMsg[0]);
                p.setColor(0xDD0B1220);
                rr(c, W / 2f - tw / 2 - dp(16), H - dp(150), tw + dp(32), dp(36), dp(12), p);
                txt.setColor(0xFFEAF2FF);
                txt.setTextSize(dp(13));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText(toastMsg[0], W / 2f, H - dp(127), txt);
                txt.setTextAlign(Paint.Align.LEFT);
                postInvalidateDelayed(400);
            }
            Win gvw = lastWin(W_GAME);
            if (gvw != null && !gvw.minimized) postInvalidateDelayed(16);
            if (musicPlaying && lastWin(W_MUSICAPP) != null) postInvalidateDelayed(200);
            if (videoPlaying && lastWin(W_VIDEOAPP) != null) postInvalidateDelayed(200);
        }

        void drawDebugOverlay(Canvas c) {
            if (devShowBounds) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(1));
                p.setColor(0x99FF5252);
                c.drawRect(dp(2), dp(2), W - dp(2), H - dp(2), p);
                p.setColor(0x8834D399);
                c.drawRect(0, 0, W, taskY - dp(54), p);
                for (Win win : wins) {
                    p.setColor(win.kind == W_EXPLORER ? 0xCC66D9FF : 0x99FFB020);
                    c.drawRect(win.x, win.y, win.x + win.w, win.y + win.h, p);
                    p.setColor(0xFFB388FF);
                    c.drawRect(win.x + dp(12), win.y + dp(40), win.x + win.w - dp(12), win.y + win.h - dp(12), p);
                }
                p.setStyle(Paint.Style.FILL);
            }
            if (devTouch && lastTouchX >= 0) {
                p.setColor(0x99FF5252);
                p.setStrokeWidth(dp(1.5f));
                c.drawLine(lastTouchX - dp(14), lastTouchY, lastTouchX + dp(14), lastTouchY, p);
                c.drawLine(lastTouchX, lastTouchY - dp(14), lastTouchX, lastTouchY + dp(14), p);
                p.setStyle(Paint.Style.STROKE);
                c.drawCircle(lastTouchX, lastTouchY, dp(10), p);
                p.setStyle(Paint.Style.FILL);
                String coord = String.format(java.util.Locale.US, "x=%.0f y=%.0f  (%.0f, %.0f dp)", lastTouchX, lastTouchY,
                        lastTouchX / density, lastTouchY / density);
                float tw = txt.measureText(coord);
                p.setColor(0xCC0B1220);
                rr(c, Math.min(W - tw - dp(30), lastTouchX + dp(18)), Math.max(dp(40), lastTouchY - dp(44)), tw + dp(20), dp(28), dp(7), p);
                txt.setColor(0xFFFFD166);
                txt.setTextSize(dp(11));
                txt.setTextAlign(Paint.Align.LEFT);
                c.drawText(coord, Math.min(W - tw - dp(20), lastTouchX + dp(28)), Math.max(dp(60), lastTouchY - dp(25)), txt);
            }
        }

        void rr(Canvas c, float x, float y, float w, float h, float rad, Paint paint) {
            r.set(x, y, x + w, y + h);
            c.drawRoundRect(r, rad, rad, paint);
        }

        // ------------------------------------------------------------ system screens

        void drawSystemScreen(Canvas c) {
            long now = System.currentTimeMillis();
            if (state == ST_BOOT) {
                if (!bootStarted) {
                    bootStarted = true;
                    if (bootPlayer != null) bootPlayer.run();
                }
                if (externalBoot) {
                    if (bootAt == 0) bootAt = now;
                    postInvalidateDelayed(16);
                    return;
                }
                if (bootAt == 0) bootAt = now;
                long el = now - bootAt;
                float t = Math.min(1f, el / 6200f);
                float cx = W / 2f, cy = H / 2f - dp(30);
                Paint bg = new Paint();
                bg.setShader(new LinearGradient(0, 0, 0, H, new int[]{0xFF04060B, 0xFF0A1526, 0xFF061020},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, W, H, bg);
                bg.setShader(new RadialGradient(cx, cy, dp(320), new int[]{0x2A7FD3FF, 0x00000000},
                        new float[]{0f, 1f}, Shader.TileMode.CLAMP));
                c.drawCircle(cx, cy, dp(320), bg);

                float pulse = 1f + 0.035f * (float) Math.sin(el / 380.0);
                float ringR = dp(96) * pulse;
                Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
                ring.setStyle(Paint.Style.STROKE);
                ring.setStrokeWidth(dp(2));
                ring.setColor(0x557FD3FF);
                c.drawCircle(cx, cy, ringR, ring);
                ring.setStrokeWidth(dp(3));
                ring.setColor(0xFF7FD3FF);
                c.drawArc(cx - ringR, cy - ringR, cx + ringR, cy + ringR,
                        (el / 3f) % 360f, 90f, false, ring);

                p.setColor(0xFF7FD3FF);
                float u = dp(25) * pulse, g = dp(7);
                rr(c, cx - u - g / 2, cy - u - g / 2, u, u, dp(6), p);
                rr(c, cx + g / 2, cy - u - g / 2, u, u, dp(6), p);
                rr(c, cx - u - g / 2, cy + g / 2, u, u, dp(6), p);
                rr(c, cx + g / 2, cy + g / 2, u, u, dp(6), p);

                txt.setTextAlign(Paint.Align.CENTER);
                txt.setColor(0xFFF4F9FF);
                txt.setTextSize(dp(28));
                c.drawText("星云 OS", cx, cy + dp(132), txt);
                txt.setColor(0xFF7C8DA6);
                txt.setTextSize(dp(11));
                c.drawText("NEBULA OS · JAVA EDITION", cx, cy + dp(154), txt);

                float bw = dp(300), bh = dp(5), by = cy + dp(186);
                p.setColor(0x22FFFFFF);
                rr(c, cx - bw / 2, by, bw, bh, dp(2.5f), p);
                Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
                fill.setShader(new LinearGradient(cx - bw / 2, 0, cx + bw / 2, 0,
                        new int[]{0xFF4A8DFF, 0xFF7FD3FF}, null, Shader.TileMode.CLAMP));
                rr(c, cx - bw / 2, by, Math.max(dp(2), bw * t), bh, dp(2.5f), fill);

                txt.setColor(0xFF8FA2BC);
                txt.setTextSize(dp(10.5f));
                String tip = t < 0.35f ? "正在加载系统内核…" : t < 0.7f ? "正在启动系统组件…"
                        : t < 0.98f ? "正在初始化桌面…" : "启动完成，正在进入登录";
                c.drawText(tip, cx, by + dp(26), txt);
                txt.setColor(0xFF5CE1A0);
                txt.setTextSize(dp(9.5f));
                c.drawText(Math.round(t * 100) + "%  ·  RELEASE 4.0.0", cx, by + dp(44), txt);
                txt.setTextAlign(Paint.Align.LEFT);

                if (t >= 1f && el >= 6800) {
                    state = ST_LOCK;
                    stateAt = now; bootAt = 0;
                    syncChildren();
                    invalidate();
                } else {
                    postInvalidateDelayed(16);
                }
                return;
            }
            if (state == ST_LOCK) {
                if (wall != null) c.drawBitmap(wall, 0, 0, null);
                else c.drawColor(0xFF07101C);
                p.setColor(0x8C00040A);
                c.drawRect(0, 0, W, H, p);
                // 左上角：时间与日期（Windows 11 风格）
                Date lockNow = new Date();
                txt.setColor(0xFFF6FAFF);
                txt.setTextSize(dp(56));
                txt.setTextAlign(Paint.Align.LEFT);
                c.drawText(new SimpleDateFormat("HH:mm", Locale.CHINA).format(lockNow), dp(48), dp(96), txt);
                txt.setColor(0xFFC2D2E6);
                txt.setTextSize(dp(14));
                c.drawText(new SimpleDateFormat("yyyy 年 M 月 d 日  EEEE", Locale.CHINA).format(lockNow), dp(50), dp(122), txt);
                // 下方登录卡：上头像 + 名称 + 登录
                float cw = Math.min(dp(430), W - dp(64)), ch = dp(210);
                float cx0 = (W - cw) / 2f, cy0 = H - ch - dp(58);
                p.setColor(0xD80E1726);
                rr(c, cx0, cy0, cw, ch, dp(14), p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(1));
                p.setColor(0x33FFFFFF);
                rr(c, cx0, cy0, cw, ch, dp(14), p);
                p.setStyle(Paint.Style.FILL);
                // 头像（压在卡片上沿）
                float ax = W / 2f, ay = cy0 - dp(6);
                if (avatarBmp != null) {
                    c.save();
                    Path clip = new Path();
                    clip.addCircle(ax, ay, dp(34), Path.Direction.CW);
                    c.clipPath(clip);
                    float sc = Math.max(dp(68) / avatarBmp.getWidth(), dp(68) / avatarBmp.getHeight());
                    float bw = avatarBmp.getWidth() * sc, bh = avatarBmp.getHeight() * sc;
                    c.drawBitmap(avatarBmp, ax - bw / 2f, ay - bh / 2f, null);
                    c.restore();
                } else {
                    p.setColor(AVATAR_COLORS[avatarIndex % AVATAR_COLORS.length]);
                    c.drawCircle(ax, ay, dp(34), p);
                    txt.setColor(0xFFF2F7FF);
                    txt.setTextSize(dp(30));
                    txt.setTextAlign(Paint.Align.CENTER);
                    String ini = userName.isEmpty() ? "Y" : userName.substring(0, 1).toUpperCase(Locale.CHINA);
                    c.drawText(ini, ax, ay + dp(11), txt);
                }
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2));
                p.setColor(0x66FFFFFF);
                c.drawCircle(ax, ay, dp(34), p);
                p.setStyle(Paint.Style.FILL);
                txt.setColor(0xFFF2F7FF);
                txt.setTextSize(dp(18));
                c.drawText(userName, W / 2f, cy0 + dp(52), txt);
                txt.setColor(0xFF8FA2BC);
                txt.setTextSize(dp(11));
                c.drawText(userPass.isEmpty() ? "星云 OS 本地账户 · 免密码" : "星云 OS 本地账户 · 需要密码", W / 2f, cy0 + dp(72), txt);
                // 登录按钮
                float bw2 = cw - dp(64), bh2 = dp(46);
                float bx2 = cx0 + dp(32), by2 = cy0 + ch - dp(70);
                p.setColor(0xCC3D7BE0);
                rr(c, bx2, by2, bw2, bh2, dp(10), p);
                txt.setColor(0xFFFFFFFF);
                txt.setTextSize(dp(15));
                c.drawText("登  录", W / 2f, by2 + dp(29), txt);
                // 左下角电源按钮（Windows 11 风格）
                float px0 = dp(46), py0 = H - dp(46);
                p.setColor(0x33FFFFFF);
                c.drawCircle(px0, py0, dp(22), p);
                p.setColor(0xFFE8F1FF);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2.2f));
                c.drawArc(px0 - dp(9), py0 - dp(9), px0 + dp(9), py0 + dp(9), -60f, 300f, false, p);
                p.setStyle(Paint.Style.FILL);
                rr(c, px0 - dp(1.5f), py0 - dp(12), dp(3), dp(9), dp(1.5f), p);
                txt.setColor(0xFF9FB0C8);
                txt.setTextSize(dp(10.5f));
                txt.setTextAlign(Paint.Align.LEFT);
                c.drawText("关机", px0 + dp(30), py0 + dp(4), txt);
                return;
            }
            if (state == ST_SHUTTING) {
                if (!shutStarted) {
                    shutStarted = true;
                    if (shutPlayer != null) shutPlayer.run();
                }
                if (externalShut) {
                    postInvalidateDelayed(16);
                    return;
                }
                long el = now - stateAt;
                float t = Math.min(1f, el / 4200f);
                float cx = W / 2f, cy = H / 2f;
                Paint bg = new Paint();
                bg.setShader(new LinearGradient(0, 0, 0, H, new int[]{0xFF05070C, 0xFF0A1424, 0xFF020306},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, W, H, bg);
                float size = dp(66) * (1f - 0.72f * t);
                float gap = dp(8) * (1f - 0.5f * t);
                c.save();
                c.rotate(t * 26f, cx, cy);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF7FD3FF);
                p.setAlpha((int) (210 * (1f - 0.35f * t)));
                rr(c, cx - gap - size, cy - gap - size, size, size, dp(10) * (1f - 0.6f * t), p);
                rr(c, cx + gap, cy - gap - size, size, size, dp(10) * (1f - 0.6f * t), p);
                rr(c, cx - gap - size, cy + gap, size, size, dp(10) * (1f - 0.6f * t), p);
                rr(c, cx + gap, cy + gap, size, size, dp(10) * (1f - 0.6f * t), p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2));
                p.setColor(0x99BFE6FF);
                p.setAlpha((int) (230 * (1f - 0.4f * t)));
                rr(c, cx - gap - size, cy - gap - size, size, size, dp(10) * (1f - 0.6f * t), p);
                rr(c, cx + gap, cy - gap - size, size, size, dp(10) * (1f - 0.6f * t), p);
                rr(c, cx - gap - size, cy + gap, size, size, dp(10) * (1f - 0.6f * t), p);
                rr(c, cx + gap, cy + gap, size, size, dp(10) * (1f - 0.6f * t), p);
                c.restore();
                p.setStyle(Paint.Style.FILL);
                p.setAlpha(255);
                Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
                ring.setStyle(Paint.Style.STROKE);
                ring.setStrokeWidth(dp(2));
                ring.setColor(0x557FD3FF);
                c.drawCircle(cx, cy, dp(150) * (1f - 0.55f * t), ring);
                txt.setColor(0xFFB9CBE2);
                txt.setTextSize(dp(16));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText(t >= 1f ? "正在安全关机…" : "正在保存会话并关机…", W / 2f, H / 2f + dp(150), txt);
                txt.setColor(0xFF7C8DA6);
                txt.setTextSize(dp(10));
                c.drawText("星云 OS · SHUTDOWN", W / 2f, H / 2f + dp(174), txt);
                txt.setTextAlign(Paint.Align.LEFT);
                if (t >= 1f && el >= 4500) {
                    state = ST_OFF; stateAt = now; syncChildren(); invalidate();
                } else postInvalidateDelayed(16);
                return;
            }
            // ST_OFF
            c.drawColor(0xFF000000);
            txt.setColor(0xFF3C4A5C);
            txt.setTextSize(dp(13));
            txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("已关机 · 点按屏幕开机", W / 2f, H / 2f, txt);
            txt.setTextAlign(Paint.Align.LEFT);
        }

        void drawLockClock(Canvas c) {
            Date now = new Date();
            txt.setColor(0xFFF4F8FF);
            txt.setTextSize(dp(64));
            txt.setTextAlign(Paint.Align.LEFT);
            c.drawText(new SimpleDateFormat("HH:mm", Locale.CHINA).format(now), dp(54), H / 2f - dp(60), txt);
            txt.setColor(0xFFB9CBE2);
            txt.setTextSize(dp(16));
            c.drawText(new SimpleDateFormat("yyyy 年 M 月 d 日  EEEE", Locale.CHINA).format(now), dp(56), H / 2f - dp(24), txt);
            txt.setColor(0xFF7C8DA6);
            txt.setTextSize(dp(11));
            c.drawText("星云 OS 0.3.0 · Java 原生", dp(56), H / 2f + dp(6), txt);
        }

        void drawCardDialog(Canvas c) {
            p.setColor(0x99000000);
            c.drawRect(0, 0, W, H, p);
            float dw = Math.min(dp(480), W - dp(60)), dh = dp(250);
            float dx = (W - dw) / 2f, dy = (H - dh) / 2f;
            p.setColor(0xF5121B2A);
            rr(c, dx, dy, dw, dh, dp(16), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            p.setColor(0x33FFFFFF);
            rr(c, dx, dy, dw, dh, dp(16), p);
            p.setStyle(Paint.Style.FILL);
            txt.setColor(0xFFF2F7FF);
            txt.setTextSize(dp(16));
            txt.setTextAlign(Paint.Align.LEFT);
            c.drawText("卡密兑换", dx + dp(28), dy + dp(40), txt);
            txt.setColor(0xFF8FA2BC);
            txt.setTextSize(dp(12));
            c.drawText(cardItemName, dx + dp(28), dy + dp(66), txt);
            label(c, "请输入卡密（示例：" + cardItemCode + "）", dx + dp(28), dy + dp(90), 10.5f, 0xFF7C8DA6);
            float by = dy + dh - dp(56);
            p.setColor(0x1FFFFFFF);
            rr(c, dx + dp(28), by, dp(140), dp(40), dp(9), p);
            txt.setColor(0xFFC9D6E8);
            txt.setTextSize(dp(13));
            txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("取消", dx + dp(98), by + dp(25), txt);
            p.setColor(0x664A8DFF);
            rr(c, dx + dw - dp(190), by, dp(162), dp(40), dp(9), p);
            txt.setColor(0xFFEAF3FF);
            c.drawText("确认兑换", dx + dw - dp(109), by + dp(25), txt);
            txt.setTextAlign(Paint.Align.LEFT);
        }

        void drawIcons(Canvas c) {
            for (int i = 0; i < apps.size(); i++) {
                float x = iconPos[i][0], y = iconPos[i][1];
                boolean sel = pressed == i;
                float pressT = 0f;
                if (sel) {
                    pressT = Math.min(1f, (System.currentTimeMillis() - pressStart) / 110f);
                    if (pressT < 1f) postInvalidateOnAnimation();
                }
                float scale = 1f - 0.10f * pressT;
                float cx = x + iconTile / 2f, cy = y + iconTile / 2f;
                if (sel) {
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(0x22000000);
                    c.drawCircle(cx, cy + dp(3), iconTile * 0.56f, p);
                    p.setColor(0x665CE1A0);
                    c.drawCircle(cx, cy, iconTile * 0.60f, p);
                }
                c.save();
                c.scale(scale, scale, cx, cy);
                p.setStyle(Paint.Style.FILL);
                if (iconArtFor(i) != null) {
                    p.setColor(sel ? 0x55000000 : 0x22000000);
                    rr(c, x, y, iconTile, iconTile, dp(10), p);
                } else {
                    p.setColor(sel ? 0x99FFFFFF : 0x24FFFFFF);
                    rr(c, x, y, iconTile, iconTile, dp(10), p);
                }
                drawIconArt(c, i, x, y, iconTile);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(sel ? dp(2) : dp(1));
                p.setColor(sel ? 0xFF7FD3FF : 0x44FFFFFF);
                rr(c, x, y, iconTile, iconTile, dp(10), p);
                p.setStyle(Paint.Style.FILL);
                drawGlyph(c, apps.get(i).kind, x, y, iconTile);
                c.restore();
                if (showLabels) {
                    txt.setColor(sel ? 0xFF7FD3FF : 0xFFF2F6FC);
                    txt.setTextSize(dp(12.5f));
                    txt.setTextAlign(Paint.Align.CENTER);
                    txt.setShadowLayer(dp(3), 0, dp(1), 0xCC000000);
                    c.drawText(apps.get(i).name, cx, y + iconTile + dp(17) + (sel ? dp(1) : 0), txt);
                    txt.clearShadowLayer();
                }
                if (sel && pressT < 1f) postInvalidateOnAnimation();
            }
        }

        void drawIconArt(Canvas c, int appIdx, float x, float y, float s) {
            p.setStyle(Paint.Style.FILL);
            Bitmap art = iconArtFor(appIdx);
            if (art == null || art.isRecycled()) return;
            Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG);
            bp.setAlpha(220);
            c.save();
            c.clipRect(x, y, x + s, y + s);
            RectF dst = new RectF(x, y, x + s, y + s);
            c.drawBitmap(art, null, dst, bp);
            p.setColor(0x7A06101C);
            c.drawRect(x, y, x + s, y + s, p);
            c.restore();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1.2f));
            p.setColor(engineIndex == 3 ? 0xCC7FD3FF : 0xCCFFB9A0);
            rr(c, x, y, s, s, dp(10), p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(engineIndex == 3 ? 0xFF9BE3FF : 0xFFFFD166);
            c.drawCircle(x + s - dp(7), y + dp(7), dp(2.6f), p);
        }

        void drawGlyph(Canvas c, int kind, float x, float y, float s) {
            float cx = x + s / 2f, cy = y + s / 2f, u = s / 56f;
            Paint q = p;
            q.setStyle(Paint.Style.FILL);
            switch (kind) {
                case K_MONITOR: {
                    q.setColor(0xFF7FC8FF);
                    rr(c, cx - 17 * u, cy - 13 * u, 34 * u, 23 * u, 3 * u, q);
                    q.setColor(0xFF0E1622);
                    rr(c, cx - 14 * u, cy - 10 * u, 28 * u, 17 * u, 2 * u, q);
                    q.setColor(0xFF7FC8FF);
                    rr(c, cx - 5 * u, cy + 11 * u, 10 * u, 4 * u, 1 * u, q);
                    rr(c, cx - 11 * u, cy + 15 * u, 22 * u, 3 * u, 1.5f * u, q);
                    break;
                }
                case K_GUARD: {
                    Path sh = new Path();
                    sh.moveTo(cx, cy - 19 * u);
                    sh.lineTo(cx + 15 * u, cy - 11 * u);
                    sh.lineTo(cx + 13 * u, cy + 7 * u);
                    sh.lineTo(cx, cy + 20 * u);
                    sh.lineTo(cx - 13 * u, cy + 7 * u);
                    sh.lineTo(cx - 15 * u, cy - 11 * u);
                    sh.close();
                    q.setColor(0xFF66E3C4);
                    c.drawPath(sh, q);
                    q.setColor(0xFF0E2A24);
                    c.drawCircle(cx, cy - 1 * u, 7 * u, q);
                    q.setColor(0xFF66E3C4);
                    q.setStyle(Paint.Style.STROKE);
                    q.setStrokeWidth(2.4f * u);
                    Path ck = new Path();
                    ck.moveTo(cx - 4 * u, cy);
                    ck.lineTo(cx - 1 * u, cy + 3 * u);
                    ck.lineTo(cx + 5 * u, cy - 4 * u);
                    c.drawPath(ck, q);
                    q.setStyle(Paint.Style.FILL);
                    break;
                }
                case K_DRIVE: {
                    q.setColor(0xFF7FD3FF);
                    rr(c, cx - 16 * u, cy - 8 * u, 32 * u, 20 * u, 3 * u, q);
                    q.setColor(0xFF4A78C8);
                    rr(c, cx - 10 * u, cy - 3 * u, 20 * u, 8 * u, 2 * u, q);
                    q.setColor(0xFF9BE3FF);
                    c.drawCircle(cx + 10 * u, cy + 12 * u, 2.2f * u, q);
                    break;
                }
                case K_GAME: {
                    q.setColor(0xFFFF8A80);
                    rr(c, cx - 20 * u, cy - 12 * u, 30 * u, 22 * u, 8 * u, q);
                    rr(c, cx - 6 * u, cy - 7 * u, 14 * u, 12 * u, 4 * u, q);
                    q.setColor(0xFFFFD166);
                    c.drawCircle(cx - 9 * u, cy + 4 * u, 3 * u, q);
                    c.drawCircle(cx - 1 * u, cy + 4 * u, 3 * u, q);
                    break;
                }
                case K_INFO: {
                    q.setColor(0xFF7FC8FF);
                    c.drawCircle(cx, cy, 15 * u, q);
                    q.setColor(0xFF0E1622);
                    rr(c, cx - 2 * u, cy - 6 * u, 4 * u, 4 * u, 2 * u, q);
                    c.drawCircle(cx, cy - 9 * u, 2 * u, q);
                    rr(c, cx - 2 * u, cy - 1 * u, 4 * u, 10 * u, 2 * u, q);
                    break;
                }
                case K_GRID: {
                    q.setColor(0xFF8FD3FF);
                    float d = 8 * u, g = 5 * u;
                    for (int a = 0; a < 3; a++)
                        for (int b = 0; b < 3; b++)
                            rr(c, cx - (3 * d + 2 * g) / 2 + a * (d + g), cy - (3 * d + 2 * g) / 2 + b * (d + g), d, d, 2 * u, q);
                    break;
                }
                case K_MINE: {
                    q.setColor(0xFFB8C2D0);
                    c.drawCircle(cx, cy + 2 * u, 15 * u, q);
                    q.setColor(0xFF2A3342);
                    c.drawCircle(cx, cy + 2 * u, 11 * u, q);
                    q.setColor(0xFFFF6B6B);
                    c.drawCircle(cx - 4 * u, cy - 2 * u, 2.2f * u, q);
                    q.setColor(0xFFFFD166);
                    rr(c, cx + 1 * u, cy - 12 * u, 3 * u, 10 * u, 1.5f * u, q);
                    break;
                }
                case K_BAG: {
                    q.setColor(0xFFFFC46B);
                    rr(c, cx - 14 * u, cy - 8 * u, 28 * u, 24 * u, 4 * u, q);
                    q.setColor(0xFF3A2A10);
                    rr(c, cx - 6 * u, cy - 15 * u, 12 * u, 9 * u, 5 * u, q);
                    q.setColor(0xFFFFC46B);
                    rr(c, cx - 5 * u, cy - 13 * u, 10 * u, 12 * u, 5 * u, q);
                    break;
                }
                case K_CAL: {
                    q.setColor(0xFF7EE0B0);
                    rr(c, cx - 14 * u, cy - 17 * u, 28 * u, 34 * u, 4 * u, q);
                    q.setColor(0xFF10201A);
                    rr(c, cx - 10 * u, cy - 13 * u, 20 * u, 8 * u, 2 * u, q);
                    for (int a = 0; a < 3; a++)
                        for (int b = 0; b < 3; b++)
                            c.drawCircle(cx - 8 * u + a * 8 * u, cy + 1 * u + b * 6 * u, 2 * u, q);
                    break;
                }
                case K_NOTE: {
                    q.setColor(0xFFF2F5FA);
                    rr(c, cx - 13 * u, cy - 17 * u, 26 * u, 34 * u, 3 * u, q);
                    q.setColor(0xFF9AA7BB);
                    for (int a = 0; a < 5; a++) rr(c, cx - 9 * u, cy - 11 * u + a * 6 * u, 18 * u, 1.8f * u, 1 * u, q);
                    q.setColor(0xFF7FC8FF);
                    rr(c, cx + 4 * u, cy - 20 * u, 4 * u, 14 * u, 2 * u, q);
                    break;
                }
                case K_PAINT: {
                    q.setColor(0xFFFF9F6B);
                    c.drawCircle(cx - 3 * u, cy - 3 * u, 12 * u, q);
                    q.setColor(0xFF2A1A12);
                    c.drawCircle(cx - 7 * u, cy - 7 * u, 2.4f * u, q);
                    q.setColor(0xFF8FE3FF);
                    rr(c, cx + 5 * u, cy + 2 * u, 12 * u, 4 * u, 2 * u, q);
                    break;
                }
                case K_GEAR: {
                    q.setColor(0xFF9FB4FF);
                    c.drawCircle(cx, cy, 13 * u, q);
                    q.setColor(0xFF101622);
                    c.drawCircle(cx, cy, 5 * u, q);
                    q.setColor(0xFF9FB4FF);
                    for (int a = 0; a < 8; a++) {
                        double ang = Math.toRadians(a * 45);
                        c.drawCircle((float) (cx + Math.cos(ang) * 15 * u), (float) (cy + Math.sin(ang) * 15 * u), 3.4f * u, q);
                    }
                    break;
                }
                case K_TRASH: {
                    q.setColor(0xFFAEB9C8);
                    rr(c, cx - 13 * u, cy - 10 * u, 26 * u, 27 * u, 3 * u, q);
                    q.setColor(0xFF2A3342);
                    for (int a = -1; a <= 1; a++) rr(c, cx - 2 * u + a * 7 * u, cy - 5 * u, 3 * u, 19 * u, 1.5f * u, q);
                    q.setColor(0xFFAEB9C8);
                    rr(c, cx - 16 * u, cy - 15 * u, 32 * u, 4 * u, 2 * u, q);
                    break;
                }
                case K_CAM: {
                    q.setColor(0xFFC9D6E8);
                    rr(c, cx - 17 * u, cy - 10 * u, 34 * u, 22 * u, 4 * u, q);
                    q.setColor(0xFF1A2230);
                    c.drawCircle(cx, cy + 1 * u, 8 * u, q);
                    q.setColor(0xFF8FE3FF);
                    c.drawCircle(cx, cy + 1 * u, 4 * u, q);
                    q.setColor(0xFFC9D6E8);
                    rr(c, cx - 6 * u, cy - 16 * u, 12 * u, 5 * u, 2 * u, q);
                    q.setColor(0xFFFFD166);
                    c.drawCircle(cx + 12 * u, cy - 6 * u, 2 * u, q);
                    break;
                }
                case K_MUSIC: {
                    q.setColor(0xFFB79CFF);
                    rr(c, cx + 4 * u, cy - 18 * u, 4 * u, 24 * u, 2 * u, q);
                    rr(c, cx + 8 * u, cy - 18 * u, 3 * u, 9 * u, 1.5f * u, q);
                    c.drawCircle(cx + 1 * u, cy + 8 * u, 7 * u, q);
                    c.drawCircle(cx + 11 * u, cy + 4 * u, 5.5f * u, q);
                    break;
                }
                case K_VIDEO: {
                    q.setColor(0xFF7FD3FF);
                    rr(c, cx - 16 * u, cy - 12 * u, 32 * u, 24 * u, 4 * u, q);
                    q.setColor(0xFF0E1622);
                    Path tri = new Path();
                    tri.moveTo(cx - 4 * u, cy - 7 * u);
                    tri.lineTo(cx + 7 * u, cy);
                    tri.lineTo(cx - 4 * u, cy + 7 * u);
                    tri.close();
                    c.drawPath(tri, q);
                    break;
                }
                case K_WEATHER: {
                    q.setColor(0xFFFFD166);
                    c.drawCircle(cx - 4 * u, cy - 6 * u, 9 * u, q);
                    q.setColor(0xFFCFE2F5);
                    c.drawCircle(cx + 2 * u, cy + 4 * u, 8 * u, q);
                    c.drawCircle(cx + 11 * u, cy + 5 * u, 6 * u, q);
                    rr(c, cx - 5 * u, cy + 5 * u, 18 * u, 7 * u, 3.5f * u, q);
                    break;
                }
                default: {
                    q.setColor(0xFF8FC7FF);
                    c.drawCircle(cx, cy, 15 * u, q);
                    q.setStyle(Paint.Style.STROKE);
                    q.setStrokeWidth(1.4f * u);
                    q.setColor(0xFF0E1A28);
                    c.drawCircle(cx, cy, 15 * u, q);
                    c.drawLine(cx - 14 * u, cy, cx + 14 * u, cy, q);
                    RectF e = new RectF(cx - 7 * u, cy - 15 * u, cx + 7 * u, cy + 15 * u);
                    c.drawOval(e, q);
                    q.setStyle(Paint.Style.FILL);
                    break;
                }
            }
        }

        boolean hasMaximized() {
            for (Win w : wins) if (!w.minimized && w.maximized) return true;
            return false;
        }

        void drawSnapHint(Canvas c) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x2E4A8DFF);
            if (snapHint == 1) c.drawRect(0, 0, W / 2f, taskY - dp(6), p);
            else if (snapHint == 2) c.drawRect(W / 2f, 0, W, taskY - dp(6), p);
            else c.drawRect(0, 0, W, taskY - dp(6), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            p.setColor(0xAA7FD3FF);
            if (snapHint == 1) c.drawRect(dp(2), dp(2), W / 2f - dp(2), taskY - dp(8), p);
            else if (snapHint == 2) c.drawRect(W / 2f + dp(2), dp(2), W - dp(2), taskY - dp(8), p);
            else c.drawRect(dp(2), dp(2), W - dp(2), taskY - dp(8), p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFDCE9FF);
            p.setTextSize(dp(11));
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(snapHint == 1 ? "贴靠左半屏" : snapHint == 2 ? "贴靠右半屏" : "最大化", W / 2f, dp(26), p);
            p.setTextAlign(Paint.Align.LEFT);
        }

        void toggleMaximize(Win w) {
            menuOpen = false; qsOpen = false;
            if (!w.maximized && w.snapSide == 0) {
                w.rx = w.x; w.ry = w.y; w.rw = w.w; w.rh = w.h;
            }
            if (w.maximized || w.snapSide != 0) {
                w.x = w.rx; w.y = w.ry; w.w = w.rw; w.h = w.rh;
                w.maximized = false; w.snapSide = 0;
            } else {
                w.x = 0; w.y = 0; w.w = W; w.h = H;
                w.maximized = true; w.snapSide = 0;
            }
            wins.remove(w); wins.add(w);
            syncChildren(); invalidate();
        }

        void drawTaskbar(Canvas c) {
            p.setColor(0xCC0D1424);
            rr(c, taskX, taskY, taskW, taskH, dp(14), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            p.setColor(0x33FFFFFF);
            rr(c, taskX, taskY, taskW, taskH, dp(14), p);
            p.setStyle(Paint.Style.FILL);
            float bx = taskX + dp(8), by = taskY + dp(8), bw = dp(100), bh = taskH - dp(16);
            p.setColor(menuOpen ? 0x664A8DFF : 0x33FFFFFF);
            rr(c, bx, by, bw, bh, dp(10), p);
            p.setColor(0xFF9ED2FF);
            float mx = bx + dp(14), my = by + bh / 2f - dp(9), q = dp(8), g2 = dp(2);
            rr(c, mx, my, q, q, dp(1.5f), p);
            rr(c, mx + q + g2, my, q, q, dp(1.5f), p);
            rr(c, mx, my + q + g2, q, q, dp(1.5f), p);
            rr(c, mx + q + g2, my + q + g2, q, q, dp(1.5f), p);
            txt.setColor(0xFFF4F8FF);
            txt.setTextSize(dp(14));
            txt.setTextAlign(Paint.Align.LEFT);
            c.drawText("开始", mx + 2 * q + g2 + dp(8), by + bh / 2f + dp(5), txt);
            float sx = bx + bw + dp(10);
            float sw = Math.min(dp(320), taskW - bw - dp(320));
            float sy = taskY + dp(9), sh = taskH - dp(18);
            p.setColor(0x26FFFFFF);
            rr(c, sx, sy, sw, sh, dp(9), p);
            p.setColor(0xFF9FB0C8);
            float lx = sx + dp(14), ly = sy + sh / 2f;
            c.drawCircle(lx + dp(5), ly - dp(2), dp(6), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            c.drawLine(lx + dp(9.5f), ly + dp(2.5f), lx + dp(13), ly + dp(6), p);
            p.setStyle(Paint.Style.FILL);
            txt.setColor(0xFF9FB0C8);
            txt.setTextSize(dp(13));
            c.drawText("搜索应用与文件", lx + dp(22), ly + dp(4.5f), txt);
            float chipX = sx + sw + dp(10);
            float chipEnd = taskX + taskW - dp(128);
            int shown = 0;
            for (Win w : wins) {
                if (shown >= 4 || chipX + dp(84) > chipEnd) break;
                p.setColor(w.minimized ? 0x14FFFFFF : 0x33FFFFFF);
                rr(c, chipX, taskY + dp(9), dp(80), taskH - dp(18), dp(9), p);
                drawGlyph(c, glyphForWindow(w.kind), chipX + dp(8), taskY + dp(14), dp(20));
                txt.setColor(0xFFE6EDF9);
                txt.setTextSize(dp(9.5f));
                txt.setTextAlign(Paint.Align.LEFT);
                String nm = w.title.length() > 4 ? w.title.substring(0, 4) : w.title;
                c.drawText(nm, chipX + dp(32), taskY + taskH / 2f + dp(3), txt);
                chipX += dp(86);
                shown++;
            }
            float ex = taskX + taskW - dp(112);
            p.setColor(0x1F7FD3FF);
            rr(c, ex - dp(34), taskY + taskH / 2f - dp(11), dp(76), dp(22), dp(7), p);
            txt.setColor(0xFF8FD3FF);
            txt.setTextSize(dp(10));
            txt.setTextAlign(Paint.Align.CENTER);
            c.drawText(ENGINE_SHORT[Math.max(0, Math.min(4, engineIndex))], ex, taskY + taskH / 2f + dp(4), txt);
            Date now = new Date();
            txt.setTextAlign(Paint.Align.RIGHT);
            txt.setColor(0xFFF2F6FC);
            txt.setTextSize(dp(13));
            c.drawText(new SimpleDateFormat("HH:mm", Locale.CHINA).format(now), taskX + taskW - dp(20), taskY + taskH / 2f - dp(2), txt);
            txt.setColor(0xFF9FB0C8);
            txt.setTextSize(dp(11));
            c.drawText(new SimpleDateFormat("yyyy/M/d", Locale.CHINA).format(now), taskX + taskW - dp(20), taskY + taskH / 2f + dp(14), txt);
        }

        float qsPanelW() { return dp(380); }
        float qsPanelH() { return dp(238); }
        float qsPanelX() { return taskX + taskW - qsPanelW() - dp(12); }
        float qsPanelY() { return taskY - qsPanelH() - dp(10); }

        void drawQuickPanel(Canvas c) {
            float px = qsPanelX(), py = qsPanelY(), pw = qsPanelW(), ph = qsPanelH();
            p.setColor(0xF20B1424);
            rr(c, px, py, pw, ph, dp(16), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            p.setColor(0x33FFFFFF);
            rr(c, px, py, pw, ph, dp(16), p);
            p.setStyle(Paint.Style.FILL);
            label(c, "控制中心", px + dp(20), py + dp(30), 14, 0xFFEAF2FF);
            label(c, "快速设置 · 亮度 · 音量", px + dp(20), py + dp(48), 9.5f, 0xFF7C8DA6);

            String[] names = {"Wi-Fi", "蓝牙", "飞行模式", "勿扰"};
            boolean[] on = {qsWifi, qsBt, qsAir, qsDnd};
            for (int i = 0; i < 4; i++) {
                float tx = px + dp(16) + i * dp(88), ty = py + dp(62);
                p.setColor(on[i] ? 0x3D6FA8FF : 0x14FFFFFF);
                rr(c, tx, ty, dp(80), dp(56), dp(10), p);
                p.setColor(on[i] ? 0xFF9BE3FF : 0xFF7C8DA6);
                c.drawCircle(tx + dp(40), ty + dp(20), dp(9), p);
                txt.setColor(on[i] ? 0xFFEAF2FF : 0xFF9FB0C8);
                txt.setTextSize(dp(10.5f));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText(names[i], tx + dp(40), ty + dp(44), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
            label(c, "亮度", px + dp(20), py + dp(140), 10.5f, 0xFFC2D2E6);
            p.setColor(0x22FFFFFF);
            rr(c, px + dp(20), py + dp(150), pw - dp(40), dp(5), dp(2.5f), p);
            p.setColor(0xFFFFD166);
            rr(c, px + dp(20), py + dp(150), (pw - dp(40)) * qsBright, dp(5), dp(2.5f), p);
            label(c, "音量", px + dp(20), py + dp(184), 10.5f, 0xFFC2D2E6);
            p.setColor(0x22FFFFFF);
            rr(c, px + dp(20), py + dp(194), pw - dp(40), dp(5), dp(2.5f), p);
            p.setColor(0xFF7FD3FF);
            rr(c, px + dp(20), py + dp(194), (pw - dp(40)) * (qsVol / 100f), dp(5), dp(2.5f), p);
            label(c, String.valueOf(qsVol) + "%", px + pw - dp(36), py + dp(184), 9.5f, 0xFF9FB7D0);
        }

        void minimizeAll() {
            for (Win w : wins) w.minimized = true;
            menuOpen = false;
            qsOpen = false;
            syncChildren();
            invalidate();
        }

        void drawStartMenu(Canvas c) {
            p.setColor(0xF00B1220);
            rr(c, menuX, menuY, menuW, menuH, dp(16), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            p.setColor(0x33FFFFFF);
            rr(c, menuX, menuY, menuW, menuH, dp(16), p);
            p.setStyle(Paint.Style.FILL);
            txt.setColor(0xFFF5F9FF);
            txt.setTextSize(dp(17));
            txt.setTextAlign(Paint.Align.LEFT);
            c.drawText("星云 OS", menuX + dp(24), menuY + dp(38), txt);
            txt.setColor(0xFF8FA2BC);
            txt.setTextSize(dp(11.5f));
            c.drawText("所有应用", menuX + dp(24), menuY + dp(58), txt);
            int cols = 6;
            float cellW = (menuW - dp(32)) / cols, cellH = dp(70);
            float top = menuY + dp(70);
            int rows = Math.max(1, (int) Math.floor((menuH - dp(92)) / cellH));
            for (int i = 0; i < apps.size(); i++) {
                int col = i / Math.max(1, rows), row = i % Math.max(1, rows);
                if (col >= cols) break;
                float cx = menuX + dp(16) + col * cellW, cy = top + row * cellH;
                p.setColor(0x1AFFFFFF);
                rr(c, cx + dp(4), cy, cellW - dp(8), cellH - dp(8), dp(10), p);
                drawGlyph(c, apps.get(i).kind, cx + dp(4) + (cellW - dp(8) - dp(30)) / 2f, cy + dp(6), dp(30));
                txt.setColor(0xFFE6EDF9);
                txt.setTextSize(dp(11.5f));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText(apps.get(i).name, cx + cellW / 2f, cy + cellH - dp(9), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
            // 底部：显示桌面 / 关机
            float sy = menuY + menuH - dp(46);
            float fw = (menuW - dp(48)) / 2f;
            p.setColor(0x1FFFFFFF);
            rr(c, menuX + dp(16), sy, fw, dp(34), dp(9), p);
            rr(c, menuX + dp(32) + fw, sy, fw, dp(34), dp(9), p);
            txt.setColor(0xFFC9D6E8);
            txt.setTextSize(dp(12.5f));
            txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("显示桌面", menuX + dp(16) + fw / 2f, sy + dp(22), txt);
            c.drawText("关  机", menuX + dp(32) + fw + fw / 2f, sy + dp(22), txt);
            txt.setTextAlign(Paint.Align.LEFT);
        }

        void drawWindowChrome(Canvas c, Win w) {
            p.setColor(0x66000000);
            rr(c, w.x + dp(4), w.y + dp(6), w.w, w.h, dp(12), p);
            p.setColor(0xFF121A28);
            rr(c, w.x, w.y, w.w, w.h, dp(12), p);
            p.setColor(0x2E7FB8FF);
            rr(c, w.x, w.y, w.w, dp(40), dp(12), p);
            c.drawRect(w.x, w.y + dp(26), w.x + w.w, w.y + dp(40), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            p.setColor(0x33FFFFFF);
            rr(c, w.x, w.y, w.w, w.h, dp(12), p);
            p.setStyle(Paint.Style.FILL);
            txt.setColor(0xFFEAF2FF);
            txt.setTextSize(dp(13.5f));
            txt.setTextAlign(Paint.Align.LEFT);
            c.drawText(w.title, w.x + dp(16), w.y + dp(26), txt);
            float cxx = w.x + w.w - dp(26), cyy = w.y + dp(20);
            p.setColor(0x33FFFFFF);
            c.drawCircle(cxx, cyy, dp(11), p);
            float mxx = cxx - dp(30);
            p.setColor(0x22FFFFFF);
            c.drawCircle(mxx, cyy, dp(11), p);
            p.setColor(0xFFE8EFFF);
            rr(c, mxx - dp(6), cyy - dp(1.5f), dp(12), dp(3), dp(1.5f), p);
            float zxx = cxx - dp(60);
            p.setColor(0x22FFFFFF);
            c.drawCircle(zxx, cyy, dp(11), p);
            p.setColor(0xFFE8EFFF);
            if (w.maximized) {
                rr(c, zxx - dp(5), cyy - dp(5), dp(8), dp(8), dp(1), p);
                rr(c, zxx - dp(2), cyy - dp(8), dp(8), dp(8), dp(1), p);
            } else {
                rr(c, zxx - dp(6), cyy - dp(6), dp(12), dp(12), dp(1.5f), p);
            }
            p.setColor(0xFFE8EFFF);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            c.drawLine(cxx - dp(4), cyy - dp(4), cxx + dp(4), cyy + dp(4), p);
            c.drawLine(cxx + dp(4), cyy - dp(4), cxx - dp(4), cyy + dp(4), p);
            p.setStyle(Paint.Style.FILL);
        }

        void drawWindows(Canvas c) {
            for (Win w : wins) {
                if (w.minimized) continue;
                drawWindowChrome(c, w);
                drawContent(c, w);
            }
        }

        void drawContent(Canvas c, Win w) {
            if (w.kind == W_SEARCH) {
                // 搜索框是原生控件，固定在标题栏下方；只让结果列表滚动。
                drawSearchHeader(c, w);
                c.save();
                c.clipRect(w.x + dp(1), w.y + viewTop(w), w.x + w.w - dp(1), w.y + w.h - dp(1));
                c.translate(0, -scrollOff(w));
                drawSearchResults(c, w);
                c.restore();
                drawScrollbar(c, w);
            } else if (scrollable(w.kind) || w.kind == W_ENGINE) {
                c.save();
                c.clipRect(w.x + dp(1), w.y + viewTop(w), w.x + w.w - dp(1), w.y + w.h - dp(1));
                c.translate(0, -scrollOff(w));
                drawContentRaw(c, w);
                c.restore();
                drawScrollbar(c, w);
            } else {
                drawContentRaw(c, w);
            }
        }

        float viewTop(Win w) {
            // 搜索窗口顶部留出原生搜索框与结果标题，避免结果滚到搜索框上。
            return w.kind == W_SEARCH ? dp(116) : dp(41);
        }

        boolean scrollable(int kind) {
            // 原生控件（记事本、网页）由控件自身滚动；账户/搜索改为窗口滚动。
            if (kind == W_NOTE || kind == W_WEB
                    || kind == W_ENGINE || kind == W_EXPLORER || kind == W_DEVMODE
                    || kind == W_GAME || kind == W_UPDATE) return false;
            return true;
        }

        float contentHeight(Win w) {
            switch (w.kind) {
                case W_APPS: return dp(54) + Math.min(apps.size(), 15) / 3f * dp(86) + dp(8);
                case W_STORE: return dp(56) + SHOP_APPS.length * dp(66) + dp(8);
                case W_SHOP: return dp(86) + (storeTab == 0 ? SHOP_THEMES.length : SHOP_PACKS.length) * dp(66) + dp(8);
                case W_COMPUTER: return dp(50) + dp(18) + 3 * dp(50) + dp(14) + dp(18) + 5 * dp(42) + dp(8);
                case W_EXPLORER: return dp(430);
                case W_DEVMODE: return dp(360);
                case W_UPDATE: return dp(360);
                case W_TRASH: return dp(52) + Math.max(1, trashApps.size()) * dp(46) + dp(8);
                case W_DEV: return dp(58) + 78 * dp(22) + dp(8);
                case W_ABOUT: return dp(500);
                case W_TASKS: return dp(52) + wins.size() * dp(42) + dp(8);
                case W_WEATHERAPP: return dp(170) + WEATHER_7.length * dp(34) + dp(8);
                case W_MUSICAPP: return dp(174) + TRACKS.length * dp(54) + dp(8);
                case W_VIDEOAPP: return dp(196) + dp(112) + dp(8);
                case W_DRIVE: return dp(84) + DRIVE_FILES.length * dp(58) + dp(8);
                case W_SETTINGS: return dp(310);
                case W_ACCOUNT: return dp(560);
                case W_SEARCH: return dp(116) + Math.max(1, searchAppHits().size() + searchFileHits().size()) * dp(46) + dp(8);
                case W_ENGINE: return dp(78) + 4 * dp(70) + dp(64) + dp(6);
                default: return w.h;
            }
        }

        float maxScroll(Win w) {
            float viewH = w.h - viewTop(w);
            return Math.max(0, contentHeight(w) - viewH);
        }

        float scrollOff(Win w) {
            Float f = scroll.get(w.kind);
            return f == null ? 0 : Math.max(0, Math.min(maxScroll(w), f));
        }

        void drawScrollbar(Canvas c, Win w) {
            float viewH = w.h - viewTop(w), max = maxScroll(w);
            if (max <= 0) return;
            if (w.kind == W_ENGINE) {
                float trackX = w.x + w.w - dp(14);
                float trackY = w.y + dp(46), trackH = viewH - dp(10);
                p.setColor(0x1FFFFFFF);
                rr(c, trackX, trackY, dp(10), trackH, dp(5), p);
                float thumbH = Math.max(dp(42), trackH * (viewH / contentHeight(w)));
                float off = scrollOff(w);
                float thumbY = trackY + (trackH - thumbH) * (off / max);
                p.setColor(0xCC9BD7FF);
                rr(c, trackX, thumbY, dp(10), thumbH, dp(5), p);
                p.setColor(0x660B1522);
                for (int i = 1; i <= 3; i++) {
                    float gy = thumbY + thumbH * i / 4f;
                    c.drawLine(trackX + dp(2), gy, trackX + dp(8), gy, p);
                }
                return;
            }
            float trackX = w.x + w.w - dp(9);
            float trackY = w.y + viewTop(w) + dp(5), trackH = viewH - dp(10);
            p.setColor(0x33FFFFFF);
            rr(c, trackX, trackY, dp(6), trackH, dp(3), p);
            float thumbH = Math.max(dp(30), trackH * (viewH / contentHeight(w)));
            float off = scrollOff(w);
            float thumbY = trackY + (trackH - thumbH) * (off / max);
            p.setColor(0xCCCFE2FF);
            rr(c, trackX, thumbY, dp(6), thumbH, dp(3), p);
        }

        void drawContentRaw(Canvas c, Win w) {
            switch (w.kind) {
                case W_CALC: drawCalc(c, w); break;
                case W_MINE: drawMine(c, w); break;
                case W_PAINT: drawPaint(c, w); break;
                case W_SETTINGS: drawSettings(c, w); break;
                case W_ENGINE: drawEnginePanel(c, w); break;
                case W_COMPUTER: drawComputer(c, w); break;
                case W_EXPLORER: drawExplorer(c, w); break;
                case W_DEVMODE: drawDevMode(c, w); break;
                case W_UPDATE: drawUpdate(c, w); break;
                case W_STORE: drawStore(c, w); break;
                case W_SHOP: drawShop(c, w); break;
                case W_TASKS: drawTasks(c, w); break;
                case W_GAME: drawGame(c, w); break;
                case W_ABOUT: drawAbout(c, w); break;
                case W_DEV: drawDev(c, w); break;
                case W_SEARCH: break; // 搜索窗口由 drawContent 固定标题 + 滚动结果
                case W_ACCOUNT: drawAccount(c, w); break;
                case W_MUSICAPP: drawMusicApp(c, w); break;
                case W_VIDEOAPP: drawVideoApp(c, w); break;
                case W_WEATHERAPP: drawWeatherApp(c, w); break;
                case W_DRIVE: drawDriveApp(c, w); break;
                case W_APPS: drawAppsPanel(c, w); break;
                case W_TRASH: drawTrash(c, w); break;
                case W_CAM: drawCamera(c, w); break;
                case W_NOTE: drawNoteChrome(c, w); break;
                case W_WEB:
                    if (browserExt) {
                        p.setColor(0xF20B1526);
                        c.drawRect(w.x + 1, w.y + w.h - dp(22), w.x + w.w - 1, w.y + w.h, p);
                        p.setColor(0xFF5CE1A0);
                        c.drawCircle(w.x + dp(16), w.y + w.h - dp(11), dp(3), p);
                        label(c, "扩展已启用 · 网页增强 · 缩放", w.x + dp(26), w.y + w.h - dp(7), 10, 0xFF9FB7D0);
                    }
                    break;
                default: drawInfo(c, w);
            }
        }

        void label(Canvas c, String s, float x, float y, float size, int color) {
            txt.setColor(color);
            txt.setTextSize(dp(size));
            txt.setTextAlign(Paint.Align.LEFT);
            c.drawText(s, x, y, txt);
        }

        void drawInfo(Canvas c, Win w) {
            label(c, w.title, w.x + dp(22), w.y + dp(78), 15, 0xFFDDE8F8);
            label(c, "该模块尚未接入", w.x + dp(22), w.y + dp(106), 12, 0xFF8FA2BC);
        }

        void drawCalc(Canvas c, Win w) {
            float pad = dp(12), dx = w.x + pad, dy = w.y + dp(40) + pad, dw = w.w - 2 * pad, displayH = dp(46);
            p.setColor(0xFF0A1220);
            rr(c, dx, dy, dw, displayH, dp(8), p);
            txt.setColor(0xFFBEE3FF);
            txt.setTextSize(dp(20));
            txt.setTextAlign(Paint.Align.RIGHT);
            c.drawText(calcExpr, dx + dw - dp(12), dy + displayH - dp(14), txt);
            float gx = dp(8), gy = dp(8), bw = (dw - 3 * gx) / 4f;
            float top = dy + displayH + dp(10);
            float bh = (w.y + w.h - dp(10) - top - 4 * gy) / 5f;
            for (int i = 0; i < CALC_KEYS.length; i++) {
                int col = i % 4, row = i / 4;
                float bx = dx + col * (bw + gx), by = top + row * (bh + gy);
                boolean op = (i % 4 == 3) || i == 0 || i == 19;
                p.setColor(op ? 0x3D6FA8FF : 0x1FFFFFFF);
                rr(c, bx, by, bw, bh, dp(7), p);
                txt.setColor(op ? 0xFFD9E9FF : 0xFFF3F7FF);
                txt.setTextSize(dp(15));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText(CALC_KEYS[i], bx + bw / 2f, by + bh / 2f + dp(6), txt);
            }
            txt.setTextAlign(Paint.Align.LEFT);
        }

        float mineCell(Win w) {
            float availW = w.w - 2 * dp(14), availH = w.h - dp(40) - dp(56);
            return Math.min(availW / MCOLS, availH / MROWS);
        }

        void initMine() {
            if (mineInit) return;
            mineInit = true;
            mineDead = mineWin = false;
            Random rnd = new Random();
            for (int i = 0; i < MROWS; i++) for (int j = 0; j < MCOLS; j++) {
                mineCount[i][j] = 0; opened[i][j] = false; flagged[i][j] = false;
            }
            int placed = 0;
            while (placed < 14) {
                int i = rnd.nextInt(MROWS), j = rnd.nextInt(MCOLS);
                if (mineCount[i][j] == -1) continue;
                mineCount[i][j] = -1; placed++;
            }
            for (int i = 0; i < MROWS; i++) for (int j = 0; j < MCOLS; j++) {
                if (mineCount[i][j] == -1) continue;
                int n = 0;
                for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
                    int ii = i + a, jj = j + b;
                    if (ii >= 0 && ii < MROWS && jj >= 0 && jj < MCOLS && mineCount[ii][jj] == -1) n++;
                }
                mineCount[i][j] = n;
            }
        }

        void reveal(int i, int j) {
            if (i < 0 || i >= MROWS || j < 0 || j >= MCOLS || opened[i][j] || flagged[i][j]) return;
            opened[i][j] = true;
            if (mineCount[i][j] == -1) { mineDead = true; return; }
            if (mineCount[i][j] == 0) {
                for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) reveal(i + a, j + b);
            }
        }

        void drawMine(Canvas c, Win w) {
            initMine();
            float cell = mineCell(w);
            float ox = w.x + (w.w - cell * MCOLS) / 2f, oy = w.y + dp(40) + dp(12);
            label(c, (mineDead ? "踩雷了，点任意格重开" : mineWin ? "通关！点任意格重开" : "轻点翻开 · 长按插旗 · 共 14 颗雷"),
                    w.x + dp(14), w.y + dp(64), 11.5f, mineDead ? 0xFFFF8080 : 0xFF9FB0C8);
            for (int i = 0; i < MROWS; i++) for (int j = 0; j < MCOLS; j++) {
                float x = ox + j * cell, y = oy + i * cell;
                p.setColor(0x1FFFFFFF);
                if (opened[i][j]) p.setColor(mineCount[i][j] == -1 ? 0xAA552222 : 0x33FFFFFF);
                if (flagged[i][j]) p.setColor(0xAA1E3A5E);
                rr(c, x + dp(1), y + dp(1), cell - dp(2), cell - dp(2), dp(3), p);
                if (opened[i][j]) {
                    if (mineCount[i][j] == -1) {
                        p.setColor(0xFFFF6B6B);
                        c.drawCircle(x + cell / 2f, y + cell / 2f, cell * 0.26f, p);
                    } else if (mineCount[i][j] > 0) {
                        txt.setColor(numColor(mineCount[i][j]));
                        txt.setTextSize(Math.min(dp(15), cell * 0.55f));
                        txt.setTextAlign(Paint.Align.CENTER);
                        c.drawText(String.valueOf(mineCount[i][j]), x + cell / 2f, y + cell / 2f + cell * 0.18f, txt);
                        txt.setTextAlign(Paint.Align.LEFT);
                    }
                } else if (flagged[i][j]) {
                    p.setColor(0xFFFFD166);
                    c.drawCircle(x + cell / 2f, y + cell / 2f, cell * 0.2f, p);
                    p.setColor(0xFF8A6A10);
                    c.drawLine(x + cell / 2f, y + cell / 2f - cell * 0.2f, x + cell / 2f, y + cell * 0.18f, p);
                }
            }
            if (mineDead || mineWin) {
                p.setColor(0xAA0B1220);
                rr(c, w.x + dp(20), w.y + w.h - dp(46), w.w - dp(40), dp(30), dp(8), p);
                txt.setColor(0xFFEAF2FF);
                txt.setTextSize(dp(12));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText("点任意格子重新开局", w.x + w.w / 2f, w.y + w.h - dp(25), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
        }

        int numColor(int n) {
            switch (n) {
                case 1: return 0xFF8FC7FF;
                case 2: return 0xFF7EE0B0;
                case 3: return 0xFFFFD166;
                case 4: return 0xFFFF9F6B;
                default: return 0xFFFF8080;
            }
        }

        int mineHit(Win w, float x, float y) {
            float cell = mineCell(w);
            float ox = w.x + (w.w - cell * MCOLS) / 2f, oy = w.y + dp(40) + dp(12);
            if (x < ox || y < oy) return -1;
            int j = (int) ((x - ox) / cell), i = (int) ((y - oy) / cell);
            if (i < 0 || i >= MROWS || j < 0 || j >= MCOLS) return -1;
            return i * MCOLS + j;
        }

        void drawPaint(Canvas c, Win w) {
            float pad = dp(10);
            float top = w.y + dp(46), left = w.x + pad, right = w.x + w.w - pad;
            p.setColor(0xFF0A1220);
            rr(c, left, top, right - left, w.h - dp(56), dp(8), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(3));
            for (float[] s : strokes) {
                p.setColor((int) s[4]);
                p.setStrokeWidth(dp(3));
                c.drawLine(s[0], s[1], s[2], s[3], p);
            }
            p.setStyle(Paint.Style.FILL);
            int[] cols = {0xFF7FD3FF, 0xFFFFD166, 0xFFFF8A80, 0xFF7EE0B0};
            float cy = w.y + w.h - dp(22);
            for (int i = 0; i < cols.length; i++) {
                p.setColor(cols[i]);
                c.drawCircle(left + dp(20) + i * dp(34), cy, dp(10), p);
                if (paintColor == cols[i]) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(dp(2));
                    p.setColor(0xFFEAF2FF);
                    c.drawCircle(left + dp(20) + i * dp(34), cy, dp(13), p);
                    p.setStyle(Paint.Style.FILL);
                }
            }
            label(c, "在框内拖动即可作画", right - dp(140), cy + dp(4), 11, 0xFF6C7A90);
        }

        void drawSettings(Canvas c, Win w) {
            float y0 = w.y + dp(64);
            label(c, "显示图标名称", w.x + dp(20), y0 + dp(16), 13, 0xFFDDE8F8);
            p.setColor(showLabels ? 0x664A8DFF : 0x22FFFFFF);
            rr(c, w.x + w.w - dp(70), y0 + dp(2), dp(46), dp(22), dp(11), p);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(w.x + w.w - dp(70) + (showLabels ? dp(35) : dp(11)), y0 + dp(13), dp(8), p);

            label(c, "壁纸暗化（提升可读性）", w.x + dp(20), y0 + dp(62), 13, 0xFFDDE8F8);
            p.setColor(dimWall ? 0x664A8DFF : 0x22FFFFFF);
            rr(c, w.x + w.w - dp(70), y0 + dp(48), dp(46), dp(22), dp(11), p);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(w.x + w.w - dp(70) + (dimWall ? dp(35) : dp(11)), y0 + dp(59), dp(8), p);

            label(c, "系统引擎", w.x + dp(20), y0 + dp(108), 13, 0xFFDDE8F8);
            label(c, ENGINE_NAMES[engineIndex], w.x + dp(20), y0 + dp(126), 10.5f, 0xFF8FC7FF);
            p.setColor(0x3D6FA8FF);
            rr(c, w.x + w.w - dp(84), y0 + dp(98), dp(62), dp(26), dp(7), p);
            txt.setColor(0xFFDCE9FF); txt.setTextSize(dp(11)); txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("切换", w.x + w.w - dp(53), y0 + dp(115), txt); txt.setTextAlign(Paint.Align.LEFT);

            if (systemExt) {
                label(c, "系统扩展 · 任务管理器", w.x + dp(20), y0 + dp(154), 13, 0xFFDDE8F8);
                p.setColor(0x3D6FA8FF);
                rr(c, w.x + w.w - dp(96), y0 + dp(140), dp(72), dp(24), dp(7), p);
                txt.setColor(0xFFDCE9FF); txt.setTextSize(dp(11));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText("打开", w.x + w.w - dp(60), y0 + dp(156), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
            if (developerMode) {
                label(c, "开发者选项", w.x + dp(20), y0 + dp(204), 13, 0xFFFFD166);
                label(c, "布局边界 · 触摸坐标 · 原生基准", w.x + dp(20), y0 + dp(222), 10.5f, 0xFF8FA2BC);
                p.setColor(0x3D6FA8FF);
                rr(c, w.x + w.w - dp(96), y0 + dp(198), dp(72), dp(26), dp(7), p);
                txt.setColor(0xFFDCE9FF); txt.setTextSize(dp(11));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText("打开", w.x + w.w - dp(60), y0 + dp(216), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
            label(c, "当前权限 Lv." + userLevel + " · " + USER_LEVEL_NAMES[userLevel - 1]
                    + "  |  星云 OS 4.0.0 · 正式版", w.x + dp(20), w.y + w.h - dp(18), 10.5f, 0xFF6C7A90);
        }

        void drawComputer(Canvas c, Win w) {
            float y = w.y + dp(50);
            label(c, "设备与驱动器", w.x + dp(18), y + dp(12), 10.5f, 0xFF8FA2BC);
            y += dp(18);
            String[][] devices = {
                    {"本地磁盘 C:", "系统盘 · 24.6 GB 可用", "C:"},
                    {"本地磁盘 D:", "资料盘 · 108 GB 可用", "D:"},
                    {"Nebula 云盘", "已同步 1,204 个文件", "云盘"}};
            for (String[] row : devices) {
                p.setColor(0x14FFFFFF);
                rr(c, w.x + dp(14), y, w.w - dp(28), dp(44), dp(8), p);
                drawGlyph(c, K_DRIVE, w.x + dp(24), y + dp(8), dp(28));
                label(c, row[0], w.x + dp(62), y + dp(18), 13, 0xFFE6EDF9);
                label(c, row[1], w.x + dp(62), y + dp(34), 10.5f, 0xFF8FA2BC);
                label(c, "›", w.x + w.w - dp(28), y + dp(26), 15, 0xFF8FA2BC);
                y += dp(50);
            }
            y += dp(14);
            label(c, "常用位置", w.x + dp(18), y + dp(12), 10.5f, 0xFF8FA2BC);
            y += dp(18);
            String[][] places = {
                    {"桌面", "快捷方式与项目", "桌面"},
                    {"文档", "说明、日志与旧版本", "文档"},
                    {"下载", "安装包与素材", "下载"},
                    {"图片", "壁纸与截图", "图片"},
                    {"资源管理器", "浏览电脑中的文件和文件夹", "此电脑"}};
            for (String[] row : places) {
                p.setColor(0x14FFFFFF);
                rr(c, w.x + dp(14), y, w.w - dp(28), dp(38), dp(8), p);
                drawGlyph(c, K_GRID, w.x + dp(24), y + dp(7), dp(24));
                label(c, row[0], w.x + dp(58), y + dp(16), 12.5f, 0xFFE6EDF9);
                label(c, row[1], w.x + dp(150), y + dp(16), 10.2f, 0xFF8FA2BC);
                label(c, "›", w.x + w.w - dp(28), y + dp(22), 15, 0xFF8FA2BC);
                y += dp(42);
            }
        }

        String[][] explorerRows() {
            if ("此电脑".equals(explorerPath)) {
                return new String[][]{{"本地磁盘 C:", "系统盘 · 24.6 GB 可用", "C:"},
                        {"本地磁盘 D:", "资料盘 · 108 GB 可用", "D:"},
                        {"Nebula 云盘", "已同步 1,204 个文件", "云盘"},
                        {"网络位置", "未连接", ""}};
            }
            if ("C:".equals(explorerPath)) {
                return new String[][]{{"Windows", "系统文件 · 只读", "C:/Windows"},
                        {"Program Files", "已安装应用", "C:/Program Files"},
                        {"Users", "用户目录", "C:/Users"},
                        {"星云 OS", "系统源码与资源", "C:/星云OS"},
                        {"readme.txt", "系统说明 · 2 KB", ""}};
            }
            if ("D:".equals(explorerPath)) {
                return new String[][]{{"资料", "文档与素材", "D:/资料"},
                        {"项目", "星云 OS 工程", "D:/项目"},
                        {"备份", "历史版本与 APK", "D:/备份"}};
            }
            if ("桌面".equals(explorerPath)) {
                return new String[][]{{"项目", "星云 OS 工程", "D:/项目"},
                        {"星云壁纸.jpg", "3840 × 2160 · 3.8 MB", ""},
                        {"说明.txt", "桌面说明 · 1 KB", ""}};
            }
            if ("文档".equals(explorerPath)) {
                return new String[][]{{"公测说明.md", "版本说明 · 9 KB", ""},
                        {"更新日志.md", "版本记录 · 19 KB", ""},
                        {"旧版本", "0.1–0.13.3 历史包", "D:/备份"}};
            }
            if ("下载".equals(explorerPath)) {
                return new String[][]{{"星云OS-0.13.3-beta-release.apk", "11.6 MB", ""},
                        {"星云OS-4.0.0-release.apk", "安装包 · 待生成", ""},
                        {"素材", "图标与壁纸", "D:/资料"}};
            }
            if ("图片".equals(explorerPath)) {
                return new String[][]{{"星云-秋叶吉他.jpg", "1773 × 2364", ""},
                        {"星云-绿荫白花.jpg", "1773 × 2364", ""},
                        {"星云-雪中红发.jpg", "1661 × 2524", ""}};
            }
            if ("音乐".equals(explorerPath)) {
                return new String[][]{{"星云主题曲.mp3", "原创配乐 · 2.1 MB", ""},
                        {"开机音效.wav", "系统音效 · 180 KB", ""}};
            }
            if ("云盘".equals(explorerPath)) {
                return new String[][]{{"备份", "1,204 个文件", "D:/备份"},
                        {"共享", "团队协作目录", ""},
                        {"回收站", "30 天内可恢复", ""}};
            }
            return new String[][]{{"返回此电脑", "查看设备与驱动器", "此电脑"}};
        }

        void openExplorer(String path) {
            explorerPath = path;
            newWin(W_EXPLORER, "资源管理器", dp(560), dp(430));
            invalidate();
        }

        String explorerParent() {
            if (explorerPath == null || "此电脑".equals(explorerPath)) return "此电脑";
            if (explorerPath.startsWith("C:/")) return "C:";
            if (explorerPath.startsWith("D:/")) return "D:";
            return "此电脑";
        }

        void drawExplorer(Canvas c, Win w) {
            float top = w.y + dp(48);
            p.setColor(0x1AFFFFFF);
            rr(c, w.x + dp(12), top, w.w - dp(24), dp(34), dp(7), p);
            p.setColor(0x3D6FA8FF);
            rr(c, w.x + dp(18), top + dp(5), dp(48), dp(24), dp(6), p);
            txt.setColor(0xFFDCE9FF); txt.setTextSize(dp(11)); txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("← 返回", w.x + dp(42), top + dp(21), txt);
            txt.setTextAlign(Paint.Align.LEFT);
            label(c, explorerPath, w.x + dp(78), top + dp(21), 12, 0xFF9BD7FF);
            label(c, "此电脑", w.x + w.w - dp(62), top + dp(21), 10, 0xFF8FA2BC);

            String[][] rows = explorerRows();
            float y = top + dp(44);
            for (String[] row : rows) {
                p.setColor(0x14FFFFFF);
                rr(c, w.x + dp(12), y, w.w - dp(24), dp(46), dp(8), p);
                boolean file = row[2].isEmpty();
                drawGlyph(c, file ? K_NOTE : K_DRIVE, w.x + dp(22), y + dp(9), dp(28));
                label(c, row[0], w.x + dp(60), y + dp(19), 13, 0xFFE6EDF9);
                label(c, row[1], w.x + dp(60), y + dp(35), 10.5f, 0xFF8FA2BC);
                if (!file) label(c, "›", w.x + w.w - dp(28), y + dp(29), 15, 0xFF8FA2BC);
                y += dp(50);
            }
            label(c, "资源管理器 · 双击文件夹进入 · 返回上一级", w.x + dp(16), w.y + w.h - dp(16), 10, 0xFF6C7A90);
        }

        void drawDevMode(Canvas c, Win w) {
            label(c, "开发者选项", w.x + dp(18), w.y + dp(58), 17, 0xFFFFD166);
            label(c, "连续点击「关于系统」的系统图标 3 次可开启", w.x + dp(18), w.y + dp(80), 10.5f, 0xFF8FA2BC);
            float y = w.y + dp(110);
            label(c, "显示布局边界", w.x + dp(20), y + dp(18), 13, 0xFFDDE8F8);
            label(c, "在窗口和屏幕边缘绘制调试框", w.x + dp(20), y + dp(34), 10.2f, 0xFF7C8DA6);
            p.setColor(devShowBounds ? 0x664A8DFF : 0x22FFFFFF);
            rr(c, w.x + w.w - dp(70), y + dp(4), dp(46), dp(22), dp(11), p);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(w.x + w.w - dp(70) + (devShowBounds ? dp(35) : dp(11)), y + dp(15), dp(8), p);
            y += dp(58);
            label(c, "显示触摸坐标", w.x + dp(20), y + dp(18), 13, 0xFFDDE8F8);
            label(c, "显示最近一次点击的坐标十字", w.x + dp(20), y + dp(34), 10.2f, 0xFF7C8DA6);
            p.setColor(devTouch ? 0x664A8DFF : 0x22FFFFFF);
            rr(c, w.x + w.w - dp(70), y + dp(4), dp(46), dp(22), dp(11), p);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(w.x + w.w - dp(70) + (devTouch ? dp(35) : dp(11)), y + dp(15), dp(8), p);
            y += dp(62);

            p.setColor(0x3D6FA8FF);
            rr(c, w.x + dp(18), y, (w.w - dp(50)) / 2f, dp(34), dp(7), p);
            txt.setColor(0xFFDCE9FF); txt.setTextSize(dp(11)); txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("原生基准", w.x + dp(18) + (w.w - dp(50)) / 4f, y + dp(22), txt);
            p.setColor(0x33FF8A80);
            rr(c, w.x + dp(32) + (w.w - dp(50)) / 2f, y, (w.w - dp(50)) / 2f, dp(34), dp(7), p);
            txt.setColor(0xFFFFB4A9);
            c.drawText("关闭开发者模式", w.x + dp(32) + (w.w - dp(50)) / 2f + (w.w - dp(50)) / 4f, y + dp(22), txt);
            txt.setTextAlign(Paint.Align.LEFT);
            label(c, "版本 4.0.0 · 调试构建会保留这些开关状态", w.x + dp(18), w.y + w.h - dp(16), 10, 0xFF6C7A90);
        }

        static final String[] SHOP_TABS = {"应用", "主题", "扩展包"};
        static final String[][] SHOP_APPS = {
                {"星云音乐", "音乐播放器 · 40MB", "NEB-APP-MUSIC"},
                {"视频播放器", "本地与在线视频 · 28MB", "NEB-APP-VIDEO"},
                {"天气", "实时天气与七天预报 · 6MB", "NEB-APP-WEATHER"},
                {"云盘助手", "文件同步与备份 · 12MB", "NEB-APP-DRIVE"},
                {"星云突袭", "空战射击 · 火力强化 · 86MB", ""},
                {"极速狂飙", "赛道竞速 · 金币/撞击 · 120MB", ""},
                {"深渊猎手", "地牢打怪 · 连击/炸弹 · 96MB", ""},
                {"星云弹球", "打砖块 · 关卡/补给 · 32MB", ""}};
        static final String[][] SHOP_THEMES = {
                {"极光主题", "蓝紫星云配色 · 桌面焕新", ""},
                {"深海主题", "深蓝水光配色 · 桌面焕新", ""},
                {"暗夜主题", "纯黑护眼配色 · 桌面焕新", ""}};
        static final String[][] SHOP_PACKS = {
                {"浏览器扩展包", "深色阅读 + 广告拦截 · 增强浏览", ""},
                {"系统扩展包", "任务管理器 + 多任务增强", ""}};

        String[][] shopItems() {
            if (storeTab == 1) return SHOP_THEMES;
            if (storeTab == 2) return SHOP_PACKS;
            return SHOP_APPS;
        }

        int shopKind(int i) {
            if (storeTab == 2) return K_GEAR;
            if (storeTab == 1) return K_PAINT;
            switch (i) {
                case 0: return K_MUSIC;
                case 1: return K_VIDEO;
                case 2: return K_WEATHER;
                case 3: return K_DRIVE;
                default: return K_GAME;
            }
        }

        void drawStore(Canvas c, Win w) {
            label(c, "应用 · 点击直接安装到桌面", w.x + dp(14), w.y + dp(46), 10, 0xFF7C8DA6);
            float top = w.y + dp(56);
            for (int i = 0; i < SHOP_APPS.length; i++) {
                float cy = top + i * dp(66);
                p.setColor(0x1AFFFFFF);
                rr(c, w.x + dp(14), cy, w.w - dp(28), dp(58), dp(10), p);
                drawGlyph(c, shopAppKind(i), w.x + dp(24), cy + dp(12), dp(34));
                label(c, SHOP_APPS[i][0], w.x + dp(72), cy + dp(24), 13, 0xFFE6EDF9);
                label(c, SHOP_APPS[i][1], w.x + dp(72), cy + dp(42), 10.5f, 0xFF8FA2BC);
                boolean un = isInstalled(SHOP_APPS[i][0]);
                p.setColor(un ? 0x1FFFFFFF : 0x3D6FA8FF);
                rr(c, w.x + w.w - dp(96), cy + dp(18), dp(72), dp(24), dp(7), p);
                txt.setColor(un ? 0xFF8FA2BC : 0xFFDCE9FF);
                txt.setTextSize(dp(11));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText(un ? "已安装" : "安装", w.x + w.w - dp(60), cy + dp(34), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
        }

        boolean isInstalled(String name) {
            for (AppInfo a : apps) if (a.name.equals(name)) return true;
            return false;
        }

        int shopAppKind(int i) {
            switch (i) {
                case 0: return K_MUSIC;
                case 1: return K_VIDEO;
                case 2: return K_WEATHER;
                case 3: return K_DRIVE;
                default: return K_GAME;
            }
        }

        void drawShop(Canvas c, Win w) {
            float ty = w.y + dp(48);
            String[] tabs = {"主题", "扩展包"};
            for (int i = 0; i < tabs.length; i++) {
                float tx = w.x + dp(14) + i * dp(86);
                p.setColor(i == storeTab ? 0x3D6FA8FF : 0x1AFFFFFF);
                rr(c, tx, ty, dp(78), dp(26), dp(8), p);
                txt.setColor(i == storeTab ? 0xFFDCE9FF : 0xFF9FB0C8);
                txt.setTextSize(dp(12));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText(tabs[i], tx + dp(39), ty + dp(17), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
            label(c, "全部开放 · 点击直接使用", w.x + w.w - dp(150), ty + dp(17), 10, 0xFF7C8DA6);
            String[][] items = storeTab == 0 ? SHOP_THEMES : SHOP_PACKS;
            float top = ty + dp(38);
            for (int i = 0; i < items.length; i++) {
                float cy = top + i * dp(66);
                boolean act = shopItemActive(i);
                p.setColor(act ? 0x263D6FA8 : 0x1AFFFFFF);
                rr(c, w.x + dp(14), cy, w.w - dp(28), dp(58), dp(10), p);
                drawGlyph(c, storeTab == 0 ? K_PAINT : K_GEAR, w.x + dp(24), cy + dp(12), dp(34));
                label(c, items[i][0], w.x + dp(72), cy + dp(24), 13, 0xFFE6EDF9);
                label(c, items[i][1], w.x + dp(72), cy + dp(42), 10.5f, 0xFF8FA2BC);
                p.setColor(act ? 0x1FFFFFFF : 0x3D6FA8FF);
                rr(c, w.x + w.w - dp(96), cy + dp(18), dp(72), dp(24), dp(7), p);
                txt.setColor(0xFFDCE9FF);
                txt.setTextSize(dp(11));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText(act ? (storeTab == 0 ? "使用中" : "已启用") : (storeTab == 0 ? "使用" : "启用"),
                        w.x + w.w - dp(60), cy + dp(34), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
        }

        boolean shopItemActive(int i) {
            if (storeTab == 0) {
                int want = i == 0 ? 1 : i == 1 ? 2 : 3;
                return themeIndex == want;
            }
            return i == 0 ? browserExt : systemExt;
        }

        void drawAppsPanel(Canvas c, Win w) {
            float y = w.y + dp(54);
            for (int i = 0; i < apps.size() && i < 15; i++) {
                float x = w.x + dp(14) + (i % 3) * ((w.w - dp(28)) / 3f);
                float yy = y + (i / 3) * dp(86);
                p.setColor(0x14FFFFFF);
                rr(c, x, yy, (w.w - dp(28)) / 3f - dp(6), dp(76), dp(10), p);
                float ix0 = x + ((w.w - dp(28)) / 3f - dp(6) - dp(32)) / 2f, iy0 = yy + dp(10);
                drawIconArt(c, i, ix0, iy0, dp(32));
                drawGlyph(c, apps.get(i).kind, ix0, iy0, dp(32));
                txt.setColor(0xFFE6EDF9);
                txt.setTextSize(dp(10.5f));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText(apps.get(i).name, x + ((w.w - dp(28)) / 3f - dp(6)) / 2f, yy + dp(64), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
        }

        void switchEngine() {
            if (!hasLevel(3)) { toast("需要 Lv.3 信任用户及以上权限"); return; }
            qsOpen = false;
            menuOpen = false;
            Win ew = lastWin(W_ENGINE);
            if (ew != null) {
                wins.remove(ew); ew.minimized = false; wins.add(ew);
            } else {
                newWin(W_ENGINE, "引擎中心", dp(480), dp(470));
                ew = lastWin(W_ENGINE);
            }
            if (ew != null) {
                // 居中放置，保证右侧滚轮不会被屏幕裁掉；每次打开都回到顶部，
                // 避免上次滚动位置让卡片看起来错位。
                ew.w = (int) Math.min(dp(480), W - dp(24));
                ew.h = (int) Math.min(dp(470), taskY - dp(24));
                ew.x = (W - ew.w) / 2;
                ew.y = (int) Math.max(dp(10), (taskY - ew.h) / 2);
                scroll.put(W_ENGINE, 0f);
            }
            syncChildren();
            invalidate();
        }

        void selectEngine(int idx) {
            if (idx < 0 || idx > 4) return;
            long now = android.os.SystemClock.uptimeMillis();
            if (now - engineTapAt < 320) return;
            engineTapAt = now;
            if (!hasLevel(3)) { toast("需要 Lv.3 信任用户及以上权限"); return; }
            if (idx == engineIndex) {
                Log.d("NebulaEngine", "select same idx=" + idx);
                toast("当前已是：" + ENGINE_SHORT[idx]); return;
            }
            Log.d("NebulaEngine", "select from=" + engineIndex + " to=" + idx);
            engineIndex = idx;
            prefs.edit().putInt("engine", idx).apply();
            // 先给用户即时反馈，再做动态壁纸和图标解码，避免高负载引擎看起来“点不动”
            toast("已切换：" + ENGINE_NAMES[idx] + " · " + ENGINE_TIER[idx]);
            invalidate();
            try {
                if (getContext() instanceof MainActivity) {
                    ((MainActivity) getContext()).applyEngine(idx);
                }
            } catch (Throwable t) {
                if (getContext() instanceof MainActivity) {
                    ((MainActivity) getContext()).applyEngine(0);
                }
            }
            if (idx >= 3) {
                final int target = idx;
                postDelayed(() -> {
                    if (engineIndex != target) return;
                    try { loadIconArt(); } catch (Throwable ignored) {}
                    invalidate();
                }, 180);
            } else {
                try { loadIconArt(); } catch (Throwable ignored) {}
            }
            invalidate();
        }

        void drawEnginePanel(Canvas c, Win w) {
            p.setStyle(Paint.Style.FILL);
            loadEnginePreviews();
            label(c, "按设备内存选择 · 高级引擎使用动态壁纸与图片图标", w.x + dp(18), w.y + dp(58), 9.8f, 0xFF8FA2BC);
            for (int i = 0; i < 5; i++) {
                float y = w.y + dp(78) + i * dp(70);
                boolean act = i == engineIndex;
                p.setColor(act ? 0x3D3D6FA8 : 0x14FFFFFF);
                rr(c, w.x + dp(14), y, w.w - dp(28), dp(64), dp(9), p);
                if (act) {
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.2f)); p.setColor(0xCC7FD3FF);
                    rr(c, w.x + dp(14), y, w.w - dp(28), dp(64), dp(9), p); p.setStyle(Paint.Style.FILL);
                }
                float px0 = w.x + dp(24), py0 = y + dp(8), pw0 = dp(64), ph0 = dp(48);
                Bitmap bm = enginePreview[i];
                if (bm != null && !bm.isRecycled()) {
                    Rect src = new Rect(0, 0, bm.getWidth(), bm.getHeight());
                    RectF dst = new RectF(px0, py0, px0 + pw0, py0 + ph0);
                    Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG);
                    bp.setAlpha(i == 0 ? 180 : 230);
                    c.drawBitmap(bm, src, dst, bp);
                } else {
                    p.setColor(i >= 3 ? 0xFF173B66 : i >= 1 ? 0xFF14524A : 0xFF202A3A);
                    rr(c, px0, py0, pw0, ph0, dp(6), p);
                }
                p.setColor(0x22000000); rr(c, px0, py0 + ph0 - dp(16), pw0, dp(16), dp(6), p);
                label(c, ENGINE_TIER[i], px0 + dp(5), py0 + ph0 - dp(3), 8.5f, i >= 3 ? 0xFFFFD166 : 0xFFB7C7E8);
                label(c, ENGINE_NAMES[i], w.x + dp(100), y + dp(22), 12.5f, 0xFFE6EDF9);
                label(c, ENGINE_DESC[i], w.x + dp(100), y + dp(40), 9.3f, 0xFF8FA2BC);
                label(c, "Python 评分 " + (engineScores[i] >= 0 ? engineScores[i] : "--"),
                        w.x + dp(100), y + dp(56), 8.8f, 0xFF7FD3FF);
                String tag = i == 0 ? "静态" : i >= 3 ? "动态壁纸 + 图片图标" : "仅桌面动态背景";
                label(c, tag, w.x + w.w - dp(130), y + dp(22), 9.2f, act ? 0xFF9BD7FF : 0xFF7C8DA6);
                if (act) label(c, "使用中", w.x + w.w - dp(58), y + dp(42), 9.2f, 0xFF5CE1A0);
            }
        }

        void drawAbout(Canvas c, Win w) {
            float y0 = w.y + dp(50);
            drawGlyph(c, K_INFO, w.x + dp(20), y0, dp(40));
            label(c, "星云 OS 4.0.0", w.x + dp(74), y0 + dp(18), 16, 0xFFE6EDF9);
            label(c, "Java 原生外壳 · 自绘界面", w.x + dp(74), y0 + dp(38), 10.5f, 0xFF8FA2BC);
            p.setColor(0x265CE1A0);
            rr(c, w.x + w.w - dp(86), y0 + dp(4), dp(70), dp(20), dp(6), p);
            txt.setColor(0xFF5CE1A0); txt.setTextSize(dp(9.5f)); txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("正式版", w.x + w.w - dp(51), y0 + dp(18), txt); txt.setTextAlign(Paint.Align.LEFT);

            float y = y0 + dp(60);
            p.setColor(0x14FFFFFF);
            rr(c, w.x + dp(16), y, w.w - dp(32), dp(96), dp(10), p);
            label(c, "当前引擎", w.x + dp(28), y + dp(24), 10.5f, 0xFF8FA2BC);
            label(c, ENGINE_NAMES[engineIndex], w.x + dp(28), y + dp(46), 14, 0xFF8FC7FF);
            label(c, ENGINE_DESC[engineIndex], w.x + dp(28), y + dp(66), 10.5f, 0xFF9FB7D0);
            label(c, "引擎状态：运行中 · 已接管渲染管线", w.x + dp(28), y + dp(84), 9.5f, 0xFF7C8DA6);

            float by = y + dp(112);
            p.setColor(0x3D6FA8FF);
            rr(c, w.x + dp(16), by, (w.w - dp(44)) / 2f, dp(36), dp(8), p);
            txt.setColor(0xFFDCE9FF); txt.setTextSize(dp(12)); txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("切换引擎", w.x + dp(16) + (w.w - dp(44)) / 4f, by + dp(23), txt);
            p.setColor(0x1FFFFFFF);
            rr(c, w.x + dp(28) + (w.w - dp(44)) / 2f, by, (w.w - dp(44)) / 2f, dp(36), dp(8), p);
            txt.setColor(0xFF9FB0C8);
            c.drawText("引擎说明", w.x + dp(28) + (w.w - dp(44)) / 2f + (w.w - dp(44)) / 4f, by + dp(23), txt);
            txt.setTextAlign(Paint.Align.LEFT);

            label(c, nativeText, w.x + dp(18), by + dp(62), 9.8f, nativeOk ? 0xFF5CE1A0 : 0xFFFF8A80);
            p.setColor(0x1FFFFFFF);
            rr(c, w.x + dp(16), by + dp(74), w.w - dp(32), dp(36), dp(8), p);
            p.setColor(0xFF7FD3FF);
            c.drawCircle(w.x + dp(36), by + dp(92), dp(11), p);
            txt.setColor(0xFF0E1622); txt.setTextSize(dp(10)); txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("YZ", w.x + dp(36), by + dp(96), txt);
            txt.setTextAlign(Paint.Align.LEFT);
            label(c, "关于开发者 · Yotta Zero 工作室", w.x + dp(56), by + dp(96), 11.5f, 0xFFDCE9FF);
            label(c, "›", w.x + w.w - dp(28), by + dp(98), 15, 0xFF8FA2BC);

            float ty = by + dp(126);
            label(c, "设备适配", w.x + dp(18), ty, 10.5f, 0xFF8FA2BC);
            label(c, "轻核适配 2GB；流光/静海适配 3GB；极光/星云适配 4GB+ 与高刷屏。", w.x + dp(18), ty + dp(18), 9.8f, 0xFF7C8DA6);
            label(c, "三语言核心：Java 外壳 + C++ 加速 + Python 引擎评分（NDK r25b · 双 ABI）", w.x + dp(18), ty + dp(36), 9.8f, 0xFF7C8DA6);
            label(c, pythonText, w.x + dp(18), ty + dp(54), 9.8f, PythonBridge.isReady() ? 0xFF5CE1A0 : 0xFF8FA2BC);
            label(c, "界面与交互：自绘 Canvas · 无第三方 UI 依赖 · 离线构建", w.x + dp(18), ty + dp(72), 9.8f, 0xFF7C8DA6);
            label(c, "开机 / 关机动画：即梦生成 · 7s / 5s · 内置原创配乐", w.x + dp(18), ty + dp(90), 9.8f, 0xFF7C8DA6);
            label(c, "窗口管理：拖到边缘贴靠分屏 · 双击标题栏最大化", w.x + dp(18), ty + dp(108), 9.8f, 0xFF7C8DA6);
        }

        final String[] SEARCH_FILES = {"星云壁纸.jpg", "星云 OS 公测说明.md", "更新日志.md", "星云音乐.mp3", "云盘备份.zip"};

        void openSearch() {
            Win exist = lastWin(W_SEARCH);
            if (exist != null) {
                wins.remove(exist); exist.minimized = false; wins.add(exist);
                syncChildren();
            } else {
                newWin(W_SEARCH, "搜索", dp(520), dp(480));
            }
            invalidate();
            if (searchView != null) {
                searchView.postDelayed(new Runnable() {
                    public void run() {
                        try {
                            if (!searchView.isAttachedToWindow() || !searchView.isShown()) return;
                            searchView.requestFocus();
                            searchView.setSelection(searchView.getText().length());
                            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                            if (imm != null) imm.showSoftInput(searchView, InputMethodManager.SHOW_IMPLICIT);
                        } catch (Throwable ignored) {
                            // 输入法服务异常时不要让整个系统闪退，用户仍可手动点输入框
                        }
                    }
                }, 300);
            }
        }

        List<Integer> searchAppHits() {
            List<Integer> hits = new ArrayList<>();
            String q = searchQuery.trim().toLowerCase(Locale.CHINA);
            for (int i = 0; i < apps.size(); i++) {
                if (q.isEmpty() || apps.get(i).name.toLowerCase(Locale.CHINA).contains(q)) hits.add(i);
            }
            return hits;
        }

        List<String> searchFileHits() {
            List<String> hits = new ArrayList<>();
            String q = searchQuery.trim().toLowerCase(Locale.CHINA);
            for (String f : SEARCH_FILES) {
                if (q.isEmpty() || f.toLowerCase(Locale.CHINA).contains(q)) hits.add(f);
            }
            return hits;
        }

        void drawSearchHeader(Canvas c, Win w) {
            label(c, searchQuery.isEmpty() ? "输入关键词，搜索应用或文件" : "搜索结果 · " + searchQuery,
                    w.x + dp(18), w.y + dp(103), 10.5f, 0xFF7C8DA6);
            p.setColor(0x22FFFFFF);
            rr(c, w.x + dp(14), w.y + dp(110), w.w - dp(28), dp(1), dp(0.5f), p);
        }

        void drawSearchResults(Canvas c, Win w) {
            float y = w.y + dp(116);
            List<Integer> ah = searchAppHits();
            List<String> fh = searchFileHits();
            int shown = 0;
            for (int idx : ah) {
                p.setColor(0x12FFFFFF);
                rr(c, w.x + dp(14), y, w.w - dp(28), dp(42), dp(8), p);
                drawGlyph(c, apps.get(idx).kind, w.x + dp(22), y + dp(7), dp(28));
                label(c, apps.get(idx).name, w.x + dp(60), y + dp(26), 12.5f, 0xFFE6EDF9);
                txt.setColor(0xFF7FD3FF); txt.setTextSize(dp(10)); txt.setTextAlign(Paint.Align.RIGHT);
                c.drawText("应用 ›", w.x + w.w - dp(26), y + dp(26), txt);
                txt.setTextAlign(Paint.Align.LEFT);
                y += dp(46); shown++;
            }
            for (String f : fh) {
                p.setColor(0x0DFFFFFF);
                rr(c, w.x + dp(14), y, w.w - dp(28), dp(42), dp(8), p);
                drawGlyph(c, K_DRIVE, w.x + dp(22), y + dp(7), dp(28));
                label(c, f, w.x + dp(60), y + dp(26), 12, 0xFFB9CBE2);
                txt.setColor(0xFF8FA2BC); txt.setTextSize(dp(10)); txt.setTextAlign(Paint.Align.RIGHT);
                c.drawText("文件", w.x + w.w - dp(26), y + dp(26), txt);
                txt.setTextAlign(Paint.Align.LEFT);
                y += dp(46); shown++;
            }
            if (shown == 0) {
                label(c, "没有找到匹配的应用或文件", w.x + dp(18), w.y + dp(140), 11, 0xFF8FA2BC);
            }
        }

        void drawAccount(Canvas c, Win w) {
            label(c, "账户与登录", w.x + dp(20), w.y + dp(66), 15, 0xFFE6EDF9);
            label(c, "系统保留 Lv.6 · 当前用户 Lv." + userLevel + " " + USER_LEVEL_NAMES[userLevel - 1],
                    w.x + dp(20), w.y + dp(84), 9.8f, 0xFF7C8DA6);
            drawUserAvatar(c, w.x + w.w / 2f, w.y + dp(128), dp(38));

            float ax0 = w.x + w.w / 2f - 2.5f * dp(44);
            for (int i = 0; i < 6; i++) {
                float acx = ax0 + i * dp(44), acy = w.y + dp(178);
                if (avatarBmp == null && i == avatarIndex) {
                    p.setColor(0x55FFFFFF);
                    c.drawCircle(acx, acy, dp(17), p);
                }
                p.setColor(AVATAR_COLORS[i]);
                c.drawCircle(acx, acy, dp(12), p);
                if (i == avatarIndex) {
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(0xFFE6EDF9);
                    c.drawCircle(acx, acy, dp(12), p); p.setStyle(Paint.Style.FILL);
                }
            }
            p.setColor(0x1FFFFFFF);
            rr(c, w.x + dp(20), w.y + dp(198), w.w - dp(40), dp(34), dp(8), p);
            txt.setColor(0xFFDCE9FF); txt.setTextSize(dp(11.5f)); txt.setTextAlign(Paint.Align.CENTER);
            c.drawText(avatarBmp != null ? "已使用相册头像 · 点此更换" : "从相册选择头像", w.x + w.w / 2f, w.y + dp(220), txt);
            txt.setTextAlign(Paint.Align.LEFT);

            label(c, "用户权限等级", w.x + dp(20), w.y + dp(252), 10.5f, 0xFFDDE8F8);
            float levelY = w.y + dp(264), levelW = dp(56), levelGap = dp(8);
            for (int i = 0; i < 6; i++) {
                float lx = w.x + dp(20) + i * (levelW + levelGap);
                boolean active = userLevel == i + 1;
                boolean locked = i == 5;
                p.setColor(locked ? 0x18FFFFFF : active ? 0x664A8DFF : 0x1FFFFFFF);
                rr(c, lx, levelY, levelW, dp(30), dp(7), p);
                if (active) {
                    p.setColor(0xFF7FD3FF); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1));
                    rr(c, lx, levelY, levelW, dp(30), dp(7), p); p.setStyle(Paint.Style.FILL);
                }
                txt.setColor(locked ? 0xFF6C7A90 : active ? 0xFFFFFFFF : 0xFF9FB7D0);
                txt.setTextSize(dp(9.5f)); txt.setTextAlign(Paint.Align.CENTER);
                c.drawText(USER_LEVEL_SHORT[i], lx + levelW / 2f, levelY + dp(19), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
            label(c, "当前：Lv." + userLevel + " · " + USER_LEVEL_NAMES[userLevel - 1],
                    w.x + dp(20), w.y + dp(315), 10.5f, 0xFF8FC7FF);
            label(c, "Lv.6 系统级由系统保留，用户不可设置；Lv.1–Lv.5 可在此切换。",
                    w.x + dp(20), w.y + dp(333), 9.0f, 0xFF7C8DA6);

            label(c, "用户名", w.x + dp(22), w.y + dp(358), 9.5f, 0xFF7C8DA6);
            label(c, "密码", w.x + dp(22), w.y + dp(414), 9.5f, 0xFF7C8DA6);
            p.setColor(0x3D6FA8FF);
            rr(c, w.x + dp(20), w.y + dp(476), w.w - dp(40), dp(40), dp(9), p);
            txt.setColor(0xFFDCE9FF); txt.setTextSize(dp(13)); txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("保存账户", w.x + w.w / 2f, w.y + dp(501), txt);
            txt.setTextAlign(Paint.Align.LEFT);
            label(c, "密码留空表示保持原密码；头像从相册选择，不申请读取全部文件权限。",
                    w.x + dp(20), w.y + dp(540), 9.2f, 0xFF7C8DA6);
        }

        void drawDev(Canvas c, Win w) {
            final String[] lines = {
                    "Yotta Zero（Y.Z.）工作室 · 开发团队", "2025 年规划中的起源项目：PyroFS", "一个小型仿 DOS 内核系统", "",
                    "第一章 · PyroFS 更新日志", "========================",
                    "1.0.0（2025-03-01）", "· 初始发布",
                    "1.1.0（2025-03-20）", "· 增加彩色提示符，实现 history",
                    "1.2.0（2025-04-02）", "· 增加 about、changelog 命令，界面汉化",
                    "1.3.0（2025-04-03）", "· 增加 grep、find、set、env、chmod 等命令",
                    "1.4.0（2025-04-03）", "· 增加 fortune、cowsay、sl、roll、coin 娱乐功能",
                    "· 加入隐藏彩蛋：输入 py 或 python 触发惊喜消息",
                    "1.4.1（2025-04-03）", "· 移除 fortune、cowsay、sl、coin",
                    "· 保留彩蛋（py / python）与掷骰（roll）", "· 精简命令集，保留核心功能",
                    "1.4.2（2025-04-03）", "· 优化 ASCII Logo", "· 更新项目主页与反馈链接",
                    "· 移除 man 命令，统一使用 help", "",
                    "第二章 · 三代 Pyro", "========================",
                    "第一代：PyroFS 的起点，完成了内核、命令与交互的原始搭建。",
                    "第二代：在第一代基础上大幅迭代，是三代中最稳定、最成熟的一代。",
                    "第三代：融合前两代并重磅更新，首次引入「可视化操作系统」概念。",
                    "第一代时期，团队还曾为他人定制过 okos 系统。", "",
                    "第三章 · 2026 五代规划", "========================",
                    "2026 年，团队启动第五代操作系统规划，共设 5 个分支，",
                    "每个分支拥有独立编号；最终因项目只推进了两个系列，",
                    "其余分支被废弃。", "",
                    "—— 星云 OS 由 Y.Z. 工作室开发团队打造 ——"
            };
            float startY = w.y + dp(58);
            txt.setTextAlign(Paint.Align.LEFT);
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i];
                float ly = startY + i * dp(22);
                if (line.startsWith("第") && line.contains("章")) {
                    txt.setColor(0xFF7FD3FF); txt.setTextSize(dp(13.5f)); txt.setFakeBoldText(true);
                } else if (line.startsWith("=")) {
                    txt.setColor(0xFF3D6FA8); txt.setTextSize(dp(9));
                } else if (line.matches("^\\d\\.\\d\\.\\d.*")) {
                    txt.setColor(0xFFE6EDF9); txt.setTextSize(dp(11.5f)); txt.setFakeBoldText(true);
                } else if (line.startsWith("·")) {
                    txt.setColor(0xFF9FB7D0); txt.setTextSize(dp(10.5f));
                } else {
                    txt.setColor(0xFFB9CBE2); txt.setTextSize(dp(11));
                }
                c.drawText(line, w.x + dp(20), ly, txt);
                txt.setFakeBoldText(false);
            }
        }

        void drawMusicApp(Canvas c, Win w) {
            p.setColor(0x14FFFFFF);
            rr(c, w.x + dp(16), w.y + dp(54), dp(120), dp(120), dp(12), p);
            p.setColor(0xFF3D6FA8);
            c.drawCircle(w.x + dp(76), w.y + dp(114), dp(38), p);
            p.setColor(0xFF0E1622);
            c.drawCircle(w.x + dp(76), w.y + dp(114), dp(9), p);
            label(c, "NOW PLAYING", w.x + dp(152), w.y + dp(74), 9.5f, 0xFF7C8DA6);
            label(c, TRACKS[musicTrack][0], w.x + dp(152), w.y + dp(96), 16, 0xFFE6EDF9);
            label(c, TRACKS[musicTrack][2] + " · " + TRACKS[musicTrack][1], w.x + dp(152), w.y + dp(116), 10.5f, 0xFF8FA2BC);

            float barY = w.y + dp(150), barW = w.w - dp(36);
            float prog = musicPlaying ? ((System.currentTimeMillis() - musicStart) % 252000L) / 252000f : 0.18f;
            p.setColor(0x22FFFFFF);
            rr(c, w.x + dp(18), barY, barW, dp(4), dp(2), p);
            p.setColor(0xFF7FD3FF);
            rr(c, w.x + dp(18), barY, barW * prog, dp(4), dp(2), p);

            float y = w.y + dp(174);
            for (int i = 0; i < TRACKS.length; i++) {
                p.setColor(i == musicTrack ? 0x263D6FA8 : 0x12FFFFFF);
                rr(c, w.x + dp(16), y, w.w - dp(32), dp(48), dp(8), p);
                p.setColor(0xFF9BE3FF);
                c.drawCircle(w.x + dp(36), y + dp(24), dp(9), p);
                p.setColor(0xFF0E1622);
                c.drawCircle(w.x + dp(36), y + dp(24), dp(3), p);
                label(c, TRACKS[i][0], w.x + dp(54), y + dp(22), 12.5f, 0xFFE6EDF9);
                label(c, TRACKS[i][2] + " · " + TRACKS[i][1], w.x + dp(54), y + dp(38), 9.5f, 0xFF8FA2BC);
                txt.setColor(0xFFDCE9FF); txt.setTextSize(dp(10));
                txt.setTextAlign(Paint.Align.RIGHT);
                boolean cur = i == musicTrack && musicPlaying;
                c.drawText(cur ? "暂停" : "播放", w.x + w.w - dp(24), y + dp(28), txt);
                txt.setTextAlign(Paint.Align.LEFT);
                y += dp(54);
            }
        }

        void drawVideoApp(Canvas c, Win w) {
            float gap = dp(12), cw = (w.w - dp(32) - 2 * gap) / 3f, top = w.y + dp(58), ch = dp(120);
            for (int i = 0; i < VIDEOS.length; i++) {
                float cx = w.x + dp(16) + i * (cw + gap);
                p.setColor(i == videoIdx ? 0xFF2B4A72 : 0xFF1B2740);
                rr(c, cx, top, cw, ch, dp(10), p);
                p.setColor(i == 0 ? 0xFF4A3B8C : i == 1 ? 0xFF8C5A2B : 0xFF2B6B5A);
                rr(c, cx + dp(6), top + dp(6), cw - dp(12), ch - dp(50), dp(8), p);
                drawGlyph(c, K_VIDEO, cx + cw / 2f - dp(12), top + dp(28), dp(24));
                label(c, VIDEOS[i][0], cx + dp(8), top + ch - dp(24), 10.5f, 0xFFE6EDF9);
                label(c, VIDEOS[i][1] + " · " + VIDEOS[i][2], cx + dp(8), top + ch - dp(9), 8.8f, 0xFF8FA2BC);
            }
            float py = w.y + dp(196);
            p.setColor(0xFF0A1220);
            rr(c, w.x + dp(16), py, w.w - dp(32), dp(112), dp(10), p);
            if (videoPlaying) {
                p.setColor(0xFF142A4A);
                c.drawRect(w.x + dp(16), py, w.x + w.w - dp(16), py + dp(88), p);
                p.setColor(0x667FD3FF);
                c.drawCircle(w.x + w.w / 2f, py + dp(44), dp(18), p);
                p.setColor(0xFFE6EDF9);
                rr(c, w.x + w.w / 2f - dp(3), py + dp(36), dp(6), dp(16), dp(2), p);
                rr(c, w.x + w.w / 2f + dp(7), py + dp(36), dp(6), dp(16), dp(2), p);
            } else {
                label(c, "点击上方封面开始播放", w.x + dp(30), py + dp(52), 11, 0xFF8FA2BC);
            }
            float prog = videoPlaying ? ((System.currentTimeMillis() - videoStart) % 60000L) / 60000f : 0.0f;
            p.setColor(0x22FFFFFF);
            rr(c, w.x + dp(28), py + dp(98), w.w - dp(56), dp(3), dp(1.5f), p);
            p.setColor(0xFF7FD3FF);
            rr(c, w.x + dp(28), py + dp(98), (w.w - dp(56)) * prog, dp(3), dp(1.5f), p);
        }

        void drawWeatherApp(Canvas c, Win w) {
            p.setColor(0x1A3D6FA8);
            rr(c, w.x + dp(16), w.y + dp(52), w.w - dp(32), dp(104), dp(12), p);
            label(c, "乌兰察布 · 集宁区", w.x + dp(30), w.y + dp(76), 11, 0xFF9FB7D0);
            label(c, "-8°", w.x + dp(30), w.y + dp(120), 34, 0xFFF2F7FF);
            label(c, "晴 · 体感 -11°", w.x + dp(112), w.y + dp(104), 11, 0xFF8FA2BC);
            label(c, "空气质量 优 · 湿度 46% · 西北风 3 级", w.x + dp(112), w.y + dp(126), 9.5f, 0xFF7C8DA6);
            drawGlyph(c, K_WEATHER, w.x + w.w - dp(88), w.y + dp(74), dp(54));

            float y = w.y + dp(170);
            for (int i = 0; i < WEATHER_7.length; i++) {
                p.setColor(i == 0 ? 0x1F3D6FA8 : 0x0FFFFFFF);
                rr(c, w.x + dp(16), y, w.w - dp(32), dp(32), dp(6), p);
                label(c, WEATHER_7[i][0], w.x + dp(28), y + dp(21), 11, 0xFFDDE8F8);
                label(c, WEATHER_7[i][1], w.x + dp(110), y + dp(21), 10.5f, 0xFF9FB7D0);
                txt.setColor(0xFFE6EDF9); txt.setTextSize(dp(10.5f)); txt.setTextAlign(Paint.Align.RIGHT);
                c.drawText(WEATHER_7[i][2], w.x + w.w - dp(26), y + dp(21), txt);
                txt.setTextAlign(Paint.Align.LEFT);
                y += dp(34);
            }
        }

        void drawDriveApp(Canvas c, Win w) {
            label(c, "Nebula 云盘 · 已用 38.2 GB / 128 GB", w.x + dp(18), w.y + dp(56), 10, 0xFF7C8DA6);
            p.setColor(0x22FFFFFF);
            rr(c, w.x + dp(18), w.y + dp(64), w.w - dp(36), dp(6), dp(3), p);
            p.setColor(0xFF7FD3FF);
            rr(c, w.x + dp(18), w.y + dp(64), (w.w - dp(36)) * 0.3f, dp(6), dp(3), p);
            float y = w.y + dp(84);
            for (String[] f : DRIVE_FILES) {
                p.setColor(0x12FFFFFF);
                rr(c, w.x + dp(16), y, w.w - dp(32), dp(52), dp(8), p);
                p.setColor(0xFF8FC7FF);
                rr(c, w.x + dp(26), y + dp(14), dp(24), dp(26), dp(4), p);
                label(c, f[0], w.x + dp(60), y + dp(24), 12, 0xFFE6EDF9);
                label(c, f[1], w.x + dp(60), y + dp(40), 9.5f, 0xFF8FA2BC);
                y += dp(58);
            }
        }

        void startGameLoop() {
            // 每次启动都换一个 token，旧循环即使还没退出也会自动失效；
            // 不能只判断 gameLoop，否则上一局残留的 true 会让新游戏只画一帧、像图片一样不动。
            final int token = ++gameLoopToken;
            gameLoop = true;
            ui.postDelayed(new Runnable() {
                public void run() {
                    if (token != gameLoopToken) return;
                    Win gw = lastWin(W_GAME);
                    if (gw == null || gw.minimized || state != ST_DESK) { gameLoop = false; return; }
                    invalidate();
                    ui.postDelayed(this, 16);
                }
            }, 16);
        }

        void beginGame() {
            resetGame();
            Log.d("NebulaGame", "begin game idx=" + gameIdx);
            gameStarted = true;
            gLastFrame = 0;
            startGameLoop();
            invalidate();
        }

        void resetGame() {
            gameLoopToken++;
            gameLoop = false;
            gameT = 0; gameScore = 0; gameOver = false; gamePaused = false; gameStarted = false;
            gameLives = 3; laneIdx = 1; pY = 0; pTarget = 0;
            shootT = 0; spawnT2 = 0; cellSpawnT = 0; gLastFrame = 0;
            bullets.clear(); enemies.clear(); gObs.clear(); gCoin.clear(); gParts.clear();
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) cellTimer[i][j] = 0;
            gameCombo = 0; gameComboT = 0; gameLevel = 1; gameInvuln = 0; gamePower = 0;
            for (int i = 0; i < bBricks.length; i++) { bBricks[i] = true; bBrickHp[i] = 1; }
            bBrickCount = bBricks.length; bLevel = 1; bDrops.clear();
            bPaddle = 0.5f; bPaddleTarget = 0.5f; bPaddleW = 0.16f; bWideT = 0;
            bBallX = 0.5f; bBallY = 0.64f; bVX = 0.36f; bVY = 0.56f;
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) cellType[i][j] = 0;
            hintUntil = System.currentTimeMillis() + 4200;
        }

        float engineSpeed() { return ENGINE_SPEED[Math.max(0, Math.min(4, engineIndex))]; }

        float contentTop(Win w) { return w.y + dp(42); }
        float contentBottom(Win w) { return w.y + w.h - dp(2); }

        void gameOverNow() {
            gameOver = true;
            gamePaused = false;
            gameInvuln = 0;
            gameBest[gameIdx] = Math.max(gameBest[gameIdx], gameScore);
            try { prefs.edit().putInt("best_" + gameIdx, gameBest[gameIdx]).apply(); } catch (Throwable ignored) {}
            toast("游戏结束 · 点一下重新开始");
        }

        void updateSpace(Win w, float dt) {
            float top = contentTop(w) + dp(34), bot = contentBottom(w) - dp(20);
            if (pY == 0) pY = (top + bot) / 2f;
            pY += (pTarget - pY) * Math.min(1f, dt * 9f);
            pY = Math.max(top, Math.min(bot, pY));
            gameLevel = 1 + (int) (gameT / 22f);
            if (gameComboT > 0) { gameComboT -= dt; if (gameComboT <= 0) gameCombo = 0; }
            if (gameInvuln > 0) gameInvuln -= dt;
            if (gamePower > 0) gamePower -= dt;

            float shipX = w.x + dp(66);
            float speed = dp(180) * engineSpeed() * (1f + Math.min(0.65f, gameT * 0.018f));
            shootT -= dt;
            if (shootT <= 0) {
                shootT = gamePower > 0 ? 0.105f : 0.24f;
                bullets.add(new float[]{shipX + dp(30), pY + dp(9), gamePower > 0 ? 2 : 1});
            }
            for (int i = bullets.size() - 1; i >= 0; i--) {
                float[] b = bullets.get(i);
                b[0] += dp(620) * dt;
                if (b[0] > w.x + w.w) bullets.remove(i);
            }

            spawnT2 -= dt;
            if (spawnT2 <= 0) {
                spawnT2 = Math.max(0.34f, 0.98f - gameT * 0.045f);
                int type = rnd.nextFloat() < Math.min(0.22f, 0.03f + gameT * 0.004f) ? 1
                        : rnd.nextFloat() < 0.34f ? 2 : 0;
                float radius = type == 1 ? dp(18) : dp(12);
                enemies.add(new float[]{
                        w.x + w.w + dp(10),
                        top + dp(8) + rnd.nextFloat() * Math.max(dp(1f), bot - top - dp(16)),
                        radius, type == 1 ? 3 : 1, type, rnd.nextFloat() * 6.28f});
            }
            for (int i = enemies.size() - 1; i >= 0; i--) {
                float[] e = enemies.get(i);
                if (e[4] == 2) e[1] += Math.sin(gameT * 3.2f + e[5]) * dp(58) * dt;
                e[0] -= speed * (e[4] == 1 ? 0.72f : 1f) * dt;
                e[1] = Math.max(top, Math.min(bot, e[1]));
                if (e[0] < w.x - dp(20)) {
                    enemies.remove(i);
                    if (gameInvuln <= 0) {
                        gameLives--; gameInvuln = 0.9f; gameCombo = 0;
                        if (gameLives <= 0) { gameOverNow(); return; }
                        toast("漏掉敌机 · 剩余 " + gameLives + " 条命");
                    }
                }
            }
            for (int i = enemies.size() - 1; i >= 0; i--) {
                for (int j = bullets.size() - 1; j >= 0; j--) {
                    float[] e = enemies.get(i), b = bullets.get(j);
                    if (Math.hypot(e[0] - b[0], e[1] - b[1]) < e[2] + dp(4)) {
                        e[3] -= b[2];
                        bullets.remove(j);
                        if (e[3] <= 0) {
                            enemies.remove(i);
                            gameCombo++; gameComboT = 1.5f;
                            gameScore += (e[4] == 1 ? 30 : 10) + Math.min(30, gameCombo * 3);
                            if (rnd.nextFloat() < 0.20f) {
                                gCoin.add(new float[]{e[0], e[1], rnd.nextBoolean() ? 0 : 1});
                            }
                        }
                        break;
                    }
                }
            }
            for (int i = gCoin.size() - 1; i >= 0; i--) {
                float[] c = gCoin.get(i);
                c[0] -= dp(260) * dt;
                if (c[0] < w.x - dp(20)) { gCoin.remove(i); continue; }
                if (Math.abs(c[0] - shipX - dp(18)) < dp(28) && Math.abs(c[1] - pY - dp(9)) < dp(34)) {
                    if (c[2] == 0) { gamePower = 5.5f; toast("火力强化 5 秒"); }
                    else { gameLives++; toast("补给 +1 条命"); }
                    gCoin.remove(i);
                }
            }
            gameT += dt;
        }

        void updateRace(Win w, float dt) {
            float bottom = contentBottom(w) - dp(8), roadTop = bottom - dp(168);
            gameLevel = 1 + (int) (gameT / 20f);
            if (gameComboT > 0) { gameComboT -= dt; if (gameComboT <= 0) gameCombo = 0; }
            if (gameInvuln > 0) gameInvuln -= dt;
            float speed = dp(250) * engineSpeed() * (1f + Math.min(0.85f, gameT * 0.019f));
            spawnT2 -= dt;
            if (spawnT2 <= 0) {
                spawnT2 = Math.max(0.30f, 0.86f - gameT * 0.038f);
                int lane = rnd.nextInt(3);
                float yy = roadTop + dp(26) + lane * dp(46);
                if (rnd.nextFloat() < 0.26f) {
                    gCoin.add(new float[]{w.x + w.w + dp(8), yy + dp(8), lane, 0});
                } else {
                    gObs.add(new float[]{w.x + w.w + dp(8), yy, dp(52), dp(26), lane, rnd.nextInt(2)});
                }
            }
            float px = w.x + dp(78);
            for (int i = gObs.size() - 1; i >= 0; i--) {
                float[] o = gObs.get(i);
                o[0] -= speed * dt;
                if (o[0] + o[2] < w.x) { gObs.remove(i); continue; }
                if (gameInvuln <= 0 && (int) o[4] == laneIdx
                        && px + dp(44) > o[0] + dp(4) && px < o[0] + o[2] - dp(4)) {
                    gObs.remove(i);
                    gameLives--; gameInvuln = 1.25f; gameCombo = 0;
                    if (gameLives <= 0) { gameOverNow(); return; }
                    toast("撞车了 · 剩余 " + gameLives + " 条命");
                }
            }
            for (int i = gCoin.size() - 1; i >= 0; i--) {
                float[] c = gCoin.get(i);
                c[0] -= speed * dt;
                if (c[0] + dp(18) < w.x) { gCoin.remove(i); continue; }
                if ((int) c[2] == laneIdx && px + dp(44) > c[0] && px < c[0] + dp(18)) {
                    gameCombo++; gameComboT = 1.4f;
                    gameScore += 12 + Math.min(18, gameCombo * 2);
                    gCoin.remove(i);
                }
            }
            gameScore += (int) (speed * dt / dp(70));
            gameT += dt;
        }

        float dungeonCell(Win w) {
            return Math.max(dp(42), Math.min(dp(64), (w.w - dp(44)) / 3f));
        }

        void updateDungeon(Win w, float dt) {
            gameLevel = 1 + (int) (gameT / 24f);
            if (gameComboT > 0) { gameComboT -= dt; if (gameComboT <= 0) gameCombo = 0; }
            cellSpawnT -= dt;
            if (cellSpawnT <= 0) {
                cellSpawnT = Math.max(0.32f, 0.92f - gameT * 0.045f);
                for (int k = 0; k < 8; k++) {
                    int i = rnd.nextInt(3), j = rnd.nextInt(3);
                    if (cellTimer[i][j] <= 0) {
                        float r = rnd.nextFloat();
                        int type = r < 0.11f ? 1 : r < 0.25f ? 2 : 0;
                        cellType[i][j] = type;
                        cellTimer[i][j] = type == 1 ? 1.15f
                                : type == 2 ? 2.0f
                                : Math.max(0.8f, 1.55f - gameT * 0.022f);
                        break;
                    }
                }
            }
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
                if (cellTimer[i][j] > 0) {
                    cellTimer[i][j] -= dt;
                    if (cellTimer[i][j] <= 0) {
                        boolean bomb = cellType[i][j] == 2;
                        cellType[i][j] = 0;
                        if (!bomb) {
                            gameLives--; gameCombo = 0;
                            if (gameLives <= 0) { gameOverNow(); return; }
                            toast("史莱姆逃走了 · 剩余 " + gameLives + " 条命");
                        }
                    }
                }
            }
            gameT += dt;
        }

        void updateBreakout(Win w, float dt) {
            gameLevel = bLevel;
            if (gameComboT > 0) { gameComboT -= dt; if (gameComboT <= 0) gameCombo = 0; }
            if (bWideT > 0) { bWideT -= dt; if (bWideT <= 0) bPaddleW = 0.16f; }
            bPaddle += (bPaddleTarget - bPaddle) * Math.min(1f, dt * 10f);
            bPaddle = Math.max(0.12f, Math.min(0.88f, bPaddle));
            float ballSpeed = 1f + Math.min(1.35f, (bLevel - 1) * 0.115f);
            bBallX += bVX * dt * ballSpeed;
            bBallY += bVY * dt * ballSpeed;
            if (bBallX < 0.045f) { bBallX = 0.045f; bVX = Math.abs(bVX); }
            if (bBallX > 0.955f) { bBallX = 0.955f; bVX = -Math.abs(bVX); }
            if (bBallY < 0.05f) { bBallY = 0.05f; bVY = Math.abs(bVY); }
            if (bBallY > 0.94f) {
                if (bVY > 0 && Math.abs(bBallX - bPaddle) < bPaddleW / 2f + 0.03f) {
                    bBallY = 0.94f;
                    bVY = -Math.abs(bVY);
                    bVX = Math.max(-0.62f, Math.min(0.62f, (bBallX - bPaddle) * 3.4f));
                    gameCombo++; gameComboT = 1.4f;
                    gameScore += 4 + Math.min(16, gameCombo * 2);
                } else {
                    gameLives--; gameCombo = 0;
                    if (gameLives <= 0) { gameOverNow(); return; }
                    bBallX = 0.5f; bBallY = 0.64f;
                    bVX = (rnd.nextBoolean() ? 1 : -1) * 0.36f;
                    bVY = 0.56f;
                    bPaddleW = 0.16f; bWideT = 0;
                    toast("掉球了 · 剩余 " + gameLives + " 条命");
                }
            }
            if (bBallY > 0.12f && bBallY < 0.44f) {
                int col = (int) ((bBallX - 0.08f) / 0.84f * 5f);
                int row = (int) ((bBallY - 0.12f) / 0.32f * 3f);
                if (col >= 0 && col < 5 && row >= 0 && row < 3) {
                    int idx = row * 5 + col;
                    if (bBricks[idx]) {
                        bBrickHp[idx]--;
                        bVY = -bVY;
                        if (bBrickHp[idx] <= 0) {
                            bBricks[idx] = false;
                            bBrickCount--;
                            gameCombo++; gameComboT = 1.4f;
                            gameScore += 20 + Math.min(40, gameCombo * 4);
                            if (rnd.nextFloat() < 0.16f) {
                                bDrops.add(new float[]{bBallX, bBallY, rnd.nextInt(3)});
                            }
                            if (bBrickCount <= 0) {
                                gameScore += 260 * bLevel;
                                bLevel++;
                                bBrickCount = bBricks.length;
                                for (int i = 0; i < bBricks.length; i++) {
                                    bBricks[i] = true;
                                    bBrickHp[i] = (bLevel >= 3 && i < 5) ? 2 : 1;
                                }
                                bBallX = 0.5f; bBallY = 0.64f;
                                bVY = 0.56f;
                                bVX = (rnd.nextBoolean() ? 1 : -1) * 0.36f;
                                toast("第 " + bLevel + " 关 · 砖块更硬了");
                            }
                        }
                    }
                }
            }
            for (int i = bDrops.size() - 1; i >= 0; i--) {
                float[] d = bDrops.get(i);
                d[1] += 0.10f * dt;
                if (d[1] > 0.86f && Math.abs(d[0] - bPaddle) < bPaddleW / 2f + 0.06f) {
                    if (d[2] == 0) { bPaddleW = 0.25f; bWideT = 6f; toast("宽挡板 6 秒"); }
                    else if (d[2] == 1) { gameLives = Math.min(6, gameLives + 1); toast("补给 +1 条命"); }
                    else { gameScore += 50; toast("金币 +50"); }
                    bDrops.remove(i);
                } else if (d[1] > 1.02f) {
                    bDrops.remove(i);
                }
            }
            gameT += dt;
        }

        void drawBreakout(Canvas c, Win w) {
            Paint bg = new Paint();
            bg.setShader(new LinearGradient(0, w.y, 0, w.y + w.h, new int[]{0xFF070B18, 0xFF102444, 0xFF1B3158},
                    null, Shader.TileMode.CLAMP));
            c.drawRect(w.x + 1, w.y + 42, w.x + w.w - 1, w.y + w.h - 1, bg);
            float left = w.x + dp(12), top = w.y + dp(76), cw = w.w - dp(24), ch = w.h - dp(104);
            int[] cols = {0xFF7FD3FF, 0xFF9BE3FF, 0xFFB8A6FF, 0xFFFFD166, 0xFF7EE0B0};
            for (int i = 0; i < bBricks.length; i++) {
                if (!bBricks[i]) continue;
                int row = i / 5, col = i % 5;
                float bx = left + (col * cw / 5f) + dp(3), by = top + ch * 0.12f + (row * ch * 0.105f);
                p.setColor(cols[(row + col) % cols.length]);
                p.setAlpha(bBrickHp[i] > 1 ? 245 : 200);
                rr(c, bx, by, cw / 5f - dp(6), ch * 0.085f, dp(5), p);
                if (bBrickHp[i] > 1) {
                    p.setColor(0xFFFFFFFF);
                    c.drawCircle(bx + (cw / 5f - dp(6)) / 2f, by + ch * 0.042f, dp(2.5f), p);
                }
            }
            p.setAlpha(255);
            for (float[] d : bDrops) {
                p.setColor(d[2] == 0 ? 0xFF7EE0B0 : d[2] == 1 ? 0xFFFF6B81 : 0xFFFFD166);
                c.drawCircle(left + d[0] * cw, top + d[1] * ch, dp(7), p);
                p.setColor(0xFF0A1220);
                c.drawCircle(left + d[0] * cw, top + d[1] * ch, dp(2), p);
            }
            float py = w.y + w.h - dp(30);
            p.setColor(bWideT > 0 ? 0xFFFFD166 : 0xFFCFE9FF);
            rr(c, left + bPaddle * cw - bPaddleW * cw / 2f, py, bPaddleW * cw, dp(11), dp(6), p);
            float bx = left + bBallX * cw, by = top + bBallY * ch;
            p.setColor(0xFF7FD3FF);
            c.drawCircle(bx, by, dp(7), p);
            p.setColor(0xFFEAF7FF);
            c.drawCircle(bx - dp(2), by - dp(2), dp(2), p);
            label(c, "第 " + bLevel + " 关 · 砖块 " + bBrickCount + " · 挡板接球得分 · 清屏进下一关",
                    w.x + dp(16), w.y + w.h - dp(8), 9.5f, 0xFF7C8DA6);
        }

        void drawGame(Canvas c, Win w) {
            long now = System.currentTimeMillis();
            float dt = gLastFrame == 0 ? 0 : Math.min(0.05f, (now - gLastFrame) / 1000f);
            gLastFrame = now;
            if (gameStarted && !gameOver && !gamePaused) {
                if (gameIdx == 0) updateSpace(w, dt);
                else if (gameIdx == 1) updateRace(w, dt);
                else if (gameIdx == 3) updateBreakout(w, dt);
                else updateDungeon(w, dt);
            }

            if (gameIdx == 0) drawSpace(c, w);
            else if (gameIdx == 1) drawRace(c, w);
            else if (gameIdx == 3) drawBreakout(c, w);
            else drawDungeon(c, w);

            if (!gameStarted) {
                drawGameStart(c, w);
                return;
            }

            // HUD
            label(c, "得分 " + gameScore, w.x + dp(16), w.y + dp(64), 12, 0xFFE6EDF9);
            label(c, "Lv " + gameLevel + "   连击 " + gameCombo, w.x + dp(16), w.y + dp(80), 9.5f, 0xFF8FA2BC);
            txt.setTextAlign(Paint.Align.RIGHT);
            txt.setColor(0xFF9FB7D0); txt.setTextSize(dp(10.5f));
            c.drawText("生命 " + Math.max(0, gameLives) + "   最佳 " + gameBest[gameIdx], w.x + w.w - dp(56), w.y + dp(64), txt);
            txt.setTextAlign(Paint.Align.LEFT);

            // 暂停
            float prx = w.x + w.w - dp(30), pry = w.y + dp(90);
            p.setColor(0x33FFFFFF);
            c.drawCircle(prx, pry, dp(13), p);
            p.setColor(0xFFE6EDF9);
            if (gamePaused) {
                float[] tr = {prx - dp(4), pry - dp(6), prx + dp(6), pry, prx - dp(4), pry + dp(6)};
                c.drawPath(tri(tr), p);
            } else {
                rr(c, prx - dp(5), pry - dp(6), dp(3.5f), dp(12), dp(1.5f), p);
                rr(c, prx + dp(2), pry - dp(6), dp(3.5f), dp(12), dp(1.5f), p);
            }

            if (now < hintUntil && !gameOver && !gamePaused) {
                txt.setTextAlign(Paint.Align.CENTER);
                txt.setColor(0xFF9FB7D0); txt.setTextSize(dp(10));
                String hint = gameIdx == 0 ? "上下拖动飞船 · 吃火力/补给"
                        : gameIdx == 1 ? "点左右变道 · 吃金币 · 撞车扣命"
                        : gameIdx == 3 ? "左右拖动挡板 · 打砖块 · 接补给"
                        : "点史莱姆得分 · 别点红炸弹";
                c.drawText(hint, w.x + w.w / 2f, w.y + w.h - dp(26), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }

            if (gamePaused && !gameOver) {
                p.setColor(0x99041020);
                c.drawRect(w.x + 1, w.y + 42, w.x + w.w - 1, w.y + w.h - 1, p);
                txt.setColor(0xFFE6EDF9); txt.setTextSize(dp(16)); txt.setTextAlign(Paint.Align.CENTER);
                c.drawText("已暂停", w.x + w.w / 2f, w.y + w.h / 2f - dp(6), txt);
                txt.setTextSize(dp(10.5f)); txt.setColor(0xFF9FB7D0);
                c.drawText("点右上角继续", w.x + w.w / 2f, w.y + w.h / 2f + dp(18), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }

            if (gameOver) {
                p.setColor(0xDD04101F);
                rr(c, w.x + w.w / 2f - dp(130), w.y + w.h / 2f - dp(62), dp(260), dp(124), dp(14), p);
                txt.setColor(0xFFE6EDF9); txt.setTextSize(dp(17)); txt.setTextAlign(Paint.Align.CENTER);
                c.drawText("游戏结束", w.x + w.w / 2f, w.y + w.h / 2f - dp(28), txt);
                txt.setTextSize(dp(11.5f)); txt.setColor(0xFF9FB7D0);
                c.drawText("得分 " + gameScore + "   最佳 " + gameBest[gameIdx], w.x + w.w / 2f, w.y + w.h / 2f, txt);
                p.setColor(0x3D6FA8);
                rr(c, w.x + w.w / 2f - dp(60), w.y + w.h / 2f + dp(18), dp(120), dp(34), dp(9), p);
                txt.setColor(0xFFDCE9FF); txt.setTextSize(dp(12));
                c.drawText("再来一局", w.x + w.w / 2f, w.y + w.h / 2f + dp(40), txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
        }

        void drawGameStart(Canvas c, Win w) {
            String[] names = {"星云突袭", "极速狂飙", "深渊猎手", "星云弹球"};
            String[] tips = {
                    "上下拖动飞船，自动开火；吃火力强化，别漏掉敌机",
                    "点屏幕左右变道，收集金币；撞车扣命，有短暂无敌",
                    "点击 3×3 地牢里的目标；连续命中加连击，别点红炸弹",
                    "左右拖动挡板接球，打碎全部砖块进入下一关"};
            String[] tags = {"空战射击", "赛道竞速", "地牢点击", "打砖块"};
            int gi = Math.max(0, Math.min(3, gameIdx));
            p.setColor(0xE604101F);
            c.drawRect(w.x + 1, w.y + 42, w.x + w.w - 1, w.y + w.h - 1, p);
            float cx = w.x + w.w / 2f, cy = w.y + w.h / 2f;
            label(c, names[gi], cx - dp(120), cy - dp(76), 22, 0xFFEAF4FF);
            label(c, tags[gi] + " · 原生自绘 · 无第三方引擎", cx - dp(120), cy - dp(48), 10.5f, 0xFF7FD3FF);
            label(c, tips[gi], cx - dp(120), cy - dp(16), 11, 0xFF9FB7D0);
            label(c, "最高分 " + gameBest[gi], cx - dp(120), cy + dp(12), 10.5f, 0xFF8FA2BC);
            p.setColor(0x3D6FA8FF);
            rr(c, cx - dp(92), cy + dp(36), dp(184), dp(44), dp(10), p);
            txt.setColor(0xFFE6F2FF); txt.setTextSize(dp(13)); txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("开始游戏", cx, cy + dp(63), txt);
            txt.setColor(0xFF7C8DA6); txt.setTextSize(dp(9.5f));
            c.drawText("点击开始 · 游戏中可随时点右上角暂停", cx, cy + dp(96), txt);
            txt.setTextAlign(Paint.Align.LEFT);
        }

        void drawSpace(Canvas c, Win w) {
            Paint bg = new Paint();
            bg.setShader(new LinearGradient(0, w.y, 0, w.y + w.h, new int[]{0xFF050B18, 0xFF0C2140, 0xFF173B66},
                    null, Shader.TileMode.CLAMP));
            c.drawRect(w.x + 1, w.y + 42, w.x + w.w - 1, w.y + w.h - 1, bg);
            p.setColor(0x66FFFFFF);
            for (int i = 0; i < 34; i++) {
                float sx = w.x + dp(10) + (i * 131 % (int) Math.max(dp(20), w.w));
                float sy = w.y + dp(50) + (i * 67 % (int) Math.max(dp(30), w.h - dp(60)));
                c.drawCircle(sx, sy, dp(1.1f), p);
            }
            for (float[] b : bullets) {
                p.setColor(b[2] > 1 ? 0xFFFFD166 : 0xFF7FD3FF);
                rr(c, b[0], b[1] - dp(1.5f), dp(14), dp(3), dp(1.5f), p);
            }
            for (float[] e : enemies) {
                int type = (int) e[4];
                p.setColor(type == 1 ? 0x44FFB15E : type == 2 ? 0x448B9BFF : 0x33FF6B81);
                c.drawCircle(e[0], e[1], e[2] + dp(6), p);
                p.setColor(type == 1 ? 0xFFFFB15E : type == 2 ? 0xFF8B9BFF : 0xFFFF6B81);
                c.drawCircle(e[0], e[1], e[2], p);
                p.setColor(0xFFFFD166);
                c.drawCircle(e[0] - dp(4), e[1] - dp(2), dp(2), p);
                if (e[3] > 1) {
                    p.setColor(0xCCFFFFFF);
                    c.drawCircle(e[0] + dp(6), e[1] + dp(6), dp(2.2f), p);
                }
            }
            for (float[] c0 : gCoin) {
                p.setColor(c0[2] == 0 ? 0xFFFFD166 : 0xFF7EE0B0);
                c.drawCircle(c0[0], c0[1], dp(7), p);
                p.setColor(0xFF0A1220);
                c.drawCircle(c0[0], c0[1], dp(2.5f), p);
            }
            float px = w.x + dp(66);
            if (gameInvuln > 0 && ((int) (gameInvuln * 12)) % 2 == 0) return;
            p.setColor(gamePower > 0 ? 0xFFFFD166 : 0xFF9BE3FF);
            float[] body = {px, pY + dp(18), px + dp(30), pY + dp(9), px, pY};
            c.drawPath(tri(body), p);
            p.setColor(0xFFFFF2C0);
            c.drawCircle(px + dp(9), pY + dp(9), gamePower > 0 ? dp(4) : dp(2.5f), p);
        }

        void drawRace(Canvas c, Win w) {
            float top = contentTop(w), bottom = contentBottom(w) - dp(8), roadTop = bottom - dp(168);
            Paint bg = new Paint();
            bg.setShader(new LinearGradient(0, top, 0, bottom, new int[]{0xFF2A1206, 0xFF7A3E12, 0xFFC97A2B},
                    null, Shader.TileMode.CLAMP));
            c.drawRect(w.x + 1, top, w.x + w.w - 1, bottom, bg);
            p.setColor(0xFFFFD9A0);
            c.drawCircle(w.x + w.w * 0.8f, top + dp(46), dp(26), p);
            p.setColor(0x33101820);
            c.drawRect(w.x + 1, roadTop, w.x + w.w - 1, bottom, p);
            p.setColor(0x66FFE7BF);
            c.drawRect(w.x + 1, roadTop, w.x + w.w - 1, roadTop + dp(2), p);
            for (int lane = 0; lane < 2; lane++) {
                float ly = roadTop + dp(26) + lane * dp(46) + dp(34);
                p.setColor(0x55FFE7BF);
                for (float x = w.x + dp(10); x < w.x + w.w; x += dp(54))
                    c.drawRect(x, ly, x + dp(24), ly + dp(3), p);
            }
            for (float[] o : gObs) {
                int type = (int) o[5];
                p.setColor(type == 1 ? 0xFF8B9BFF : 0xFFFF7043);
                rr(c, o[0], o[1], o[2], o[3], dp(6), p);
                p.setColor(0xFF1B2740);
                rr(c, o[0] + dp(6), o[1] + dp(4), o[2] - dp(12), dp(9), dp(3), p);
                p.setColor(type == 1 ? 0xFFE0E7FF : 0xFFFFE0B2);
                c.drawCircle(o[0] + dp(8), o[1] + o[3] - dp(5), dp(3), p);
            }
            for (float[] co : gCoin) {
                p.setColor(0xFFFFD166);
                c.drawCircle(co[0] + dp(9), co[1] + dp(9), dp(7), p);
                p.setColor(0xFF8A5A10);
                c.drawCircle(co[0] + dp(9), co[1] + dp(9), dp(2.5f), p);
            }
            float px = w.x + dp(78), laneY = roadTop + dp(26) + laneIdx * dp(46);
            if (gameInvuln > 0 && ((int) (gameInvuln * 12)) % 2 == 0) return;
            p.setColor(0xFF7FD3FF);
            rr(c, px, laneY, dp(44), dp(26), dp(7), p);
            p.setColor(0xFF0A1220);
            rr(c, px + dp(7), laneY + dp(5), dp(28), dp(9), dp(3), p);
            p.setColor(0xFFFFF2C0);
            c.drawCircle(px + dp(9), laneY + dp(21), dp(3), p);
            p.setColor(0x447FD3FF);
            for (int i = 1; i <= 3; i++) c.drawRect(px - dp(12 * i), laneY + dp(9), px - dp(4 + 12 * i), laneY + dp(11), p);
        }

        void drawDungeon(Canvas c, Win w) {
            Paint bg = new Paint();
            bg.setShader(new LinearGradient(0, contentTop(w), 0, contentBottom(w), new int[]{0xFF04120C, 0xFF0C2A1C, 0xFF155A40},
                    null, Shader.TileMode.CLAMP));
            c.drawRect(w.x + 1, w.y + 42, w.x + w.w - 1, w.y + w.h - 1, bg);
            float cs = dungeonCell(w), gap = dp(9);
            float total = 3 * cs + 2 * gap;
            float ox = w.x + w.w / 2f - total / 2f;
            float oy = contentTop(w) + dp(30);
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
                float x = ox + j * (cs + gap), y = oy + i * (cs + gap);
                p.setColor(0x1AFFFFFF);
                rr(c, x, y, cs, cs, dp(8), p);
                p.setColor(0x335CE1A0);
                rr(c, x, y, cs, dp(1.5f), dp(0.7f), p);
                if (cellTimer[i][j] > 0) {
                    int type = cellType[i][j];
                    float t = Math.min(1f, cellTimer[i][j] / (type == 2 ? 2.0f : type == 1 ? 1.15f : 1.55f));
                    p.setColor(type == 2 ? 0x44FF6B81 : type == 1 ? 0x55FFD166 : 0x445CE1A0);
                    c.drawCircle(x + cs / 2, y + cs / 2, cs * 0.34f, p);
                    p.setColor(type == 2 ? 0xFFFF6B81 : type == 1 ? 0xFFFFD166 : 0xFF8CE39F);
                    rr(c, x + cs / 2 - cs * 0.23f, y + cs / 2 - cs * 0.19f, cs * 0.46f, cs * 0.37f, cs * 0.18f, p);
                    p.setColor(0xFF0A1A12);
                    c.drawCircle(x + cs / 2 - cs * 0.08f, y + cs / 2 - cs * 0.12f, cs * 0.045f, p);
                    c.drawCircle(x + cs / 2 + cs * 0.08f, y + cs / 2 - cs * 0.12f, cs * 0.045f, p);
                    if (type == 2) {
                        p.setColor(0xFFFFFFFF);
                        c.drawCircle(x + cs / 2, y + cs / 2, cs * 0.05f, p);
                    }
                    p.setColor(0xFFB8FFD6);
                    rr(c, x + dp(4), y + cs - dp(5), cs - dp(8), dp(3), dp(1.5f), p);
                    p.setColor(type == 2 ? 0xFFFF6B81 : 0xFFB8FFD6);
                    rr(c, x + dp(4), y + cs - dp(5), (cs - dp(8)) * t, dp(3), dp(1.5f), p);
                }
            }
        }

        Path tri(float[] pts) {
            Path path = new Path();
            path.moveTo(pts[0], pts[1]);
            path.lineTo(pts[2], pts[3]);
            path.lineTo(pts[4], pts[5]);
            path.close();
            return path;
        }

        int glyphForWindow(int kind) {
            switch (kind) {
                case W_CALC: return K_CAL;
                case W_NOTE: return K_NOTE;
                case W_MINE: return K_MINE;
                case W_PAINT: return K_PAINT;
                case W_SETTINGS: return K_GEAR;
                case W_CAM: return K_CAM;
                case W_WEB: return K_WEB;
                case W_STORE: return K_BAG;
                case W_SHOP: return K_GRID;
                case W_TRASH: return K_TRASH;
                case W_COMPUTER: return K_MONITOR;
                case W_EXPLORER: return K_DRIVE;
                case W_DEVMODE: return K_GEAR;
                case W_APPS: return K_GRID;
                case W_MUSICAPP: return K_MUSIC;
                case W_VIDEOAPP: return K_VIDEO;
                case W_WEATHERAPP: return K_WEATHER;
                case W_DRIVE: return K_DRIVE;
                case W_ABOUT: return K_INFO;
                case W_DEV: return K_INFO;
                case W_ACCOUNT: return K_ACCOUNT;
                case W_SEARCH: return K_WEB;
                case W_GAME: return K_GAME;
                default: return K_MONITOR;
            }
        }

        void drawTasks(Canvas c, Win w) {
            label(c, "点击一行即可关闭该窗口", w.x + dp(14), w.y + dp(46), 10, 0xFF7C8DA6);
            float y = w.y + dp(52);
            for (int i = 0; i < wins.size(); i++) {
                Win t = wins.get(i);
                p.setColor(i == wins.size() - 1 ? 0x263D6FA8 : 0x14FFFFFF);
                rr(c, w.x + dp(12), y, w.w - dp(26), dp(36), dp(8), p);
                drawGlyph(c, glyphForWindow(t.kind), w.x + dp(20), y + dp(7), dp(22));
                label(c, t.title, w.x + dp(50), y + dp(23), 12, 0xFFE6EDF9);
                txt.setColor(0xFF8FA2BC); txt.setTextSize(dp(11));
                txt.setTextAlign(Paint.Align.RIGHT);
                c.drawText("关闭", w.x + w.w - dp(24), y + dp(23), txt);
                txt.setTextAlign(Paint.Align.LEFT);
                y += dp(42);
            }
        }

        void drawTrash(Canvas c, Win w) {
            if (trashApps.isEmpty()) {
                p.setColor(0xFF8FA2BC);
                float cx = w.x + w.w / 2f, cy = w.y + w.h / 2f - dp(20);
                rr(c, cx - dp(30), cy - dp(32), dp(60), dp(64), dp(8), p);
                txt.setColor(0xFFDDE8F8);
                txt.setTextSize(dp(13));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText("回收站是空的", cx, cy + dp(62), txt);
                txt.setColor(0xFF6C7A90);
                txt.setTextSize(dp(11));
                c.drawText("长按桌面图标拖到这里即可删除", cx, cy + dp(82), txt);
                txt.setTextAlign(Paint.Align.LEFT);
                return;
            }
            float y = w.y + dp(52);
            for (int i = 0; i < trashApps.size(); i++) {
                AppInfo a = trashApps.get(i);
                p.setColor(0x14FFFFFF);
                rr(c, w.x + dp(12), y, w.w - dp(28), dp(40), dp(8), p);
                drawGlyph(c, a.kind, w.x + dp(20), y + dp(7), dp(26));
                label(c, a.name, w.x + dp(56), y + dp(24), 12.5f, 0xFFE6EDF9);
                label(c, "点此还原", w.x + w.w - dp(78), y + dp(24), 10.5f, 0xFF7FD3FF);
                y += dp(46);
            }
        }

        void drawCamera(Canvas c, Win w) {
            float pad = dp(12);
            float left = w.x + pad, top = w.y + dp(50), ww = w.w - 2 * pad, hh = w.h - dp(108);
            p.setColor(0xFF091120);
            rr(c, left, top, ww, hh, dp(8), p);
            if (camShot != null) {
                float s = Math.min(ww / camShot.getWidth(), hh / camShot.getHeight());
                int dw = (int) (camShot.getWidth() * s), dh = (int) (camShot.getHeight() * s);
                c.drawBitmap(camShot, left + (ww - dw) / 2f, top + (hh - dh) / 2f, null);
            } else {
                txt.setColor(0xFF8FA2BC);
                txt.setTextSize(dp(13));
                txt.setTextAlign(Paint.Align.CENTER);
                c.drawText("点下方按钮调起系统相机", left + ww / 2f, top + hh / 2f, txt);
                txt.setTextAlign(Paint.Align.LEFT);
            }
            float by = w.y + w.h - dp(44);
            p.setColor(0x3D6FA8FF);
            rr(c, left, by, ww, dp(34), dp(9), p);
            txt.setColor(0xFFD9E9FF);
            txt.setTextSize(dp(13));
            txt.setTextAlign(Paint.Align.CENTER);
            c.drawText(camShot == null ? "打开相机拍摄" : "重新拍摄", left + ww / 2f, by + dp(22), txt);
            txt.setTextAlign(Paint.Align.LEFT);
        }

        void drawNoteChrome(Canvas c, Win w) {
            p.setColor(0xFF0A1220);
            rr(c, w.x + dp(10), w.y + dp(48), w.w - dp(20), w.h - dp(58), dp(8), p);
        }

        // ------------------------------------------------------------ touch

        @Override
        public boolean performClick() {
            super.performClick();
            return true;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX(), y = e.getY();
            if (state != ST_DESK) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) handleSystemTouch(x, y);
                return true;
            }
            if (cardOpen) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) handleCardTouch(x, y);
                return true;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN && qsOpen) {
                float px = qsPanelX(), py = qsPanelY(), pw = qsPanelW();
                float tx = x - px, ty = y - py;
                if (tx >= 0 && tx <= pw && ty >= 0 && ty <= qsPanelH()) {
                    if (ty >= dp(62) && ty <= dp(118)) {
                        int i = (int) ((tx - dp(16)) / dp(88));
                        if (i >= 0 && i < 4 && (tx - dp(16)) % dp(88) <= dp(80)) {
                            if (i == 0) qsWifi = !qsWifi;
                            else if (i == 1) qsBt = !qsBt;
                            else if (i == 2) qsAir = !qsAir;
                            else qsDnd = !qsDnd;
                            toast((i == 0 ? "Wi-Fi " : i == 1 ? "蓝牙 " : i == 2 ? "飞行模式 " : "勿扰 ") + ((i == 0 ? qsWifi : i == 1 ? qsBt : i == 2 ? qsAir : qsDnd) ? "已开启" : "已关闭"));
                        }
                    } else if (ty >= dp(138) && ty <= dp(170)) {
                        qsBright = Math.max(0.2f, Math.min(1f, (tx - dp(20)) / (pw - dp(40))));
                    } else if (ty >= dp(182) && ty <= dp(214)) {
                        qsVol = (int) Math.max(0, Math.min(100, (tx - dp(20)) / (pw - dp(40)) * 100));
                    }
                    invalidate();
                    return true;
                }
                qsOpen = false;
                invalidate();
                return true;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN && menuOpen) {
                float sbx = taskX + dp(8), sby = taskY + dp(8), sbw = dp(100), sbh = taskH - dp(16);
                if (x >= sbx && x <= sbx + sbw && y >= sby && y <= sby + sbh) {
                    menuOpen = false; invalidate(); return true;
                }
                float sy = menuY + menuH - dp(46);
                if (y >= sy && y <= sy + dp(34) && x >= menuX + dp(16) && x <= menuX + menuW - dp(16)) {
                    menuOpen = false;
                    beginShutdown(); return true;
                }
                int idx = menuHit(x, y);
                menuOpen = false;
                if (idx >= 0) openApp(idx);
                invalidate();
                return true;
            }
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = x; downY = y; downTime = System.currentTimeMillis();
                    lastTouchX = x; lastTouchY = y;
                    pressed = -1; dragWin = -1; iconDrag = false; scrolling = false;
                    pendingTap = -1; scrollWin = null; tapWin = null; ctxShown = false; dragIconIdx = -1;
                    wheelWin = null; wheelDrag = false;
                    snapHint = 0;
                    if (ctx != null) {
                        int ci = ctxHit(x, y);
                        if (ci >= 0) execCtx(ctx.target, ci);
                        else ctx = null;
                        invalidate();
                        return true;
                    }
                    for (int i = wins.size() - 1; i >= 0; i--) {
                        Win w = wins.get(i);
                        if (!w.inside(x, y)) continue;
                        float cxx = w.x + w.w - dp(26), cyy = w.y + dp(20);
                        if (Math.hypot(x - (cxx - dp(60)), y - cyy) <= dp(14)) {
                            toggleMaximize(w);
                            return true;
                        }
                        if (Math.hypot(x - (cxx - dp(30)), y - cyy) <= dp(14)) {
                            w.minimized = true;
                            syncChildren();
                            invalidate();
                            return true;
                        }
                        if (Math.hypot(x - cxx, y - cyy) <= dp(14)) {
                            closeWin(i);
                            invalidate();
                            return true;
                        }
                        wins.remove(i); wins.add(w);
                        if (y <= w.y + dp(40)) {
                            dragWin = wins.size() - 1;
                            dragDX = x - w.x; dragDY = y - w.y;
                        } else if (w.kind == W_ENGINE && maxScroll(w) > 0
                                && x >= w.x + w.w - dp(18) && x <= w.x + w.w - dp(2)
                                && y >= w.y + dp(42) && y <= w.y + w.h - dp(6)) {
                            wheelWin = w;
                            wheelDrag = true;
                            wheelStartY = y;
                            wheelStartOff = scrollOff(w);
                            invalidate();
                            return true;
                        } else if (w.kind == W_SHOP && y >= w.y + dp(46) && y <= w.y + dp(80)) {
                            int t = y >= w.y + dp(46) ? (x >= w.x + dp(14) + dp(86) ? 1 : 0) : 0;
                            if (x >= w.x + dp(14) && x <= w.x + dp(14) + 2 * dp(86)) {
                                storeTab = (x >= w.x + dp(14) + dp(86)) ? 1 : 0;
                                scroll.remove(w.kind);
                                invalidate();
                                return true;
                            }
                        } else if (scrollable(w.kind)) {
                            float off = scrollOff(w);
                            tapWin = w;
                            tapContentY = y + off;
                            pendingTap = panelHit(w, x, tapContentY);
                            if (maxScroll(w) > 0) {
                                scrollWin = w;
                                scrollStartY = y;
                            } else if (pendingTap < 0) {
                                tapWin = null;
                                handleContent(w, x, y);
                            }
                        } else {
                            handleContent(w, x, y);
                        }
                        invalidate();
                        return true;
                    }
                    for (int i = 0; i < apps.size(); i++) {
                        if (x >= iconPos[i][0] && x <= iconPos[i][0] + iconTile &&
                            y >= iconPos[i][1] && y <= iconPos[i][1] + iconTile + iconLabelH) {
                            pressed = i;
                            pressStart = System.currentTimeMillis();
                            scheduleLong(x, y, i);
                            invalidate();
                            return true;
                        }
                    }
                    // 任务栏右侧的引擎标签优先响应，避免被控制中心的宽命中区吞掉
                    float engCx = taskX + taskW - dp(112);
                    if (y >= taskY && y <= taskY + taskH
                            && x >= engCx - dp(38) && x <= engCx + dp(38)) {
                        switchEngine();
                        return true;
                    }
                    if (y >= taskY && y <= taskY + taskH && x >= taskX + taskW - dp(188)) {
                        qsOpen = !qsOpen;
                        invalidate();
                        return true;
                    }
                    float bx = taskX + dp(8), by = taskY + dp(8), bw = dp(100), bh = taskH - dp(16);
                    if (x >= bx && x <= bx + bw && y >= by && y <= by + bh) {
                        menuOpen = !menuOpen;
                        invalidate();
                        return true;
                    }
                    float sx0 = bx + bw + dp(10);
                    float sw0 = Math.min(dp(320), taskW - bw - dp(320));
                    if (y >= taskY && y <= taskY + taskH && x >= sx0 && x <= sx0 + sw0) {
                        openSearch();
                        return true;
                    }
                    if (y >= taskY && y <= taskY + taskH && x >= sx0 + sw0 + dp(10) && x <= taskX + taskW - dp(128)) {
                        int cix = (int) ((x - (sx0 + sw0 + dp(10))) / dp(86));
                        if (cix >= 0 && cix < Math.min(4, wins.size())) {
                            int wi = cix;
                            if (wi >= 0 && wi < wins.size()) {
                                Win cw = wins.remove(wi);
                                cw.minimized = false;
                                wins.add(cw);
                                if (cw.kind == W_GAME && gameStarted) startGameLoop();
                                syncChildren();
                                invalidate();
                                return true;
                            }
                        }
                    }
                    if (menuOpen) {
                        float sy = menuY + menuH - dp(46);
                        if (y >= sy && y <= sy + dp(34) && x >= menuX + dp(16) && x <= menuX + menuW - dp(16)) {
                            menuOpen = false;
                            if (x < menuX + menuW / 2f) minimizeAll();
                            else beginShutdown();
                            return true;
                        }
                        int idx = menuHit(x, y);
                        if (idx >= 0) { openApp(idx); menuOpen = false; invalidate(); return true; }
                        menuOpen = false;
                        invalidate();
                        return true;
                    }
                    scheduleLong(x, y, -1);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (gameIdx == 0) {
                        Win gwin = lastWin(W_GAME);
                        if (gwin != null && !gwin.minimized && x >= gwin.x && x <= gwin.x + gwin.w
                                && y >= gwin.y + dp(42) && y <= gwin.y + gwin.h) {
                            pTarget = Math.max(contentTop(gwin) + dp(34), Math.min(contentBottom(gwin) - dp(20), y));
                            invalidate();
                            return true;
                        }
                    }
                    if (gameIdx == 3) {
                        Win gwin = lastWin(W_GAME);
                        if (gwin != null && !gwin.minimized && x >= gwin.x && x <= gwin.x + gwin.w
                                && y >= gwin.y + dp(42) && y <= gwin.y + gwin.h) {
                            bPaddleTarget = (x - (gwin.x + dp(12))) / Math.max(1f, gwin.w - dp(24));
                            bPaddleTarget = Math.max(0.12f, Math.min(0.88f, bPaddleTarget));
                            invalidate();
                            return true;
                        }
                    }
                    if (dragWin >= 0) {
                        Win w = wins.get(dragWin);
                        w.x = (int) Math.max(dp(4), Math.min(W - w.w - dp(4), x - dragDX));
                        w.y = (int) Math.max(dp(4), Math.min(taskY - dp(10) - w.h, y - dragDY));
                        snapHint = x <= dp(32) ? 1 : x >= W - dp(32) ? 2 : y <= dp(18) ? 3 : 0;
                        syncChildren();
                        invalidate();
                        return true;
                    }
                    if (wheelDrag && wheelWin != null) {
                        float viewH = wheelWin.h - dp(42), max = maxScroll(wheelWin);
                        float trackH = viewH - dp(10);
                        float thumbH = Math.max(dp(42), trackH * (viewH / contentHeight(wheelWin)));
                        float travel = trackH - thumbH;
                        if (travel > 0 && max > 0) {
                            float off = wheelStartOff + (y - wheelStartY) / travel * max * 0.85f;
                            scroll.put(wheelWin.kind, Math.max(0, Math.min(max, off)));
                            invalidate();
                        }
                        return true;
                    }
                    if (scrollWin != null) {
                        if (!scrolling && Math.abs(y - downY) > dp(8) && Math.abs(y - downY) > Math.abs(x - downX)) {
                            scrolling = true;
                            pendingTap = -1;
                            cancelLong();
                        }
                        if (scrolling) {
                            float off = scrollOff(scrollWin) + (scrollStartY - y);
                            scroll.put(scrollWin.kind, Math.max(0, Math.min(maxScroll(scrollWin), off)));
                            scrollStartY = y;
                            if (scrollWin.kind == W_ACCOUNT) syncChildren();
                            invalidate();
                            return true;
                        }
                    }
                    if (pressed >= 0 && !ctxShown && !iconDrag) {
                        if (Math.hypot(x - downX, y - downY) > dp(34)) {
                            cancelLong();
                            iconDrag = true;
                            dragIconIdx = pressed;
                        }
                    }
                    if (iconDrag) {
                        dragCurX = x; dragCurY = y;
                        invalidate();
                        return true;
                    }
                    Win pw = lastWin(W_PAINT);
                    if (pw != null && inPaintArea(pw, x, y)) {
                        strokes.add(new float[]{downX, downY, x, y, paintColor});
                        downX = x; downY = y;
                        invalidate();
                        return true;
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    cancelLong();
                    if (iconDrag) {
                        dropIcon(x, y);
                        iconDrag = false; dragIconIdx = -1; pressed = -1;
                        invalidate();
                        return true;
                    }
                    if (wheelDrag) {
                        wheelDrag = false; wheelWin = null;
                        invalidate();
                        return true;
                    }
                    if (scrolling) {
                        scrolling = false; pendingTap = -1; scrollWin = null; tapWin = null;
                        invalidate();
                        return true;
                    }
                    if (pendingTap >= 0) {
                        tapWin = null;
                        int idx = pendingTap; pendingTap = -1;
                        if (idx >= 4000) {
                            if (idx == 4000) switchEngine();
                            else if (idx == 4001) toast(ENGINE_DESC[engineIndex]);
                            else if (idx == 4002) {
                                long t0 = System.currentTimeMillis();
                                long v = nativeOk ? MainActivity.nativeBench(200000) : -1;
                                long ms = System.currentTimeMillis() - t0;
                                toast(nativeOk ? "原生基准 " + ms + "ms · 校验 " + v : "原生核心未加载");
                            } else if (idx == 4003) newWin(W_DEV, "关于开发者", dp(470), dp(430));
                        }
                        else if (idx >= 5000) selectEngine(idx - 5000);
                        else if (idx >= 2000) restoreApp(idx - 2000);
                        else if (idx >= 1100) useShopItem(idx - 1100);
                        else if (idx >= 1000) installShopApp(idx - 1000);
                        else if (idx >= 3000) closeWin(idx - 3000);
                        else if (idx < apps.size()) openApp(idx);
                        invalidate();
                        return true;
                    }
                    if (pendingTap < 0 && tapWin != null) {
                        Win tw = tapWin; float ty = tapContentY; tapWin = null;
                        handleContent(tw, x, ty);
                        invalidate();
                        return true;
                    }
                    if (pressed >= 0 && !ctxShown && Math.abs(x - downX) < dp(20) && Math.abs(y - downY) < dp(20)) {
                        int i = pressed; pressed = -1; performClick(); openApp(i); invalidate(); return true;
                    }
                    if (dragWin >= 0) {
                        Win w = wins.get(dragWin);
                        boolean titleTap = Math.abs(x - downX) < dp(10) && Math.abs(y - downY) < dp(10);
                        long now = System.currentTimeMillis();
                        if (snapHint != 0) {
                            applySnap(w, snapHint);
                            lastTitleTapAt = 0; lastTitleTapKind = -1;
                        } else if (titleTap) {
                            if (now - lastTitleTapAt < 420 && lastTitleTapKind == w.kind) {
                                toggleMaximize(w);
                                lastTitleTapAt = 0; lastTitleTapKind = -1;
                            } else {
                                lastTitleTapAt = now; lastTitleTapKind = w.kind;
                            }
                        }
                        dragWin = -1;
                        snapHint = 0;
                        syncChildren();
                    }
                    pressed = -1; scrollWin = null; wheelWin = null; wheelDrag = false;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    wheelDrag = false; wheelWin = null; scrollWin = null; scrolling = false;
                    pendingTap = -1; tapWin = null; pressed = -1;
                    invalidate();
                    return true;
            }
            return super.onTouchEvent(e);
        }

        void applySnap(Win w, int hint) {
            menuOpen = false; qsOpen = false;
            if (w.snapSide == 0 && !w.maximized) {
                w.rx = w.x; w.ry = w.y; w.rw = w.w; w.rh = w.h;
            }
            if (hint == 1) {
                w.x = 0; w.y = 0; w.w = W / 2; w.h = (int) taskY;
                w.maximized = false; w.snapSide = 1;
            } else if (hint == 2) {
                w.x = W / 2; w.y = 0; w.w = W - W / 2; w.h = (int) taskY;
                w.maximized = false; w.snapSide = 2;
            } else if (hint == 3) {
                w.x = 0; w.y = 0; w.w = W; w.h = H;
                w.maximized = true; w.snapSide = 0;
            }
            wins.remove(w); wins.add(w);
            syncChildren(); invalidate();
        }

        void handleSystemTouch(float x, float y) {
            if (state == ST_BOOT) {
                if (externalBoot && animSkip != null) animSkip.run();
                return;
            }
            if (state == ST_OFF) {
                beginBoot();
                return;
            }
            if (state != ST_LOCK) return;
            float cw = Math.min(dp(430), W - dp(64)), ch = dp(210);
            float cx0 = (W - cw) / 2f, cy0 = H - ch - dp(58);
            float bw2 = cw - dp(64), bh2 = dp(46);
            float bx2 = cx0 + dp(32), by2 = cy0 + ch - dp(70);
            // 主登录按钮
            if (x >= bx2 && x <= bx2 + bw2 && y >= by2 && y <= by2 + bh2) {
                tryLogin();
                return;
            }
            // 头像 或 姓名 区域也允许登录
            if (Math.hypot(x - W / 2f, y - (cy0 - dp(6))) <= dp(40)
                    || (y >= cy0 && y <= cy0 + dp(84) && x >= cx0 && x <= cx0 + cw)) {
                tryLogin();
                return;
            }
            // 左下角电源按钮
            if (Math.hypot(x - dp(46), y - (H - dp(46))) <= dp(40)) {
                beginShutdown();
            }
        }

        void tryLogin() {
            if (!userPass.isEmpty()) {
                String entered = pwView == null ? "" : pwView.getText().toString();
                if (!hashPass(entered).equals(passHash)) { toast("密码错误"); return; }
            }
            state = ST_DESK; stateAt = System.currentTimeMillis();
            menuOpen = false; wins.clear();
            // 4.0.0 Final：功能冻结，不再检查或提示后续版本。
            if (pwView != null) pwView.setText("");
            syncChildren();
            if (deskEntered != null) deskEntered.run();
            invalidate();
        }

        String appVersionName() {
            try {
                return getContext().getPackageManager()
                        .getPackageInfo(getContext().getPackageName(), 0).versionName;
            } catch (Throwable t) {
                return "4.0.0";
            }
        }

        void maybeCheckUpdates() {
            if (updateChecked) return;
            updateChecked = true;
            long last = prefs.getLong("update_check_at", 0L);
            if (System.currentTimeMillis() - last < 6L * 60 * 60 * 1000) return;
            postDelayed(this::checkForUpdates, 4200);
        }

        void checkForUpdates() {
            new Thread(() -> {
                HttpURLConnection conn = null;
                try {
                    // 用 Releases 的 302 跳转直接拿 tag，避免 GitHub API 的匿名限流（60 次/小时）。
                    URL url = new URL("https://github.com/yzOnline/nebula-os/releases/latest");
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setInstanceFollowRedirects(true);
                    conn.setConnectTimeout(8000);
                    conn.setReadTimeout(8000);
                    conn.setRequestProperty("User-Agent", "NebulaOS-Android/" + appVersionName());
                    int code = conn.getResponseCode();
                    if (code < 200 || code >= 400) return;
                    final String finalUrl = conn.getURL().toString();
                    int k = finalUrl.indexOf("/tag/");
                    if (k < 0) return;
                    String tag = finalUrl.substring(k + 5);
                    int q = tag.indexOf('?');
                    if (q >= 0) tag = tag.substring(0, q);
                    int h = tag.indexOf('#');
                    if (h >= 0) tag = tag.substring(0, h);
                    final String page = finalUrl;
                    prefs.edit().putLong("update_check_at", System.currentTimeMillis()).apply();
                    if (!isNewerVersion(tag, appVersionName())) return;
                    final String foundTag = tag;
                    post(() -> {
                        String ignored = prefs.getString("ignored_update", "");
                        long ignoredAt = prefs.getLong("ignored_update_at", 0L);
                        if (foundTag.equals(ignored) && System.currentTimeMillis() - ignoredAt < 24L * 60 * 60 * 1000) return;
                        updateTag = foundTag;
                        updateUrl = page;
                        updateNotes = "点击前往 GitHub Releases 查看完整更新说明。";
                        newWin(W_UPDATE, "发现新版本", dp(470), dp(360));
                        invalidate();
                    });
                } catch (Throwable t) {
                    Log.d("NebulaUpdate", "check failed: " + t);
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }, "nebula-update-check").start();
        }

        boolean isNewerVersion(String remote, String local) {
            String a = remote == null ? "" : remote.replaceAll("^[vV]", "").replaceAll("[^0-9.]", "");
            String b = local == null ? "" : local.replaceAll("^[vV]", "").replaceAll("[^0-9.]", "");
            String[] av = a.split("\\.");
            String[] bv = b.split("\\.");
            int n = Math.max(av.length, bv.length);
            for (int i = 0; i < n; i++) {
                int x = i < av.length && !av[i].isEmpty() ? Integer.parseInt(av[i]) : 0;
                int y = i < bv.length && !bv[i].isEmpty() ? Integer.parseInt(bv[i]) : 0;
                if (x != y) return x > y;
            }
            return false;
        }

        void ignoreUpdateVersion() {
            if (updateTag == null || updateTag.isEmpty()) return;
            prefs.edit().putString("ignored_update", updateTag)
                    .putLong("ignored_update_at", System.currentTimeMillis()).apply();
        }

        void openUpdateUrl() {
            try {
                Intent it = new Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl));
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(it);
            } catch (Throwable t) {
                toast("打不开浏览器，请手动访问 GitHub Releases");
            }
        }

        void drawUpdate(Canvas c, Win w) {
            float y0 = w.y + dp(52);
            txt.setColor(0xFF7FD3FF);
            txt.setTextSize(dp(16));
            txt.setTextAlign(Paint.Align.LEFT);
            c.drawText("发现新版本", w.x + dp(20), y0 + dp(8), txt);
            label(c, "当前 " + appVersionName() + "  →  " + updateTag,
                    w.x + dp(20), y0 + dp(32), 11, 0xFF8FA2BC);
            p.setColor(0x14FFFFFF);
            rr(c, w.x + dp(16), y0 + dp(46), w.w - dp(32), dp(150), dp(10), p);
            label(c, "更新说明", w.x + dp(28), y0 + dp(70), 10.5f, 0xFF7FD3FF);
            String body = updateNotes == null ? "" : updateNotes.replace("\r", "").trim();
            if (body.isEmpty()) body = "包含新功能与问题修复。";
            int start = 0, lineCount = 0;
            while (start < body.length() && lineCount < 4) {
                int end = Math.min(body.length(), start + 34);
                String line = body.substring(start, end);
                label(c, line, w.x + dp(28), y0 + dp(90) + lineCount * dp(18), 9.8f, 0xFFB7C7E8);
                start = end;
                lineCount++;
            }
            float by = w.y + w.h - dp(58);
            p.setColor(0x1FFFFFFF);
            rr(c, w.x + dp(16), by, (w.w - dp(40)) / 2f, dp(40), dp(9), p);
            txt.setColor(0xFF9FB0C8); txt.setTextSize(dp(12)); txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("稍后", w.x + dp(16) + (w.w - dp(40)) / 4f, by + dp(25), txt);
            p.setColor(0x3D6FA8FF);
            rr(c, w.x + dp(24) + (w.w - dp(40)) / 2f, by, (w.w - dp(40)) / 2f, dp(40), dp(9), p);
            txt.setColor(0xFFDCE9FF);
            c.drawText("去 GitHub 更新", w.x + dp(24) + (w.w - dp(40)) / 2f + (w.w - dp(40)) / 4f, by + dp(25), txt);
            txt.setTextAlign(Paint.Align.LEFT);
        }

        void handleCardTouch(float x, float y) {
            float dw = Math.min(dp(480), W - dp(60)), dh = dp(250);
            float dx = (W - dw) / 2f, dy = (H - dh) / 2f;
            float by = dy + dh - dp(56);
            if (y >= by && y <= by + dp(40)) {
                if (x >= dx + dp(28) && x <= dx + dp(168)) closeCard();
                else if (x >= dx + dw - dp(190) && x <= dx + dw - dp(28)) confirmCard();
            }
        }

        void scheduleLong(final float x, final float y, final int iconIdx) {
            final long token = ++lpToken;
            ui.postDelayed(() -> {
                if (token != lpToken || iconDrag || ctxShown) return;
                ctxShown = true;
                showCtx(x, y, iconIdx);
                invalidate();
            }, 900);
        }

        void cancelLong() { lpToken++; }

        void showCtx(float x, float y, int target) {
            CtxMenu m = new CtxMenu();
            m.target = target;
            m.items = target >= 0
                    ? new String[]{"打开", "移到回收站", "属性"}
                    : new String[]{"刷新桌面", "显示设置", "关于星云 OS"};
            m.w = dp(148);
            m.itemH = dp(38);
            m.h = m.items.length * m.itemH + dp(10);
            float ax = x + dp(16);
            if (ax + m.w > W - dp(8)) ax = x - m.w - dp(10);
            m.x = Math.max(dp(8), Math.min(ax, W - m.w - dp(8)));
            m.y = Math.max(dp(8), Math.min(y - dp(12), taskY - dp(8) - m.h));
            ctx = m;
        }

        void drawCtx(Canvas c) {
            CtxMenu m = ctx;
            p.setColor(0x33000000);
            rr(c, m.x + dp(3), m.y + dp(4), m.w, m.h, dp(10), p);
            p.setColor(0xF00F1828);
            rr(c, m.x, m.y, m.w, m.h, dp(10), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            p.setColor(0x3DFFFFFF);
            rr(c, m.x, m.y, m.w, m.h, dp(10), p);
            p.setStyle(Paint.Style.FILL);
            float ty = m.y + dp(5);
            for (int i = 0; i < m.items.length; i++) {
                if (i > 0) {
                    p.setColor(0x1AFFFFFF);
                    rr(c, m.x + dp(10), ty + i * m.itemH, m.w - dp(20), dp(1), dp(0.5f), p);
                }
                txt.setColor(i == 1 && m.target >= 0 ? 0xFFFFB4B4 : 0xFFE8F0FC);
                txt.setTextSize(dp(13));
                txt.setTextAlign(Paint.Align.LEFT);
                c.drawText(m.items[i], m.x + dp(18), ty + i * m.itemH + dp(24), txt);
            }
        }

        int ctxHit(float x, float y) {
            CtxMenu m = ctx;
            if (x < m.x || x > m.x + m.w || y < m.y || y > m.y + m.h) return -1;
            int idx = (int) ((y - m.y - dp(5)) / m.itemH);
            if (idx < 0 || idx >= m.items.length) return -1;
            return idx;
        }

        void execCtx(int target, int idx) {
            ctx = null;
            if (target >= 0 && target < apps.size()) {
                if (idx == 0) openApp(target);
                else if (idx == 1) removeApp(target);
                else toast(apps.get(target).name + " · 应用图标");
            } else {
                if (idx == 0) { toast("桌面已刷新"); invalidate(); }
                else if (idx == 1) openApp(indexOfKind(K_GEAR));
                else toast("星云 OS 0.2.2 · Java 原生外壳");
            }
            invalidate();
        }

        int indexOfKind(int iconKind) {
            for (int i = 0; i < apps.size(); i++) if (apps.get(i).kind == iconKind) return i;
            return 0;
        }

        void dropIcon(float x, float y) {
            int trashIdx = -1;
            for (int i = 0; i < apps.size(); i++) if (apps.get(i).kind == K_TRASH) trashIdx = i;
            if (trashIdx < 0) return;
            if (x >= iconPos[trashIdx][0] - dp(8) && x <= iconPos[trashIdx][0] + iconTile + dp(8) &&
                y >= iconPos[trashIdx][1] - dp(8) && y <= iconPos[trashIdx][1] + iconTile + iconLabelH) {
                removeApp(dragIconIdx);
            }
        }

        void removeApp(int i) {
            if (i < 0 || i >= apps.size()) return;
            AppInfo a = apps.remove(i);
            if (a.kind == K_TRASH) { apps.add(a); return; }
            trashApps.add(a);
            int wk = winKindFor(a.kind);
            for (int k = wins.size() - 1; k >= 0; k--) if (wins.get(k).kind == wk) wins.remove(k);
            layoutChrome();
            syncChildren();
            toast("「" + a.name + "」已移入回收站");
        }

        void installShopApp(int i) {
            if (i < 0 || i >= SHOP_APPS.length) return;
            if (isInstalled(SHOP_APPS[i][0])) { toast(SHOP_APPS[i][0] + " 已经装过了"); return; }
            apps.add(new AppInfo(SHOP_APPS[i][0], shopAppKind(i)));
            layoutChrome();
            toast(SHOP_APPS[i][0] + " 已安装到桌面");
            invalidate();
        }

        void useShopItem(int i) {
            if (storeTab == 0) {
                if (i < 0 || i >= SHOP_THEMES.length) return;
                themeIndex = i == 0 ? 1 : i == 1 ? 2 : 3;
                buildWall();
                try { prefs.edit().putInt("theme", themeIndex).apply(); } catch (Throwable ignored) {}
                toast(SHOP_THEMES[i][0] + " 已应用");
            } else {
                if (i < 0 || i >= SHOP_PACKS.length) return;
                if (i == 0) {
                    browserExt = true;
                    if (webView != null) {
                        webView.getSettings().setJavaScriptEnabled(true);
                        webView.getSettings().setSupportZoom(true);
                        webView.getSettings().setBuiltInZoomControls(true);
                        webView.getSettings().setDisplayZoomControls(false);
                    }
                    toast("浏览器扩展包已启用：网页增强 + 缩放");
                } else {
                    systemExt = true;
                    Win st = lastWin(W_SETTINGS);
                    if (st != null) { st.h = Math.max(st.h, (int) dp(320)); }
                    toast("系统扩展包已启用：设置里新增任务管理器");
                }
                syncChildren();
            }
            invalidate();
        }

        void openCardDialog(String[][] items, int i, String type) {
            if (i < 0 || i >= items.length) return;
            if (unlocked.contains(items[i][0])) { toast(items[i][0] + " 已解锁"); return; }
            cardItemName = items[i][0];
            cardItemCode = items[i][2];
            cardItemType = type;
            cardOpen = true;
            if (cardView != null) cardView.setText("");
            syncChildren();
            invalidate();
        }

        void closeCard() {
            cardOpen = false;
            if (cardView != null) cardView.setText("");
            syncChildren();
            invalidate();
        }

        void confirmCard() {
            String input = cardView == null ? "" : cardView.getText().toString().trim().toUpperCase(Locale.US);
            if (!input.equals(cardItemCode)) {
                toast("卡密不正确，正确示例：" + cardItemCode);
                return;
            }
            unlocked.add(cardItemName);
            if (cardItemType.equals("app")) {
                int gk = K_MONITOR;
                if (cardItemName.contains("音乐")) gk = K_MUSIC;
                else if (cardItemName.contains("视频")) gk = K_VIDEO;
                else if (cardItemName.contains("天气")) gk = K_WEATHER;
                apps.add(new AppInfo(cardItemName, gk));
                layoutChrome();
                toast(cardItemName + " 已安装到桌面");
            } else if (cardItemType.equals("theme")) {
                themeIndex = cardItemName.contains("极光") ? 1 : cardItemName.contains("深海") ? 2 : 3;
                buildWall();
                try { prefs.edit().putInt("theme", themeIndex).apply(); } catch (Throwable ignored) {}
                toast(cardItemName + " 已应用");
            } else {
                if (cardItemName.contains("浏览器")) { browserExt = true; toast("浏览器扩展包已启用：深色阅读 + 广告拦截"); }
                else { systemExt = true; toast("系统扩展包已启用：窗口动画 + 多任务"); }
            }
            cardOpen = false;
            if (cardView != null) cardView.setText("");
            syncChildren();
            invalidate();
        }

        void restoreApp(int trashIdx) {
            if (trashIdx < 0 || trashIdx >= trashApps.size()) return;
            apps.add(trashApps.remove(trashIdx));
            layoutChrome();
            toast("已恢复到桌面");
        }

        int winKindFor(int iconKind) {
            switch (iconKind) {
                case K_CAL: return W_CALC;
                case K_NOTE: return W_NOTE;
                case K_MINE: return W_MINE;
                case K_PAINT: return W_PAINT;
                case K_GEAR: return W_SETTINGS;
                case K_MONITOR: return W_COMPUTER;
                case K_BAG: return W_STORE;
                case K_GRID: return W_SHOP;
                case K_CAM: return W_CAM;
                case K_WEB: return W_WEB;
                case K_DRIVE: return W_DRIVE;
                case K_MUSIC: return W_MUSICAPP;
                case K_VIDEO: return W_VIDEOAPP;
                case K_WEATHER: return W_WEATHERAPP;
                default: return W_INFO;
            }
        }

        int panelHit(Win w, float x, float y) {
            if (w.kind == W_STORE) {
                float top = w.y + dp(56);
                for (int i = 0; i < SHOP_APPS.length; i++) {
                    float cy = top + i * dp(66);
                    if (y >= cy && y <= cy + dp(58) && x >= w.x + dp(14) && x <= w.x + w.w - dp(14)) return 1000 + i;
                }
                return -1;
            }
            if (w.kind == W_SHOP) {
                String[][] items = storeTab == 0 ? SHOP_THEMES : SHOP_PACKS;
                float top = w.y + dp(48) + dp(38);
                for (int i = 0; i < items.length; i++) {
                    float cy = top + i * dp(66);
                    if (y >= cy && y <= cy + dp(58) && x >= w.x + dp(14) && x <= w.x + w.w - dp(14)) return 1100 + i;
                }
                return -1;
            }
            if (w.kind == W_ENGINE) {
                for (int i = 0; i < 5; i++) {
                    float cy = w.y + dp(78) + i * dp(70);
                    if (y >= cy && y <= cy + dp(64) && x >= w.x + dp(14) && x <= w.x + w.w - dp(14)) return 5000 + i;
                }
                return -1;
            }
            if (w.kind == W_APPS) {
                for (int i = 0; i < apps.size() && i < 15; i++) {
                    float cx = w.x + dp(14) + (i % 3) * ((w.w - dp(28)) / 3f);
                    float cy = w.y + dp(54) + (i / 3) * dp(86);
                    if (x >= cx && x <= cx + (w.w - dp(28)) / 3f - dp(6) && y >= cy && y <= cy + dp(76)) return i;
                }
                return -1;
            }
            if (w.kind == W_ABOUT) {
                float y0 = w.y + dp(50);
                float ay = y0 + dp(60), by = ay + dp(112);
                if (y >= by && y <= by + dp(36)) {
                    return (x <= w.x + w.w / 2f - dp(10)) ? 4000 : 4001;
                }
                if (y >= by + dp(74) && y <= by + dp(110)) return 4003;
                if (y >= by + dp(52) && y <= by + dp(70)) return 4002;
                return -1;
            }
            if (w.kind == W_TASKS) {
                for (int i = 0; i < wins.size(); i++) {
                    float cy = w.y + dp(52) + i * dp(42);
                    if (y >= cy && y <= cy + dp(38) && x >= w.x + dp(12) && x <= w.x + w.w - dp(14)) return 3000 + i;
                }
                return -1;
            }
            if (w.kind == W_TRASH) {
                for (int i = 0; i < trashApps.size(); i++) {
                    float cy = w.y + dp(52) + i * dp(46);
                    if (x >= w.x + dp(12) && x <= w.x + w.w - dp(16) && y >= cy && y <= cy + dp(40)) return 2000 + i;
                }
                return -1;
            }
            return -1;
        }

        Win lastWin(int kind) {
            for (Win w : wins) if (w.kind == kind) return w;
            return null;
        }

        boolean inPaintArea(Win w, float x, float y) {
            return x >= w.x + dp(10) && x <= w.x + w.w - dp(10) && y >= w.y + dp(46) && y <= w.y + w.h - dp(44);
        }

        void handleContent(Win w, float x, float y) {
            // 这里的 y 已经是内容坐标（滚动窗口在 ACTION_DOWN 时已加上 scrollOff）。
            switch (w.kind) {
                case W_CALC: {
                    int k = calcHit(w, x, y);
                    if (k >= 0) pressCalc(CALC_KEYS[k]);
                    break;
                }
                case W_MINE: {
                    int idx = mineHit(w, x, y);
                    if (idx < 0) break;
                    if (mineDead || mineWin) { mineInit = false; initMine(); break; }
                    int i = idx / MCOLS, j = idx % MCOLS;
                    if (System.currentTimeMillis() - downTime > 320) {
                        if (!opened[i][j]) flagged[i][j] = !flagged[i][j];
                    } else reveal(i, j);
                    int closed = 0;
                    for (int a = 0; a < MROWS; a++) for (int b = 0; b < MCOLS; b++)
                        if (!opened[a][b] && mineCount[a][b] != -1) closed++;
                    if (closed == 0 && !mineDead) mineWin = true;
                    break;
                }
                case W_PAINT: {
                    float left = w.x + dp(10), cy = w.y + w.h - dp(22);
                    int[] cols = {0xFF7FD3FF, 0xFFFFD166, 0xFFFF8A80, 0xFF7EE0B0};
                    for (int i = 0; i < cols.length; i++) {
                        if (Math.hypot(x - (left + dp(20) + i * dp(34)), y - cy) <= dp(16)) paintColor = cols[i];
                    }
                    break;
                }
                case W_MUSICAPP: {
                    float y0 = w.y + dp(174);
                    int i = (int) ((y - y0) / dp(54));
                    if (i >= 0 && i < TRACKS.length && y >= y0 && x >= w.x + dp(16) && x <= w.x + w.w - dp(16)) {
                        if (i == musicTrack) musicPlaying = !musicPlaying;
                        else { musicTrack = i; musicPlaying = true; }
                        musicStart = System.currentTimeMillis();
                        invalidate();
                    }
                    break;
                }
                case W_VIDEOAPP: {
                    float gap = dp(12), cw = (w.w - dp(32) - 2 * gap) / 3f, top = w.y + dp(58);
                    if (y >= top && y <= top + dp(120)) {
                        for (int i = 0; i < VIDEOS.length; i++) {
                            float cx = w.x + dp(16) + i * (cw + gap);
                            if (x >= cx && x <= cx + cw) {
                                if (videoIdx == i) videoPlaying = !videoPlaying;
                                else { videoIdx = i; videoPlaying = true; }
                                videoStart = System.currentTimeMillis();
                                invalidate();
                                break;
                            }
                        }
                    }
                    break;
                }
                case W_ABOUT: {
                    if (x >= w.x + dp(10) && x <= w.x + dp(72)
                            && y >= w.y + dp(40) && y <= w.y + dp(102)) {
                        if (developerMode) {
                            toast("开发者模式已开启");
                            break;
                        }
                        long now = System.currentTimeMillis();
                        if (now - devTapAt > 900) devTapCount = 0;
                        devTapCount++;
                        devTapAt = now;
                        if (devTapCount >= 3) {
                            developerMode = true;
                            devTapCount = 0;
                            prefs.edit().putBoolean("developer_mode", true).apply();
                            toast("开发者模式已开启：设置 → 开发者选项");
                            invalidate();
                        } else {
                            toast("再点击 " + (3 - devTapCount) + " 次开启开发者模式");
                        }
                        break;
                    }
                    float by = w.y + dp(110) + dp(112);
                    if (y >= by + dp(74) && y <= by + dp(110)) {
                        newWin(W_DEV, "关于开发者", dp(470), dp(430));
                        break;
                    }
                    if (y >= by + dp(48) && y <= by + dp(78)) {
                        long t0 = System.currentTimeMillis();
                        long v = nativeOk ? MainActivity.nativeBench(200000) : -1;
                        long ms = System.currentTimeMillis() - t0;
                        toast(nativeOk ? "原生基准 " + ms + "ms · 校验 " + v : "原生核心未加载");
                        break;
                    }
                    if (y >= by && y <= by + dp(36)) {
                        if (x <= w.x + w.w / 2f - dp(10)) switchEngine();
                        else toast(ENGINE_DESC[engineIndex]);
                    }
                    break;
                }
                case W_ACCOUNT: {
                    float acy = w.y + dp(178), ax0 = w.x + w.w / 2f - 2.5f * dp(44);
                    if (y >= acy - dp(18) && y <= acy + dp(18)) {
                        for (int i = 0; i < 6; i++) {
                            if (Math.abs(x - (ax0 + i * dp(44))) <= dp(18)) {
                                avatarIndex = i; avatarBmp = null;
                                try { new java.io.File(getContext().getFilesDir(), "avatar.png").delete(); } catch (Throwable ignored) {}
                                prefs.edit().putInt("avatar", avatarIndex).apply();
                                invalidate();
                                break;
                            }
                        }
                        break;
                    }
                    if (y >= w.y + dp(198) && y <= w.y + dp(232)) { if (avatarLauncher != null) avatarLauncher.run(); break; }
                    float levelY = w.y + dp(264), levelW = dp(56), levelGap = dp(8);
                    if (y >= levelY && y <= levelY + dp(30)) {
                        float lx0 = w.x + dp(20);
                        for (int i = 0; i < 6; i++) {
                            float lx = lx0 + i * (levelW + levelGap);
                            if (x >= lx && x <= lx + levelW) {
                                setUserLevel(i + 1);
                                break;
                            }
                        }
                        break;
                    }
                    if (y >= w.y + dp(476) && y <= w.y + dp(516)) { saveAccount(); break; }
                    break;
                }
                case W_SEARCH: {
                    float y0 = w.y + dp(116);
                    List<Integer> ah = searchAppHits();
                    List<String> fh = searchFileHits();
                    int row = 0;
                    for (int idx : ah) {
                        if (y >= y0 + row * dp(46) && y <= y0 + row * dp(46) + dp(42)) {
                            closeWinKind(W_SEARCH);
                            openApp(idx);
                            return;
                        }
                        row++;
                    }
                    for (String f : fh) {
                        if (y >= y0 + row * dp(46) && y <= y0 + row * dp(46) + dp(42)) {
                            toast("文件：" + f + "（演示索引）");
                            return;
                        }
                        row++;
                    }
                    break;
                }
                case W_GAME: {
                    if (!gameStarted) {
                        float bx = w.x + w.w / 2f - dp(92), by = w.y + w.h / 2f + dp(36);
                        if (x >= bx && x <= bx + dp(184) && y >= by && y <= by + dp(44)) {
                            beginGame();
                        }
                        break;
                    }
                    if (gameOver) { beginGame(); break; }
                    float prx = w.x + w.w - dp(30), pry = w.y + dp(90);
                    if (Math.hypot(x - prx, y - pry) <= dp(22)) {
                        gamePaused = !gamePaused;
                        gLastFrame = 0;
                        invalidate();
                        break;
                    }
                    if (gamePaused) { gamePaused = false; gLastFrame = 0; startGameLoop(); invalidate(); break; }
                    if (gameIdx == 0) {
                        pTarget = Math.max(contentTop(w) + dp(34), Math.min(contentBottom(w) - dp(20), y));
                        invalidate();
                    } else if (gameIdx == 1) {
                        float cx = w.x + w.w / 2f;
                        laneIdx = Math.max(0, Math.min(2, laneIdx + (x < cx ? -1 : 1)));
                        invalidate();
                    } else if (gameIdx == 3) {
                        bPaddleTarget = (x - (w.x + dp(12))) / Math.max(1f, w.w - dp(24));
                        bPaddleTarget = Math.max(0.12f, Math.min(0.88f, bPaddleTarget));
                        invalidate();
                    } else {
                        float cs = dungeonCell(w), gap = dp(9), total = 3 * cs + 2 * gap;
                        float ox = w.x + w.w / 2f - total / 2f, oy = contentTop(w) + dp(30);
                        int j = (int) ((x - ox) / (cs + gap)), i = (int) ((y - oy) / (cs + gap));
                        if (i >= 0 && i < 3 && j >= 0 && j < 3 && cellTimer[i][j] > 0) {
                            int type = cellType[i][j];
                            cellTimer[i][j] = 0; cellType[i][j] = 0;
                            if (type == 2) {
                                gameLives--; gameCombo = 0;
                                gameScore = Math.max(0, gameScore - 10);
                                toast("点到炸弹了！");
                                if (gameLives <= 0) gameOverNow();
                            } else {
                                gameCombo++; gameComboT = 1.6f;
                                gameScore += (type == 1 ? 15 : 5) + Math.min(15, gameCombo * 2);
                            }
                            invalidate();
                        }
                    }
                    break;
                }
                case W_ENGINE: {
                    // 先把屏幕 y 换算到内容坐标，再和卡片内容坐标比较；
                    // 不能把 scrollOff 加到卡片起点，否则滚动后点第三张会命中第一张。
                    float off = scrollOff(w);
                    float contentY = y + off;
                    float y0 = w.y + dp(78);
                    for (int i = 0; i < 5; i++) {
                        float cy = y0 + i * dp(70);
                        if (contentY >= cy && contentY <= cy + dp(64)) {
                            Log.d("NebulaEngine",
                                    "tap y=" + y + " off=" + off + " contentY=" + contentY + " -> card=" + i);
                            selectEngine(i);
                            break;
                        }
                    }
                    break;
                }
                case W_SETTINGS: {
                    float y0 = w.y + dp(64);
                    if (y >= y0 && y <= y0 + dp(30)) showLabels = !showLabels;
                    else if (y >= y0 + dp(46) && y <= y0 + dp(76)) { dimWall = !dimWall; buildWall(); }
                    else if (y >= y0 + dp(92) && y <= y0 + dp(126)) switchEngine();
                    else if (systemExt && y >= y0 + dp(138) && y <= y0 + dp(172)) {
                        if (!hasLevel(4)) { toast("需要 Lv.4 管理员及以上权限"); break; }
                        newWin(W_TASKS, "任务管理器", dp(400), dp(300));
                    }
                    else if (developerMode && y >= y0 + dp(190) && y <= y0 + dp(230)) {
                        if (!hasLevel(5)) { toast("需要 Lv.5 超级管理员权限"); break; }
                        newWin(W_DEVMODE, "开发者选项", dp(480), dp(360));
                        toast("布局边界和触摸坐标已就绪");
                    }
                    break;
                }
                case W_EXPLORER: {
                        float top = w.y + dp(48);
                        if (y >= top + dp(5) && y <= top + dp(29)
                                && x >= w.x + dp(18) && x <= w.x + dp(66)) {
                            explorerPath = explorerParent();
                            invalidate();
                            break;
                        }
                        if (y >= top + dp(5) && y <= top + dp(29)
                                && x >= w.x + w.w - dp(78) && x <= w.x + w.w - dp(18)) {
                            explorerPath = "此电脑";
                            invalidate();
                            break;
                        }
                        float ry = top + dp(44);
                        for (String[] row : explorerRows()) {
                            if (y >= ry && y <= ry + dp(46)) {
                                if (row[2].isEmpty()) toast("文件：" + row[0] + "（只读）");
                                else { explorerPath = row[2]; invalidate(); }
                                break;
                            }
                            ry += dp(50);
                        }
                        break;
                    }
                case W_DEVMODE: {
                        float dy = w.y + dp(110);
                        if (y >= dy && y <= dy + dp(38)) {
                            devShowBounds = !devShowBounds;
                            prefs.edit().putBoolean("dev_show_bounds", devShowBounds).apply();
                            invalidate();
                            break;
                        }
                        if (y >= dy + dp(58) && y <= dy + dp(96)) {
                            devTouch = !devTouch;
                            prefs.edit().putBoolean("dev_touch", devTouch).apply();
                            invalidate();
                            break;
                        }
                        float rowY = dy + dp(120);
                        if (y >= rowY && y <= rowY + dp(34)) {
                            if (x < w.x + w.w / 2f) {
                                long t0 = System.currentTimeMillis();
                                long v = nativeOk ? MainActivity.nativeBench(200000) : -1;
                                toast(nativeOk ? "原生基准 " + (System.currentTimeMillis() - t0) + "ms · 校验 " + v : "原生核心未加载");
                            } else {
                                developerMode = false;
                                devShowBounds = false;
                                devTouch = false;
                                prefs.edit().putBoolean("developer_mode", false)
                                        .putBoolean("dev_show_bounds", false)
                                        .putBoolean("dev_touch", false).apply();
                                closeWinKind(W_DEVMODE);
                                toast("开发者模式已关闭");
                            }
                            invalidate();
                            break;
                        }
                        break;
                    }
                case W_UPDATE: {
                        float by = w.y + w.h - dp(58);
                        if (y >= by && y <= by + dp(40)) {
                            if (x < w.x + w.w / 2f) {
                                closeWinKind(W_UPDATE);
                                ignoreUpdateVersion();
                                toast("已取消更新");
                            } else {
                                openUpdateUrl();
                                toast("已打开 GitHub Releases");
                            }
                            invalidate();
                        }
                        break;
                    }
                case W_CAM: {
                    if (y >= w.y + w.h - dp(50) && cameraLauncher != null) cameraLauncher.run();
                    break;
                }
                case W_COMPUTER: {
                        float devicesTop = w.y + dp(68);
                        String[][] targets = {{"C:"}, {"D:"}, {"云盘"}};
                        for (int i = 0; i < 3; i++) {
                            if (y >= devicesTop + i * dp(50) && y <= devicesTop + i * dp(50) + dp(44)) {
                                openExplorer(targets[i][0]);
                                return;
                            }
                        }
                        float placesTop = devicesTop + 3 * dp(50) + dp(32);
                        String[][] placeTargets = {{"桌面"}, {"文档"}, {"下载"}, {"图片"}, {"此电脑"}};
                        for (int i = 0; i < 5; i++) {
                            if (y >= placesTop + i * dp(42) && y <= placesTop + i * dp(42) + dp(38)) {
                                openExplorer(placeTargets[i][0]);
                                return;
                            }
                        }
                        break;
                    }
                case W_STORE:
                case W_APPS:
                case W_TRASH:
                case W_INFO:
                    break;
                default: break;
            }
        }

        int menuHit(float x, float y) {
            int cols = 6;
            float cellW = (menuW - dp(32)) / cols, cellH = dp(70);
            float top = menuY + dp(70);
            int rows = Math.max(1, (int) Math.floor((menuH - dp(92)) / cellH));
            for (int i = 0; i < apps.size(); i++) {
                int col = i / Math.max(1, rows), row = i % Math.max(1, rows);
                if (col >= cols) break;
                float cx = menuX + dp(16) + col * cellW, cy = top + row * cellH;
                if (x >= cx + dp(4) && x <= cx + cellW - dp(4) && y >= cy && y <= cy + cellH - dp(8)) return i;
            }
            return -1;
        }

        void openApp(int idx) {
            if (idx < 0 || idx >= apps.size()) return;
            openAppNow(idx);
            invalidate();
        }

        void openAppNow(int idx) {
            String nm = apps.get(idx).name;
            if (nm.equals("云盘助手")) { newWin(W_DRIVE, "云盘助手", dp(460), dp(360)); return; }
            int kind = apps.get(idx).kind;
            if (kind == K_GUARD) { launchGuard(); return; }
            switch (kind) {
                case K_DRIVE: newWin(W_DRIVE, "云盘助手", dp(460), dp(360)); break;
                case K_MUSIC: newWin(W_MUSICAPP, "星云音乐", dp(480), dp(400)); break;
                case K_VIDEO: newWin(W_VIDEOAPP, "视频播放器", dp(520), dp(400)); break;
                case K_WEATHER: newWin(W_WEATHERAPP, "天气", dp(460), dp(420)); break;
                case K_CAL: newWin(W_CALC, "计算器", dp(320), dp(440)); break;
                case K_NOTE: newWin(W_NOTE, "记事本", dp(420), dp(320)); break;
                case K_MINE: newWin(W_MINE, "扫雷", dp(430), dp(400)); break;
                case K_PAINT: newWin(W_PAINT, "画板", dp(440), dp(320)); break;
                case K_GEAR: newWin(W_SETTINGS, "设置", dp(420), dp(380)); break;
                case K_ACCOUNT: {
                    scroll.remove(W_ACCOUNT);
                    newWin(W_ACCOUNT, "账户设置", dp(440), dp(480));
                    loadAccountFields();
                    break;
                }
                case K_MONITOR: newWin(W_COMPUTER, "此电脑", dp(440), dp(390)); break;
                case K_BAG: newWin(W_STORE, "应用商店", dp(470), dp(400)); break;
                case K_GRID: newWin(W_SHOP, "个性化中心", dp(470), dp(330)); break;
                case K_INFO: newWin(W_ABOUT, "关于系统", dp(460), dp(340)); break;
                case K_GAME: {
                    closeWinKind(W_GAME);
                    gameIdx = apps.get(idx).name.contains("极速") ? 1
                            : apps.get(idx).name.contains("深渊") ? 2
                            : apps.get(idx).name.contains("弹球") ? 3 : 0;
                    resetGame();
                    gameStarted = false;
                    gameOver = false;
                    gamePaused = false;
                    newWin(W_GAME, apps.get(idx).name, dp(680), dp(400));
                    // 先停在开始界面，用户点“开始游戏”后才启动循环
                    break;
                }
                case K_TRASH: newWin(W_TRASH, "回收站", dp(360), dp(240)); break;
                case K_CAM: newWin(W_CAM, "相机", dp(420), dp(360)); break;
                case K_WEB: newWin(W_WEB, "浏览器", Math.max(dp(520), W * 0.62f), Math.max(dp(340), taskY - dp(80))); break;
                default: newWin(W_INFO, apps.get(idx).name, dp(360), dp(200));
            }
        }

        void newWin(int kind, String title, float w, float h) {
            for (Win e : wins) {
                if (e.kind == kind) { wins.remove(e); e.minimized = false; wins.add(e); syncChildren(); return; }
            }
            int ww = (int) Math.min(w, W - dp(24));
            int hh = (int) Math.min(h, taskY - dp(30));
            // 防止窗口初始 x 超出屏幕右侧；小屏上“关于系统”只露出左半边的根因就在这里。
            // 新窗口统一居中；多个窗口按 18dp 阶梯错开，避免完全重叠。
            int offset = (int) ((wins.size() % 4) * dp(18));
            int xx = (int) Math.max(dp(8), (W - ww) / 2f + offset);
            int yy = (int) Math.max(dp(8), (taskY - hh) / 2f + offset);
            if (xx + ww > W - dp(8)) xx = (int) (W - ww - dp(8));
            if (yy + hh > taskY - dp(8)) yy = (int) (taskY - hh - dp(8));
            scroll.remove(kind);
            wins.add(new Win(xx, yy, ww, hh, kind, title));
            if (kind == W_NOTE && noteView != null) noteView.setText(noteText);
            syncChildren();
        }

        void closeWinKind(int kind) {
            for (int i = wins.size() - 1; i >= 0; i--) if (wins.get(i).kind == kind) wins.remove(i);
            if (kind == W_GAME) { gameLoopToken++; gameLoop = false; }
            syncChildren();
        }

        void closeWin(int i) {
            Win w = wins.remove(i);
            if (w.kind == W_UPDATE) ignoreUpdateVersion();
            if (w.kind == W_NOTE && noteView != null) noteText = noteView.getText().toString();
            if (w.kind == W_GAME) { gameLoopToken++; gameLoop = false; }
            syncChildren();
        }

        void syncChildren() {
            Win nw = lastWin(W_NOTE), bw = lastWin(W_WEB), sw2 = lastWin(W_SEARCH);
            if (cardView != null) {
                if (!cardOpen) cardView.setVisibility(View.GONE);
                else {
                    float dw = Math.min(dp(480), W - dp(60)), dh = dp(250);
                    cardView.setVisibility(View.VISIBLE);
                    cardView.requestFocus();
                    place(cardView, (W - dw) / 2f + dp(28), (H - dh) / 2f + dp(102), dw - dp(56), dp(44));
                }
            }
            if (state != ST_DESK) {
                if (noteView != null) noteView.setVisibility(View.GONE);
                if (webView != null) webView.setVisibility(View.GONE);
                if (searchView != null) searchView.setVisibility(View.GONE);
                if (accNameView != null) accNameView.setVisibility(View.GONE);
                if (accPassView != null) accPassView.setVisibility(View.GONE);
                if (pwView != null) {
                    if (state == ST_LOCK && !userPass.isEmpty()) {
                        float cw2 = Math.min(dp(430), W - dp(64)), ch2 = dp(210);
                        float cx2 = (W - cw2) / 2f, cy2 = H - ch2 - dp(58);
                        pwView.setVisibility(View.VISIBLE);
                        place(pwView, cx2 + dp(32), cy2 + dp(92), cw2 - dp(64), dp(40));
                    } else pwView.setVisibility(View.GONE);
                }
                return;
            }
            if (pwView != null) pwView.setVisibility(View.GONE);
            Win aw = lastWin(W_ACCOUNT);
            float aoff = aw == null ? 0 : scrollOff(aw);
            if (accNameView != null) {
                if (aw == null || aw.minimized) accNameView.setVisibility(View.GONE);
                else {
                    float ny = aw.y + dp(364) - aoff;
                    if (ny < aw.y + dp(44) || ny + dp(40) > aw.y + aw.h - dp(6)) {
                        accNameView.setVisibility(View.GONE);
                    } else {
                        accNameView.setVisibility(View.VISIBLE);
                        place(accNameView, aw.x + dp(20), ny, aw.w - dp(40), dp(40));
                    }
                }
            }
            if (accPassView != null) {
                if (aw == null || aw.minimized) accPassView.setVisibility(View.GONE);
                else {
                    float py = aw.y + dp(420) - aoff;
                    if (py < aw.y + dp(44) || py + dp(40) > aw.y + aw.h - dp(6)) {
                        accPassView.setVisibility(View.GONE);
                    } else {
                        accPassView.setVisibility(View.VISIBLE);
                        place(accPassView, aw.x + dp(20), py, aw.w - dp(40), dp(40));
                    }
                }
            }
            if (searchView != null) {
                if (sw2 == null || sw2.minimized) searchView.setVisibility(View.GONE);
                else {
                    searchView.setVisibility(View.VISIBLE);
                    place(searchView, sw2.x + dp(16), sw2.y + dp(48), sw2.w - dp(32), dp(40));
                }
            }
            if (noteView != null) {
                if (nw == null) noteView.setVisibility(View.GONE);
                else {
                    noteView.setVisibility(View.VISIBLE);
                    place(noteView, nw.x + dp(18), nw.y + dp(56), nw.w - dp(36), nw.h - dp(74));
                }
            }
            if (webView != null) {
                if (bw == null) webView.setVisibility(View.GONE);
                else {
                    webView.setVisibility(View.VISIBLE);
                    place(webView, bw.x + dp(1), bw.y + dp(41), bw.w - dp(2), bw.h - dp(42) - (browserExt ? dp(22) : 0));
                }
            }
        }

        void place(View v, float l, float t, float w, float h) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
            lp.width = Math.max(1, (int) w);
            lp.height = Math.max(1, (int) h);
            lp.leftMargin = Math.max(0, (int) l);
            lp.topMargin = Math.max(0, (int) t);
            v.setLayoutParams(lp);
        }

        int calcHit(Win w, float x, float y) {
            float pad = dp(12), dx = w.x + pad, dy = w.y + dp(40) + pad, dw = w.w - 2 * pad, displayH = dp(46);
            float gx = dp(8), gy = dp(8), bw = (dw - 3 * gx) / 4f;
            float top = dy + displayH + dp(10);
            float bh = (w.y + w.h - dp(10) - top - 4 * gy) / 5f;
            for (int i = 0; i < CALC_KEYS.length; i++) {
                int col = i % 4, row = i / 4;
                float bx = dx + col * (bw + gx), by = top + row * (bh + gy);
                if (x >= bx && x <= bx + bw && y >= by && y <= by + bh) return i;
            }
            return -1;
        }

        void pressCalc(String k) {
            try {
                switch (k) {
                    case "C": calcExpr = "0"; break;
                    case "⌫":
                        calcExpr = calcExpr.length() > 1 ? calcExpr.substring(0, calcExpr.length() - 1) : "0"; break;
                    case "±":
                        if (calcExpr.startsWith("-")) calcExpr = calcExpr.substring(1);
                        else if (!calcExpr.equals("0")) calcExpr = "-" + calcExpr;
                        break;
                    case "%": calcExpr = fmt(eval(calcExpr) / 100.0); break;
                    case "=": calcExpr = fmt(eval(calcExpr)); break;
                    default: {
                        String op = k.equals("×") ? "*" : k.equals("÷") ? "/" : k.equals("−") ? "-" : k;
                        if (calcExpr.equals("0") && op.matches("[0-9.]")) calcExpr = op;
                        else calcExpr += op;
                    }
                }
            } catch (Throwable t) { calcExpr = "错误"; }
        }

        String fmt(double v) {
            if (Math.abs(v - Math.rint(v)) < 1e-9 && Math.abs(v) < 1e15) return String.valueOf((long) Math.rint(v));
            String s = String.format(Locale.US, "%.6f", v);
            while (s.contains(".") && (s.endsWith("0") || s.endsWith("."))) s = s.substring(0, s.length() - 1);
            return s;
        }

        double eval(String expr) {
            final String s = expr.replace('−', '-').replace('×', '*').replace('÷', '/').replace(" ", "");
            final int[] pos = {0};
            class P {
                double parse() {
                    double v = term();
                    while (pos[0] < s.length() && (s.charAt(pos[0]) == '+' || s.charAt(pos[0]) == '-')) {
                        char op = s.charAt(pos[0]++);
                        double rhs = term();
                        v = op == '+' ? v + rhs : v - rhs;
                    }
                    return v;
                }
                double term() {
                    double v = fact();
                    while (pos[0] < s.length() && (s.charAt(pos[0]) == '*' || s.charAt(pos[0]) == '/')) {
                        char op = s.charAt(pos[0]++);
                        double rhs = fact();
                        v = op == '*' ? v * rhs : v / rhs;
                    }
                    return v;
                }
                double fact() {
                    if (pos[0] < s.length() && s.charAt(pos[0]) == '-') { pos[0]++; return -fact(); }
                    if (pos[0] < s.length() && s.charAt(pos[0]) == '(') {
                        pos[0]++;
                        double v = parse();
                        if (pos[0] < s.length() && s.charAt(pos[0]) == ')') pos[0]++;
                        return v;
                    }
                    int st = pos[0];
                    while (pos[0] < s.length() && (Character.isDigit(s.charAt(pos[0])) || s.charAt(pos[0]) == '.')) pos[0]++;
                    return Double.parseDouble(s.substring(st, pos[0]));
                }
            }
            return new P().parse();
        }
    }
}
