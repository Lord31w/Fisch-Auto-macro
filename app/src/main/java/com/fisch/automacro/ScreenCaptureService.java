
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
import java.util.Locale;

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

    private static final int GRID_W = 96;
    private static final int GRID_H = 54;
    private static final int EDGE_THRESHOLD = 45;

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

    private void sendAnalysis(String value) {
        Intent intent = new Intent(
            "com.fisch.automacro.ANALYSIS_UPDATE"
        );

        intent.setPackage(getPackageName());
        intent.putExtra("analysis", value);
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

                    );
                    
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

        int[][] gray = new int[GRID_H][GRID_W];

        long totalBrightness = 0;
        int samples = 0;

        for (int y = 0; y < GRID_H; y++) {
            int sourceY = y * height / GRID_H;

            for (int x = 0; x < GRID_W; x++) {
                int sourceX = x * width / GRID_W;

                int index = base + sourceY * rowStride
                    + sourceX * pixelStride;

                if (index < 0 || index + 2 >= buffer.limit()) {
                    continue;
                }

                int red = buffer.get(index) & 0xFF;
                int green = buffer.get(index + 1) & 0xFF;
                int blue = buffer.get(index + 2) & 0xFF;

                int value = (int) (
                    0.299 * red +
                    0.587 * green +
                    0.114 * blue
                );

                gray[y][x] = value;
                totalBrightness += value;
                samples++;
            }
        }

        if (samples == 0) {
            return;
        }

        boolean[][] horizontal = new boolean[GRID_H][GRID_W];
        boolean[][] vertical = new boolean[GRID_H][GRID_W];

        int edgePixels = 0;

        for (int y = 1; y < GRID_H - 1; y++) {
            for (int x = 1; x < GRID_W - 1; x++) {

                int horizontalDiff = Math.abs(
                    gray[y + 1][x] - gray[y - 1][x]
                );

                int verticalDiff = Math.abs(
                    gray[y][x + 1] - gray[y][x - 1]
                );

                if (horizontalDiff > EDGE_THRESHOLD) {
                    horizontal[y][x] = true;
                    edgePixels++;
                }

                if (verticalDiff > EDGE_THRESHOLD) {
                    vertical[y][x] = true;
                    edgePixels++;
                }
            }
        }

        int horizontalLines = countHorizontalLines(horizontal);
        int verticalLines = countVerticalLines(vertical);

        double brightness = (double) totalBrightness / samples;

        String result = String.format(
            Locale.US,
            "FRAMES: %d\n" +
            "BRIGHTNESS: %.1f\n" +
            "EDGES: %d\n" +
            "H-LINES: %d\n" +
            "V-LINES: %d",
            frameCount,
            brightness,
            edgePixels,
            horizontalLines,
            verticalLines
        );

        sendAnalysis(result);
        Log.i(TAG, result)
    

private String findBar(boolean[][] edges) {

    int[] rowCount = new int[GRID_H];

    for (int y = 0; y < GRID_H; y++) {
        for (int x = 0; x < GRID_W; x++) {
            if (edges[y][x]) rowCount[y]++;
        }
    }

    int bestScore = 0;
    int bestTop = -1;
    int bestBottom = -1;

    for (int a = 0; a < GRID_H; a++) {
        for (int b = a + 2; b < Math.min(GRID_H, a + 13); b++) {

            if (rowCount[a] < 8 || rowCount[b] < 8) continue;

            int score = rowCount[a] + rowCount[b];

            if (score > bestScore) {
                bestScore = score;
                bestTop = a;
                bestBottom = b;
            }
        }
    }

    if (bestTop == -1) return "NOT FOUND";

    return "Y:" + bestTop + "-" + bestBottom
        + " SCORE:" + bestScore;
}

private String findObjects(
    boolean[][] horizontal,
    boolean[][] vertical
) {

    boolean[][] visited = new boolean[GRID_H][GRID_W];

    int[] qx = new int[GRID_W * GRID_H];
    int[] qy = new int[GRID_W * GRID_H];

    int objectCount = 0;
    String result = "OBJECTS:";

    for (int y = 0; y < GRID_H; y++) {
        for (int x = 0; x < GRID_W; x++) {

            if (visited[y][x]) continue;
            if (!horizontal[y][x] && !vertical[y][x]) continue;

            int head = 0;
            int tail = 0;

            qx[tail] = x;
            qy[tail] = y;
            tail++;

            visited[y][x] = true;

            int minX = x, maxX = x;
            int minY = y, maxY = y;
            int area = 0;

            while (head < tail) {

                int cx = qx[head];
                int cy = qy[head];
                head++;

                area++;

                minX = Math.min(minX, cx);
                maxX = Math.max(maxX, cx);
                minY = Math.min(minY, cy);
                maxY = Math.max(maxY, cy);

                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {

                        int nx = cx + dx;
                        int ny = cy + dy;

                        if (nx < 0 || ny < 0 ||
                            nx >= GRID_W || ny >= GRID_H) continue;

                        if (visited[ny][nx]) continue;

                        if (!horizontal[ny][nx] &&
                            !vertical[ny][nx]) continue;

                        visited[ny][nx] = true;

                        if (tail < qx.length) {
                            qx[tail] = nx;
                            qy[tail] = ny;
                            tail++;
                        }
                    }
                }
            }

            if (area >= 5) {
                objectCount++;

                if (objectCount <= 4) {
                    result += " [" + objectCount +
                        " X:" + minX + "-" + maxX +
                        " Y:" + minY + "-" + maxY +
                        " A:" + area + "]";
                }
            }
        }
    }

    if (objectCount == 0) return "OBJECTS: NONE";

    return result + " TOTAL:" + objectCount;
}

