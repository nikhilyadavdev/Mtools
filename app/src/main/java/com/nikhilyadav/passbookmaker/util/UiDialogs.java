package com.nikhilyadav.passbookmaker.util;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

/** Builds and positions centered card dialogs using the custom app style. */
public final class UiDialogs {
    private UiDialogs() {
    }

    public static Dialog createCard(Activity activity, int layoutRes) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(layoutRes);
        dialog.setCanceledOnTouchOutside(true);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.55f);
        }
        return dialog;
    }

    public static void showCentered(Activity activity, Dialog dialog) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || dialog == null) {
            return;
        }
        try {
            dialog.show();
        } catch (Exception ignored) {
            return;
        }
        Window window = dialog.getWindow();
        if (window == null) return;
        DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        int sideMargin = Math.round(40f * dm.density);
        int maxWidth = Math.round(420f * dm.density);
        int width = Math.min(dm.widthPixels - sideMargin, maxWidth);
        if (width < Math.round(240f * dm.density)) width = dm.widthPixels - sideMargin;
        window.setLayout(Math.max(1, width), ViewGroup.LayoutParams.WRAP_CONTENT);
        window.setGravity(Gravity.CENTER);
    }
}
