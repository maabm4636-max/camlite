// camlite-version: 7
package com.example.camlite;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.ColorSpaceTransform;
import android.hardware.camera2.params.MeteringRectangle;
import android.hardware.camera2.params.RggbChannelVector;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaRecorder;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.ParcelFileDescriptor;
import android.os.StatFs;
import android.provider.MediaStore;
import android.util.Range;
import android.util.Rational;
import android.util.Size;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;

final class Strings {
    static final String APP_NAME = "CamLite";
    static final String RECORD = "Record";
    static final String STOP = "Stop";
    static final String CLIPS = "Clips";
    static final String FLIP = "Flip";
    static final String BACK = "Back";
    static final String NO_CLIPS = "No clips yet. Record something first.";
    static final String PERMISSION_NEEDED = "Camera and microphone permission are needed.";
    static final String CAMERA_NOT_FOUND = "No camera found on this phone.";
    static final String SAVED = "Saved to Movies/CamLite";
    static final String PHOTO_SAVED = "Photo saved to Pictures/CamLite";
    static final String DELETE_TITLE = "Delete this clip?";
    static final String DELETE = "Delete";
    static final String CANCEL = "Cancel";
    static final String RECORDING_FAILED = "Recording failed. Try a lower resolution.";
    static final String PHOTO_FAILED = "Photo capture failed.";
    static final String CAMERA_ERROR = "Camera error";
    static final String PREVIEW_FAILED = "Could not start the preview.";
    static final String AUTO = "Auto";
    static final String OFF = "Off";
    static final String TORCH = "Torch";
    static final String FOCUS_CONT = "Continuous";
    static final String FOCUS_AUTO = "Auto (tap)";
    static final String FOCUS_MACRO = "Macro";
    static final String FOCUS_MANUAL = "Manual";
    static final String GRID = "Grid";
    static final String HIST = "Histogram";
    static final String QUALITY = "Quality";
    static final String[] Q_NAMES = { "Low", "Normal", "High (Max Bitrate)" };
    static final String PRESETS = "Presets";
    static final String SAVE = "Save";
    static final String LOAD = "Load";
    static final String REPORT = "Device report";
    static final String ON = "On";
    static final String STABILIZE = "Stabilize";
    static final String RESET = "Reset to auto";
    static final String GUIDES = "Guides";
    static final String[] GUIDE_NAMES = { "Off", "16:9", "2.39:1", "4:3", "1:1" };
    static final String ZEBRA = "Zebra (approx.)";
    static final String CODEC = "Codec";
    static final String ANGLE = "Angle";
    static final String SPEED = "Speed";
    static final String HEVC_FAILED = "H.265 failed on this phone. Using H.264.";
    static final String RESET_DONE = "All manual settings reset";
    static final String KELVIN = "Kelvin";
    static final String OK = "OK";
    static final String PRESET_SAVED = "Preset saved";
    static final String PRESET_EMPTY = "That preset is empty";
    static final String PRESET_LOADED = "Preset loaded";
    static final String REC = "REC";
    static final String PHOTO = "PHOTO";
    static final String LOCK = "LOCK";
    static final String TIMER = "Timer";
    static final String[] WB_NAMES = { "Off", "Auto", "Tungsten", "Fluorescent", "Warm fluor.", "Daylight", "Cloudy", "Twilight", "Shade" };
}

final class Theme {
    static final int BG = 0xFF000000;
    static final int ACCENT = 0xFFE53935;
    static final int PHOTO_BTN = 0xFF1E88E5;
    static final int TEXT = 0xFFFFFFFF;
    static final int MUTED = 0xB3FFFFFF;
    static final int SCRIM = 0x66000000;
    static final int PANEL = 0xFF1C1C1E;
    static final int MARGIN_DP = 16;
    static final int TOUCH_DP = 48;
    static final int RECORD_DP = 72;
    static final int TEXT_SP = 14;
}

