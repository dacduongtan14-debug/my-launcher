package net.kdt.pojavlaunch.ml;

import android.app.Activity;
import android.os.Build;
import android.view.Display;
import android.view.Window;
import android.view.WindowManager;

/** Xin điện thoại chạy màn hình ở tần số quét cao nhất khi đang chơi. */
public final class HighRefreshRate {
    private HighRefreshRate() {}

    public static void apply(Activity activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return;
        Window window = activity.getWindow();
        WindowManager.LayoutParams params = window.getAttributes();
        params.preferredDisplayModeId =
                fastestMode(activity.getWindowManager().getDefaultDisplay()).getModeId();
        window.setAttributes(params);
    }

    /** Số Hz cao nhất mà màn hình có ở đúng độ phân giải đang dùng. */
    public static int maxHz(Activity activity) {
        Display display = activity.getWindowManager().getDefaultDisplay();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return Math.round(display.getRefreshRate());
        }
        return Math.round(fastestMode(display).getRefreshRate());
    }

    private static Display.Mode fastestMode(Display display) {
        Display.Mode current = display.getMode();
        Display.Mode best = current;
        for (Display.Mode mode : display.getSupportedModes()) {
            if (mode.getPhysicalWidth() == current.getPhysicalWidth()
                    && mode.getPhysicalHeight() == current.getPhysicalHeight()
                    && mode.getRefreshRate() > best.getRefreshRate()) {
                best = mode;
            }
        }
        return best;
    }
}
