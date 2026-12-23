package vn.g6mapper;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/** Lớp phủ để đặt nút ngay trên màn hình game. */
class EditorView extends FrameLayout {
    private static final String HELP =
            "Kéo: di chuyển • Chạm: đổi kiểu (Giữ → Liên tục → Macro) hoặc cỡ cần • Nhấn giữ: xóa";
    private final List<Binding> list;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextView hint;
    private final Button saveMacro;
    private final int[] origin = new int[2];
    private boolean waitingKey;
    private Binding dragging, recording;
    private float downX, downY;
    private long downTime, firstStep;
    private boolean moved;

    EditorView(Context c, List<Binding> list, Runnable close) {
        super(c);
        this.list = list;
        setWillNotDraw(false);
        setBackgroundColor(0x66000000);

        LinearLayout bar = new LinearLayout(c);
        button(bar, "+ Nút", () -> { waitingKey = true; say("Bấm một phím trên tay cầm…"); });
        button(bar, "+ Cần", this::addStick);
        saveMacro = button(bar, "Lưu macro", this::endRecording);
        saveMacro.setVisibility(GONE);
        button(bar, "Xong", () -> { endRecording(); close.run(); });
        hint = new TextView(c);
        hint.setTextColor(Color.WHITE);
        hint.setPadding(24, 8, 24, 8);
        say(HELP);

        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(80, 24, 80, 0);
        top.addView(bar);
        top.addView(hint);
        addView(top, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
    }

    private Button button(LinearLayout bar, String text, Runnable action) {
        Button b = new Button(getContext());
        b.setText(text);
        b.setOnClickListener(v -> action.run());
        bar.addView(b);
        return b;
    }

    private void say(String s) { hint.setText(s); }

    /** Nhận phím tay cầm khi đang chờ gán. */
    boolean capture(KeyEvent e) {
        if (!waitingKey || e.getKeyCode() == KeyEvent.KEYCODE_BACK) return false;
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        waitingKey = false;
        Binding b = new Binding();
        b.key = e.getKeyCode();
        place(b);
        say("Đã thêm " + name(b.key) + ". Kéo vào đúng nút trong game.");
        return true;
    }

    private void addStick() {
        for (Binding b : list) if (b.type == Binding.STICK) { say("Đã có cần rồi."); return; }
        Binding b = new Binding();
        b.type = Binding.STICK;
        place(b);
        say("Kéo tâm cần vào đúng cần di chuyển trong game.");
    }

    private void place(Binding b) {
        getLocationOnScreen(origin);
        b.x = origin[0] + getWidth() / 2f;
        b.y = origin[1] + getHeight() / 2f;
        list.add(b);
        invalidate();
    }

    private void endRecording() {
        if (recording == null) return;
        if (recording.steps.isEmpty()) recording.type = Binding.HOLD;
        recording = null;
        saveMacro.setVisibility(GONE);
        say(HELP);
        invalidate();
    }

    private static String name(int key) {
        return KeyEvent.keyCodeToString(key).replace("KEYCODE_", "").replace("BUTTON_", "");
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getRawX(), y = e.getRawY();
        int action = e.getActionMasked();
        if (recording != null) {
            if (action == MotionEvent.ACTION_DOWN) {
                long now = SystemClock.uptimeMillis();
                if (recording.steps.isEmpty()) firstStep = now;
                recording.steps.add(new Binding.Step(x, y, now - firstStep));
                invalidate();
            }
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            dragging = null;
            for (Binding b : list) if (Math.hypot(b.x - x, b.y - y) < 90) dragging = b;
            downX = x; downY = y; moved = false;
            downTime = SystemClock.uptimeMillis();
        } else if (dragging != null && action == MotionEvent.ACTION_MOVE) {
            if (Math.hypot(x - downX, y - downY) > 20) moved = true;
            if (moved) { dragging.x = Math.max(0, x); dragging.y = Math.max(0, y); }
        } else if (dragging != null && action == MotionEvent.ACTION_UP && !moved) {
            if (SystemClock.uptimeMillis() - downTime > 600) list.remove(dragging);
            else cycle(dragging);
        }
        invalidate();
        return true;
    }

    private void cycle(Binding b) {
        if (b.type == Binding.STICK) {
            b.radius = b.radius >= 300 ? 120 : b.radius + 60;
        } else if (b.type == Binding.HOLD) {
            b.type = Binding.TURBO;
        } else if (b.type == Binding.TURBO) {
            b.type = Binding.MACRO;
            b.steps.clear();
            recording = b;
            saveMacro.setVisibility(VISIBLE);
            say("Chạm lần lượt các vị trí theo đúng nhịp, rồi bấm \"Lưu macro\".");
        } else {
            b.type = Binding.HOLD;
            b.steps.clear();
        }
    }

    @Override protected void onDraw(Canvas c) {
        getLocationOnScreen(origin);
        for (Binding b : list) {
            float x = b.x - origin[0], y = b.y - origin[1];
            if (b.type == Binding.STICK) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(5);
                paint.setColor(Color.WHITE);
                c.drawCircle(x, y, b.radius, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(b.type == Binding.TURBO ? 0xCCE67E22
                    : b.type == Binding.MACRO ? 0xCC8E44AD : 0xCC2980B9);
            c.drawCircle(x, y, 60, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(32);
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(b.type == Binding.STICK ? "CẦN" : name(b.key), x, y + 11, paint);
        }
        if (recording != null) {
            int n = 1;
            for (Binding.Step s : recording.steps) {
                paint.setColor(0xCCC0392B);
                c.drawCircle(s.x - origin[0], s.y - origin[1], 36, paint);
                paint.setColor(Color.WHITE);
                c.drawText(String.valueOf(n++), s.x - origin[0], s.y - origin[1] + 11, paint);
            }
        }
    }
}