private String findBar(boolean[][] edges) {

    int[] rowCount = new int[GRID_H];

    for (int y = 0; y < GRID_H; y++) {
        for (int x = 0; x < GRID_W; x++) {
            if (edges[y][x]) rowCount[y]++;
        }
    }

    int bestScore = 0;
    int bestTop = -1;
    int bestBottom = -1;

    for (int a = 0; a < GRID_H; a++) {
        for (int b = a + 2; b < Math.min(GRID_H, a + 13); b++) {

            if (rowCount[a] < 8 || rowCount[b] < 8) continue;

            int score = rowCount[a] + rowCount[b];

            if (score > bestScore) {
                bestScore = score;
                bestTop = a;
                bestBottom = b;
            }
        }
    }

    if (bestTop == -1) return "NOT FOUND";

    return "Y:" + bestTop + "-" + bestBottom
        + " SCORE:" + bestScore;
}

private String findObjects(
    boolean[][] horizontal,
    boolean[][] vertical
) {

    boolean[][] visited = new boolean[GRID_H][GRID_W];

    int[] qx = new int[GRID_W * GRID_H];
    int[] qy = new int[GRID_W * GRID_H];

    int objectCount = 0;
    String result = "OBJECTS:";

    for (int y = 0; y < GRID_H; y++) {
        for (int x = 0; x < GRID_W; x++) {

            if (visited[y][x]) continue;
            if (!horizontal[y][x] && !vertical[y][x]) continue;

            int head = 0;
            int tail = 0;

            qx[tail] = x;
            qy[tail] = y;
            tail++;

            visited[y][x] = true;

            int minX = x, maxX = x;
            int minY = y, maxY = y;
            int area = 0;

            while (head < tail) {

                int cx = qx[head];
                int cy = qy[head];
                head++;

                area++;

                minX = Math.min(minX, cx);
                maxX = Math.max(maxX, cx);
                minY = Math.min(minY, cy);
                maxY = Math.max(maxY, cy);

                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {

                        int nx = cx + dx;
                        int ny = cy + dy;

                        if (nx < 0 || ny < 0 ||
                            nx >= GRID_W || ny >= GRID_H) continue;

                        if (visited[ny][nx]) continue;

                        if (!horizontal[ny][nx] &&
                            !vertical[ny][nx]) continue;

                        visited[ny][nx] = true;

                        if (tail < qx.length) {
                            qx[tail] = nx;
                            qy[tail] = ny;
                            tail++;
                        }
                    }
                }
            }

            if (area >= 5) {
                objectCount++;

                if (objectCount <= 4) {
                    result += " [" + objectCount +
                        " X:" + minX + "-" + maxX +
                        " Y:" + minY + "-" + maxY +
                        " A:" + area + "]";
                }
            }
        }
    }

    if (objectCount == 0) return "OBJECTS: NONE";

    return result + " TOTAL:" + objectCount;
}

    private int countHorizontalLines(boolean[][] edges) {

        int count = 0;

        for (int y = 0; y < GRID_H; y++) {

            int run = 0;

            for (int x = 0; x < GRID_W; x++) {

                if (edges[y][x]) {
                    run++;
                } else {
                    if (run >= 10) {
                        count++;
                    }
                    run = 0;
                }
            }

            if (run >= 10) {
                count++;
            }
        }

        return count;
    }

    private int countVerticalLines(boolean[][] edges) {

        int count = 0;

        for (int x = 0; x < GRID_W; x++) {

            int run = 0;

            for (int y = 0; y < GRID_H; y++) {

                if (edges[y][x]) {
                    run++;
                } else {
                    if (run >= 8) {
                        count++;
                    }
                    run = 0;
                }
            }

            if (run >= 8) {
                count++;
            }
        }

        return count;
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
