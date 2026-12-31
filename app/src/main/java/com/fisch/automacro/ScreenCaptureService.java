
package com.fisch.automacro;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.WindowManager;

import java.nio.ByteBuffer;

public class ScreenCaptureService extends Service {

    public static final String ACTION_STATUS =
        "com.fisch.automacro.CAPTURE_STATUS";

    public static final String EXTRA_STATUS = "status";

    private static final String CHANNEL_ID = "screen_capture";
    private static final String TAG = "FischCapture";

    private MediaProjection mediaProjection;
    private MediaProjection.Callback projectionCallback;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;

    private Handler handler;
    private long frameCount = 0;
    private boolean active = false;

    private static final int SAMPLE_COLS = 24;
    private static final int SAMPLE_ROWS = 14;

    @Override
    public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        createNotificationChannel();
    }

    private void sendStatus(String value) {
        Intent intent = new Intent(ACTION_STATUS);
        intent.setPackage(getPackageName());
        intent.putExtra(EXTRA_STATUS, value);
        sendBroadcast(intent);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel =
                new NotificationChannel(
                    CHANNEL_ID,
                    "Screen Capture",
                    NotificationManager.IMPORTANCE_LOW
                );

            NotificationManager manager =
                getSystemService(NotificationManager.class);

            manager.createNotificationChannel(channel);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        if (intent == null) {
            sendStatus("ERROR");
            stopSelf();
            return START_NOT_STICKY;
        }

        sendStatus("STARTING");

        Notification notification =
            new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Fisch Auto Macro")
                .setContentText("Screen capture is active")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .build();

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                1,
                notification,
                android.content.pm.ServiceInfo
                    .FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            );
        } else {
            startForeground(1, notification);
        }

        int resultCode = intent.getIntExtra("resultCode", 0);

        Intent data;
        if (Build.VERSION.SDK_INT >= 33) {
            data = intent.getParcelableExtra("data", Intent.class);
        } else {
            data = intent.getParcelableExtra("data");
        }

        if (data == null) {
            sendStatus("ERROR");
            stopSelf();
            return START_NOT_STICKY;
        }

        MediaProjectionManager manager =
            (MediaProjectionManager) getSystemService(
                MEDIA_PROJECTION_SERVICE
            );

        try {
            mediaProjection =
                manager.getMediaProjection(resultCode, data);

            if (mediaProjection == null) {
                sendStatus("ERROR");
                stopSelf();
                return START_NOT_STICKY;
            }

            projectionCallback = new MediaProjection.Callback() {
                @Override
                public void onStop() {
                    sendStatus("STOPPED");
                    stopSelf();
                }
            };

            mediaProjection.registerCallback(projectionCallback, handler);

            startCapture();

        } catch (Exception e) {
            Log.e(TAG, "Capture error", e);
            sendStatus("ERROR");
            stopSelf();
        }

        return START_NOT_STICKY;
    }

    private void startCapture() {

        DisplayMetrics metrics = new DisplayMetrics();

        WindowManager wm =
            (WindowManager) getSystemService(WINDOW_SERVICE);

        wm.getDefaultDisplay().getRealMetrics(metrics);

        int width = metrics.widthPixels;
        int height = metrics.heightPixels;
        int density = metrics.densityDpi;

        imageReader = ImageReader.newInstance(
            width,
            height,
            PixelFormat.RGBA_8888,
            2
        );

        imageReader.setOnImageAvailableListener(reader -> {

            Image image = reader.acquireLatestImage();

            if (image != null) {
                try {
                    frameCount++;

                    if (!active) {
                        active = true;
                        sendStatus("ACTIVE");
                    }

                    if (frameCount % 30 == 0) {
                        analyzeImage(image);
                    }

                } catch (Exception e) {
                    Log.e(TAG, "Frame analysis error", e);
                } finally {
                    image.close();
                }
            }

        }, handler);

        virtualDisplay = mediaProjection.createVirtualDisplay(
            "FischScreenCapture",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader.getSurface(),
            null,
            handler
        );

        Log.i(TAG, "Capture initialized: " + width + "x" + height);
    }

    private void analyzeImage(Image image) {

        Image.Plane[] planes = image.getPlanes();

        if (planes == null || planes.length == 0) {
            return;
        }

        Image.Plane plane = planes[0];
        ByteBuffer buffer = plane.getBuffer();

        int rowStride = plane.getRowStride();
        int pixelStride = plane.getPixelStride();
        int base = buffer.position();

        int width = image.getWidth();
        int height = image.getHeight();

        long totalBrightness = 0;
        long centerBrightness = 0;

        int totalSamples = 0;
        int centerSamples = 0;

        for (int row = 0; row < SAMPLE_ROWS; row++) {

            int y = row * height / SAMPLE_ROWS;

            for (int col = 0; col < SAMPLE_COLS; col++) {

                int x = col * width / SAMPLE_COLS;

                int index = base + y * rowStride
                    + x * pixelStride;

                if (index < 0 || index + 2 >= buffer.limit()) {
                    continue;
                }

                int red = buffer.get(index) & 0xFF;
                int green = buffer.get(index + 1) & 0xFF;
                int blue = buffer.get(index + 2) & 0xFF;

                int brightness = (int) (
                    0.299 * red +
                    0.587 * green +
                    0.114 * blue
                );

                totalBrightness += brightness;
                totalSamples++;

                if (col >= 8 && col < 16 &&
                    row >= 5 && row < 9) {

                    centerBrightness += brightness;
                    centerSamples++;
                }
            }
        }

        if (totalSamples == 0) {
            return;
        }

        double average = (double) totalBrightness / totalSamples;

        double centerAverage = centerSamples > 0
            ? (double) centerBrightness / centerSamples
            : 0;

        Log.i(
            TAG,
            "Frames: " + frameCount +
            " | Average brightness: " + String.format("%.1f", average) +
            " | Center brightness: " + String.format("%.1f", centerAverage)
        );
    }

    @Override
    public void onDestroy() {

        sendStatus("STOPPED");

        if (virtualDisplay != null) {
            virtualDisplay.release();
            virtualDisplay = null;
        }

        if (imageReader != null) {
            imageReader.setOnImageAvailableListener(null, null);
            imageReader.close();
            imageReader = null;
        }

        if (mediaProjection != null) {
            if (projectionCallback != null) {
                mediaProjection.unregisterCallback(projectionCallback);
                projectionCallback = null;
            }

            mediaProjection.stop();
            mediaProjection = null;
        }

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
