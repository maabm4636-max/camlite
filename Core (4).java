// camlite-version: 7
package com.example.camlite;

import android.app.Activity;
import android.graphics.ImageFormat;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Canvas;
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

/* All user-visible text lives here, so another language can be added later. */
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
    static final String DELETE_TITLE = "Delete this clip?";
    static final String DELETE = "Delete";
    static final String CANCEL = "Cancel";
    static final String RECORDING_FAILED = "Recording failed. Try a lower resolution.";
    static final String CAMERA_ERROR = "Camera error";
    static final String PREVIEW_FAILED = "Could not start the preview.";
    static final String CHIP_RES = "Res";
    static final String CHIP_FPS = "FPS";
    static final String CHIP_EV = "EV";
    static final String CHIP_ISO = "ISO";
    static final String CHIP_SHUTTER = "Shutter";
    static final String CHIP_WB = "WB";
    static final String CHIP_FLASH = "Flash";
    static final String AUTO = "Auto";
    static final String OFF = "Off";
    static final String TORCH = "Torch";
    static final String CHIP_FOCUS = "Focus";
    static final String CHIP_MORE = "More";
    static final String FOCUS_CONT = "Continuous";
    static final String FOCUS_AUTO = "Auto (tap)";
    static final String FOCUS_MACRO = "Macro";
    static final String GRID = "Grid";
    static final String HIST = "Histogram";
    static final String QUALITY = "Quality";
    static final String[] Q_NAMES = { "Low", "Normal", "High" };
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
    static final String PHOTO = "Photo";
    static final String TIMER = "Timer";
    static final String AE_LOCK = "AE lock";
    static final String AE_LOCKED = "AE locked";
    static final String AF_LOCK = "AF lock";
    static final String AF_LOCKED = "AF locked";
    static final String AE_UNSUPPORTED = "Exposure lock is not supported on this phone";
    static final String MANUAL = "Manual";
    static final String MAGNIFY = "Magnify";
    static final String AUDIO = "Mic";
    static final String[] AUDIO_NAMES = { "Mic", "Camcorder", "Raw", "Off" };
    static final String FILE_NAME = "File name";
    static final String ORIENT = "Orientation";
    static final String[] ORIENT_NAMES = { "Auto", "Vertical", "Horizontal" };
    static final String CLEAN = "Clean view";
    static final String PHOTO_SAVED = "Photo saved to Pictures/CamLite";
    static final String PHOTO_FAILED = "Could not save the photo";
    static final String PHOTO_NOT_WHILE_REC = "Photos are not available while recording";
    static final String BUSY = "Not available while recording";
    static final String TOO_SHORT = "Clip was too short to save";
    static final String[] WB_NAMES = { "Off", "Auto", "Tungsten", "Fluorescent", "Warm fluor.", "Daylight", "Cloudy", "Twilight", "Shade" };
}

/* Colors and sizes. No raw values in the screens. */
final class Theme {
    static final int BG = 0xFF000000;
    static final int ACCENT = 0xFFE53935;
    static final int TEXT = 0xFFFFFFFF;
    static final int MUTED = 0xB3FFFFFF;
    static final int SCRIM = 0x66000000;
    static final int PANEL = 0xFF1C1C1E;
    static final int MARGIN_DP = 16;
    static final int TOUCH_DP = 48;
    static final int RECORD_DP = 72;
    static final int TEXT_SP = 14;
}

/* Small view helpers. */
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

/* Saved choices. */
final class SettingsStore {
    private final SharedPreferences p;

    SettingsStore(Context c) {
        p = c.getSharedPreferences("camlite", Context.MODE_PRIVATE);
        if (p.getInt("ver", 0) < 5) {
            // one-time cleanup: earlier test values (for example a low Kelvin) could leave a strong color cast
            p.edit().putInt("awb", 1).putInt("kelvin", 0).putInt("iso", 0).putLong("shutter", 0L)
                    .putInt("ev", 0).putInt("af", 3).putInt("ver", 5).apply();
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
    int timer() { return p.getInt("timer", 0); }
    void setTimer(int v) { p.edit().putInt("timer", v).apply(); }
    int audio() { int a = p.getInt("audio", 0); return (a < 0 || a > 3) ? 0 : a; }
    void setAudio(int v) { p.edit().putInt("audio", v).apply(); }
    int orient() { int o = p.getInt("orient", 0); return (o < 0 || o > 2) ? 0 : o; }
    void setOrient(int v) { p.edit().putInt("orient", v).apply(); }
    boolean clean() { return p.getBoolean("clean", true); }
    void setClean(boolean v) { p.edit().putBoolean("clean", v).apply(); }
    String fileName() { return p.getString("fname", "CamLite"); }
    void setFileName(String s) {
        String t = s == null ? "" : s.trim().replaceAll("[^A-Za-z0-9_\\-]", "_");
        if (t.length() > 30) t = t.substring(0, 30);
        if (t.length() == 0) t = "CamLite";
        p.edit().putString("fname", t).apply();
    }

    void savePreset(int slot) {
        String v = videoHeight() + "," + fps() + "," + aeComp() + "," + iso() + "," + shutterNs() + ","
                + awb() + "," + kelvin() + "," + afMode();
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
            e.apply();
            return true;
        } catch (NumberFormatException ex) {
            return false;
        }
    }
}

/* Manual settings chosen by the user. 0 means automatic. */
final class Controls {
    int aeComp = 0;
    int iso = 0;
    long shutterNs = 0L;
    int awb = 1;
    boolean torch = false;
    int kelvin = 0;
    int afMode = 3;
    boolean stabilize = false;
    boolean aeLock = false;
    boolean afLock = false;
    float focusDist = -1f; // diopters; negative = autofocus
}

/* A TextureView that keeps the camera's aspect ratio. */
final class AspectTextureView extends TextureView {
    private int aw = 0;
    private int ah = 0;

