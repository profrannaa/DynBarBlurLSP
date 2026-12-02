package com.ranna.dynbarblur;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

import java.util.Map;
import java.util.WeakHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Dynamic Bar Blur v2 (XOS 17).
 * Target (dari log): island.plugin.ui.capsule.* (pill kecil) dan
 * island.plugin.ui.card.* (pill besar 1080x300).
 */
public class Hook implements IXposedHookLoadPackage {
    static final String TAG = "[DynBarBlur] ";
    static final int BLUR_RADIUS = 70;
    static final int TINT = 0x99000000;
    static final boolean DEBUG = true;

    final Map<View, Boolean> done = new WeakHashMap<>();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpp) {
        if (!"com.android.systemui".equals(lpp.packageName)) return;
        XposedBridge.log(TAG + "v2 loaded in SystemUI");
        try {
            XposedHelpers.findAndHookMethod(View.class, "onAttachedToWindow", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    View v = (View) param.thisObject;
                    String cn = v.getClass().getName();
                    boolean card = cn.contains("island.plugin.ui.card.");
                    boolean cap = cn.contains("island.plugin.ui.capsule.");
                    if (!card && !cap) return;
                    if (done.containsKey(v)) return;
                    done.put(v, true);
                    try {
                        if (cap) applyCapsule(v); else applyCard(v);
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "err " + t);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "hook fail " + t);
        }
    }

    private Object newBlur(View v, float radius) {
        Object vri = XposedHelpers.callMethod(v, "getViewRootImpl");
        if (vri == null) return null;
        Object b = XposedHelpers.callMethod(vri, "createBackgroundBlurDrawable");
        XposedHelpers.callMethod(b, "setBlurRadius", BLUR_RADIUS);
        XposedHelpers.callMethod(b, "setColor", TINT);
        XposedHelpers.callMethod(b, "setCornerRadius", radius);
        return b;
    }

    /** pill kecil: ganti background ColorDrawable-nya */
    private void applyCapsule(final View v) {
        final Object b = newBlur(v, v.getHeight() * 0.5f);
        if (b == null) return;
        v.setBackground((Drawable) b);
        v.addOnLayoutChangeListener((view, l, t, r, bt, ol, ot, or, ob) -> {
            try { XposedHelpers.callMethod(b, "setCornerRadius", (bt - t) * 0.5f); } catch (Throwable ignored) {}
        });
        XposedBridge.log(TAG + "capsule blur on " + v.getClass().getName());
    }

    /** pill besar: view 1080x300, pill sebenarnya lebih kecil -> pakai inset */
    private void applyCard(final View v) {
        v.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            boolean ok = false;
            @Override
            public void onLayoutChange(View view, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                int w = r - l, h = b - t;
                if (ok || w <= 0 || h <= 0) return;
                ok = true;
                try {
                    if (DEBUG) dumpTree(view, 0);
                    int insH = Math.round(w * 0.035f);
                    int insV = Math.round(h * 0.09f);
                    float radius = (h - 2 * insV) * 0.4f;
                    Object blur = newBlur(view, radius);
                    if (blur == null) return;
                    view.setBackground(new InsetDrawable((Drawable) blur, insH, insV, insH, insV));
                    XposedBridge.log(TAG + "card blur on " + view.getClass().getName()
                            + " " + w + "x" + h + " inset=" + insH + "," + insV);
                } catch (Throwable e) {
                    XposedBridge.log(TAG + "card err " + e);
                }
            }
        });
    }

    private void dumpTree(View v, int depth) {
        if (depth > 4) return;
        Drawable bg = v.getBackground();
        StringBuilder sb = new StringBuilder(TAG + "tree ");
        for (int i = 0; i < depth; i++) sb.append("  ");
        sb.append(v.getClass().getName()).append(" [")
          .append(v.getLeft()).append(",").append(v.getTop()).append(",")
          .append(v.getRight()).append(",").append(v.getBottom()).append("] bg=")
          .append(bg == null ? "null" : bg.getClass().getName());
        if (bg instanceof GradientDrawable) {
            try { sb.append(" r=").append(((GradientDrawable) bg).getCornerRadius()); } catch (Throwable ignored) {}
        }
        XposedBridge.log(sb.toString());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount() && i < 12; i++) dumpTree(g.getChildAt(i), depth + 1);
        }
    }
}
