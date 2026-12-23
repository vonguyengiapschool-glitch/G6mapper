package vn.g6mapper;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.*;

/** Ghi lại dữ liệu Bluetooth LE mà tay cầm gửi, để tìm ra giao thức riêng. */
@SuppressLint("MissingPermission")
public class ProbeActivity extends Activity {
    private static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private final StringBuilder log = new StringBuilder();
    private final ArrayDeque<BluetoothGattCharacteristic> pending = new ArrayDeque<>();
    private final Set<String> seen = new HashSet<>();
    private LinearLayout devices;
    private TextView out;
    private BluetoothGatt gatt;
    private BluetoothLeScanner scanner;
    private long start;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(32, 32, 32, 32);
        TextView help = new TextView(this);
        help.setText("Bật tay cầm, chọn đúng tên của nó. Khi hiện \"SẴN SÀNG\", bấm từng nút một "
                + "(cách nhau 2 giây) theo thứ tự: A, B, các nút còn lại, rồi đẩy cần lên, xuống, trái, phải. "
                + "Sau đó chạm \"Sao chép nhật ký\".");
        box.addView(help);
        button(box, "Tìm thiết bị", this::findDevices);
        devices = new LinearLayout(this);
        devices.setOrientation(LinearLayout.VERTICAL);
        box.addView(devices);
        button(box, "Sao chép nhật ký", () -> ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                .setPrimaryClip(ClipData.newPlainText("g6", log.toString())));
        out = new TextView(this);
        out.setTextIsSelectable(true);
        box.addView(out);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
    }

    private void button(LinearLayout parent, String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        parent.addView(b);
    }

    private void say(String line) {
        runOnUiThread(() -> {
            if (log.length() > 60000) return; // tránh nhật ký quá dài
            log.append(line).append('\n');
            out.setText(log);
        });
    }

    private void findDevices() {
        String[] need = Build.VERSION.SDK_INT >= 31
                ? new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN}
                : new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
        for (String p : need) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(need, 1);
                return;
            }
        }
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null || !adapter.isEnabled()) { say("Hãy bật Bluetooth."); return; }
        stopScan();
        devices.removeAllViews();
        seen.clear();
        for (BluetoothDevice d : adapter.getBondedDevices()) addDevice(d, "đã ghép đôi");
        scanner = adapter.getBluetoothLeScanner();
        if (scanner != null) scanner.startScan(scanCallback);
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] results) {
        for (int r : results) {
            if (r != PackageManager.PERMISSION_GRANTED) { say("Bạn chưa cấp quyền Bluetooth."); return; }
        }
        if (results.length > 0) findDevices();
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult r) {
            if (r.getDevice().getName() != null) addDevice(r.getDevice(), "đang phát");
        }
    };

    private void addDevice(BluetoothDevice d, String note) {
        if (!seen.add(d.getAddress())) return;
        button(devices, d.getName() + " (" + note + ")", () -> connect(d));
    }

    private void stopScan() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (scanner != null && adapter != null && adapter.isEnabled()) scanner.stopScan(scanCallback);
        scanner = null;
    }

    private void connect(BluetoothDevice d) {
        stopScan();
        if (gatt != null) gatt.close();
        log.setLength(0);
        pending.clear();
        start = SystemClock.uptimeMillis();
        say("Thiết bị: " + d.getName() + " | loại " + d.getType() + " (1 cổ điển, 2 LE, 3 cả hai)");
        say("Đang kết nối…");
        gatt = d.connectGatt(this, false, callback, BluetoothDevice.TRANSPORT_LE);
    }

    private final BluetoothGattCallback callback = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt g, int status, int state) {
            say("Kết nối: trạng thái " + state + ", mã " + status);
            if (state == BluetoothProfile.STATE_CONNECTED) g.discoverServices();
        }

        @Override public void onServicesDiscovered(BluetoothGatt g, int status) {
            for (BluetoothGattService s : g.getServices()) {
                say("Dịch vụ " + s.getUuid());
                for (BluetoothGattCharacteristic c : s.getCharacteristics()) {
                    say("  đặc tính " + c.getUuid() + " thuộc tính " + c.getProperties());
                    int notify = BluetoothGattCharacteristic.PROPERTY_NOTIFY
                            | BluetoothGattCharacteristic.PROPERTY_INDICATE;
                    if ((c.getProperties() & notify) != 0) pending.add(c);
                }
            }
            subscribeNext(g);
        }

        @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) {
            say("  đăng ký " + d.getCharacteristic().getUuid() + ": mã " + status);
            subscribeNext(g);
        }

        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
            StringBuilder hex = new StringBuilder();
            byte[] value = c.getValue();
            if (value != null) for (byte b : value) hex.append(String.format("%02X ", b));
            say((SystemClock.uptimeMillis() - start) + " " + c.getUuid().toString().substring(4, 8) + ": " + hex);
        }
    };

    /** Android chỉ cho đăng ký từng đặc tính một. */
    private void subscribeNext(BluetoothGatt g) {
        BluetoothGattCharacteristic c;
        while ((c = pending.poll()) != null) {
            try {
                g.setCharacteristicNotification(c, true);
                BluetoothGattDescriptor d = c.getDescriptor(CCCD);
                if (d == null) continue;
                d.setValue((c.getProperties() & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                        ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        : BluetoothGattDescriptor.ENABLE_INDICATION_VALUE);
                if (g.writeDescriptor(d)) return;
                say("  không đăng ký được " + c.getUuid());
            } catch (SecurityException e) {
                say("  Android không cho đọc " + c.getUuid());
            }
        }
        say("=== SẴN SÀNG: bấm nút trên tay cầm ===");
    }

    @Override protected void onDestroy() {
        stopScan();
        if (gatt != null) gatt.close();
        super.onDestroy();
    }
}
