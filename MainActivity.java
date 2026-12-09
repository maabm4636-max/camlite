// camlite-version: 7
package com.example.camlite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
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
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

/* Camera screen. Portrait or landscape: preview, record, a clear HUD of value boxes, overlays, settings, presets. */
public class MainActivity extends Activity implements CameraController.Listener {
    private static final int REQ_PERMISSIONS = 1;
    private static final int[] FPS_CHOICES = { 15, 20, 24, 25, 30, 60 };
    private static final String[] IDS = { "res", "fps", "ev", "iso", "shutter", "wb", "focus", "flash", "more" };

    private interface Change {
        void onChange(int progress);
    }

    /* One HUD box: small label on top, big value below. */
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

        void setActive(boolean active) {
            bg.setColor(active ? Theme.ACCENT : 0xCC000000);
        }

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
    private TextView flipButton;
    private TextView clipsButton;
    private TextView info;
    private TextView message;
    private HorizontalScrollView hudScroll;
    private LinearLayout quick;
    private TextView photoButton;
    private TextView timerButton;
    private TextView aeButton;
    private TextView afButton;
    private TextView countdown;
    private boolean counting = false;
    private int remaining = 0;
    private Runnable countdownRun;
    private boolean cleanHidden = false;
    private long lastTap = 0L;
    private boolean magnified = false;
    private static final int[] TIMER_CHOICES = { 0, 3, 5, 10 };
    private final Runnable cleanTask = new Runnable() {
        @Override
        public void run() {
            if (recording && settings.clean()) setClean(true);
        }
    };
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
        public void run() {
            ring.setVisibility(View.GONE);
        }
    };
    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override
        public void onDisplayAdded(int id) {
        }

        @Override
        public void onDisplayRemoved(int id) {
        }

        @Override
        public void onDisplayChanged(int id) {
            if (controller != null) controller.refreshTransform();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new SettingsStore(this);
        setRequestedOrientation(orientFromSettings());
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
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
            public void onClick(View v) {
                showPanel(id);
            }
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
            public void onSurfaceTextureUpdated(SurfaceTexture s) {
            }
        });
        preview.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_UP && v.getWidth() > 0 && v.getHeight() > 0) {
                    if (cleanHidden) {
                        setClean(false);
                        scheduleClean();
                        return true;
                    }
                    long now = SystemClock.elapsedRealtime();
                    if (!recording && !counting && now - lastTap < 300L) {
                        lastTap = 0L;
                        settings.setUseBack(!settings.useBack());
                        restartCamera();
                        return true;
                    }
                    lastTap = now;
                    scheduleClean();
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

        // histogram: bottom-left, above the controls in portrait
        hist = new HistogramView(this);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(Ui.dp(this, 128), Ui.dp(this, 64),
                Gravity.BOTTOM | Gravity.START);
        hp.setMargins(m, m, m, landscape ? m : m + Ui.dp(this, 176));
        root.addView(hist, hp);
        hist.setVisibility(settings.histogram() ? View.VISIBLE : View.GONE);

        message = Ui.pill(this, "", 0xCC000000);
        message.setVisibility(View.GONE);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(message, mp);

        // top stack: status line, level bar, HUD boxes, option panel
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

        hudScroll = new HorizontalScrollView(this);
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

        // controls: clips, record, flip
        int rs = Ui.dp(this, Theme.RECORD_DP);
        recordButton = Ui.recordButton(this);
        recordButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (controller == null) return;
                if (recording) {
                    controller.toggleRecording();
                } else {
                    runWithTimer(new Runnable() {
                        @Override
                        public void run() {
                            if (controller != null) controller.toggleRecording();
                        }
                    });
                }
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
            a.setMargins(0, m / 2, 0, m / 2);
            bar.addView(flipButton, a);
            LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(rs, rs);
            b.setMargins(0, m / 2, 0, m / 2);
            bar.addView(recordButton, b);
            LinearLayout.LayoutParams c = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            c.setMargins(0, m / 2, 0, m / 2);
            bar.addView(clipsButton, c);
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.MATCH_PARENT,
                    Gravity.END | Gravity.CENTER_VERTICAL);
            bp.setMargins(m, m, m, m);
            root.addView(bar, bp);
        } else {
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.addView(centered(clipsButton), new LinearLayout.LayoutParams(0, rs, 1f));
            bar.addView(recordButton, new LinearLayout.LayoutParams(rs, rs));
            bar.addView(centered(flipButton), new LinearLayout.LayoutParams(0, rs, 1f));
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            bp.setMargins(m, m, m, m * 2);
            root.addView(bar, bp);
        }

        countdown = new TextView(this);
        countdown.setTextColor(Theme.TEXT);
        countdown.setTextSize(96);
        countdown.setGravity(Gravity.CENTER);
        countdown.setVisibility(View.GONE);
        root.addView(countdown, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        // quick row: photo, timer, exposure lock, focus lock
        quick = new LinearLayout(this);
        quick.setOrientation(LinearLayout.HORIZONTAL);
        quick.setGravity(Gravity.CENTER_VERTICAL);
        photoButton = Ui.pill(this, Strings.PHOTO, 0xCC000000);
        photoButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (controller == null) return;
                if (recording) {
                    toast(Strings.PHOTO_NOT_WHILE_REC);
                    return;
                }
                runWithTimer(new Runnable() {
                    @Override
                    public void run() {
                        if (controller != null) controller.takePhoto();
                    }
                });
            }
        });
        timerButton = Ui.pill(this, "", 0xCC000000);
        timerButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cycleTimer();
            }
        });
        aeButton = Ui.pill(this, Strings.AE_LOCK, 0xCC000000);
        aeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleAeLock();
            }
        });
        afButton = Ui.pill(this, Strings.AF_LOCK, 0xCC000000);
        afButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleAfLock();
            }
        });
        View[] qv = { photoButton, timerButton, aeButton, afButton };
        for (int i = 0; i < qv.length; i++) {
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            qlp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            quick.addView(qv[i], qlp);
        }
        updateTimerButton();
        FrameLayout.LayoutParams qp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        qp.setMargins(0, 0, 0, landscape ? m : m * 2 + rs + m);
        root.addView(quick, qp);

        setContentView(root);
    }

    // ---------- timer, locks, clean view, small helpers ----------

    private void setPillOn(TextView t, boolean on) {
        GradientDrawable g = (GradientDrawable) t.getBackground();
        g.setColor(on ? Theme.ACCENT : 0xCC000000);
    }

    private void updateTimerButton() {
        int s = settings.timer();
        timerButton.setText(Strings.TIMER + ": " + (s == 0 ? Strings.OFF : s + "s"));
        setPillOn(timerButton, s != 0);
    }

    private void cycleTimer() {
        int cur = settings.timer();
        int next = TIMER_CHOICES[1];
        for (int i = 0; i < TIMER_CHOICES.length; i++) {
            if (TIMER_CHOICES[i] == cur) next = TIMER_CHOICES[(i + 1) % TIMER_CHOICES.length];
        }
        settings.setTimer(next);
        updateTimerButton();
    }

    private void runWithTimer(final Runnable action) {
        if (counting) {
            cancelCountdown();
            return;
        }
        int secs = settings.timer();
        if (secs == 0) {
            action.run();
            return;
        }
        counting = true;
        remaining = secs;
        countdown.setVisibility(View.VISIBLE);
        countdownRun = new Runnable() {
            @Override
            public void run() {
                if (!counting) return;
                if (remaining <= 0) {
                    cancelCountdown();
                    action.run();
                    return;
                }
                countdown.setText(String.valueOf(remaining));
                remaining--;
                ui.postDelayed(this, 1000);
            }
        };
        ui.post(countdownRun);
    }

    private void cancelCountdown() {
        counting = false;
        if (countdownRun != null) ui.removeCallbacks(countdownRun);
        if (countdown != null) countdown.setVisibility(View.GONE);
    }

    private void toggleAeLock() {
        if (caps == null || controller == null) return;
        if (!caps.aeLockAvail) {
            toast(Strings.AE_UNSUPPORTED);
            return;
        }
        controls.aeLock = !controls.aeLock;
        aeButton.setText(controls.aeLock ? Strings.AE_LOCKED : Strings.AE_LOCK);
        setPillOn(aeButton, controls.aeLock);
        push();
    }

    private void toggleAfLock() {
        if (caps == null || controller == null) return;
        controls.afLock = !controls.afLock;
        afButton.setText(controls.afLock ? Strings.AF_LOCKED : Strings.AF_LOCK);
        setPillOn(afButton, controls.afLock);
        push();
    }

    private void setClean(boolean hide) {
        cleanHidden = hide;
        int vis = hide ? View.INVISIBLE : View.VISIBLE;
        if (hide) hidePanel();
        hudScroll.setVisibility(vis);
        quick.setVisibility(vis);
        clipsButton.setVisibility(vis);
        flipButton.setVisibility(vis);
    }

    private void scheduleClean() {
        ui.removeCallbacks(cleanTask);
        if (recording && settings.clean()) ui.postDelayed(cleanTask, 3000);
    }

    private int orientFromSettings() {
        int o = settings.orient();
        if (o == 1) return ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT;
        if (o == 2) return ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
        return ActivityInfo.SCREEN_ORIENTATION_FULL_USER;
    }

    private void askFileName() {
        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setText(settings.fileName());
        new AlertDialog.Builder(this)
                .setTitle(Strings.FILE_NAME)
                .setView(et)
                .setPositiveButton(Strings.OK, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        settings.setFileName(et.getText().toString());
                        if (controller != null) controller.setFileName(settings.fileName());
                        refreshPanel();
                    }
                })
                .setNegativeButton(Strings.CANCEL, null)
                .show();
    }

    private static String focusText(float diopters) {
        if (diopters <= 0.01f) return "INF";
        return String.format(Locale.US, "%.2f m", 1f / diopters);
    }

    // ---------- periodic work: timer, audio level, histogram ----------

    private static String mmss(long secs) {
        return (secs / 60) + ":" + (secs % 60 < 10 ? "0" : "") + (secs % 60);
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

    // ---------- HUD and panel ----------

    private static String shutterText(long ns) {
        return "1/" + Math.round(1000000000.0 / ns);
    }

    private String shutterLabel(long ns) {
        if (settings.angleMode()) return Math.round(ns * (double) fps / 1000000000.0 * 360.0) + "\u00B0";
        return shutterText(ns);
    }

    private static String focusName(int mode) {
        if (mode == 1) return Strings.FOCUS_AUTO;
        if (mode == 2) return Strings.FOCUS_MACRO;
        return Strings.FOCUS_CONT;
    }

    private static String focusShort(int mode) {
        if (mode == 1) return "Tap";
        if (mode == 2) return "Macro";
        return "Auto";
    }

    private void refreshHud() {
        if (caps == null || videoSize == null) return;
        boxes[0].set(videoSize.getHeight() + "p");
        boxes[1].set(String.valueOf(fps));
        boxes[2].set(String.format(Locale.US, "%+.1f", controls.aeComp * caps.aeStep));
        boxes[3].set(controls.iso == 0 ? Strings.AUTO : String.valueOf(controls.iso));
        boxes[4].set(controls.shutterNs == 0L ? Strings.AUTO : shutterLabel(controls.shutterNs));
        String wb;
        if (controls.kelvin > 0) {
            wb = controls.kelvin + "K";
        } else if (controls.awb >= 0 && controls.awb < Strings.WB_NAMES.length) {
            wb = Strings.WB_NAMES[controls.awb];
        } else {
            wb = String.valueOf(controls.awb);
        }
        boxes[5].set(wb);
        boxes[6].set(controls.focusDist >= 0f ? "Man" : (controls.afLock ? "Lock" : focusShort(controls.afMode)));
        boxes[7].set(controls.torch ? Strings.TORCH : Strings.OFF);
        int manual = caps.manualSensor ? View.VISIBLE : View.GONE;
        boxes[3].view.setVisibility(manual);
        boxes[4].view.setVisibility(manual);
        boxes[5].view.setVisibility(caps.awbModes != null && caps.awbModes.length > 1 ? View.VISIBLE : View.GONE);
        boxes[6].view.setVisibility((caps.afModes != null && caps.afModes.length > 1) || caps.minFocusDist > 0f ? View.VISIBLE : View.GONE);
        boxes[7].view.setVisibility(caps.torch ? View.VISIBLE : View.GONE);
        boxes[0].setUsable(!recording);
        boxes[1].setUsable(!recording);
        refreshActive();
    }

    private void refreshActive() {
        for (int i = 0; i < IDS.length; i++) {
            if (boxes[i] == null) continue;
            boolean active = IDS[i].equals(selected) || ("presets".equals(selected) && "more".equals(IDS[i]));
            boxes[i].setActive(active);
        }
    }

    private void push() {
        settings.setAeComp(controls.aeComp);
        settings.setIso(controls.iso);
        settings.setShutterNs(controls.shutterNs);
        settings.setAwb(controls.awb);
        settings.setKelvin(controls.kelvin);
        settings.setAfMode(controls.afMode);
        settings.setStabilize(controls.stabilize);
        if (controller != null) controller.setControls(controls);
        refreshHud();
    }

    private void hidePanel() {
        selected = null;
        panelScroll.setVisibility(View.GONE);
        refreshActive();
    }

    private void refreshPanel() {
        String id = selected;
        selected = null;
        if (id != null) showPanel(id);
    }

    private void addOption(String label, boolean isSelected, View.OnClickListener l) {
        TextView t = Ui.pill(this, label, isSelected ? Theme.ACCENT : Theme.PANEL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, Ui.dp(this, 8), 0);
        panel.addView(t, lp);
        t.setOnClickListener(l);
    }

    private void addSeek(int max, int progress, final Change ch) {
        SeekBar sb = new SeekBar(this);
        sb.setMax(max);
        sb.setProgress(progress);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                Ui.dp(this, 220), LinearLayout.LayoutParams.WRAP_CONTENT);
        panel.addView(sb, lp);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser) ch.onChange(p);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        readout = new TextView(this);
        readout.setTextColor(Theme.TEXT);
        readout.setTextSize(Theme.TEXT_SP);
        readout.setMinWidth(Ui.dp(this, 64));
        readout.setGravity(Gravity.CENTER);
        panel.addView(readout);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private int isoToProgress(int iso) {
        if (iso <= 0) return 30;
        double r = Math.log((double) iso / caps.isoMin) / Math.log((double) caps.isoMax / caps.isoMin);
        return clamp((int) Math.round(r * 100), 0, 100);
    }

    private int progressToIso(int p) {
        double v = caps.isoMin * Math.pow((double) caps.isoMax / caps.isoMin, p / 100.0);
        return clamp((int) Math.round(v), caps.isoMin, caps.isoMax);
    }

    private long maxShutter() {
        return Math.max(caps.expMin, Math.min(caps.expMax, 1000000000L / fps));
    }

    private int shutterToProgress(long ns) {
        if (ns <= 0L) return 50;
        double r = Math.log((double) ns / caps.expMin) / Math.log((double) maxShutter() / caps.expMin);
        return clamp((int) Math.round(r * 100), 0, 100);
    }

    private long progressToShutter(int p) {
        double v = caps.expMin * Math.pow((double) maxShutter() / caps.expMin, p / 100.0);
        return Math.max(caps.expMin, Math.min(maxShutter(), Math.round(v)));
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    private void showPanel(String id) {
        if (caps == null) return;
        if (recording) scheduleClean();
        if (id.equals(selected)) {
            hidePanel();
            return;
        }
        selected = id;
        panel.removeAllViews();
        readout = null;

        if (id.equals("res")) {
            int[] hs = caps.videoHeights();
            for (int i = 0; i < hs.length; i++) {
                final int h = hs[i];
                addOption(h + "p", h == videoSize.getHeight(), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        settings.setVideoHeight(h);
                        restartCamera();
                    }
                });
            }
        } else if (id.equals("fps")) {
            for (int i = 0; i < FPS_CHOICES.length; i++) {
                final int f = FPS_CHOICES[i];
                if (!caps.hasFixedFps(f)) continue;
                addOption(String.valueOf(f), f == fps, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        settings.setFps(f);
                        restartCamera();
                    }
                });
            }
        } else if (id.equals("ev")) {
            int range = caps.aeMax - caps.aeMin;
            if (range <= 0) {
                addOption("n/a", false, null);
            } else {
                addSeek(range, controls.aeComp - caps.aeMin, new Change() {
                    @Override
                    public void onChange(int p) {
                        controls.aeComp = p + caps.aeMin;
                        push();
                        readout.setText(String.format(Locale.US, "%+.1f", controls.aeComp * caps.aeStep));
                    }
                });
                readout.setText(String.format(Locale.US, "%+.1f", controls.aeComp * caps.aeStep));
            }
        } else if (id.equals("iso")) {
            addOption(Strings.AUTO, controls.iso == 0, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    controls.iso = 0;
                    push();
                    refreshPanel();
                }
            });
            addSeek(100, isoToProgress(controls.iso), new Change() {
                @Override
                public void onChange(int p) {
                    controls.iso = progressToIso(p);
                    push();
                    readout.setText(String.valueOf(controls.iso));
                }
            });
            readout.setText(controls.iso == 0 ? Strings.AUTO : String.valueOf(controls.iso));
        } else if (id.equals("shutter")) {
            addOption(Strings.AUTO, controls.shutterNs == 0L, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    controls.shutterNs = 0L;
                    push();
                    refreshPanel();
                }
            });
            addOption(settings.angleMode() ? Strings.ANGLE : Strings.SPEED, false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    settings.setAngleMode(!settings.angleMode());
                    refreshHud();
                    refreshPanel();
                }
            });
            if (settings.angleMode()) {
                int[] angles = { 360, 180, 90, 45 };
                for (int i = 0; i < angles.length; i++) {
                    final int a = angles[i];
                    addOption(a + "\u00B0", false, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            long ns = Math.round(a / 360.0 / fps * 1000000000.0);
                            controls.shutterNs = Math.max(caps.expMin, Math.min(maxShutter(), ns));
                            push();
                            refreshPanel();
                        }
                    });
                }
            }
            addSeek(100, shutterToProgress(controls.shutterNs), new Change() {
                @Override
                public void onChange(int p) {
                    controls.shutterNs = progressToShutter(p);
                    push();
                    readout.setText(shutterLabel(controls.shutterNs));
                }
            });
            readout.setText(controls.shutterNs == 0L ? Strings.AUTO : shutterLabel(controls.shutterNs));
        } else if (id.equals("wb")) {
            for (int mode = 1; mode < Strings.WB_NAMES.length; mode++) {
                if (!caps.hasAwb(mode)) continue;
                final int md = mode;
                addOption(Strings.WB_NAMES[mode], controls.kelvin == 0 && md == controls.awb,
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                controls.awb = md;
                                controls.kelvin = 0;
                                push();
                                refreshPanel();
                            }
                        });
            }
            if (caps.manualPost) {
                addOption(Strings.KELVIN, controls.kelvin > 0, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        controls.kelvin = controls.kelvin > 0 ? 0 : 5000;
                        push();
                        refreshPanel();
                    }
                });
                if (controls.kelvin > 0) {
                    addSeek(55, (controls.kelvin - 2500) / 100, new Change() {
                        @Override
                        public void onChange(int p) {
                            controls.kelvin = 2500 + p * 100;
                            push();
                            readout.setText(controls.kelvin + "K");
                        }
                    });
                    readout.setText(controls.kelvin + "K");
                }
            }
        } else if (id.equals("focus")) {
            int[] modes = { 3, 1, 2 };
            for (int i = 0; i < modes.length; i++) {
                final int md = modes[i];
                if (!caps.supportsAf(md)) continue;
                addOption(focusName(md), controls.afMode == md, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        controls.afMode = md;
                        controls.focusDist = -1f;
                        push();
                        refreshPanel();
                    }
                });
            }
            if (caps.minFocusDist > 0f) {
                addOption(Strings.MANUAL, controls.focusDist >= 0f, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        controls.focusDist = controls.focusDist >= 0f ? -1f : caps.minFocusDist / 2f;
                        push();
                        refreshPanel();
                    }
                });
                addOption(Strings.MAGNIFY + ": " + (magnified ? Strings.ON : Strings.OFF), magnified,
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                magnified = !magnified;
                                preview.setScaleX(magnified ? 2.5f : 1f);
                                preview.setScaleY(magnified ? 2.5f : 1f);
                                refreshPanel();
                            }
                        });
                if (controls.focusDist >= 0f) {
                    addSeek(100, clamp(Math.round(controls.focusDist / caps.minFocusDist * 100f), 0, 100), new Change() {
                        @Override
                        public void onChange(int p) {
                            controls.focusDist = p / 100f * caps.minFocusDist;
                            push();
                            readout.setText(focusText(controls.focusDist));
                        }
                    });
                    readout.setText(focusText(controls.focusDist));
                }
            }
        } else if (id.equals("flash")) {
            addOption(Strings.OFF, !controls.torch, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    controls.torch = false;
                    push();
                    refreshPanel();
                }
            });
            addOption(Strings.TORCH, controls.torch, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    controls.torch = true;
                    push();
                    refreshPanel();
                }
            });
        } else if (id.equals("more")) {
            addOption(Strings.GRID + ": " + (settings.grid() ? Strings.ON : Strings.OFF), settings.grid(),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            settings.setGrid(!settings.grid());
                            grid.setVisibility(settings.grid() ? View.VISIBLE : View.GONE);
                            refreshPanel();
                        }
                    });
            addOption(Strings.HIST + ": " + (settings.histogram() ? Strings.ON : Strings.OFF), settings.histogram(),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            settings.setHistogram(!settings.histogram());
                            hist.setVisibility(settings.histogram() ? View.VISIBLE : View.GONE);
                            refreshPanel();
                        }
                    });
            addOption(Strings.QUALITY + ": " + Strings.Q_NAMES[settings.quality()], false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            settings.setQuality((settings.quality() + 1) % 3);
                            if (controller != null) controller.setQuality(settings.quality());
                            refreshPanel();
                        }
                    });
            addOption(Strings.GUIDES + ": " + Strings.GUIDE_NAMES[settings.guide()], settings.guide() > 0,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            settings.setGuide((settings.guide() + 1) % Strings.GUIDE_NAMES.length);
                            updateGuide();
                            refreshPanel();
                        }
                    });
            addOption(Strings.ZEBRA + ": " + (settings.zebra() ? Strings.ON : Strings.OFF), settings.zebra(),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            settings.setZebra(!settings.zebra());
                            zebra.setVisibility(settings.zebra() ? View.VISIBLE : View.GONE);
                            refreshPanel();
                        }
                    });
            if (Sys.hasHevc()) {
                addOption(Strings.CODEC + ": " + (settings.hevc() ? "H.265" : "H.264"), settings.hevc(),
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                settings.setHevc(!settings.hevc());
                                restartCamera();
                            }
                        });
            }
            if (caps.hasStab) {
                addOption(Strings.STABILIZE + ": " + (controls.stabilize ? Strings.ON : Strings.OFF),
                        controls.stabilize, new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                controls.stabilize = !controls.stabilize;
                                push();
                                refreshPanel();
                            }
                        });
            }
            addOption(Strings.AUDIO + ": " + Strings.AUDIO_NAMES[settings.audio()], settings.audio() == 3,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (recording) {
                                toast(Strings.BUSY);
                                return;
                            }
                            settings.setAudio((settings.audio() + 1) % 4);
                            if (controller != null) controller.setAudioMode(settings.audio());
                            refreshPanel();
                        }
                    });
            addOption(Strings.FILE_NAME + ": " + settings.fileName(), false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askFileName();
                }
            });
            addOption(Strings.ORIENT + ": " + Strings.ORIENT_NAMES[settings.orient()], settings.orient() > 0,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (recording) return;
                            settings.setOrient((settings.orient() + 1) % 3);
                            setRequestedOrientation(orientFromSettings());
                        }
                    });
            addOption(Strings.CLEAN + ": " + (settings.clean() ? Strings.ON : Strings.OFF), settings.clean(),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            settings.setClean(!settings.clean());
                            refreshPanel();
                        }
                    });
            addOption(Strings.RESET, false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    controls.aeComp = 0;
                    controls.iso = 0;
                    controls.shutterNs = 0L;
                    controls.awb = 1;
                    controls.kelvin = 0;
                    controls.afMode = 3;
                    controls.stabilize = false;
                    controls.torch = false;
                    push();
                    toast(Strings.RESET_DONE);
                    refreshPanel();
                }
            });
            addOption(Strings.PRESETS, false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPanel("presets");
                }
            });
            addOption(Strings.REPORT, false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showReport();
                }
            });
        } else if (id.equals("presets")) {
            addOption(Strings.BACK, false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selected = null;
                    showPanel("more");
                }
            });
            for (int slot = 1; slot <= 3; slot++) {
                final int sl = slot;
                addOption(Strings.SAVE + " " + slot, false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        settings.savePreset(sl);
                        toast(Strings.PRESET_SAVED);
                    }
                });
                addOption(Strings.LOAD + " " + slot, false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (settings.loadPreset(sl)) {
                            toast(Strings.PRESET_LOADED);
                            restartCamera();
                        } else {
                            toast(Strings.PRESET_EMPTY);
                        }
                    }
                });
            }
        }
        panelScroll.setVisibility(View.VISIBLE);
        refreshActive();
    }

    private void showReport() {
        StringBuilder r = new StringBuilder();
        r.append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        r.append("Android ").append(Build.VERSION.RELEASE).append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n");
        r.append("ABI: ").append(Arrays.toString(Build.SUPPORTED_ABIS)).append('\n');
        if (caps != null) {
            r.append("Camera: ").append(caps.back ? "back" : "front").append(", level ").append(caps.hwLevel)
                    .append(" (0 limited, 1 full, 2 legacy, 3 level 3)\n");
            r.append("Manual exposure: ").append(caps.manualSensor).append('\n');
            r.append("Manual white balance: ").append(caps.manualPost).append('\n');
            r.append("Tap to focus: ").append(caps.maxAfRegions > 0).append('\n');
            r.append("Stabilization: ").append(caps.hasStab).append('\n');
            r.append("Torch: ").append(caps.torch).append('\n');
            r.append("ISO ").append(caps.isoMin).append(" - ").append(caps.isoMax).append('\n');
            r.append("Shutter ").append(shutterText(caps.expMax)).append(" to ").append(shutterText(caps.expMin)).append('\n');
            r.append("Video heights: ").append(Arrays.toString(caps.videoHeights())).append('\n');
            Size best = caps.videoSizes[0];
            for (int i = 0; i < caps.videoSizes.length; i++) {
                Size s = caps.videoSizes[i];
                if (s.getWidth() * s.getHeight() > best.getWidth() * best.getHeight()) best = s;
            }
            r.append("Largest video size offered to apps: ").append(best.getWidth()).append('x').append(best.getHeight()).append('\n');
        }
        new AlertDialog.Builder(this)
                .setTitle(Strings.REPORT)
                .setMessage(r.toString())
                .setPositiveButton(Strings.OK, null)
                .show();
    }

    // ---------- permissions and camera lifecycle ----------

    private boolean has(String permission) {
        return Build.VERSION.SDK_INT < 23 || checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private String[] missingPermissions() {
        ArrayList<String> list = new ArrayList<String>();
        if (!has(android.Manifest.permission.CAMERA)) list.add(android.Manifest.permission.CAMERA);
        if (!has(android.Manifest.permission.RECORD_AUDIO)) list.add(android.Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT < 29 && !has(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
            list.add(android.Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
        return list.toArray(new String[list.size()]);
    }

    @Override
    protected void onResume() {
        super.onResume();
        DisplayManager dm = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        dm.registerDisplayListener(displayListener, null);
        ui.post(ticker);
        String[] missing = missingPermissions();
        if (missing.length > 0) {
            if (!askedPermission && Build.VERSION.SDK_INT >= 23) {
                askedPermission = true;
                requestPermissions(missing, REQ_PERMISSIONS);
            } else {
                showMessage(Strings.PERMISSION_NEEDED);
            }
            return;
        }
        if (preview.isAvailable()) {
            surfaceReady = true;
            openCamera();
        }
    }

    @Override
    protected void onPause() {
        cancelCountdown();
        ui.removeCallbacks(cleanTask);
        ui.removeCallbacks(ticker);
        DisplayManager dm = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        dm.unregisterDisplayListener(displayListener);
        closeCamera();
        super.onPause();
    }

    private void restartCamera() {
        hidePanel();
        closeCamera();
        openCamera();
    }

    private void openCamera() {
        if (!surfaceReady || controller != null || missingPermissions().length > 0) return;
        boolean wantBack = settings.useBack();
        caps = DeviceCaps.find(this, wantBack);
        if (caps == null) caps = DeviceCaps.find(this, !wantBack);
        if (caps == null) {
            showMessage(Strings.CAMERA_NOT_FOUND);
            return;
        }
        videoSize = caps.pickVideoSize(settings.videoHeight());
        fps = settings.fps();
        if (!caps.hasFixedFps(fps)) fps = 30;

        controls.aeComp = clamp(settings.aeComp(), caps.aeMin, caps.aeMax);
        controls.iso = caps.manualSensor ? settings.iso() : 0;
        controls.shutterNs = caps.manualSensor ? settings.shutterNs() : 0L;
        controls.awb = caps.hasAwb(settings.awb()) ? settings.awb() : 1;
        controls.kelvin = caps.manualPost ? settings.kelvin() : 0;
        controls.afMode = caps.supportsAf(settings.afMode()) ? settings.afMode() : 3;
        controls.stabilize = caps.hasStab && settings.stabilize();
        controls.torch = false;
        controls.aeLock = false;
        controls.afLock = false;
        controls.focusDist = -1f;
        aeButton.setText(Strings.AE_LOCK);
        afButton.setText(Strings.AF_LOCK);
        setPillOn(aeButton, false);
        setPillOn(afButton, false);
        magnified = false;
        preview.setScaleX(1f);
        preview.setScaleY(1f);

        Size ps = caps.pickPreviewSize(videoSize);
        int aw = landscape ? ps.getWidth() : ps.getHeight();
        int ah = landscape ? ps.getHeight() : ps.getWidth();
        preview.setAspect(aw, ah);
        grid.setAspect(aw, ah);
        guide.setAspect(aw, ah);
        zebra.setAspect(aw, ah);
        boolean useHevc = settings.hevc() && Sys.hasHevc();
        infoBase = videoSize.getHeight() + "p " + fps + "  " + (useHevc ? "H.265" : "H.264") + "  " + (caps.back ? "back" : "front");
        info.setText(infoBase + statusExtra());
        refreshHud();
        controller = new CameraController(this, this);
        controller.setQuality(settings.quality());
        controller.setAudioMode(settings.audio());
        controller.setFileName(settings.fileName());
        controller.setHevc(useHevc);
        controller.setControls(controls);
        controller.open(preview, caps, videoSize, fps);
    }

    private void closeCamera() {
        if (controller != null) {
            controller.close();
            controller = null;
        }
    }

    private void showMessage(String text) {
        message.setText(text);
        message.setVisibility(View.VISIBLE);
        toast(text);
    }

    @Override
    public void onMessage(String msg) {
        showMessage(msg);
    }

    @Override
    public void onRecording(boolean isRecording) {
        recording = isRecording;
        Ui.setRecording(this, recordButton, isRecording);
        flipButton.setEnabled(!isRecording);
        clipsButton.setEnabled(!isRecording);
        GradientDrawable ib = (GradientDrawable) info.getBackground();
        if (isRecording) {
            recordStart = SystemClock.elapsedRealtime();
            message.setVisibility(View.GONE);
            level.setVisibility(View.VISIBLE);
            ib.setColor(Theme.ACCENT);
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED);
            if ("res".equals(selected) || "fps".equals(selected)) hidePanel();
            scheduleClean();
        } else {
            level.setVisibility(View.GONE);
            ib.setColor(0xCC000000);
            info.setText(infoBase + statusExtra());
            setRequestedOrientation(orientFromSettings());
            ui.removeCallbacks(cleanTask);
            setClean(false);
        }
        refreshHud();
    }
}
