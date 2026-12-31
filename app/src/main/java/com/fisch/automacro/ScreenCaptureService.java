package com.fisch.automacro;

import android.app.*;
import android.content.*;
import android.media.projection.*;
import android.os.*;

public class ScreenCaptureService extends Service {

    private MediaProjection mediaProjection;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        int resultCode = intent.getIntExtra("resultCode", 0);
        Intent data = intent.getParcelableExtra("data");

        MediaProjectionManager manager =
            (MediaProjectionManager) getSystemService(
                Context.MEDIA_PROJECTION_SERVICE
            );

        if (data == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        mediaProjection =
            manager.getMediaProjection(resultCode, data);

        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        if (mediaProjection != null) {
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
