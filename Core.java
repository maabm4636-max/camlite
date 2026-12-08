// camlite-version: 7
package com.example.camlite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Size;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.TextureView;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

public class MainActivity extends Activity implements CameraController.Listener {
    private static final int REQ_PERMISSIONS = 1;
    private static final int[] FPS_CHOICES = { 15, 20, 24, 25, 30, 60 };
    private static final String[] IDS = { "res", "fps", "ev", "iso", "shutter", "wb", "focus", "flash", "more" };

    private interface Change { void onChange(int progress); }

    private static final class HudBox {
        final LinearLayout view;
        final TextView label;
        final TextView value;
        final GradientDrawable bg = new GradientDrawable();

        HudBox(Context c, String labelText) {
            view = new LinearLayout(c);
            view.setOrientation(LinearLayout.VERTICAL);
            view.setGravity(Gravity.CENTER);
            int px = Ui.dp(c, 10);
            int py = Ui.dp(c, 6);
            view.setPadding(px, py, px, py);
            view.setMinimumWidth(Ui.dp(c, 64));
            bg.setColor(0xCC000000);
            bg.setCornerRadius(Ui.dp(c, 10));
            view.setBackground(bg);
            label = new TextView(c);
            label.setText(labelText);
            label.setTextColor(Theme.MUTED);
            label.setTextSize(10);
            label.setGravity(Gravity.CENTER);
            value = new TextView(c);
            value.setTextColor(Theme.TEXT);
            value.setTextSize(15);
            value.setTypeface(Typeface.DEFAULT_BOLD);
            value.setGravity(Gravity.CENTER);
            view.addView(label);
            view.addView(value);
        }

        void set(String v) {
            value.setText(v);
            view.setContentDescription(label.getText() + " " + v);
        }

        void setActive(boolean active) { bg.setColor(active ? Theme.ACCENT : 0xCC000000); }
        void setUsable(boolean usable) {
            view.setEnabled(usable);
            view.setAlpha(usable ? 1f : 0.4f);
        }
    }

    private SettingsStore settings;
    private boolean landscape = false;
    private AspectTextureView preview;
    private GridView grid;
    private GuideView guide;
    private ZebraView zebra;
    private HistogramView hist;
    private LevelView level;
    private View ring;
    private View recordButton;
    private TextView photoButton;
    private TextView lockButton;
    private TextView flipButton;
    private TextView clipsButton;
    private TextView info;
    private TextView message;
    private final HudBox[] boxes = new HudBox[IDS.length];
    private HorizontalScrollView panelScroll;
    private LinearLayout panel;
    private TextView readout;
    private String selected = null;

