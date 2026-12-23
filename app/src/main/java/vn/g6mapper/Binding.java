package vn.g6mapper;

import java.util.ArrayList;
import java.util.List;

/** Một phím (hoặc cần) được gán vào một vị trí trên màn hình. */
public class Binding {
    public static final int HOLD = 0, TURBO = 1, MACRO = 2, STICK = 3;

    public static class Step {
        public float x, y;
        public long at; // mili giây tính từ lúc bắt đầu macro
        public Step(float x, float y, long at) { this.x = x; this.y = y; this.at = at; }
    }

    public int type = HOLD;
    public int key;                 // mã phím Android, 0 với cần
    public float x, y;
    public float radius = 180;      // chỉ dùng cho cần
    public long interval = 100;     // chu kỳ bấm liên tục (ms)
    public List<Step> steps = new ArrayList<>();
}
