package org.mt6750.ubuntulauncher;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Typeface;
import android.widget.*;
import android.view.ViewGroup;
import java.io.BufferedReader;
import java.io.InputStreamReader;

public class MainActivity extends Activity {
    private TextView output;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFF111827);
        getWindow().setNavigationBarColor(0xFF111827);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 28, 24, 20);
        root.setBackgroundColor(0xFF0B1220);

        TextView title = new TextView(this);
        title.setText("MT6750 Ubuntu Launcher");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(23);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Экспериментальная подготовка загрузки Ubuntu с USB");
        subtitle.setTextColor(0xFFB8C4D8);
        subtitle.setTextSize(14);
        subtitle.setPadding(0, 8, 0, 18);
        root.addView(subtitle);

        Button check = new Button(this);
        check.setText("Проверить планшет и USB");
        root.addView(check);
        Button save = new Button(this);
        save.setText("Сохранить отчёт");
        root.addView(save);

        output = new TextView(this);
        output.setTextColor(0xFFE5E7EB);
        output.setTextSize(13);
        output.setTypeface(Typeface.MONOSPACE);
        output.setText("Проверка не изменяет разделы и не перезагружает устройство.");
        output.setPadding(0, 18, 0, 0);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        check.setOnClickListener(v -> {
            check.setEnabled(false);
            output.setText("Получаю root и проверяю систему…");
            new Thread(() -> {
                String result = runRootCheck();
                runOnUiThread(() -> { output.setText(result); check.setEnabled(true); });
            }).start();
        });
        save.setOnClickListener(v -> {
            try {
                java.io.File f = new java.io.File(getExternalFilesDir(null), "mt6750-ubuntu-report.txt");
                java.io.FileOutputStream os = new java.io.FileOutputStream(f);
                os.write(output.getText().toString().getBytes("UTF-8"));
                os.close();
                output.append("\n\nОтчёт сохранён: " + f.getAbsolutePath());
            } catch (Exception e) { output.append("\nОшибка сохранения: " + e.getMessage()); }
        });
    }

    private String runRootCheck() {
        String script =
            "echo '=== ROOT ==='; id; " +
            "echo '=== DEVICE ==='; getprop ro.product.device; getprop ro.board.platform; getprop ro.build.version.release; " +
            "echo '=== KERNEL ==='; uname -a; " +
            "echo '=== BOOT STATE (informational) ==='; getprop ro.boot.flash.locked; getprop ro.boot.verifiedbootstate; " +
            "echo '=== KERNEL FEATURES ==='; " +
            "(zcat /proc/config.gz 2>/dev/null || cat /proc/config.gz 2>/dev/null) | grep -E 'CONFIG_(ARM64|KEXEC|SQUASHFS|EXT4_FS|USB_XHCI|USB_STORAGE|FB|DRM)='; " +
            "echo '=== FILESYSTEMS ==='; cat /proc/filesystems; " +
            "echo '=== KEXEC ==='; command -v kexec || echo 'kexec executable not found'; " +
            "echo '=== USB BLOCK DEVICES ==='; cat /proc/partitions; " +
            "echo '=== UBUNTU MOUNT ==='; mount | grep -E 'ubuntuiso|/mnt/media_rw|/storage' | head -30; " +
            "echo '=== CASPER FILES ==='; ls -lh /mnt/ubuntuiso/casper/vmlinuz /mnt/ubuntuiso/casper/initrd /mnt/ubuntuiso/casper/minimal.squashfs 2>&1; " +
            "echo '=== BOOT LINKS ==='; ls -l /dev/block/platform/mtk-msdc.0/11230000.msdc0/by-name/.boot /dev/block/platform/mtk-msdc.0/11230000.msdc0/by-name/recovery 2>&1; " +
            "echo '=== END ==='";
        try {
            Process p = new ProcessBuilder("su", "-c", script).redirectErrorStream(true).start();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder b = new StringBuilder(); String line;
            while ((line = r.readLine()) != null) b.append(line).append('\n');
            int code = p.waitFor();
            return "Код завершения: " + code + "\n\n" + b;
        } catch (Exception e) {
            return "Не удалось выполнить root-проверку: " + e.getMessage() +
                "\nПроверь, что Magisk/SU установлен и запрос root разрешён.";
        }
    }
}
