package vn.g6mapper;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tính xem tại mỗi thời điểm cần có những "ngón tay" nào trên màn hình. Không phụ thuộc Android. */
public class Engine {
    static final long TAP_MS = 40;
    static final float DEADZONE = 0.2f;

    private final List<Binding> bindings;
    private final Map<Binding, Long> held = new HashMap<>();
    private final Map<Binding, Long> macros = new HashMap<>();
    private final Map<Binding, Boolean> unseen = new HashMap<>();
    private float sx, sy;
    private boolean stickDown;

    public Engine(List<Binding> bindings) { this.bindings = bindings; }

    /** Trả về true nếu phím này đã được gán. */
    public boolean key(int code, boolean down, long now) {
        boolean used = false;
        for (Binding b : bindings) {
            if (b.type == Binding.STICK || b.key != code) continue;
            used = true;
            if (!down) { held.remove(b); continue; }
            if (held.containsKey(b)) continue;
            held.put(b, now);
            if (b.type == Binding.MACRO) macros.putIfAbsent(b, now);
            else unseen.put(b, true); // bấm rất nhanh vẫn phải chạm ít nhất 1 lần
        }
        return used;
    }

    public void stick(float x, float y) { sx = x; sy = y; }

    public void reset() {
        held.clear(); macros.clear(); unseen.clear();
        sx = sy = 0; stickDown = false;
    }

    public Map<String, float[]> frame(long now) {
        Map<String, float[]> out = new LinkedHashMap<>();
        for (int i = 0; i < bindings.size(); i++) {
            Binding b = bindings.get(i);
            if (b.type == Binding.HOLD) {
                if (held.containsKey(b) || unseen.containsKey(b)) out.put("h" + i, new float[]{b.x, b.y});
                unseen.remove(b);
            } else if (b.type == Binding.TURBO) {
                Long start = held.get(b);
                boolean on = unseen.containsKey(b)
                        || (start != null && (now - start) % b.interval < b.interval / 2);
                if (on) out.put("t" + i, new float[]{b.x, b.y});
                unseen.remove(b);
            } else if (b.type == Binding.MACRO) {
                Long start = macros.get(b);
                if (start == null) continue;
                long t = now - start, end = 0;
                for (int s = 0; s < b.steps.size(); s++) {
                    Binding.Step p = b.steps.get(s);
                    end = Math.max(end, p.at + TAP_MS);
                    if (t >= p.at && t < p.at + TAP_MS) out.put("m" + i + "." + s, new float[]{p.x, p.y});
                }
                if (t >= end) macros.remove(b);
            } else {
                double len = Math.hypot(sx, sy);
                if (len < DEADZONE) { stickDown = false; continue; }
                float k = (float) (b.radius / Math.max(1, len));
                // khung đầu chạm đúng tâm, khung sau mới kéo, để game nhận ra cần ảo
                out.put("s" + i, stickDown
                        ? new float[]{Math.max(0, b.x + sx * k), Math.max(0, b.y + sy * k)}
                        : new float[]{b.x, b.y});
                stickDown = true;
            }
        }
        return out;
    }

    /** Còn việc phải làm ở các khung sau không. */
    public boolean busy() {
        return !held.isEmpty() || !macros.isEmpty() || !unseen.isEmpty() || Math.hypot(sx, sy) >= DEADZONE;
    }
}