    AspectTextureView(Context c) {
        super(c);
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
}

/* Base for overlays that have the same shape as the preview. */
class AspectOverlay extends View {
    private int aw = 0;
    private int ah = 0;

    AspectOverlay(Context c) {
        super(c);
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
}

/* Frame guides: dims everything outside the chosen shape (long side : short side). */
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

/* Approximate zebra: marks blocks that are nearly white. Updates a few times per second. */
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

/* Phone status and codec checks. */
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
            // treat as unsupported
        }
        return false;
    }
}

/* Rule-of-thirds lines, same shape as the preview. */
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

/* Small brightness histogram (64 bars). */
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

/* Thin audio level bar. */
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

/* What this phone's camera can do. Read once, used to choose sizes and later to hide unsupported controls. */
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
    final Range<Integer>[] fpsRanges;
    final int[] afModes;
    final int aeMin;
    final int aeMax;
    final float aeStep;
    final int isoMin;
    final int isoMax;
    final long expMin;
    final long expMax;
    final int[] awbModes;
    final int[] nrModes;
    final int[] edgeModes;
    final boolean aeLockAvail;
    final float minFocusDist;
    final Size[] jpegSizes;

    private DeviceCaps(String id, CameraCharacteristics c) {
        cameraId = id;
        Integer facing = c.get(CameraCharacteristics.LENS_FACING);
        back = facing != null && facing.intValue() == CameraCharacteristics.LENS_FACING_BACK;
        Integer so = c.get(CameraCharacteristics.SENSOR_ORIENTATION);
        sensorOrientation = so == null ? 90 : so.intValue();
        Integer lvl = c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL);
        hwLevel = lvl == null ? 0 : lvl.intValue();
        boolean ms = false;
        boolean mp = false;
        int[] caps = c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES);
        if (caps != null) {
            for (int i = 0; i < caps.length; i++) {
                if (caps[i] == CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) ms = true;
                if (caps[i] == CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING) mp = true;
            }
        }
        manualSensor = ms;
        manualPost = mp;
        boolean hs = false;
        int[] stab = c.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES);
        if (stab != null) {
            for (int i = 0; i < stab.length; i++) {
                if (stab[i] == CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_ON) hs = true;
            }
        }
        hasStab = hs;
        Rect arr = c.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
        activeArray = arr == null ? new Rect(0, 0, 1, 1) : arr;
        Integer maxAf = c.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF);
        maxAfRegions = maxAf == null ? 0 : maxAf.intValue();
        Boolean fl = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
        torch = fl != null && fl.booleanValue();
        fpsRanges = c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
        afModes = c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES);
        Range<Integer> ae = c.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE);
        aeMin = ae == null ? 0 : ae.getLower().intValue();
        aeMax = ae == null ? 0 : ae.getUpper().intValue();
        Rational st = c.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP);
        aeStep = st == null ? 0.5f : st.floatValue();
        Range<Integer> isoR = c.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE);
        isoMin = isoR == null ? 100 : isoR.getLower().intValue();
        isoMax = isoR == null ? 800 : isoR.getUpper().intValue();
        Range<Long> expR = c.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE);
        expMin = expR == null ? 1000000L : expR.getLower().longValue();
        expMax = expR == null ? 33000000L : expR.getUpper().longValue();
        awbModes = c.get(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES);
        nrModes = c.get(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES);
        edgeModes = c.get(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES);
        Boolean ael = c.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE);
        aeLockAvail = ael != null && ael.booleanValue();
        Float mfd = c.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE);
        minFocusDist = mfd == null ? 0f : mfd.floatValue();
        StreamConfigurationMap map = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        Size[] vs = map == null ? null : map.getOutputSizes(MediaRecorder.class);
        Size[] ps = map == null ? null : map.getOutputSizes(SurfaceTexture.class);
        videoSizes = (vs == null || vs.length == 0) ? new Size[] { new Size(640, 480) } : vs;
        previewSizes = (ps == null || ps.length == 0) ? videoSizes : ps;
        Size[] js = map == null ? null : map.getOutputSizes(ImageFormat.JPEG);
        jpegSizes = (js == null || js.length == 0) ? previewSizes : js;
    }

    static DeviceCaps find(Context ctx, boolean wantBack) {
        try {
            CameraManager m = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
            String[] ids = m.getCameraIdList();
            for (int i = 0; i < ids.length; i++) {
                CameraCharacteristics c = m.getCameraCharacteristics(ids[i]);
                Integer facing = c.get(CameraCharacteristics.LENS_FACING);
                if (facing == null) continue;
                boolean isBack = facing.intValue() == CameraCharacteristics.LENS_FACING_BACK;
                if (isBack == wantBack) return new DeviceCaps(ids[i], c);
            }
        } catch (Exception e) {
            // fall through
        }
        return null;
    }

    /* Largest 16:9 size not taller than targetHeight, else the best fit. */
    Size pickVideoSize(int targetHeight) {
        Size best = null;
        for (int i = 0; i < videoSizes.length; i++) {
            Size s = videoSizes[i];
            if (s.getWidth() * 9 != s.getHeight() * 16) continue;
            if (s.getHeight() <= targetHeight && (best == null || s.getHeight() > best.getHeight())) best = s;
        }
        if (best != null) return best;
        for (int i = 0; i < videoSizes.length; i++) {
            Size s = videoSizes[i];
            if (s.getHeight() <= targetHeight
                    && (best == null || s.getWidth() * s.getHeight() > best.getWidth() * best.getHeight())) best = s;
        }
        if (best != null) return best;
        return videoSizes[videoSizes.length - 1];
    }

    /* Preview with the same shape as the video, small enough for a weak phone. */
    Size pickPreviewSize(Size video) {
        Size best = null;
        for (int i = 0; i < previewSizes.length; i++) {
            Size s = previewSizes[i];
            if (s.getWidth() * video.getHeight() != s.getHeight() * video.getWidth()) continue;
            if (s.getWidth() > 1920) continue;
            if (best == null || s.getWidth() > best.getWidth()) best = s;
        }
        return best != null ? best : video;
    }

    Range<Integer> pickFpsRange(int fps) {
        if (fpsRanges == null || fpsRanges.length == 0) return null;
        for (int i = 0; i < fpsRanges.length; i++) {
            Range<Integer> r = fpsRanges[i];
            if (r.getLower().intValue() == fps && r.getUpper().intValue() == fps) return r;
        }
        Range<Integer> best = null;
        for (int i = 0; i < fpsRanges.length; i++) {
            Range<Integer> r = fpsRanges[i];
            if (r.contains(Integer.valueOf(fps))) {
                int width = r.getUpper().intValue() - r.getLower().intValue();
                if (best == null || width < best.getUpper().intValue() - best.getLower().intValue()) best = r;
            }
        }
        return best != null ? best : fpsRanges[fpsRanges.length - 1];
    }

    boolean hasFixedFps(int fps) {
        if (fpsRanges == null) return false;
        for (int i = 0; i < fpsRanges.length; i++) {
            if (fpsRanges[i].getLower().intValue() == fps && fpsRanges[i].getUpper().intValue() == fps) return true;
        }
        return false;
    }

    boolean hasAwb(int mode) {
        if (awbModes == null) return false;
        for (int i = 0; i < awbModes.length; i++) {
            if (awbModes[i] == mode) return true;
        }
        return false;
    }

    /* Heights of the 16:9 video sizes between 480p and 1440p, ascending. */
    int[] videoHeights() {
        ArrayList<Integer> list = new ArrayList<Integer>();
        for (int i = 0; i < videoSizes.length; i++) {
            Size s = videoSizes[i];
            if (s.getWidth() * 9 == s.getHeight() * 16 && s.getHeight() >= 480 && s.getHeight() <= 1440
                    && !list.contains(Integer.valueOf(s.getHeight()))) {
                list.add(Integer.valueOf(s.getHeight()));
            }
        }
        Collections.sort(list);
        if (list.isEmpty()) return new int[] { pickVideoSize(1080).getHeight() };
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) out[i] = list.get(i).intValue();
        return out;
    }

    static boolean has(int[] a, int v) {
        if (a == null) return false;
        for (int i = 0; i < a.length; i++) {
            if (a[i] == v) return true;
        }
        return false;
    }

    /* Biggest JPEG (up to 12.5 MP, to stay light on a small phone) with the same shape as the preview. */
    Size pickPhotoSize(Size preview) {
        Size match = null;
        Size any = null;
        for (int i = 0; i < jpegSizes.length; i++) {
            Size s = jpegSizes[i];
            long area = (long) s.getWidth() * s.getHeight();
            if (area > 12500000L) continue;
            if (any == null || area > (long) any.getWidth() * any.getHeight()) any = s;
            if (s.getWidth() * preview.getHeight() == s.getHeight() * preview.getWidth()) {
                if (match == null || area > (long) match.getWidth() * match.getHeight()) match = s;
            }
        }
        if (match != null) return match;
        if (any != null) return any;
        return jpegSizes[jpegSizes.length - 1];
    }

    boolean supportsAf(int mode) {
        if (afModes == null) return false;
        for (int i = 0; i < afModes.length; i++) {
            if (afModes[i] == mode) return true;
        }
        return false;
    }
}

