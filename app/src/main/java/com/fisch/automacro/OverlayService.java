
package com.fisch.automacro;

import android.content.Context;
import android.app.Service;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.BroadcastReceiver;
import android.os.Build;
import android.os.IBinder;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class OverlayService extends Service {

    private WindowManager windowManager;
    private View panel;
    private TextView status;

    private final BroadcastReceiver statusReceiver =
        new BroadcastReceiver() {
            @Override
            public void onReceive(
                android.content.Context context,
                Intent intent
            ) {
                String value = intent.getStringExtra(
                    ScreenCaptureService.EXTRA_STATUS
                );

                if (value != null && status != null) {
                    status.setText("CAPTURE: " + value);
                }
            }
        };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();

        windowManager = (WindowManager)
            getSystemService(WINDOW_SERVICE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(12, 12, 12, 12);
        layout.setBackgroundColor(Color.rgb(25, 30, 40));

        TextView title = new TextView(this);
        title.setText("FISCH AUTO MACRO");
        title.setTextColor(Color.WHITE);
        title.setTextSize(17);

        status = new TextView(this);
        status.setText("CAPTURE: STOPPED");
        status.setTextColor(Color.YELLOW);

        Button ready = new Button(this);
        ready.setText("READY");

        Button start = new Button(this);
        start.setText("START");

        Button stop = new Button(this);
        stop.setText("STOP");

        Button close = new Button(this);
        close.setText("CLOSE");

        layout.addView(title);
        layout.addView(status);
        layout.addView(ready);
        layout.addView(start);
        layout.addView(stop);
        layout.addView(close);

        ready.setOnClickListener(v ->
            status.setText("STATUS: READY"));

        start.setOnClickListener(v ->
            status.setText("STATUS: STARTED"));

        stop.setOnClickListener(v ->
            status.setText("STATUS: STOPPED"));

        close.setOnClickListener(v -> stopSelf());

        title.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float touchX, touchY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                WindowManager.LayoutParams p =
                    (WindowManager.LayoutParams) panel.getLayoutParams();

                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    initialX = p.x;
                    initialY = p.y;
                    touchX = event.getRawX();
                    touchY = event.getRawY();
                    return true;
                }

                if (event.getAction() == MotionEvent.ACTION_MOVE) {
                    p.x = initialX + (int)(event.getRawX() - touchX);
                    p.y = initialY + (int)(event.getRawY() - touchY);
                    windowManager.updateViewLayout(panel, p);
                    return true;
                }

                return true;
            }
        });

        panel = layout;

        WindowManager.LayoutParams params =
            new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            );

        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 30;
        params.y = 150;

        windowManager.addView(panel, params);

        IntentFilter filter = new IntentFilter(
            ScreenCaptureService.ACTION_STATUS
        );

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(
                statusReceiver,
                filter,
                Context.RECEIVER_NOT_EXPORTED
            );
        } else {
            registerReceiver(statusReceiver, filter);
        }
    }

    @Override
    public void onDestroy() {
        try {
            unregisterReceiver(statusReceiver);
        } catch (Exception ignored) {
        }

        if (panel != null && windowManager != null) {
            windowManager.removeView(panel);
            panel = null;
        }

        super.onDestroy();
    }
}