    private CameraController controller;
    private DeviceCaps caps;
    private Size videoSize;
    private int fps = 30;
    private String infoBase = "";
    private final Controls controls = new Controls();
    private boolean recording = false;
    private long recordStart = 0L;
    private boolean surfaceReady = false;
    private boolean askedPermission = false;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private int tick = 0;
    private final int[] pixels = new int[128 * 72];
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            onTick();
            ui.postDelayed(this, 250);
        }
    };
    private final Runnable hideRing = new Runnable() {
        @Override
        public void run() { ring.setVisibility(View.GONE); }
    };
    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) {}
        @Override public void onDisplayRemoved(int id) {}
        @Override
        public void onDisplayChanged(int id) {
            if (controller != null) controller.refreshTransform();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_FULL_USER);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        settings = new SettingsStore(this);
        landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        buildUi();
    }

    private HudBox box(LinearLayout row, int index, String labelText) {
        final String id = IDS[index];
        HudBox b = new HudBox(this, labelText);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, Ui.dp(this, 6), 0);
        row.addView(b.view, lp);
        b.view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { showPanel(id); }
        });
        boxes[index] = b;
        return b;
    }

    private FrameLayout centered(View v) {
        FrameLayout f = new FrameLayout(this);
        f.addView(v, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        return f;
    }

    private void buildUi() {
        int m = Ui.dp(this, Theme.MARGIN_DP);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Theme.BG);

        preview = new AspectTextureView(this);
        root.addView(preview, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        preview.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) {
                surfaceReady = true;
                openCamera();
            }

            @Override
            public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) {
                if (controller != null) controller.refreshTransform();
            }

            @Override
            public boolean onSurfaceTextureDestroyed(SurfaceTexture s) {
                surfaceReady = false;
                return true;
            }

            @Override
            public void onSurfaceTextureUpdated(SurfaceTexture s) {}
        });
        preview.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_UP && v.getWidth() > 0 && v.getHeight() > 0) {
                    hidePanel();
                    if (controller != null) {
                        controller.focusAt(e.getX() / v.getWidth(), e.getY() / v.getHeight());
                        showRing(v.getLeft() + e.getX(), v.getTop() + e.getY());
                    }
                }
                return true;
            }
        });

        grid = new GridView(this);
        root.addView(grid, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        grid.setVisibility(settings.grid() ? View.VISIBLE : View.GONE);

        guide = new GuideView(this);
        root.addView(guide, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        zebra = new ZebraView(this);
        root.addView(zebra, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        zebra.setVisibility(settings.zebra() ? View.VISIBLE : View.GONE);
        updateGuide();

        int ringSize = Ui.dp(this, 64);
        ring = new View(this);
        GradientDrawable rg = new GradientDrawable();
        rg.setShape(GradientDrawable.OVAL);
        rg.setColor(0x00000000);
        rg.setStroke(Ui.dp(this, 2), Theme.TEXT);
        ring.setBackground(rg);
        ring.setVisibility(View.GONE);
        root.addView(ring, new FrameLayout.LayoutParams(ringSize, ringSize, Gravity.TOP | Gravity.START));

        hist = new HistogramView(this);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(Ui.dp(this, 128), Ui.dp(this, 64),
                Gravity.BOTTOM | Gravity.START);
        hp.setMargins(m, m, m, landscape ? m : m + Ui.dp(this, 120));
        root.addView(hist, hp);
        hist.setVisibility(settings.histogram() ? View.VISIBLE : View.GONE);

        message = Ui.pill(this, "", 0xCC000000);
        message.setVisibility(View.GONE);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(message, mp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        tp.setMargins(Ui.dp(this, 8), Ui.dp(this, 8), landscape ? Ui.dp(this, 112) : Ui.dp(this, 8), 0);
        root.addView(top, tp);

        info = Ui.pill(this, "", 0xCC000000);
        info.setTextSize(13);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ip.setMargins(0, 0, 0, Ui.dp(this, 6));
        top.addView(info, ip);

        level = new LevelView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 140), Ui.dp(this, 6));
        lp.setMargins(0, 0, 0, Ui.dp(this, 6));
        top.addView(level, lp);
        level.setVisibility(View.GONE);

        HorizontalScrollView hudScroll = new HorizontalScrollView(this);
        hudScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout hudRow = new LinearLayout(this);
        hudRow.setOrientation(LinearLayout.HORIZONTAL);
        hudScroll.addView(hudRow);
        top.addView(hudScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        box(hudRow, 0, "RES");
        box(hudRow, 1, "FPS");
        box(hudRow, 2, "EV");
        box(hudRow, 3, "ISO");
        box(hudRow, 4, "SHUTTER");
        box(hudRow, 5, "WB");
        box(hudRow, 6, "FOCUS");
        box(hudRow, 7, "FLASH");
        box(hudRow, 8, "MORE");
        boxes[8].set("Menu");

        panelScroll = new HorizontalScrollView(this);
        panelScroll.setHorizontalScrollBarEnabled(false);
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(0xCC000000);
        pbg.setCornerRadius(Ui.dp(this, 10));
        panelScroll.setBackground(pbg);
        panelScroll.setVisibility(View.GONE);
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.HORIZONTAL);
        panel.setGravity(Gravity.CENTER_VERTICAL);
        panel.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        panelScroll.addView(panel);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pp.setMargins(0, Ui.dp(this, 6), 0, 0);
        top.addView(panelScroll, pp);

        int rs = Ui.dp(this, Theme.RECORD_DP);
        recordButton = Ui.recordButton(this);
        recordButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { handleTrigger(true); }
        });

        photoButton = Ui.pill(this, Strings.PHOTO, Theme.PHOTO_BTN);
        photoButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { handleTrigger(false); }
        });

        lockButton = Ui.pill(this, Strings.LOCK, controls.lockAeAf ? Theme.ACCENT : 0xCC000000);
        lockButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                controls.lockAeAf = !controls.lockAeAf;
                settings.setLockAeAf(controls.lockAeAf);
                lockButton.setBackground(Ui.pill(MainActivity.this, Strings.LOCK, controls.lockAeAf ? Theme.ACCENT : 0xCC000000).getBackground());
                push();
            }
        });

        clipsButton = Ui.pill(this, Strings.CLIPS, 0xCC000000);
        clipsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ClipsActivity.class));
            }
        });

        flipButton = Ui.pill(this, Strings.FLIP, 0xCC000000);
        flipButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                settings.setUseBack(!settings.useBack());
                restartCamera();
            }
        });

        LinearLayout bar = new LinearLayout(this);
        if (landscape) {
            bar.setOrientation(LinearLayout.VERTICAL);
            bar.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            a.setMargins(0, m / 4, 0, m / 4);
            bar.addView(flipButton, a);
            bar.addView(lockButton, a);
            bar.addView(photoButton, a);
            LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(rs, rs);
            b.setMargins(0, m / 4, 0, m / 4);
            bar.addView(recordButton, b);
            bar.addView(clipsButton, a);
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.MATCH_PARENT,
                    Gravity.END | Gravity.CENTER_VERTICAL);
            bp.setMargins(m, m, m, m);
            root.addView(bar, bp);
        } else {
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.addView(centered(lockButton), new LinearLayout.LayoutParams(0, rs, 1f));
            bar.addView(centered(photoButton), new LinearLayout.LayoutParams(0, rs, 1f));
            bar.addView(recordButton, new LinearLayout.LayoutParams(rs, rs));
            bar.addView(centered(clipsButton), new LinearLayout.LayoutParams(0, rs, 1f));
            bar.addView(centered(flipButton), new LinearLayout.LayoutParams(0, rs, 1f));
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            bp.setMargins(m, m, m, m * 2);
            root.addView(bar, bp);
        }

        setContentView(root);
    }

    private void handleTrigger(final boolean isVideo) {
        int delay = settings.timerSeconds();
        if (delay > 0) {
            runCountdown(delay, new Runnable() {
                @Override
                public void run() {
                    if (isVideo) {
                        if (controller != null) controller.toggleRecording();
                    } else {
                        if (controller != null) controller.capturePhoto();
                    }
                }
            });
        } else {
            if (isVideo) {
                if (controller != null) controller.toggleRecording();
            } else {
                if (controller != null) controller.capturePhoto();
            }
        }
    }

    private void runCountdown(final int seconds, final Runnable onComplete) {
        if (seconds <= 0) {
            message.setVisibility(View.GONE);
            onComplete.run();
            return;
        }
        message.setText(String.valueOf(seconds));
        message.setVisibility(View.VISIBLE);
        ui.postDelayed(new Runnable() {
            @Override
            public void run() { runCountdown(seconds - 1, onComplete); }
        }, 1000);
    }

    private void onTick() {
        tick++;
        if (!recording && tick % 20 == 1) info.setText(infoBase + statusExtra());
        if (recording) {
            long secs = (SystemClock.elapsedRealtime() - recordStart) / 1000;
            long ms = SystemClock.elapsedRealtime() - recordStart;
            long frames = (ms % 1000) * fps / 1000;
            long hh = secs / 3600;
            long mm = (secs / 60) % 60;
            long ss = secs % 60;
            info.setText(Strings.REC + " " + String.format(Locale.US, "%02d:%02d:%02d:%02d", hh, mm, ss, frames)
                    + "  " + infoBase);
            if (controller != null) level.setLevel(controller.audioLevel() / 32767f);
        }
        boolean needHist = settings.histogram() && tick % 2 == 0;
        boolean needZebra = settings.zebra();
        if ((needHist || needZebra) && preview.isAvailable()) updateAnalysis(needHist, needZebra);
    }

    private void updateAnalysis(boolean wantHist, boolean wantZebra) {
        Bitmap bm = preview.getBitmap(ZebraView.COLS, ZebraView.ROWS);
        if (bm == null) return;
        bm.getPixels(pixels, 0, ZebraView.COLS, 0, 0, ZebraView.COLS, ZebraView.ROWS);
        bm.recycle();
        int[] bins = new int[64];
        boolean[] mask = new boolean[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            int c = pixels[i];
            int y = (((c >> 16) & 255) * 30 + ((c >> 8) & 255) * 59 + (c & 255) * 11) / 100;
            bins[y >> 2]++;
            mask[i] = y >= 235;
        }
        if (wantHist) hist.setBins(bins);
        if (wantZebra) zebra.setMask(mask);
    }

    private String statusExtra() {
        String free = Sys.freeSpace();
        int bat = Sys.battery(this);
        return (free.length() > 0 ? "  " + free : "") + (bat >= 0 ? "  " + bat + "%" : "");
    }

    private void updateGuide() {
        int g = settings.guide();
        float[] ratios = { 0f, 16f / 9f, 2.39f, 4f / 3f, 1f };
        guide.setRatio(g >= 0 && g < ratios.length ? ratios[g] : 0f);
    }

    private void showRing(float x, float y) {
        float half = Ui.dp(this, 32);
        ring.setX(x - half);
        ring.setY(y - half);
        ring.setVisibility(View.VISIBLE);
        ui.removeCallbacks(hideRing);
        ui.postDelayed(hideRing, 1200);
    }

    private static String shutterText(long ns) {
        return "1/" + Math.round(1000000000.0 / ns);
    }

    private String shutterLabel(long ns) {
        if (settings.angleMode()) return Math.round(ns * (double) fps / 1000000000.0 * 360.0) + "\u00B0";
        return shutterText(ns);
    }

    private static String focusName(int mode) {
      