/* Opens the camera, shows the preview and records H.264 video. Everything runs on one background thread. */
final class CameraController {
    interface Listener {
        void onMessage(String msg);
        void onRecording(boolean recording);
    }

    private final Activity activity;
    private final Listener listener;
    private final CameraManager manager;

    private HandlerThread thread;
    private Handler handler;
    private CameraDevice device;
    private CameraCaptureSession session;
    private CaptureRequest.Builder builder;
    private MediaRecorder recorder;
    private Surface previewSurface;
    private TextureView textureView;
    private DeviceCaps caps;
    private Size previewSize;
    private Size videoSize;
    private int fps = 30;
    private boolean recording = false;
    private boolean busy = false;
    private int quality = 1;
    private boolean wbTouched = false;
    private boolean hevc = false;
    private static final boolean VIDEO_HQ = true; // high-quality noise reduction/edge while recording; set false if the phone drops frames
    private ImageReader reader;
    private int audioMode = 0;
    private String fileName = "CamLite";
    private volatile float lastFocus = 0f;
    private float lockedFocus = 0f;
    private String lastError = null;
    private final Controls controls = new Controls();
    private volatile int lastIso = 400;
    private volatile long lastShutter = 16666666L;
    private final CameraCaptureSession.CaptureCallback captureCallback = new CameraCaptureSession.CaptureCallback() {
        @Override
        public void onCaptureCompleted(CameraCaptureSession s, CaptureRequest r, TotalCaptureResult result) {
            Float fd = result.get(CaptureResult.LENS_FOCUS_DISTANCE);
            if (fd != null) lastFocus = fd.floatValue();
            if (controls.iso == 0 && controls.shutterNs == 0L) {
                Integer i = result.get(CaptureResult.SENSOR_SENSITIVITY);
                Long t = result.get(CaptureResult.SENSOR_EXPOSURE_TIME);
                if (i != null) lastIso = i.intValue();
                if (t != null) lastShutter = t.longValue();
            }
        }
    };