final class Ui {
    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView pill(Context c, String text, int bg) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(Theme.TEXT);
        t.setTextSize(Theme.TEXT_SP);
        t.setGravity(Gravity.CENTER);
        int pad = dp(c, 12);
        t.setPadding(pad, pad / 2, pad, pad / 2);
        t.setMinHeight(dp(c, Theme.TOUCH_DP));
        t.setMinWidth(dp(c, Theme.TOUCH_DP));
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(dp(c, 24));
        t.setBackground(g);
        t.setContentDescription(text);
        return t;
    }

    static View recordButton(Context c) {
        View v = new View(c);
        v.setContentDescription(Strings.RECORD);
        setRecording(c, v, false);
        return v;
    }

    static void setRecording(Context c, View v, boolean recording) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Theme.ACCENT);
        g.setStroke(dp(c, 4), Theme.TEXT);
        if (recording) {
            g.setShape(GradientDrawable.RECTANGLE);
            g.setCornerRadius(dp(c, 16));
        } else {
            g.setShape(GradientDrawable.OVAL);
        }
        v.setBackground(g);
        v.setContentDescription(recording ? Strings.STOP : Strings.RECORD);
    }
}

final class SettingsStore {
    private final SharedPreferences p;

    SettingsStore(Context c) {
        p = c.getSharedPreferences("camlite", Context.MODE_PRIVATE);
        if (p.getInt("ver", 0) < 7) {
            p.edit().putInt("awb", 1).putInt("kelvin", 0).putInt("iso", 0).putLong("shutter", 0L)
                    .putInt("ev", 0).putInt("af", 3).putFloat("focus_dist", 0f).putInt("timer", 0).putInt("ver", 7).apply();
        }
    }

    boolean useBack() { return p.getBoolean("back", true); }
    void setUseBack(boolean v) { p.edit().putBoolean("back", v).apply(); }
    int videoHeight() { return p.getInt("height", 1080); }
    void setVideoHeight(int v) { p.edit().putInt("height", v).apply(); }
    int fps() { return p.getInt("fps", 30); }
    void setFps(int v) { p.edit().putInt("fps", v).apply(); }
    int aeComp() { return p.getInt("ev", 0); }
    void setAeComp(int v) { p.edit().putInt("ev", v).apply(); }
    int iso() { return p.getInt("iso", 0); }
    void setIso(int v) { p.edit().putInt("iso", v).apply(); }
    long shutterNs() { return p.getLong("shutter", 0L); }
    void setShutterNs(long v) { p.edit().putLong("shutter", v).apply(); }
    int awb() { return p.getInt("awb", 1); }
    void setAwb(int v) { p.edit().putInt("awb", v).apply(); }
    int kelvin() { return p.getInt("kelvin", 0); }
    void setKelvin(int v) { p.edit().putInt("kelvin", v).apply(); }
    int afMode() { return p.getInt("af", 3); }
    void setAfMode(int v) { p.edit().putInt("af", v).apply(); }
    float focusDistance() { return p.getFloat("focus_dist", 0f); }
    void setFocusDistance(float v) { p.edit().putFloat("focus_dist", v).apply(); }
    boolean lockAeAf() { return p.getBoolean("lock_ae_af", false); }
    void setLockAeAf(boolean v) { p.edit().putBoolean("lock_ae_af", v).apply(); }
    int timerSeconds() { return p.getInt("timer", 0); }
    void setTimerSeconds(int v) { p.edit().putInt("timer", v).apply(); }
    boolean grid() { return p.getBoolean("grid", false); }
    void setGrid(boolean v) { p.edit().putBoolean("grid", v).apply(); }
    boolean histogram() { return p.getBoolean("hist", false); }
    void setHistogram(boolean v) { p.edit().putBoolean("hist", v).apply(); }
    boolean stabilize() { return p.getBoolean("stab", false); }
    void setStabilize(boolean v) { p.edit().putBoolean("stab", v).apply(); }
    int guide() { return p.getInt("guide", 0); }
    void setGuide(int v) { p.edit().putInt("guide", v).apply(); }
    boolean zebra() { return p.getBoolean("zebra", false); }
    void setZebra(boolean v) { p.edit().putBoolean("zebra", v).apply(); }
    boolean hevc() { return p.getBoolean("hevc", false); }
    void setHevc(boolean v) { p.edit().putBoolean("hevc", v).apply(); }
    boolean angleMode() { return p.getBoolean("angle", false); }
    void setAngleMode(boolean v) { p.edit().putBoolean("angle", v).apply(); }
    int quality() { return p.getInt("quality", 2); }
    void setQuality(int v) { p.edit().putInt("quality", v).apply(); }

    void savePreset(int slot) {
        String v = videoHeight() + "," + fps() + "," + aeComp() + "," + iso() + "," + shutterNs() + ","
                + awb() + "," + kelvin() + "," + afMode() + "," + focusDistance();
        p.edit().putString("preset" + slot, v).apply();
    }

