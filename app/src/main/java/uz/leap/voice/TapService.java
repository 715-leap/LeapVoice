package uz.leap.voice;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;

/** Нажимает на экран по координатам. Работает офлайн, права ADB не нужны. */
public class TapService extends AccessibilityService {
    static volatile TapService instance;

    @Override protected void onServiceConnected() { instance = this; }
    @Override public boolean onUnbind(Intent i) { instance = null; return super.onUnbind(i); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    /** true, если нажатие отправлено (это не значит, что экран его принял). */
    static boolean tap(int x, int y) {
        TapService s = instance;
        if (s == null) return false;
        Path p = new Path();
        p.moveTo(x, y);
        GestureDescription g = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 60)).build();
        return s.dispatchGesture(g, null, null);
    }
}
