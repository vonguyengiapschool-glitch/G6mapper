package vn.g6mapper;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Hướng dẫn bật dịch vụ và kiểm tra tín hiệu tay cầm. */
public class MainActivity extends Activity {
    private TextView keyLog, stickLog;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 48, 48, 48);

        TextView help = new TextView(this);
        help.setText("1. Ghép tay cầm qua Bluetooth.\n"
                + "2. Bật dịch vụ G6 Mapper trong Trợ năng.\n"
                + "3. Mở game, chạm nút nổi G6 để đặt phím. Nhấn giữ nút G6 để tạm tắt.\n\n"
                + "Lưu ý: nhiều game cấm macro / bấm liên tục và có thể khóa tài khoản.\n\n"
                + "Kiểm tra tay cầm: bấm phím hoặc đẩy cần khi đang ở màn hình này.");
        box.addView(help);

        Button open = new Button(this);
        open.setText("Mở cài đặt Trợ năng");
        open.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        box.addView(open);

        Button probe = new Button(this);
        probe.setText("Dò giao thức Bluetooth");
        probe.setOnClickListener(v -> startActivity(new Intent(this, ProbeActivity.class)));
        box.addView(probe);

        stickLog = new TextView(this);
        keyLog = new TextView(this);
        box.addView(stickLog);
        box.addView(keyLog);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            keyLog.setText(KeyEvent.keyCodeToString(e.getKeyCode()) + "\n" + keyLog.getText());
        }
        return true;
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) {
        stickLog.setText(String.format("Cần: X=%.2f  Y=%.2f",
                e.getAxisValue(MotionEvent.AXIS_X), e.getAxisValue(MotionEvent.AXIS_Y)));
        return true;
    }
}
