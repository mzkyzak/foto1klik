package com.mzkyzak.camrec;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.IBinder;
import android.provider.MediaStore;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class FloatingCameraService extends Service {
    private static final String TAG = "FloatingCameraService";
    private static final String CHANNEL_ID = "camrec_channel";
    private static final int NOTIFICATION_ID = 1;
    private WindowManager windowManager;
    private View floatingView;
    private Camera camera;
    private int currentCameraId = Camera.CameraInfo.CAMERA_FACING_FRONT;
    private SurfaceTexture previewTexture;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        startForegroundWithNotification();
        try {
            previewTexture = new SurfaceTexture(0);
        } catch (Exception e) {
            Log.e(TAG, "Error initializing preview texture: " + e.getMessage());
        }

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        
        LinearLayout rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.HORIZONTAL);
        rootLayout.setPadding(10, 8, 10, 8);
        rootLayout.setBackgroundColor(0xDD222222);

        Button btnCapture = new Button(this);
        btnCapture.setText("📸");
        btnCapture.setTextSize(16);
        btnCapture.setPadding(18, 6, 18, 6);
        btnCapture.setMinWidth(0);
        btnCapture.setMinimumWidth(0);

        Button btnSwitch = new Button(this);
        btnSwitch.setText("🔄");
        btnSwitch.setTextSize(16);
        btnSwitch.setPadding(18, 6, 18, 6);
        btnSwitch.setMinWidth(0);
        btnSwitch.setMinimumWidth(0);

        Button btnClose = new Button(this);
        btnClose.setText("✕");
        btnClose.setTextSize(16);
        btnClose.setPadding(18, 6, 18, 6);
        btnClose.setMinWidth(0);
        btnClose.setMinimumWidth(0);

        rootLayout.addView(btnCapture);
        rootLayout.addView(btnSwitch);
        rootLayout.addView(btnClose);

        floatingView = rootLayout;

        int LAYOUT_TYPE;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            LAYOUT_TYPE = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        } else {
            LAYOUT_TYPE = WindowManager.LayoutParams.TYPE_PHONE;
        }

        final WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                LAYOUT_TYPE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );

        params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        params.y = 160;

        rootLayout.setOnTouchListener(new View.OnTouchListener() {
            private int initialX;
            private int initialY;
            private float initialTouchX;
            private float initialTouchY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = params.x;
                        initialY = params.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        params.x = initialX + (int) (event.getRawX() - initialTouchX);
                        params.y = initialY + (int) (event.getRawY() - initialTouchY);
                        windowManager.updateViewLayout(floatingView, params);
                        return true;
                }
                return false;
            }
        });

        btnCapture.setOnClickListener(v -> takePhoto());

        btnSwitch.setOnClickListener(v -> {
            switchCamera();
            String camName = (currentCameraId == Camera.CameraInfo.CAMERA_FACING_FRONT) ? "Depan (Front)" : "Belakang (Back)";
            Toast.makeText(this, "Kamera beralih ke: " + camName, Toast.LENGTH_SHORT).show();
        });

        btnClose.setOnClickListener(v -> stopSelf());

        try {
            windowManager.addView(floatingView, params);
        } catch (Exception e) {
            Log.e(TAG, "Error adding floating window: " + e.getMessage());
        }

        // Auto take photo on service start
        takePhoto();
    }

    private void switchCamera() {
        releaseCamera();
        int numberOfCameras = Camera.getNumberOfCameras();
        Camera.CameraInfo cameraInfo = new Camera.CameraInfo();
        int targetFacing = (currentCameraId == Camera.CameraInfo.CAMERA_FACING_FRONT) ?
                Camera.CameraInfo.CAMERA_FACING_BACK : Camera.CameraInfo.CAMERA_FACING_FRONT;

        for (int i = 0; i < numberOfCameras; i++) {
            Camera.getCameraInfo(i, cameraInfo);
            if (cameraInfo.facing == targetFacing) {
                currentCameraId = i;
                break;
            }
        }
    }

    private void releaseCamera() {
        if (camera != null) {
            try {
                camera.stopPreview();
                camera.release();
                camera = null;
            } catch (Exception ignored) {}
        }
        if (previewTexture != null) {
            try {
                previewTexture.release();
            } catch (Exception ignored) {}
            previewTexture = null;
        }
    }

    public void takePhoto() {
        try {
            if (previewTexture == null) {
                previewTexture = new SurfaceTexture(0);
            }
            if (camera == null) {
                camera = Camera.open(currentCameraId);
            }
            camera.setPreviewTexture(previewTexture);
            camera.startPreview();

            camera.takePicture(null, null, (data, cam) -> {
                try {
                    String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
                    String camType = (currentCameraId == Camera.CameraInfo.CAMERA_FACING_FRONT) ? "FRONT" : "BACK";
                    savePhotoToGallery(data, camType, timeStamp);
                    Log.i(TAG, "Photo saved: IMG_SNAP_" + camType + "_" + timeStamp);
                } catch (Exception e) {
                    Log.e(TAG, "Photo save error: " + e.getMessage());
                    e.printStackTrace();
                } finally {
                    try {
                        cam.stopPreview();
                        cam.release();
                        camera = null;
                    } catch (Exception ignored) {}
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Take photo failed: " + e.getMessage());
            Toast.makeText(this, "Gagal mengambil foto: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void savePhotoToGallery(byte[] data, String camType, String timeStamp) throws Exception {
        String fileName = "IMG_SNAP_" + camType + "_" + timeStamp + ".jpg";

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/KlikFotoCamRec");
            values.put(MediaStore.Images.Media.IS_PENDING, 1);

            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new Exception("MediaStore insert returned null");

            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new Exception("Cannot open output stream");
                out.write(data);
            }

            values.clear();
            values.put(MediaStore.Images.Media.IS_PENDING, 0);
            getContentResolver().update(uri, values, null, null);
        } else {
            File storageDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
            if (storageDir != null && !storageDir.exists()) storageDir.mkdirs();
            File photoFile = new File(storageDir, fileName);
            try (FileOutputStream fos = new FileOutputStream(photoFile)) {
                fos.write(data);
            }

            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DATA, photoFile.getAbsolutePath());
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            values.put(MediaStore.Images.Media.DATE_ADDED, System.currentTimeMillis() / 1000);
            getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        }
    }

    private void startForegroundWithNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Camera Recorder", NotificationManager.IMPORTANCE_MIN);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }

        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, openIntent,
                PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }
        builder.setContentTitle("Klik Foto CamRec")
                .setContentText("Floating camera aktif")
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentIntent(pendingIntent)
                .setOngoing(true);

        startForeground(NOTIFICATION_ID, builder.build());
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        releaseCamera();
        if (floatingView != null && windowManager != null) {
            try {
                windowManager.removeView(floatingView);
            } catch (Exception ignored) {}
        }
    }
}
