package com.qiiin.dexbar;

import android.app.ActivityOptions;
import android.app.Presentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Bar bawah di dalam display DeX: tombol drawer, strip app, jam + baterai. */
class BarPresentation extends Presentation {

    final Display display;
    private final BarService svc;
    private final List<BarService.AppInfo> apps = new ArrayList<>();
    private final Map<String, BarService.AppInfo> byPkg = new HashMap<>();
    private final List<String> shownPkgs = new ArrayList<>();
    private final Handler h = new Handler(Looper.getMainLooper());
    private TextView clock, batt;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refreshStatus();
            h.postDelayed(this, 20000);
        }
    };

    BarPresentation(BarService svc, Display d) {
        super(svc, d);
        this.svc = svc;
        this.display = d;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Context c = getContext().createDisplayContext(display); // density ikut display DeX (240), bukan layar HP (420)
        Window w = getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, BarService.px(c, BarService.BAR_DP));
            // taskbar DeX asli (NAVIGATION_BAR_PANEL) menutupi strip terbawah -> geser bar kita ke atasnya
            android.view.WindowManager.LayoutParams lp = w.getAttributes();
            lp.y = BarService.px(c, BarService.BAR_DP);
            w.setAttributes(lp);
            int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
            w.setFlags(flags, flags);
        }

        apps.addAll(BarService.loadApps(c));
        for (BarService.AppInfo a : apps) byPkg.put(a.pkg, a);

        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setBackgroundColor(BarService.BG);
        root.setPadding(BarService.px(c, 4), 0, BarService.px(c, 130), 0); // kanan: kasih ruang cluster status DeX
        root.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        BarService.DotGrid dots = new BarService.DotGrid(c);
        dots.setLayoutParams(new LinearLayout.LayoutParams(BarService.px(c, 20), BarService.px(c, 20)));
        dots.setOnClickListener(v -> openDrawer());
        root.addView(dots);

        View sep = new View(c);
        sep.setBackgroundColor(0x40FFFFFF);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(Math.max(1, BarService.px(c, 1)),
                BarService.px(c, 18));
        sp.setMargins(BarService.px(c, 8), 0, BarService.px(c, 8), 0);
        sep.setLayoutParams(sp);
        root.addView(sep);

        // kluster kiri ala DeX: search, recents, home, back
        addIcon(c, root, 3, () -> openDrawer());
        addIcon(c, root, 2, () -> navKey(2));
        addIcon(c, root, 1, () -> navKey(1));
        addIcon(c, root, 0, () -> navKey(0));

        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(c);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        hs.addView(strip);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        hlp.setMargins(BarService.px(c, 10), 0, 0, 0);
        root.addView(hs, hlp);

        fillStrip(c, strip);

        batt = new TextView(c);
        batt.setTextColor(BarService.FG);
        batt.setTextSize(11);
        clock = new TextView(c);
        clock.setTextColor(BarService.FG);
        clock.setTextSize(11);
        clock.setPadding(BarService.px(c, 8), 0, BarService.px(c, 8), 0);
        root.addView(batt);
        root.addView(clock);

        setContentView(root);
        h.post(tick);
    }

    private void addIcon(Context c, LinearLayout root, int kind, Runnable onClick) {
        BarService.NavIcon v = new BarService.NavIcon(c, kind);
        int px = BarService.px(c, 20);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px, px);
        lp.setMargins(BarService.px(c, 8), 0, 0, 0);
        v.setLayoutParams(lp);
        v.setOnClickListener(x -> onClick.run());
        root.addView(v);
    }

    private void fillStrip(Context c, LinearLayout strip) {
        List<BarService.AppInfo> chosen = new ArrayList<>();
        for (String p : BarService.PINNED) {
            BarService.AppInfo a = byPkg.get(p);
            if (a != null) chosen.add(a);
        }
        for (BarService.AppInfo a : apps) {
            if (chosen.size() >= 10) break;
            if (!chosen.contains(a)) chosen.add(a);
        }
        for (BarService.AppInfo a : chosen) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(a.icon);
            int px = BarService.px(c, 26);
            iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
            iv.setPadding(BarService.px(c, 2), BarService.px(c, 2), BarService.px(c, 2), BarService.px(c, 2));
            iv.setOnClickListener(v -> {
                shownPkgs.remove(a.pkg);
                shownPkgs.add(0, a.pkg);
                launch(c, display, a);
            });
            strip.addView(iv);
        }
    }

    private void openDrawer() {
        try {
            new DrawerPresentation(svc, display, apps).show();
        } catch (Throwable ignored) {
        }
    }

    /** Tombol nav: butuh root (Magisk) supaya bisa `input -d <display> keyevent`. */
    private void navKey(int kind) {
        int code = kind == 0 ? 4 : kind == 1 ? 3 : 187; // back / home / recents
        try {
            Runtime.getRuntime().exec(new String[]{"su", "-c",
                    "input -d " + display.getDisplayId() + " keyevent " + code});
        } catch (Throwable ignored) {
        }
    }

    private void refreshStatus() {
        SimpleDateFormat f = new SimpleDateFormat("HH:mm  EEE MM/dd", Locale.US);
        clock.setText(f.format(new Date()));
        int pct = BarService.batteryPct(svc);
        batt.setText(pct < 0 ? "--" : pct + "%");
    }

    @Override
    public void onDetachedFromWindow() {
        h.removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    /** Buka app sebagai jendela freeform di display DeX. */
    static void launch(Context c, Display d, BarService.AppInfo a) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        i.setClassName(a.pkg, a.act);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
        ActivityOptions o = ActivityOptions.makeBasic();
        int w = d.getWidth(), h = d.getHeight();
        try {
            o.setLaunchDisplayId(d.getDisplayId());
            o.setLaunchBounds(new Rect(w / 12, BarService.px(c, 24), w - w / 12,
                    h - BarService.px(c, BarService.BAR_DP) - BarService.px(c, 12)));
            try { // setLaunchWindowingMode = hidden API; reflection, kalau diblokir ya sudah
                ActivityOptions.class.getMethod("setLaunchWindowingMode", int.class).invoke(o, 5);
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
        try {
            c.startActivity(i, o.toBundle());
        } catch (Throwable ignored) {
        }
    }
}
