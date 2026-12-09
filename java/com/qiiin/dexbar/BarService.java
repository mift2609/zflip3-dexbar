package com.qiiin.dexbar;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Presentation;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.hardware.display.DisplayManager;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Bar ala taskbar DeX yang digambar DI DALAM display DeX (bukan di laptop).
 * Dipasang sebagai overlap window (Presentation) pada tiap display sekunder
 * yang layak jadi display desktop (<= kondisi sekarang: > 1000 px lebar).
 */
public class BarService extends Service implements DisplayManager.DisplayListener {

    static final int BAR_DP = 38;      // tinggi bar: DeX asli 56 px @240dpi ~ 37dp
    static final int BG = 0xF20E1116;  // latar bar
    static final int FG = 0xFFE6E9EF;

    static final String[] PINNED = {
            "com.android.dialer", "com.samsung.android.dialer", "com.samsung.android.messaging",
            "com.sec.android.app.camera", "com.android.chrome", "com.sec.android.gallery3d",
            "com.android.settings", "com.sec.android.app.myfiles",
    };

    private DisplayManager dm;
    private final List<Presentation> shown = new ArrayList<>();
    private final List<BarService.AppInfo> recents = new ArrayList<>();

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("bar", "DeX Bar", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "bar")
                .setContentTitle("DeX Bar")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .build();
        startForeground(1, n);

        dm = (DisplayManager) getSystemService(DISPLAY_SERVICE);
        dm.registerDisplayListener(this, null);
        attachAll();
    }

    @Override
    public void onDestroy() {
        if (dm != null) dm.unregisterDisplayListener(this);
        for (Presentation p : shown) {
            try { p.dismiss(); } catch (Throwable ignored) {}
        }
        shown.clear();
        super.onDestroy();
    }

    // ---------- display plumbing ----------

    private void attachAll() {
        for (Display d : dm.getDisplays()) attach(d);
    }

    private static boolean isDeskDisplay(Display d) {
        return d.getDisplayId() != Display.DEFAULT_DISPLAY && d.getWidth() >= 1000;
    }

    private void attach(Display d) {
        if (!isDeskDisplay(d)) return;
        for (Presentation p : shown) {
            if ((((BarPresentation) p).display).getDisplayId() == d.getDisplayId()) return;
        }
        BarPresentation bar = new BarPresentation(this, d);
        try {
            bar.show();
            shown.add(bar);
        } catch (Throwable t) {
            // display hilang saat dipasang - listener akan mencoba lagi
        }
    }

    @Override
    public void onDisplayAdded(int id) {
        Display d = dm.getDisplay(id);
        if (d != null) attach(d);
    }

    @Override
    public void onDisplayRemoved(int id) {
        for (int i = shown.size() - 1; i >= 0; i--) {
            BarPresentation p = (BarPresentation) shown.get(i);
            if (p.display.getDisplayId() == id) {
                try { p.dismiss(); } catch (Throwable ignored) {}
                shown.remove(i);
            }
        }
    }

    @Override
    public void onDisplayChanged(int id) {
        onDisplayRemoved(id);
        Display d = dm.getDisplay(id);
        if (d != null) attach(d);
    }

    // ---------- helpers ----------

    static int px(Context c, int dp) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, c.getResources().getDisplayMetrics());
    }

    static int batteryPct(Context c) {
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return -1;
        int lvl = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int sc = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        return sc <= 0 || lvl < 0 ? -1 : lvl * 100 / sc;
    }

    static List<AppInfo> loadApps(Context c) {
        PackageManager pm = c.getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(i, 0);
        List<AppInfo> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo r : found) {
            String p = r.activityInfo.packageName;
            if (p.equals(c.getPackageName()) || !seen.add(p)) continue;
            AppInfo a = new AppInfo();
            a.pkg = p;
            a.act = r.activityInfo.name;
            a.label = String.valueOf(r.loadLabel(pm));
            a.icon = r.loadIcon(pm);
            out.add(a);
        }
        out.sort((x, y) -> x.label.compareToIgnoreCase(y.label));
        return out;
    }

    static class AppInfo {
        String pkg, act, label;
        Drawable icon;
    }

    /** 9 titik ala tombol app drawer DeX. */
    static class DotGrid extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        DotGrid(Context c) {
            super(c);
            paint.setColor(FG);
        }

        @Override
        protected void onDraw(Canvas cv) {
            float r = Math.min(getWidth(), getHeight()) / 26f;
            float step = r * 4f;
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            for (int y = -1; y <= 1; y++)
                for (int x = -1; x <= 1; x++)
                    cv.drawCircle(cx + x * step, cy + y * step, r, paint);
        }
    }

    /** Ikon ala DeX: 0 = back (chevron), 1 = home (bulat), 2 = recents (garis), 3 = search (kaca). */
    static class NavIcon extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int kind;

        NavIcon(Context c, int kind) {
            super(c);
            this.kind = kind;
            paint.setColor(FG);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(Canvas cv) {
            float s = Math.min(getWidth(), getHeight());
            paint.setStrokeWidth(Math.max(2f, s / 12f));
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float r = s * 0.26f;
            android.graphics.Path p = new android.graphics.Path();
            switch (kind) {
                case 0: // back: chevron ke kiri
                    p.moveTo(cx + r * 0.6f, cy - r);
                    p.lineTo(cx - r * 0.6f, cy);
                    p.lineTo(cx + r * 0.6f, cy + r);
                    cv.drawPath(p, paint);
                    break;
                case 1: // home: bulat
                    cv.drawCircle(cx, cy, r, paint);
                    break;
                case 2: // recents: tiga garis
                    for (int i = -1; i <= 1; i++) {
                        cv.drawLine(cx - r, cy + i * r, cx + r, cy + i * r, paint);
                    }
                    break;
                default: { // search: kaca pembesar
                    float rr = r * 0.75f;
                    cv.drawCircle(cx - r * 0.15f, cy - r * 0.15f, rr, paint);
                    cv.drawLine(cx - r * 0.15f + rr * 0.7f, cy - r * 0.15f + rr * 0.7f,
                            cx + r, cy + r, paint);
                    break;
                }
            }
        }
    }
}
