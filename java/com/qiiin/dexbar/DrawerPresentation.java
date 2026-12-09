package com.qiiin.dexbar;

import android.app.Presentation;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Grid semua aplikasi, gaya app drawer DeX. Tanpa kolom pencarian (v1). */
class DrawerPresentation extends Presentation {

    private final BarService svc;
    private final Display display;
    private final List<BarService.AppInfo> apps;

    DrawerPresentation(BarService svc, Display d, List<BarService.AppInfo> apps) {
        super(svc, d);
        this.svc = svc;
        this.display = d;
        this.apps = apps;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Context c = getContext().createDisplayContext(display); // density ikut display DeX
        Window w = getWindow();
        if (w != null) {
            w.setGravity(Gravity.TOP);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
            w.setFlags(flags, flags);
        }

        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xF00B0E12);
        root.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.setOnClickListener(v -> dismiss());

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(BarService.px(c, 24), BarService.px(c, 18), BarService.px(c, 18), BarService.px(c, 8));
        TextView title = new TextView(c);
        title.setText("Aplikasi");
        title.setTextColor(BarService.FG);
        title.setTextSize(20);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = new TextView(c);
        close.setText("\u2715");
        close.setTextColor(BarService.FG);
        close.setTextSize(18);
        close.setPadding(BarService.px(c, 12), BarService.px(c, 6), BarService.px(c, 12), BarService.px(c, 6));
        close.setOnClickListener(v -> dismiss());
        head.addView(close);
        root.addView(head);

        ScrollView sc = new ScrollView(c);
        GridLayout grid = new GridLayout(c);
        grid.setColumnCount(6);
        grid.setPadding(BarService.px(c, 12), 0, BarService.px(c, 12), BarService.px(c, 70));
        for (BarService.AppInfo a : apps) {
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(a.icon);
            int px = BarService.px(c, 46);
            cell.addView(iv, new LinearLayout.LayoutParams(px, px));
            TextView lbl = new TextView(c);
            lbl.setText(a.label);
            lbl.setTextColor(BarService.FG);
            lbl.setTextSize(11);
            lbl.setGravity(Gravity.CENTER_HORIZONTAL);
            lbl.setMaxLines(1);
            lbl.setEllipsize(TextUtils.TruncateAt.END);
            cell.addView(lbl, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            cell.setOnClickListener(v -> {
                BarPresentation.launch(c, display, a);
                dismiss();
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(BarService.px(c, 6), BarService.px(c, 12), BarService.px(c, 6), BarService.px(c, 12));
            grid.addView(cell, lp);
        }
        sc.addView(grid);
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }
}
