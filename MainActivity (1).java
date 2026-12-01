package com.example.camlite;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.SurfaceTexture;
import android.os.Build;
import android.os.Bundle;
import android.util.Size;
import android.view.Gravity;
import android.view.TextureView;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;

/* S01: the camera screen. Preview, record button, and two small buttons. */
public class MainActivity extends Activity implements CameraController.Listener {
    private static final int REQ_PERMISSIONS = 1;

    private SettingsStore settings;
    private AspectTextureView preview;
    private View recordButton;
    private TextView flipButton;
    private TextView clipsButton;
    private TextView info;
    private TextView message;
    private CameraController controller;
    private boolean surfaceReady = false;
    private boolean askedPermission = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        settings = new SettingsStore(this);
        buildUi();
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

        info = Ui.pill(this, "", Theme.SCRIM);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        ip.setMargins(m, m, m, m);
        root.addView(info, ip);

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
                closeCamera();
                openCamera();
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
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        mp.setMargins(m, m, m, m);
        root.addView(message, mp);

        setContentView(root);
    }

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
        closeCamera();
        super.onPause();
    }

    private void openCamera() {
        if (!surfaceReady || controller != null || missingPermissions().length > 0) return;
        boolean wantBack = settings.useBack();
        DeviceCaps caps = DeviceCaps.find(this, wantBack);
        if (caps == null) caps = DeviceCaps.find(this, !wantBack);
        if (caps == null) {
            showMessage(Strings.CAMERA_NOT_FOUND);
            return;
        }
        Size video = caps.pickVideoSize(settings.videoHeight());
        int fps = settings.fps();
        Size ps = caps.pickPreviewSize(video);
        preview.setAspect(ps.getWidth(), ps.getHeight());
        info.setText(video.getWidth() + "x" + video.getHeight() + "  " + fps + " fps  " + (caps.back ? "back" : "front"));
        controller = new CameraController(this, this);
        controller.open(preview, caps, video, fps);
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
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onMessage(String msg) {
        showMessage(msg);
    }

    @Override
    public void onRecording(boolean recording) {
        Ui.setRecording(this, recordButton, recording);
        flipButton.setEnabled(!recording);
        clipsButton.setEnabled(!recording);
        if (recording) message.setVisibility(View.GONE);
    }
}
