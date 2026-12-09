package com.qiiin.dexbar;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Layar bantu: nyalakan/matikan bar. Bar sendiri digambar BarService di display DeX. */
public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int pad = BarService.px(this, 16);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(pad, pad, pad, pad);

        TextView t = new TextView(this);
        t.setText("DeX Bar\nBar bawah digambar di display DeX (bukan di laptop).\nJalankan lewat: adb shell am start-foreground-service -n com.qiiin.dexbar/.BarService");
        t.setTextSize(14);
        t.setPadding(0, 0, 0, pad);
        root.addView(t);

        Button on = new Button(this);
        on.setText("Mulai bar");
        on.setOnClickListener(v -> startForegroundService(new Intent(this, BarService.class)));
        root.addView(on);

        Button off = new Button(this);
        off.setText("Stop bar");
        off.setOnClickListener(v -> stopService(new Intent(this, BarService.class)));
        root.addView(off);

        setContentView(root);
    }
}
