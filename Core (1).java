package com.example.camlite;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.MediaRecorder;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.util.Range;
import android.util.Size;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.TextView;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Arrays;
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
    }

    boolean useBack() { return p.getBoolean("back", true); }
    void setUseBack(boolean v) { p.edit().putBoolean("back", v).apply(); }
    int videoHeight() { return p.getInt("height", 1080); }
    int fps() { return p.getInt("fps", 30); }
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

/* What this phone's camera can do. Read once, used to choose sizes and later to hide unsupported controls. */
final class DeviceCaps {
    final String cameraId;
    final boolean back;
    final int sensorOrientation;
    final int hwLevel;
    final boolean manualSensor;
    final boolean torch;
    final Size[] videoSizes;
    final Size[] previewSizes;
    final Range<Integer>[] fpsRanges;
    final int[] afModes;

    private DeviceCaps(String id, CameraCharacteristics c) {
        cameraId = id;
        Integer facing = c.get(CameraCharacteristics.LENS_FACING);
        back = facing != null && facing.intValue() == CameraCharacteristics.LENS_FACING_BACK;
        Integer so = c.get(CameraCharacteristics.SENSOR_ORIENTATION);
        sensorOrientation = so == null ? 90 : so.intValue();
        Integer lvl = c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL);
        hwLevel = lvl == null ? 0 : lvl.intValue();
        boolean ms = false;
        int[] caps = c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES);
        if (caps != null) {
            for (int i = 0; i < caps.length; i++) {
                if (caps[i] == CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) ms = true;
            }
        }
        manualSensor = ms;
        Boolean fl = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
        torch = fl != null && fl.booleanValue();
        fpsRanges = c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
        afModes = c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES);
        StreamConfigurationMap map = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        Size[] vs = map == null ? null : map.getOutputSizes(MediaRecorder.class);
        Size[] ps = map == null ? null : map.getOutputSizes(SurfaceTexture.class);
        videoSizes = (vs == null || vs.length == 0) ? new Size[] { new Size(640, 480) } : vs;
        previewSizes = (ps == null || ps.length == 0) ? videoSizes : ps;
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
            if (s.getWidth() > 1280) continue;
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

    private void applyTransform() {
        final int rot = rotationNeeded();
        ui(new Runnable() {
            @Override
            public void run() {
                Matrix m = new Matrix();
                if (rot == 180) {
                    m.postRotate(180, textureView.getWidth() / 2f, textureView.getHeight() / 2f);
                }
                textureView.setTransform(m);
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
            device.createCaptureSession(Arrays.asList(surface), new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(CameraCaptureSession s) {
                    session = s;
                    try {
                        s.setRepeatingRequest(builder.build(), null, handler);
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
                        s.setRepeatingRequest(builder.build(), null, handler);
                        recorder.start();
                        recording = true;
                        busy = false;
                        notifyRecording(true);
                    } catch (Exception e) {
                        failRecording();
                    }
                }

                @Override
                public void onConfigureFailed(CameraCaptureSession s) {
                    failRecording();
                }
            }, handler);
        } catch (Exception e) {
            failRecording();
        }
    }

    private void failRecording() {
        recording = false;
        releaseRecorder(false);
        busy = false;
        say(Strings.RECORDING_FAILED);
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
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        openOutput();
        int bitrate = videoSize.getWidth() * videoSize.getHeight() * fps / 6;
        recorder.setVideoEncodingBitRate(bitrate);
        recorder.setVideoFrameRate(fps);
        recorder.setVideoSize(videoSize.getWidth(), videoSize.getHeight());
        recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setOrientationHint(rotationNeeded());
        recorder.prepare();
    }

    private void openOutput() throws Exception {
        String name = "CamLite_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4";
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
            outputUri = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
            if (outputUri == null) throw new Exception("insert failed");
            outputPfd = cr.openFileDescriptor(outputUri, "w");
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
