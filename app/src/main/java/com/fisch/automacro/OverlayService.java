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
    private View miniView;

    private TextView status;
    private TextView metrics;

    private WindowManager.LayoutParams params;

    private boolean minimized = false;

    private final BroadcastReceiver statusReceiver =
        new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {

                String action = intent.getAction();

                if (ScreenCaptureService.ACTION_STATUS.equals(action)) {

                    String value = intent.getStringExtra(
                        ScreenCaptureService.EXTRA_STATUS
                    );

                    if (value != null && status != null) {
                        status.setText("CAPTURE: " + value);
                    }
                }

                if ("com.fisch.automacro.ANALYSIS_UPDATE".equals(action)) {

                    String value = intent.getStringExtra("analysis");

                    if (value != null && metrics != null) {
                        metrics.setText(value);
                    }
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

        createPanel();
        createMiniView();

        params = new WindowManager.LayoutParams(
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

        IntentFilter filter = new IntentFilter();
        filter.addAction(ScreenCaptureService.ACTION_STATUS);
        filter.addAction("com.fisch.automacro.ANALYSIS_UPDATE");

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

    private void createPanel() {

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(12, 8, 12, 8);
        layout.setBackgroundColor(Color.rgb(25, 30, 40));

        TextView title = new TextView(this);
        title.setText("FISCH AUTO MACRO");
        title.setTextColor(Color.WHITE);
        title.setTextSize(17);
        title.setPadding(4, 6, 4, 10);

        status = new TextView(this);
        status.setText("CAPTURE: STOPPED");
        status.setTextColor(Color.YELLOW);
        status.setTextSize(13);

        metrics = new TextView(this);
        metrics.setText("FRAMES: 0\nBRIGHTNESS: --");
        metrics.setTextColor(Color.WHITE);
        metrics.setTextSize(12);
        metrics.setPadding(0, 8, 0, 8);

        Button ready = new Button(this);
        ready.setText("READY");

        Button start = new Button(this);
        start.setText("START");

        Button stop = new Button(this);
        stop.setText("STOP");

        Button minimize = new Button(this);
        minimize.setText("MINIMIZE");

        Button close = new Button(this);
        close.setText("CLOSE");

        layout.addView(title);
        layout.addView(status);
        layout.addView(metrics);
        layout.addView(ready);
        layout.addView(start);
        layout.addView(stop);
        layout.addView(minimize);
        layout.addView(close);

        ready.setOnClickListener(v ->
            status.setText("STATUS: READY"));

        start.setOnClickListener(v ->
            status.setText("STATUS: STARTED"));

        stop.setOnClickListener(v ->
            status.setText("STATUS: STOPPED"));

        minimize.setOnClickListener(v -> showMini());

        close.setOnClickListener(v -> stopSelf());

        setDragListener(title);

        panel = layout;
    }

    private void createMiniView() {

        TextView mini = new TextView(this);
        mini.setText("F");
        mini.setTextColor(Color.WHITE);
        mini.setTextSize(20);
        mini.setGravity(Gravity.CENTER);
        mini.setBackgroundColor(Color.rgb(25, 100, 180));
        mini.setPadding(18, 12, 18, 12);

        mini.setOnClickListener(v -> showFull());

        setDragListener(mini);

        miniView = mini;
    }

    private void setDragListener(View view) {

        view.setOnTouchListener(new View.OnTouchListener() {

            private int initialX;
            private int initialY;
            private float touchX;
            private float touchY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {

                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    initialX = params.x;
                    initialY = params.y;
                    touchX = event.getRawX();
                    touchY = event.getRawY();
                    return false;
                }

                if (event.getAction() == MotionEvent.ACTION_MOVE) {
                    params.x = initialX +
                        (int)(event.getRawX() - touchX);

                    params.y = initialY +
                        (int)(event.getRawY() - touchY);

                    if (panel.getParent() != null ||
                        miniView.getParent() != null) {

                        View current = minimized ? miniView : panel;
                        windowManager.updateViewLayout(current, params);
                    }

                    return true;
                }

                return false;
            }
        });
    }

    private void showMini() {

        if (panel.getParent() != null) {
            windowManager.removeView(panel);
        }

        minimized = true;
        windowManager.addView(miniView, params);
    }

    private void showFull() {

        if (miniView.getParent() != null) {
            windowManager.removeView(miniView);
        }

        minimized = false;
        windowManager.addView(panel, params);
    }

    @Override
    public void onDestroy() {

        try {
            unregisterReceiver(statusReceiver);
        } catch (Exception ignored) {
        }

        if (panel != null && panel.getParent() != null) {
            windowManager.removeView(panel);
        }

        if (miniView != null && miniView.getParent() != null) {
            windowManager.removeView(miniView);
        }

        super.onDestroy();
    }
}