    boolean loadPreset(int slot) {
        String v = p.getString("preset" + slot, null);
        if (v == null) return false;
        String[] a = v.split(",");
        if (a.length < 8) return false;
        try {
            SharedPreferences.Editor e = p.edit();
            e.putInt("height", Integer.parseInt(a[0]));
            e.putInt("fps", Integer.parseInt(a[1]));
            e.putInt("ev", Integer.parseInt(a[2]));
            e.putInt("iso", Integer.parseInt(a[3]));
            e.putLong("shutter", Long.parseLong(a[4]));
            e.putInt("awb", Integer.parseInt(a[5]));
            e.putInt("kelvin", Integer.parseInt(a[6]));
            e.putInt("af", Integer.parseInt(a[7]));
            if (a.length >= 9) e.putFloat("focus_dist", Float.parseFloat(a[8]));
            e.apply();
            return true;
        } catch (NumberFormatException ex) {
            return false;
        }
    }
}

final class Controls {
    int aeComp = 0;
    int iso = 0;
    long shutterNs = 0L;
    int awb = 1;
    boolean torch = false;
    int kelvin = 0;
    int afMode = 3;
    float focusDistance = 0f;
    boolean lockAeAf = false;
    boolean stabilize = false;
}

final class AspectTextureView extends TextureView {
    private int aw = 0;
    private int ah = 0;

    AspectTextureView(Context c) { super(c); }

    void setAspect(int w, int h) {
        aw = w;
        ah = h;
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = View.MeasureSpec.getSize(widthSpec);
        int h = View.MeasureSpec.getSize(heightSpec);
        if (aw == 0 || ah == 0) {
            setMeasuredDimension(w, h);
        } else if (w * ah > h * aw) {
            setMeasuredDimension(h * aw / ah, h);
        } else {
            setMeasuredDimension(w, w * ah / aw);
        }
    }
}

class AspectOverlay extends View {
    private int aw = 0;
    private int ah = 0;

    AspectOverlay(Context c) { super(c); }

    void setAspect(int w, int h) {
        aw = w;
        ah = h;
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = View.MeasureSpec.getSize(widthSpec);
        int h = View.MeasureSpec.getSize(heightSpec);
        if (aw == 0 || ah == 0) {
            setMeasuredDimension(w, h);
        } else if (w * ah > h * aw) {
            setMeasuredDimension(h * aw / ah, h);
        } else {
            setMeasuredDimension(w, w * ah / aw);
        }
    }
}

final class GuideView extends AspectOverlay {
    private final Paint dim = new Paint();
    private final Paint line = new Paint();
    private float ratio = 0f;

    GuideView(Context c) {
        super(c);
        dim.setColor(0x99000000);
        line.setColor(0xCCFFFFFF);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2f);
    }

    void setRatio(float r) {
        ratio = r;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (ratio <= 0f) return;
        float w = getWidth();
        float h = getHeight();
        float viewR = w / h;
        float target = viewR >= 1f ? ratio : 1f / ratio;
        if (target < viewR) {
            float gw = h * target;
            float left = (w - gw) / 2f;
            c.drawRect(0, 0, left, h, dim);
            c.drawRect(w - left, 0, w, h, dim);
            c.drawRect(left, 0, w - left, h, line);
        } else {
            float gh = w / target;
            float top = (h - gh) / 2f;
            c.drawRect(0, 0, w, top, dim);
            c.drawRect(0, h - top, w, h, dim);
            c.drawRect(0, top, w, h - top, line);
        }
    }
}

final class ZebraView extends AspectOverlay {
    static final int COLS = 128;
    static final int ROWS = 72;
    private final Paint fill = new Paint();
    private final Paint stripe = new Paint();
    private boolean[] mask = new boolean[COLS * ROWS];

    ZebraView(Context c) {
        super(c);
        fill.setColor(0x33FF3030);
        stripe.setColor(0xCCFFFFFF);
        stripe.setStrokeWidth(2f);
    }

    void setMask(boolean[] m) {
        mask = m;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float cw = (float) getWidth() / COLS;
        float ch = (float) getHeight() / ROWS;
        for (int y = 0; y < ROWS; y++) {
            for (int x = 0; x < COLS; x++) {
                if (!mask[y * COLS + x]) continue;
                float l = x * cw;
                float t = y * ch;
                c.drawRect(l, t, l + cw, t + ch, fill);
                c.drawLine(l, t + ch, l + cw, t, stripe);
            }
        }
    }
}

