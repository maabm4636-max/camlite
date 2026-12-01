// camlite-version: 3
package com.example.camlite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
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

/* Camera screen: preview, record, control chips, overlays, settings and presets. */
public class MainActivity extends Activity implements CameraController.Listener {
    private static final int REQ_PERMISSIONS = 1;
    private static final int[] FPS_CHOICES = { 15, 20, 24, 25, 30, 60 };

    private interface Change {
        void onChange(int progress);
    }

    private SettingsStore settings;
    private AspectTextureView preview;
    private GridView grid;
    private HistogramView hist;
    private LevelView level;
    private View ring;
    private View recordButton;
    private TextView flipButton;
    private TextView clipsButton;
    private TextView info;
    private TextView message;
    private TextView chipRes;
    private TextView chipFps;
    private TextView chipEv;
    private TextView chipIso;
    private TextView chipShutter;
    private TextView chipWb;
    private TextView chipFocus;
    private TextView chipFlash;
    private TextView chipMore;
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
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        settings = new SettingsStore(this);
        buildUi();
    }

    private TextView chip(LinearLayout row, final String id) {
        TextView t = Ui.pill(this, "", Theme.SCRIM);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, Ui.dp(this, 8), 0);
        row.addView(t, lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPanel(id);
            }
        });
        return t;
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

        int ringSize = Ui.dp(this, 64);
        ring = new View(this);
        GradientDrawable rg = new GradientDrawable();
        rg.setShape(GradientDrawable.OVAL);
        rg.setColor(0x00000000);
        rg.setStroke(Ui.dp(this, 2), Theme.TEXT);
        ring.setBackground(rg);
        ring.setVisibility(View.GONE);
        root.addView(ring, new FrameLayout.LayoutParams(ringSize, ringSize, Gravity.TOP | Gravity.START));

        info = Ui.pill(this, "", Theme.SCRIM);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        ip.setMargins(m, m, m, m);
        root.addView(info, ip);

        level = new LevelView(this);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(this, 120), Ui.dp(this, 8),
                Gravity.TOP | Gravity.START);
        lp.setMargins(m, m + Ui.dp(this, 56), m, m);
        root.addView(level, lp);
        level.setVisibility(View.GONE);

        hist = new HistogramView(this);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(Ui.dp(this, 128), Ui.dp(this, 64),
                Gravity.TOP | Gravity.START);
        hp.setMargins(m, m + Ui.dp(this, 72), m, m);
        root.addView(hist, hp);
        hist.setVisibility(settings.histogram() ? View.VISIBLE : View.GONE);

        int rs = Ui.dp(this, Theme.RECORD_DP);
        recordButton = Ui.recordButton(this);
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(rs, rs, Gravity.END | Gravity.CENTER_VERTICAL);
        rp.setMargins(m, m, m, m);
        root.addView(recordButton, rp);
        recordButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (controller != null) controller.toggleRecording();
            }
        });

        flipButton = Ui.pill(this, Strings.FLIP, Theme.SCRIM);
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.END | Gravity.TOP);
        fp.setMargins(m, m, m, m);
        root.addView(flipButton, fp);
        flipButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                settings.setUseBack(!settings.useBack());
                restartCamera();
            }
        });

        clipsButton = Ui.pill(this, Strings.CLIPS, Theme.SCRIM);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.END | Gravity.BOTTOM);
        cp.setMargins(m, m, m, m);
        root.addView(clipsButton, cp);
        clipsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ClipsActivity.class));
            }
        });

        message = Ui.pill(this, "", Theme.SCRIM);
        message.setVisibility(View.GONE);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        mp.setMargins(m, m, m, m);
        root.addView(message, mp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
        bp.setMargins(m, m, Ui.dp(this, 120), m);
        root.addView(bottom, bp);

        panelScroll = new HorizontalScrollView(this);
        panelScroll.setHorizontalScrollBarEnabled(false);
        panelScroll.setBackgroundColor(Theme.SCRIM);
        panelScroll.setVisibility(View.GONE);
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.HORIZONTAL);
        panel.setGravity(Gravity.CENTER_VERTICAL);
        panel.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        panelScroll.addView(panel);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pp.setMargins(0, 0, 0, Ui.dp(this, 8));
        bottom.addView(panelScroll, pp);

        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipScroll.addView(chipRow);
        bottom.addView(chipScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        chipRes = chip(chipRow, "res");
        chipFps = chip(chipRow, "fps");
        chipEv = chip(chipRow, "ev");
        chipIso = chip(chipRow, "iso");
        chipShutter = chip(chipRow, "shutter");
        chipWb = chip(chipRow, "wb");
        chipFocus = chip(chipRow, "focus");
        chipFlash = chip(chipRow, "flash");
        chipMore = chip(chipRow, "more");
        chipMore.setText(Strings.CHIP_MORE);

        setContentView(root);
    }

    // ---------- periodic work: timer, audio level, histogram ----------

    private static String mmss(long secs) {
        return (secs / 60) + ":" + (secs % 60 < 10 ? "0" : "") + (secs % 60);
    }

    private void onTick() {
        tick++;
        if (recording) {
            long secs = (SystemClock.elapsedRealtime() - recordStart) / 1000;
            info.setText(Strings.REC + " " + mmss(secs) + "  " + infoBase);
            if (controller != null) level.setLevel(controller.audioLevel() / 32767f);
        }
        if (settings.histogram() && tick % 2 == 0 && preview.isAvailable()) updateHistogram();
    }

    private void updateHistogram() {
        Bitmap bm = preview.getBitmap(128, 72);
        if (bm == null) return;
        bm.getPixels(pixels, 0, 128, 0, 0, 128, 72);
        bm.recycle();
        int[] bins = new int[64];
        for (int i = 0; i < pixels.length; i++) {
            int c = pixels[i];
            int y = (((c >> 16) & 255) * 30 + ((c >> 8) & 255) * 59 + (c & 255) * 11) / 100;
            bins[y >> 2]++;
        }
        hist.setBins(bins);
    }

    private void showRing(float x, float y) {
        float half = Ui.dp(this, 32);
        ring.setX(x - half);
        ring.setY(y - half);
        ring.setVisibility(View.VISIBLE);
        ui.removeCallbacks(hideRing);
        ui.postDelayed(hideRing, 1200);
    }

    // ---------- chips and panel ----------

    private static String shutterText(long ns) {
        return "1/" + Math.round(1000000000.0 / ns);
    }

    private static String focusName(int mode) {
        if (mode == 1) return Strings.FOCUS_AUTO;
        if (mode == 2) return Strings.FOCUS_MACRO;
        return Strings.FOCUS_CONT;
    }

    private void refreshChips() {
        if (caps == null || videoSize == null) return;
        chipRes.setText(Strings.CHIP_RES + " " + videoSize.getHeight() + "p");
        chipFps.setText(Strings.CHIP_FPS + " " + fps);
        chipEv.setText(Strings.CHIP_EV + " " + String.format(Locale.US, "%+.1f", controls.aeComp * caps.aeStep));
        chipIso.setText(Strings.CHIP_ISO + " " + (controls.iso == 0 ? Strings.AUTO : String.valueOf(controls.iso)));
        chipShutter.setText(Strings.CHIP_SHUTTER + " "
                + (controls.shutterNs == 0L ? Strings.AUTO : shutterText(controls.shutterNs)));
        String wb;
        if (controls.kelvin > 0) {
            wb = controls.kelvin + "K";
        } else if (controls.awb >= 0 && controls.awb < Strings.WB_NAMES.length) {
            wb = Strings.WB_NAMES[controls.awb];
        } else {
            wb = String.valueOf(controls.awb);
        }
        chipWb.setText(Strings.CHIP_WB + " " + wb);
        chipFocus.setText(Strings.CHIP_FOCUS + " " + focusName(controls.afMode));
        chipFlash.setText(Strings.CHIP_FLASH + " " + (controls.torch ? Strings.TORCH : Strings.OFF));
        int manual = caps.manualSensor ? View.VISIBLE : View.GONE;
        chipIso.setVisibility(manual);
        chipShutter.setVisibility(manual);
        chipWb.setVisibility(caps.awbModes != null && caps.awbModes.length > 1 ? View.VISIBLE : View.GONE);
        chipFocus.setVisibility(caps.afModes != null && caps.afModes.length > 1 ? View.VISIBLE : View.GONE);
        chipFlash.setVisibility(caps.torch ? View.VISIBLE : View.GONE);
        chipRes.setEnabled(!recording);
        chipFps.setEnabled(!recording);
        chipRes.setAlpha(recording ? 0.4f : 1f);
        chipFps.setAlpha(recording ? 0.4f : 1f);
    }

    private void push() {
        settings.setAeComp(controls.aeComp);
        settings.setIso(controls.iso);
        settings.setShutterNs(controls.shutterNs);
        settings.setAwb(controls.awb);
        settings.setKelvin(controls.kelvin);
        settings.setAfMode(controls.afMode);
        if (controller != null) controller.setControls(controls);
        refreshChips();
    }

    private void hidePanel() {
        selected = null;
        panelScroll.setVisibility(View.GONE);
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
                Ui.dp(this, 240), LinearLayout.LayoutParams.WRAP_CONTENT);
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
            addSeek(100, shutterToProgress(controls.shutterNs), new Change() {
                @Override
                public void onChange(int p) {
                    controls.shutterNs = progressToShutter(p);
                    push();
                    readout.setText(shutterText(controls.shutterNs));
                }
            });
            readout.setText(controls.shutterNs == 0L ? Strings.AUTO : shutterText(controls.shutterNs));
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
                        push();
                        refreshPanel();
                    }
                });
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
            r.append("Torch: ").append(caps.torch).append('\n');
            r.append("ISO ").append(caps.isoMin).append(" - ").append(caps.isoMax).append('\n');
            r.append("Shutter ").append(shutterText(caps.expMax)).append(" to ").append(shutterText(caps.expMin)).append('\n');
            r.append("Video heights: ").append(Arrays.toString(caps.videoHeights())).append('\n');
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
        controls.torch = false;

        Size ps = caps.pickPreviewSize(videoSize);
        preview.setAspect(ps.getWidth(), ps.getHeight());
        grid.setAspect(ps.getWidth(), ps.getHeight());
        infoBase = videoSize.getWidth() + "x" + videoSize.getHeight() + "  " + (caps.back ? "back" : "front");
        info.setText(infoBase);
        refreshChips();
        controller = new CameraController(this, this);
        controller.setQuality(settings.quality());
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
        if (isRecording) {
            recordStart = SystemClock.elapsedRealtime();
            message.setVisibility(View.GONE);
            level.setVisibility(View.VISIBLE);
            if ("res".equals(selected) || "fps".equals(selected)) hidePanel();
        } else {
            level.setVisibility(View.GONE);
            info.setText(infoBase);
        }
        refreshChips();
    }
}
