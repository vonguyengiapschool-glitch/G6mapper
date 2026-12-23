package vn.g6mapper;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MapperService extends AccessibilityService {
    private static final long FRAME_MS = 30;

    private static class Finger {
        GestureDescription.StrokeDescription stroke;
        float x, y;
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, Finger> fingers = new HashMap<>();
    private final Runnable tick = this::tick;
    private WindowManager windows;
    private List<Binding> bindings;
    private Engine engine;
    private EditorView editor;
    private Button bubble;
    private boolean running, paused;

    @Override protected void onServiceConnected() {
        windows = (WindowManager) getSystemService(WINDOW_SERVICE);
        bindings = Store.load(this);
        engine = new Engine(bindings);
        if (Build.VERSION.SDK_INT >= 34) { // cần analog chỉ đọc được từ Android 14
            AccessibilityServiceInfo info = getServiceInfo();
            info.setMotionEventSources(InputDevice.SOURCE_JOYSTICK);
            setServiceInfo(info);
        }
        showBubble();
    }

    private WindowManager.LayoutParams params(int size) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(size, size,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return p;
    }

    private void showBubble() {
        bubble = new Button(this);
        bubble.setText("G6");
        bubble.setAlpha(0.6f);
        bubble.setOnClickListener(v -> openEditor());
        bubble.setOnLongClickListener(v -> {
            paused = !paused;
            stopAll();
            bubble.setText(paused ? "TẮT" : "G6");
            return true;
        });
        WindowManager.LayoutParams p = params(WindowManager.LayoutParams.WRAP_CONTENT);
        p.gravity = android.view.Gravity.TOP | android.view.Gravity.START;
        windows.addView(bubble, p);
    }

    private void openEditor() {
        stopAll();
        windows.removeView(bubble);
        editor = new EditorView(this, bindings, () -> {
            windows.removeView(editor);
            editor = null;
            Store.save(this, bindings);
            showBubble();
        });
        windows.addView(editor, params(WindowManager.LayoutParams.MATCH_PARENT));
    }

    @Override protected boolean onKeyEvent(KeyEvent e) {
        if (editor != null) return editor.capture(e);
        if (paused || engine == null) return false;
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean used = engine.key(e.getKeyCode(), down, SystemClock.uptimeMillis());
        // cần gửi dạng D-pad (Android 13 trở xuống)
        int c = e.getKeyCode();
        if (!used && c >= KeyEvent.KEYCODE_DPAD_UP && c <= KeyEvent.KEYCODE_DPAD_RIGHT && hasStick()) {
            float x = c == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : c == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
            float y = c == KeyEvent.KEYCODE_DPAD_UP ? -1 : c == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
            engine.stick(down ? x : 0, down ? y : 0);
            used = true;
        }
        if (used) start();
        return used;
    }

    @Override public void onMotionEvent(MotionEvent e) {
        if (paused || editor != null || engine == null || !hasStick()) return;
        engine.stick(e.getAxisValue(MotionEvent.AXIS_X), e.getAxisValue(MotionEvent.AXIS_Y));
        if (engine.busy()) start();
    }

    private boolean hasStick() {
        for (Binding b : bindings) if (b.type == Binding.STICK) return true;
        return false;
    }

    private void start() {
        if (!running) { running = true; handler.post(tick); }
    }

    private void stopAll() {
        engine.reset(); // vòng lặp đang chạy sẽ tự nhấc các ngón ở khung kế tiếp
    }

    /** Gửi một đoạn cử chỉ ngắn; xong đoạn này mới gửi đoạn kế. */
    private void tick() {
        Map<String, float[]> frame = engine.frame(SystemClock.uptimeMillis());
        GestureDescription.Builder g = new GestureDescription.Builder();
        int count = 0, max = GestureDescription.getMaxStrokeCount();

        // ngón đang chạm: di chuyển tiếp hoặc nhấc lên
        for (java.util.Iterator<Map.Entry<String, Finger>> it = fingers.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Finger> entry = it.next();
            Finger f = entry.getValue();
            float[] to = frame.remove(entry.getKey());
            boolean keep = to != null;
            Path path = new Path();
            path.moveTo(f.x, f.y);
            if (keep) { path.lineTo(to[0], to[1]); f.x = to[0]; f.y = to[1]; }
            f.stroke = f.stroke.continueStroke(path, 0, FRAME_MS, keep);
            g.addStroke(f.stroke);
            count++;
            if (!keep) it.remove();
        }
        // ngón mới
        for (Map.Entry<String, float[]> entry : frame.entrySet()) {
            if (count >= max) break;
            Finger f = new Finger();
            f.x = entry.getValue()[0];
            f.y = entry.getValue()[1];
            Path path = new Path();
            path.moveTo(f.x, f.y);
            f.stroke = new GestureDescription.StrokeDescription(path, 0, FRAME_MS, true);
            g.addStroke(f.stroke);
            fingers.put(entry.getKey(), f);
            count++;
        }

        if (count == 0) { // đang chờ bước macro kế hoặc pha nghỉ của bấm liên tục
            if (engine.busy()) handler.postDelayed(tick, FRAME_MS); else running = false;
            return;
        }
        boolean sent = dispatchGesture(g.build(), new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription d) {
                if (engine.busy() || !fingers.isEmpty()) handler.post(tick); else running = false;
            }
            @Override public void onCancelled(GestureDescription d) {
                fingers.clear(); // Android hủy, thường do có ngón thật chạm màn hình
                if (engine.busy()) handler.postDelayed(tick, FRAME_MS); else running = false;
            }
        }, handler);
        if (!sent) { fingers.clear(); running = false; }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        if (editor != null) windows.removeView(editor);
        else if (bubble != null) windows.removeView(bubble);
        super.onDestroy();
    }
}