final class Sys {
    static String freeSpace() {
        try {
            StatFs fs = new StatFs(Environment.getExternalStorageDirectory().getPath());
            return String.format(Locale.US, "%.1f GB", fs.getAvailableBytes() / 1073741824.0);
        } catch (Exception e) {
            return "";
        }
    }

    static int battery(Context c) {
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i == null) return -1;
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        return scale <= 0 ? -1 : level * 100 / scale;
    }

    static boolean hasHevc() {
        if (Build.VERSION.SDK_INT < 24) return false;
        try {
            MediaCodecList list = new MediaCodecList(MediaCodecList.REGULAR_CODECS);
            MediaCodecInfo[] infos = list.getCodecInfos();
            for (int i = 0; i < infos.length; i++) {
                if (!infos[i].isEncoder()) continue;
                String[] types = infos[i].getSupportedTypes();
                for (int j = 0; j < types.length; j++) {
                    if ("video/hevc".equalsIgnoreCase(types[j])) return true;
                }
            }
        } catch (Exception e) {
            // ignore
        }
        return false;
    }
}

final class GridView extends View {
    private final Paint paint = new Paint();
    private int aw = 0;
    private int ah = 0;

    GridView(Context c) {
        super(c);
        paint.setColor(0x88FFFFFF);
        paint.setStrokeWidth(2f);
    }

    void setAspect(int w, int h) {
        aw = w;
        ah = h;
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = View.MeasureSpec.getSize(widthSpec);
        int h = View.MeasureSpec.getSize(heightSpec);
        if (aw == 0 || ah == 0) {
            setMeasuredDimension(w, h);
        } else if (w * ah > h * aw) {
            setMeasuredDimension(h * aw / ah, h);
        } else {
            setMeasuredDimension(w, w * ah / aw);
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        for (int i = 1; i <= 2; i++) {
            c.drawLine(w * i / 3f, 0, w * i / 3f, h, paint);
            c.drawLine(0, h * i / 3f, w, h * i / 3f, paint);
        }
    }
}

final class HistogramView extends View {
    private final Paint bg = new Paint();
    private final Paint bar = new Paint();
    private int[] bins = new int[64];

    HistogramView(Context c) {
        super(c);
        bg.setColor(Theme.SCRIM);
        bar.setColor(Theme.TEXT);
    }

    void setBins(int[] b) {
        bins = b;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        c.drawRect(0, 0, w, h, bg);
        int max = 1;
        for (int i = 0; i < bins.length; i++) {
            if (bins[i] > max) max = bins[i];
        }
        float bw = (float) w / bins.length;
        for (int i = 0; i < bins.length; i++) {
            float bh = h * ((float) bins[i] / max);
            c.drawRect(i * bw, h - bh, (i + 1) * bw, h, bar);
        }
    }
}

final class LevelView extends View {
    private final Paint bg = new Paint();
    private final Paint fill = new Paint();
    private float level = 0f;

    LevelView(Context c) {
        super(c);
        bg.setColor(Theme.SCRIM);
        fill.setColor(0xFF4CAF50);
    }

    void setLevel(float l) {
        level = Math.max(0f, Math.min(1f, l));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        c.drawRect(0, 0, w, h, bg);
        c.drawRect(0, 0, w * level, h, fill);
    }
}

final class DeviceCaps {
    final String cameraId;
    final boolean back;
    final int sensorOrientation;
    final int hwLevel;
    final boolean manualSensor;
    final boolean manualPost;
    final boolean hasStab;
    final Rect activeArray;
    final int maxAfRegions;
    final boolean torch;
    final Size[] videoSizes;
    final Size[] previewSizes;
    final Size[] photoSizes;
    final Range<Integer>[] fpsRanges;
    final int[] afModes;
    final int aeMin;
    final int aeMax;
    final float aeStep;
    final int isoMin;
    final int isoMax;
    final long expMin;
    final long expMax;
    final float minFocusDistance;
    final int[] awbModes;
    final int[] edgeModes;
    final int[] noiseModes;

    private DeviceCaps(String id, CameraCharacteristics c) {
        cameraId = id;
        Integer facing = c.get(CameraCharacteristics.LENS_FACING);
        back = facing != null && facing.intValue() == CameraCharacteristics.LENS_FACING_BACK;
        Integer so = c.get(CameraCharacteristics.SENSOR_ORIENTATION);
        sensorOrientation = so == null ? 90 : so.intValue();
        Integer lvl = c.get(CameraCharacteristics
