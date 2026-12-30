package com.fisch.automacro;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.*;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(30, 30, 30, 30);
        layout.setBackgroundColor(Color.rgb(18, 22, 30));

        TextView title = new TextView(this);
        title.setText("FISCH AUTO MACRO");
        title.setTextSize(26);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);

        TextView status = new TextView(this);
        status.setText("STATUS: READY");
        status.setTextSize(18);
        status.setTextColor(Color.GREEN);
        status.setGravity(Gravity.CENTER);

        Button ready = new Button(this);
        ready.setText("READY");

        Button start = new Button(this);
        start.setText("START");

        Button stop = new Button(this);
        stop.setText("STOP");

        layout.addView(title);
        layout.addView(status);
        layout.addView(ready);
        layout.addView(start);
        layout.addView(stop);

        ready.setOnClickListener(v ->
            status.setText("STATUS: READY"));

        start.setOnClickListener(v ->
            status.setText("STATUS: STARTED"));

        stop.setOnClickListener(v ->
            status.setText("STATUS: STOPPED"));

        setContentView(layout);
    }
}
