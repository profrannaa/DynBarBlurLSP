package com.ranna.dynbarblur;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewParent;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Dynamic Bar Blur (XOS 17, SystemUI 17.00.00.245).
 * Semua pill (template common/capsule) dirender oleh kelas
 * com.transsion.atomiccore.entrysdk.* di dalam SystemUI.
 */
public class Hook implements IXposedHookLoadPackage {
    static final String TAG = "[DynBarBlur] ";
    static final String PREFIX = "com.transsion.atomiccore.entrysdk";
    static final int BLUR_RADIUS = 70;          // px, makin besar makin blur
    static final int TINT = 0x99000000;         // hitam alpha ~60%
    static final boolean DEBUG = true;          // log hierarki view ke LSPosed log

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpp) {
        if (!"com.android.systemui".equals(lpp.packageName)) return;
        XposedBridge.log(TAG + "loaded in SystemUI");
        try {
            XposedHelpers.findAndHookMethod(View.class, "onAttachedToWindow", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    View v = (View) param.thisObject;
                    if (!v.getClass().getName().startsWith(PREFIX)) return;
                    try { handle(v); } catch (Throwable t) { XposedBridge.log(TAG + "err " + t); }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "hook fail " + t);
        }
    }

    private void handle(final View v) {
        if (DEBUG) dump(v);
        // cari view berlatar (diri sendiri atau induk terdekat) yang menggambar pill
        View target = null;
        View cur = v;
        for (int i = 0; i < 6 && cur != null; i++) {
            Drawable bg = cur.getBackground();
            if (bg != null) {
                if (bg.getClass().getName().contains("BackgroundBlurDrawable")) return; // sudah
                target = cur;
                break;
            }
            ViewParent p = cur.getParent();
            cur = (p instanceof View) ? (View) p : null;
        }
        if (target == null) { if (DEBUG) XposedBridge.log(TAG + "no background found"); return; }
        apply(target);
    }

    private void apply(final View t) {
        Object vri = XposedHelpers.callMethod(t, "getViewRootImpl");
        if (vri == null) return;
        float orig = 0f;
        Drawable old = t.getBackground();
        if (old instanceof GradientDrawable) {
            try { orig = ((GradientDrawable) old).getCornerRadius(); } catch (Throwable ignored) {}
        }
        final float radius = orig;
        Object blur = XposedHelpers.callMethod(vri, "createBackgroundBlurDrawable");
        XposedHelpers.callMethod(blur, "setBlurRadius", BLUR_RADIUS);
        XposedHelpers.callMethod(blur, "setColor", TINT);
        XposedHelpers.callMethod(blur, "setCornerRadius", radius > 0 ? radius : t.getHeight() * 0.4f);
        t.setBackground((Drawable) blur);
        final Object b = blur;
        t.addOnLayoutChangeListener((view, l, tp, r, bt, ol, ot, or, ob) -> {
            if (radius <= 0) {
                try { XposedHelpers.callMethod(b, "setCornerRadius", (bt - tp) * 0.4f); } catch (Throwable ignored) {}
            }
        });
        XposedBridge.log(TAG + "blur applied on " + t.getClass().getName() + " radius=" + radius);
    }

    private void dump(View v) {
        StringBuilder sb = new StringBuilder(TAG + "attach: ");
        View cur = v;
        for (int i = 0; i < 8 && cur != null; i++) {
            Drawable bg = cur.getBackground();
            sb.append("\n  [").append(i).append("] ").append(cur.getClass().getName())
              .append(" ").append(cur.getWidth()).append("x").append(cur.getHeight())
              .append(" bg=").append(bg == null ? "null" : bg.getClass().getName());
            ViewParent p = cur.getParent();
            cur = (p instanceof View) ? (View) p : null;
        }
        XposedBridge.log(sb.toString());
    }
}
