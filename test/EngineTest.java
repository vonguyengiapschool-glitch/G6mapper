import vn.g6mapper.*;
import java.util.*;

public class EngineTest {
    static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        System.out.println("OK  " + name);
    }
    static Binding b(int type, int key) {
        Binding b = new Binding(); b.type = type; b.key = key; b.x = 500; b.y = 500; return b;
    }
    public static void main(String[] a) {
        Binding hold = b(Binding.HOLD, 1), turbo = b(Binding.TURBO, 2), macro = b(Binding.MACRO, 3), stick = b(Binding.STICK, 0);
        macro.steps.add(new Binding.Step(10, 10, 0));
        macro.steps.add(new Binding.Step(20, 20, 200));
        Engine e = new Engine(List.of(hold, turbo, macro, stick));

        check(!e.key(99, true, 0), "phím chưa gán được bỏ qua");
        e.key(1, true, 0); e.key(1, false, 1);
        check(e.frame(2).size() == 1 && e.frame(32).isEmpty() && !e.busy(), "bấm nhanh vẫn chạm một lần");
        e.key(1, true, 100);
        check(e.frame(100).size() == 1 && e.frame(900).size() == 1, "giữ phím thì giữ ngón");
        e.key(1, false, 901); check(e.frame(902).isEmpty(), "thả phím thì nhấc ngón");

        e.key(2, true, 1000);
        check(e.frame(1000).size() == 1 && e.frame(1060).isEmpty() && e.frame(1100).size() == 1, "bấm liên tục bật/tắt theo chu kỳ");
        e.key(2, false, 1101); check(e.frame(1102).isEmpty() && !e.busy(), "thả thì ngừng bấm liên tục");

        e.key(3, true, 2000); e.key(3, false, 2001);
        check(e.frame(2000).containsKey("m2.0") && e.frame(2100).isEmpty() && e.busy(), "macro bước 1 rồi chờ");
        check(e.frame(2210).containsKey("m2.1"), "macro bước 2");
        check(e.frame(2300).isEmpty() && !e.busy(), "macro kết thúc");

        e.stick(1, 0);
        check(e.frame(0).get("s3")[0] == 500, "cần chạm tâm trước");
        check(e.frame(30).get("s3")[0] == 680, "rồi kéo theo hướng");
        e.stick(1, 1);
        float[] p = e.frame(60).get("s3");
        check(Math.abs(Math.hypot(p[0] - 500, p[1] - 500) - 180) < 0.1, "đẩy chéo không vượt bán kính");
        e.stick(0.1f, 0); check(e.frame(90).isEmpty() && !e.busy(), "vùng chết nhả cần");
    }
}