    private Uri outputUri;
    private ParcelFileDescriptor outputPfd;
    private File legacyFile;

    CameraController(Activity a, Listener l) {
        activity = a;
        listener = l;
        manager = (CameraManager) a.getSystemService(Context.CAMERA_SERVICE);
    }

    private void ui(Runnable r) {
        activity.runOnUiThread(r);
    }

    private void say(final String msg) {
        ui(new Runnable() {
            @Override
            public void run() {
                listener.onMessage(msg);
            }
        });
    }

    private void notifyRecording(final boolean r) {
        ui(new Runnable() {
            @Override
            public void run() {
                listener.onRecording(r);
            }
        });
    }

    void open(TextureView tv, DeviceCaps c, Size video, int targetFps) {
        textureView = tv;
        caps = c;
        videoSize = video;
        fps = targetFps;
        previewSize = c.pickPreviewSize(video);
        thread = new HandlerThread("camlite-camera");
        thread.start();
        handler = new Handler(thread.getLooper());
        Size photo = c.pickPhotoSize(previewSize);
        reader = ImageReader.newInstance(photo.getWidth(), photo.getHeight(), ImageFormat.JPEG, 2);
        reader.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
            @Override
            public void onImageAvailable(ImageReader r) {
                savePhoto(r);
            }
        }, handler);
        try {
            manager.openCamera(c.cameraId, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(CameraDevice d) {
                    device = d;
                    startPreview();
                }

                @Override
                public void onDisconnected(CameraDevice d) {
                    d.close();
                    device = null;
                }

                @Override
                public void onError(CameraDevice d, int error) {
                    d.close();
                    device = null;
                    say(Strings.CAMERA_ERROR + " " + error);
                }
            }, handler);
        } catch (CameraAccessException e) {
            say(Strings.CAMERA_ERROR + ": " + e.getMessage());
        } catch (SecurityException e) {
            say(Strings.PERMISSION_NEEDED);
        }
    }

    void toggleRecording() {
        if (device == null || busy) return;
        if (recording) {
            stopRecording();
        } else {
            startRecording();
        }
    }

    boolean isRecording() {
        return recording;
    }

    /* Rotation the image needs so it looks upright on the current screen. */
    private int rotationNeeded() {
        int rot = activity.getWindowManager().getDefaultDisplay().getRotation();
        return (caps.sensorOrientation - rot * 90 + 360) % 360;
    }

    /* Rotation for saved video and photos (front camera is mirrored, so it differs from the back one). */
    private int outputRotation() {
        int rot = activity.getWindowManager().getDefaultDisplay().getRotation() * 90;
        if (caps.back) return (caps.sensorOrientation - rot + 360) % 360;
        return (caps.sensorOrientation + rot) % 360;
    }

    private void applyTransform() {
        final int rotation = activity.getWindowManager().getDefaultDisplay().getRotation();
        ui(new Runnable() {
            @Override
            public void run() {
                if (textureView == null || previewSize == null) return;
                int vw = textureView.getWidth();
                int vh = textureView.getHeight();
                if (vw == 0 || vh == 0) return;
                Matrix matrix = new Matrix();
                RectF viewRect = new RectF(0, 0, vw, vh);
                RectF bufferRect = new RectF(0, 0, previewSize.getHeight(), previewSize.getWidth());
                float cx = viewRect.centerX();
                float cy = viewRect.centerY();
                if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270) {
                    bufferRect.offset(cx - bufferRect.centerX(), cy - bufferRect.centerY());
                    matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL);
                    float scale = Math.max((float) vh / previewSize.getHeight(), (float) vw / previewSize.getWidth());
                    matrix.postScale(scale, scale, cx, cy);
                    matrix.postRotate(90 * (rotation - 2), cx, cy);
                } else if (rotation == Surface.ROTATION_180) {
                    matrix.postRotate(180, cx, cy);
                }
                textureView.setTransform(matrix);
            }
        });
    }

    private void applyDefaults(CaptureRequest.Builder b) {
        b.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO);
        if (caps.supportsAf(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)) {
            b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO);
        }
        Range<Integer> r = caps.pickFpsRange(fps);
        if (r != null) b.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, r);
        applyControls(b, false);
    }

    /* Copy the user's manual settings; safe to call from the UI thread. */
    void setControls(Controls c) {
        if (c.afLock && !controls.afLock) lockedFocus = lastFocus;
        controls.aeComp = c.aeComp;
        controls.iso = c.iso;
        controls.shutterNs = c.shutterNs;
        controls.awb = c.awb;
        controls.torch = c.torch;
        controls.kelvin = c.kelvin;
        controls.afMode = c.afMode;
        controls.stabilize = c.stabilize;
        controls.aeLock = c.aeLock;
        controls.afLock = c.afLock;
        controls.focusDist = c.focusDist;
        if (handler != null) {
            handler.post(new Runnable() {
                @Override
                public void run() {
                    applyLive();
                }
            });
        }
    }

    private void applyLive() {
        if (session == null || builder == null) return;
        try {
            applyControls(builder, false);
            session.setRepeatingRequest(builder.build(), captureCallback, handler);
        } catch (Exception e) {
            // ignore; the next preview restart applies the values again
        }
    }

    private void applyControls(CaptureRequest.Builder b, boolean still) {
        b.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, Integer.valueOf(controls.aeComp));
        if (controls.kelvin > 0 && caps.manualPost) {
            wbTouched = true;
            float[] g = kelvinGains(controls.kelvin);
            Rational one = new Rational(1, 1);
            Rational zero = new Rational(0, 1);
            b.set(CaptureRequest.CONTROL_AWB_MODE, Integer.valueOf(CaptureRequest.CONTROL_AWB_MODE_OFF));
            b.set(CaptureRequest.COLOR_CORRECTION_MODE, Integer.valueOf(CaptureRequest.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX));
            b.set(CaptureRequest.COLOR_CORRECTION_GAINS, new RggbChannelVector(g[0], g[1], g[1], g[2]));
            b.set(CaptureRequest.COLOR_CORRECTION_TRANSFORM, new ColorSpaceTransform(
                    new Rational[] { one, zero, zero, zero, one, zero, zero, zero, one }));
        } else {
            b.set(CaptureRequest.CONTROL_AWB_MODE, Integer.valueOf(controls.awb));
            if (wbTouched && caps.manualPost) {
                b.set(CaptureRequest.COLOR_CORRECTION_MODE, Integer.valueOf(CaptureRequest.COLOR_CORRECTION_MODE_FAST));
            }
        }
        boolean manualFocus = caps.minFocusDist > 0f && controls.focusDist >= 0f;
        if (manualFocus) {
            b.set(CaptureRequest.CONTROL_AF_MODE, Integer.valueOf(CaptureRequest.CONTROL_AF_MODE_OFF));
            b.set(CaptureRequest.LENS_FOCUS_DISTANCE, Float.valueOf(Math.min(controls.focusDist, caps.minFocusDist)));
        } else if (controls.afLock) {
            if (caps.minFocusDist > 0f) {
                b.set(CaptureRequest.CONTROL_AF_MODE, Integer.valueOf(CaptureRequest.CONTROL_AF_MODE_OFF));
                b.set(CaptureRequest.LENS_FOCUS_DISTANCE, Float.valueOf(Math.max(0f, Math.min(lockedFocus, caps.minFocusDist))));
            } else if (caps.supportsAf(CaptureRequest.CONTROL_AF_MODE_AUTO)) {
                b.set(CaptureRequest.CONTROL_AF_MODE, Integer.valueOf(CaptureRequest.CONTROL_AF_MODE_AUTO));
            }
        } else {
            int afm = (still && controls.afMode == 3 && caps.supportsAf(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE))
                    ? CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE : controls.afMode;
            if (caps.supportsAf(afm)) {
                b.set(CaptureRequest.CONTROL_AF_MODE, Integer.valueOf(afm));
            }
        }
        if (caps.aeLockAvail) {
            b.set(CaptureRequest.CONTROL_AE_LOCK, Boolean.valueOf(controls.aeLock));
        }
        boolean hq = still || VIDEO_HQ;
        setMode(b, CaptureRequest.NOISE_REDUCTION_MODE, caps.nrModes,
                hq ? CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY : CaptureRequest.NOISE_REDUCTION_MODE_FAST,
                CaptureRequest.NOISE_REDUCTION_MODE_FAST);
        setMode(b, CaptureRequest.EDGE_MODE, caps.edgeModes,
                hq ? CaptureRequest.EDGE_MODE_HIGH_QUALITY : CaptureRequest.EDGE_MODE_FAST,
                CaptureRequest.EDGE_MODE_FAST);
        if (caps.hasStab) {
            int stabMode = CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF;
            if (controls.stabilize) stabMode = CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON;
            b.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, Integer.valueOf(stabMode));
        }
        int flash = (controls.torch && caps.torch) ? CaptureRequest.FLASH_MODE_TORCH : CaptureRequest.FLASH_MODE_OFF;
        b.set(CaptureRequest.FLASH_MODE, Integer.valueOf(flash));
        boolean manual = caps.manualSensor && (controls.iso != 0 || controls.shutterNs != 0L);
        if (manual) {
            int iso = controls.iso != 0 ? controls.iso : lastIso;
            long ns = controls.shutterNs != 0L ? controls.shutterNs : lastShutter;
            long maxNs = Math.min(caps.expMax, 1000000000L / fps);
            ns = Math.max(caps.expMin, Math.min(ns, Math.max(maxNs, caps.expMin)));
            iso = Math.max(caps.isoMin, Math.min(iso, caps.isoMax));
            b.set(CaptureRequest.CONTROL_AE_MODE, Integer.valueOf(CaptureRequest.CONTROL_AE_MODE_OFF));
            b.set(CaptureRequest.SENSOR_SENSITIVITY, Integer.valueOf(iso));
            b.set(CaptureRequest.SENSOR_EXPOSURE_TIME, Long.valueOf(ns));
            b.set(CaptureRequest.SENSOR_FRAME_DURATION, Long.valueOf(1000000000L / fps));
        } else {
            b.set(CaptureRequest.CONTROL_AE_MODE, Integer.valueOf(CaptureRequest.CONTROL_AE_MODE_ON));
        }
    }

    private static void setMode(CaptureRequest.Builder b, CaptureRequest.Key<Integer> key, int[] avail, int want, int fallback) {
        if (DeviceCaps.has(avail, want)) {
            b.set(key, Integer.valueOf(want));
        } else if (DeviceCaps.has(avail, fallback)) {
            b.set(key, Integer.valueOf(fallback));
        }
    }

    private void closeSession() {
        if (session != null) {
            try {
                session.close();
            } catch (Exception e) {
                // ignore
            }
            session = null;
        }
    }

    private Surface previewSurface() {
        if (previewSurface == null) {
            SurfaceTexture st = textureView.getSurfaceTexture();
            st.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
            previewSurface = new Surface(st);
        }
        return previewSurface;
    }

    private void startPreview() {
        if (device == null || textureView == null || !textureView.isAvailable()) return;
        closeSession();
        try {
            applyTransform();
            Surface surface = previewSurface();
            builder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            builder.addTarget(surface);
            applyDefaults(builder);
            device.createCaptureSession(reader != null ? Arrays.asList(surface, reader.getSurface()) : Arrays.asList(surface),
                    new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(CameraCaptureSession s) {
                    session = s;
                    try {
                        s.setRepeatingRequest(builder.build(), captureCallback, handler);
                    } catch (Exception e) {
                        say(Strings.PREVIEW_FAILED);
                    }
                }

                @Override
                public void onConfigureFailed(CameraCaptureSession s) {
                    say(Strings.PREVIEW_FAILED);
                }
            }, handler);
        } catch (Exception e) {
            say(Strings.PREVIEW_FAILED);
        }
    }

    private void startRecording() {
        busy = true;
        try {
            setUpRecorder();
            closeSession();
            final Surface preview = previewSurface();
            final Surface rec = recorder.getSurface();
            builder = device.createCaptureRequest(CameraDevice.TEMPLATE_RECORD);
            builder.addTarget(preview);
            builder.addTarget(rec);
            applyDefaults(builder);
            device.createCaptureSession(Arrays.asList(preview, rec), new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(CameraCaptureSession s) {
                    session = s;
                    try {
                        s.setRepeatingRequest(builder.build(), captureCallback, handler);
                        recorder.start();
                        recording = true;
                        busy = false;
                        notifyRecording(true);
                    } catch (Exception e) {
                        lastError = e.getMessage();
                        failRecording();
                    }
                }

                @Override
                public void onConfigureFailed(CameraCaptureSession s) {
                    failRecording();
                }
            }, handler);
        } catch (Exception e) {
            lastError = e.getMessage();
            failRecording();
        }
    }

    private void failRecording() {
        recording = false;
        releaseRecorder(false);
        busy = false;
        boolean wasHevc = hevc;
        hevc = false;
        String why = lastError != null ? " (" + lastError + ")" : "";
        lastError = null;
        say((wasHevc ? Strings.HEVC_FAILED : Strings.RECORDING_FAILED) + why);
        notifyRecording(false);
        startPreview();
    }

    private void stopRecording() {
        busy = true;
        recording = false;
        try {
            if (session != null) {
                session.stopRepeating();
                session.abortCaptures();
            }
        } catch (Exception e) {
            // ignore
        }
        releaseRecorder(true);
        busy = false;
        notifyRecording(false);
        startPreview();
    }

    private void setUpRecorder() throws Exception {
        recorder = new MediaRecorder();
        if (audioMode != 3) {
            int src = MediaRecorder.AudioSource.MIC;
            if (audioMode == 1) {
                src = MediaRecorder.AudioSource.CAMCORDER;
            } else if (audioMode == 2 && Build.VERSION.SDK_INT >= 24) {
                src = MediaRecorder.AudioSource.UNPROCESSED;
            }
            recorder.setAudioSource(src);
        }
        recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        openOutput();
        long px = (long) videoSize.getWidth() * videoSize.getHeight();
        long base = px * fps / 4;
        long target = quality == 0 ? base / 2 : (quality == 1 ? base : px * fps * 3 / 5);
        int hwMax = encoderMaxBitrate(hevc ? "video/hevc" : "video/avc");
        long cap = hwMax > 0 ? Math.min((long) hwMax, 60000000L) : 40000000L;
        int bitrate = (int) Math.min(target, cap);
        recorder.setVideoEncodingBitRate(bitrate);
        recorder.setVideoFrameRate(fps);
        recorder.setVideoSize(videoSize.getWidth(), videoSize.getHeight());
        if (hevc && Build.VERSION.SDK_INT >= 24) {
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.HEVC);
        } else {
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
        }
        if (audioMode != 3) {
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioEncodingBitRate(128000);
        }
        recorder.setOrientationHint(outputRotation());
        recorder.prepare();
    }

    private void openOutput() throws Exception {
        String name = fileBase() + ".mp4";
        outputUri = null;
        outputPfd = null;
        legacyFile = null;
        if (Build.VERSION.SDK_INT >= 29) {
            ContentResolver cr = activity.getContentResolver();
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            v.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/CamLite");
            v.put(MediaStore.MediaColumns.IS_PENDING, 1);
            outputUri = cr.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
            if (outputUri == null) throw new Exception("the gallery refused to create the file");
            outputPfd = cr.openFileDescriptor(outputUri, "rw");
            if (outputPfd == null) throw new Exception("could not open the file for writing");
            recorder.setOutputFile(outputPfd.getFileDescriptor());
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "CamLite");
            dir.mkdirs();
            legacyFile = new File(dir, name);
            recorder.setOutputFile(legacyFile.getAbsolutePath());
        }
    }

    private void releaseRecorder(boolean keepFile) {
        boolean ok = keepFile;
        if (recorder != null) {
            if (keepFile) {
                try {
                    recorder.stop();
                } catch (RuntimeException e) {
                    ok = false;
                }
            }
            try {
                recorder.reset();
                recorder.release();
            } catch (Exception e) {
                // ignore
            }
            recorder = null;
        }
        if (keepFile && !ok) say(Strings.TOO_SHORT);
        finishOutput(ok);
    }

    private void finishOutput(boolean ok) {
        try {
            if (outputPfd != null) {
                try {
                    outputPfd.close();
                } catch (Exception e) {
                    // ignore
                }
                outputPfd = null;
            }
            ContentResolver cr = activity.getContentResolver();
            if (outputUri != null) {
                if (ok) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    cr.update(outputUri, v, null, null);
                    say(Strings.SAVED);
                } else {
                    cr.delete(outputUri, null, null);
                }
                outputUri = null;
            } else if (legacyFile != null) {
                if (ok) {
                    MediaScannerConnection.scanFile(activity, new String[] { legacyFile.getAbsolutePath() },
                            new String[] { "video/mp4" }, null);
                    say(Strings.SAVED);
                } else {
                    legacyFile.delete();
                }
                legacyFile = null;
            }
        } catch (Exception e) {
            // ignore
        }
    }

    private String fileBase() {
        return fileName + "_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
    }

    void setFileName(String n) {
        fileName = (n == null || n.length() == 0) ? "CamLite" : n;
    }

    void setAudioMode(int m) {
        audioMode = m;
    }

    /* Highest bitrate the phone's hardware encoder accepts, or 0 if unknown. */
    private int encoderMaxBitrate(String mime) {
        int best = 0;
        try {
            MediaCodecInfo[] infos = new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos();
            for (int i = 0; i < infos.length; i++) {
                if (!infos[i].isEncoder()) continue;
                if (Build.VERSION.SDK_INT >= 29 && infos[i].isSoftwareOnly()) continue;
                String[] types = infos[i].getSupportedTypes();
                for (int j = 0; j < types.length; j++) {
                    if (!mime.equalsIgnoreCase(types[j])) continue;
                    int up = infos[i].getCapabilitiesForType(types[j]).getVideoCapabilities().getBitrateRange().getUpper().intValue();
                    if (up > best) best = up;
                }
            }
        } catch (Exception e) {
            // unknown
        }
        return best;
    }

    void takePhoto() {
        if (handler == null) return;
        handler.post(new Runnable() {
            @Override
            public void run() {
                doTakePhoto();
            }
        });
    }

    private void doTakePhoto() {
        if (device == null || session == null || reader == null || busy) return;
        if (recording) {
            say(Strings.PHOTO_NOT_WHILE_REC);
            return;
        }
        try {
            CaptureRequest.Builder b = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
            b.addTarget(reader.getSurface());
            applyControls(b, true);
            b.set(CaptureRequest.JPEG_QUALITY, Byte.valueOf((byte) 97));
            b.set(CaptureRequest.JPEG_ORIENTATION, Integer.valueOf(outputRotation()));
            // JPEG_GPS_LOCATION is never set, so photos carry no location data
            session.capture(b.build(), null, handler);
        } catch (Exception e) {
            say(Strings.PHOTO_FAILED + ": " + e.getMessage());
        }
    }

    private void savePhoto(ImageReader r) {
        Image img = null;
        try {
            img = r.acquireLatestImage();
            if (img == null) return;
            ByteBuffer buf = img.getPlanes()[0].getBuffer();
            byte[] data = new byte[buf.remaining()];
            buf.get(data);
            img.close();
            img = null;
            String name = fileBase() + ".jpg";
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver cr = activity.getContentResolver();
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg");
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/CamLite");
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri uri = cr.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
                if (uri == null) throw new Exception("the gallery refused to create the file");
                OutputStream os = cr.openOutputStream(uri);
                if (os == null) {
                    cr.delete(uri, null, null);
                    throw new Exception("could not open the file for writing");
                }
                try {
                    os.write(data);
                } finally {
                    os.close();
                }
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                cr.update(uri, done, null, null);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "CamLite");
                dir.mkdirs();
                File f = new File(dir, name);
                FileOutputStream os = new FileOutputStream(f);
                try {
                    os.write(data);
                } finally {
                    os.close();
                }
                MediaScannerConnection.scanFile(activity, new String[] { f.getAbsolutePath() },
                        new String[] { "image/jpeg" }, null);
            }
            say(Strings.PHOTO_SAVED);
        } catch (Exception e) {
            say(Strings.PHOTO_FAILED + ": " + e.getMessage());
        } finally {
            if (img != null) img.close();
        }
    }

    void setQuality(int q) {
        quality = q;
    }

    void setHevc(boolean h) {
        hevc = h;
    }

    /* Current microphone level, 0..32767. Only meaningful while recording. */
    int audioLevel() {
        MediaRecorder r = recorder;
        if (!recording || r == null) return 0;
        try {
            return r.getMaxAmplitude();
        } catch (Exception e) {
            return 0;
        }
    }

    void refreshTransform() {
        if (caps != null && textureView != null) applyTransform();
    }

    /* Approximate gains that neutralize light of the given color temperature. */
    static float[] kelvinGains(int kelvin) {
        double t = kelvin / 100.0;
        double r;
        double g;
        double b;
        if (t <= 66) {
            r = 255;
            g = 99.4708025861 * Math.log(t) - 161.1195681661;
        } else {
            r = 329.698727446 * Math.pow(t - 60, -0.1332047592);
            g = 288.1221695283 * Math.pow(t - 60, -0.0755148492);
        }
        if (t >= 66) {
            b = 255;
        } else if (t <= 19) {
            b = 1;
        } else {
            b = 138.5177312231 * Math.log(t - 10) - 305.0447927307;
        }
        r = Math.max(1, Math.min(255, r));
        g = Math.max(1, Math.min(255, g));
        b = Math.max(1, Math.min(255, b));
        float rg = (float) (g / r);
        float bg = (float) (g / b);
        float m = Math.min(1f, Math.min(rg, bg));
        return new float[] { rg / m, 1f / m, bg / m };
    }

    /* Tap to focus. nx, ny are 0..1 inside the preview. */
    void focusAt(final float nx, final float ny) {
        if (handler == null) return;
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (session == null || builder == null || caps == null || caps.maxAfRegions <= 0) return;
                if (controls.focusDist >= 0f || controls.afLock) return;
                if (!caps.supportsAf(CaptureRequest.CONTROL_AF_MODE_AUTO)) return;
                try {
                    Rect a = caps.activeArray;
                    float fx;
                    float fy;
                    int need = rotationNeeded();
                    if (need == 90) {
                        fx = ny;
                        fy = 1f - nx;
                    } else if (need == 180) {
                        fx = 1f - nx;
                        fy = 1f - ny;
                    } else if (need == 270) {
                        fx = 1f - ny;
                        fy = nx;
                    } else {
                        fx = nx;
                        fy = ny;
                    }
                    int half = Math.max(a.width(), a.height()) / 16;
                    int cx = a.left + Math.round(fx * a.width());
                    int cy = a.top + Math.round(fy * a.height());
                    int left = Math.max(a.left, Math.min(cx - half, a.right - 2 * half));
                    int top = Math.max(a.top, Math.min(cy - half, a.bottom - 2 * half));
                    MeteringRectangle region = new MeteringRectangle(left, top, 2 * half, 2 * half,
                            MeteringRectangle.METERING_WEIGHT_MAX - 1);
                    builder.set(CaptureRequest.CONTROL_AF_MODE, Integer.valueOf(CaptureRequest.CONTROL_AF_MODE_AUTO));
                    builder.set(CaptureRequest.CONTROL_AF_REGIONS, new MeteringRectangle[] { region });
                    builder.set(CaptureRequest.CONTROL_AF_TRIGGER, Integer.valueOf(CaptureRequest.CONTROL_AF_TRIGGER_START));
                    session.capture(builder.build(), captureCallback, handler);
                    builder.set(CaptureRequest.CONTROL_AF_TRIGGER, Integer.valueOf(CaptureRequest.CONTROL_AF_TRIGGER_IDLE));
                    session.setRepeatingRequest(builder.build(), captureCallback, handler);
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            applyLive();
                        }
                    }, 3000);
                } catch (Exception e) {
                    // ignore; focus just does not move
                }
            }
        });
    }

    void close() {
        if (recording) {
            recording = false;
            try {
                if (session != null) session.stopRepeating();
            } catch (Exception e) {
                // ignore
            }
            releaseRecorder(true);
            notifyRecording(false);
        }
        closeSession();
        if (device != null) {
            device.close();
            device = null;
        }
        if (reader != null) {
            reader.close();
            reader = null;
        }
        if (previewSurface != null) {
            previewSurface.release();
            previewSurface = null;
        }
        if (thread != null) {
            thread.quitSafely();
            try {
                thread.join();
            } catch (InterruptedException e) {
                // ignore
            }
            thread = null;
            handler = null;
        }
    }
}
