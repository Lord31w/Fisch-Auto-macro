
package com.fisch.automacro;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.provider.Settings;
import android.net.Uri;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.Gravity;
import android.media.projection.MediaProjectionManager;

public class MainActivity extends Activity {

    private static final int SCREEN_CAPTURE_REQUEST = 1001;
    private MediaProjectionManager projectionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        projectionManager =
            (MediaProjectionManager) getSystemService(
                MEDIA_PROJECTION_SERVICE
            );

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(30, 30, 30, 30);

        TextView title = new TextView(this);
        title.setText("FISCH AUTO MACRO");
        title.setTextSize(24);

        Button overlay = new Button(this);
        overlay.setText("OPEN FLOATING PANEL");

        Button capture = new Button(this);
        capture.setText("ENABLE SCREEN CAPTURE");

        layout.addView(title);
        layout.addView(overlay);
        layout.addView(capture);

        overlay.setOnClickListener(v -> {
            if (Settings.canDrawOverlays(this)) {
                startService(new Intent(this, OverlayService.class));
            } else {
                Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
                );
                startActivity(intent);
            }
        });

        capture.setOnClickListener(v -> {
            Intent intent =
                projectionManager.createScreenCaptureIntent();
            startActivityForResult(
                intent,
                SCREEN_CAPTURE_REQUEST
            );
        });

        setContentView(layout);
    }

    @Override
    protected void onActivityResult(
        int requestCode,
        int resultCode,
        Intent data
    ) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == SCREEN_CAPTURE_REQUEST
                && resultCode == RESULT_OK
                && data != null) {

            Intent serviceIntent =
                new Intent(this, ScreenCaptureService.class);

            serviceIntent.putExtra("resultCode", resultCode);
            serviceIntent.putExtra("data", data);

            startForegroundService(serviceIntent);
        }
    }
}
