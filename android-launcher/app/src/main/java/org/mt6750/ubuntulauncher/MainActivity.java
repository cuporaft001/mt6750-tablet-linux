package org.mt6750.ubuntulauncher;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Typeface;
import android.widget.*;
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
        subtitle.setText("Сбор технических данных для подготовки Ubuntu с USB");
        subtitle.setTextColor(0xFFB8C4D8);
        subtitle.setTextSize(14);
        subtitle.setPadding(0, 8, 0, 18);
        root.addView(subtitle);

        Button check = new Button(this);
        check.setText("Собрать данные планшета и USB");
        root.addView(check);
        Button save = new Button(this);
        save.setText("Сохранить отчёт");
        root.addView(save);

        output = new TextView(this);
        output.setTextColor(0xFFE5E7EB);
        output.setTextSize(13);
        output.setTypeface(Typeface.MONOSPACE);
        output.setText("Проверка только читает сведения и монтирует ISO с USB в режиме read-only. Разделы памяти не изменяются.");
        output.setPadding(0, 18, 0, 0);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        check.setOnClickListener(v -> {
            check.setEnabled(false);
            output.setText("Собираю данные…");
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
            "set +e; " +
            "echo '=== ROOT ==='; id; " +
            "echo '=== DEVICE ==='; getprop ro.product.device; getprop ro.board.platform; getprop ro.build.version.release; " +
            "echo '=== KERNEL ==='; uname -a; " +
            "echo '=== BOOT STATE (informational) ==='; getprop ro.boot.flash.locked; getprop ro.boot.verifiedbootstate; " +
            "echo '=== KERNEL CONFIG AVAILABILITY ==='; " +
            "if [ -r /proc/config.gz ]; then echo '/proc/config.gz available'; " +
            "(zcat /proc/config.gz 2>/dev/null || cat /proc/config.gz 2>/dev/null) | grep -E '^(CONFIG_(ARM64|ARCH_MT6755|MTK_PLATFORM|KEXEC|KEXEC_FILE|SQUASHFS|SQUASHFS_XZ|SQUASHFS_ZLIB|EXT4_FS|USB_XHCI|USB_XHCI_MTK|USB_STORAGE|FB|DRM|EFI|BLK_DEV_LOOP)=|# CONFIG_(KEXEC|SQUASHFS|DRM|EFI) is not set)'; " +
            "else echo '/proc/config.gz unavailable'; fi; " +
            "echo '=== FILESYSTEMS ==='; cat /proc/filesystems; " +
            "echo '=== USB BLOCK DEVICES ==='; cat /proc/partitions; " +
            "echo '=== USB SYSFS ==='; for d in /sys/block/sd*; do [ -e \"$d\" ] || continue; echo \"$d\"; cat \"$d\"/device/vendor 2>/dev/null; cat \"$d\"/device/model 2>/dev/null; for p in \"$d\"/sd*; do [ -e \"$p\" ] && echo \"PARTITION $p\"; done; done; " +
            "echo '=== USB MOUNT POINTS ==='; mount | grep -E 'media_rw|ubuntuiso|/mnt' ; " +
            "echo '=== USB PARTITION TYPES ==='; for d in /dev/block/sda /dev/block/sda[0-9]*; do [ -b \"$d\" ] && blkid \"$d\" 2>/dev/null; done; " +
            "echo '=== READ-ONLY ISO MOUNT ==='; " +
            "mkdir -p /mnt/ubuntuiso; " +
            "if [ -b /dev/block/sda1 ] && ! mountpoint -q /mnt/ubuntuiso; then mount -t iso9660 -o ro /dev/block/sda1 /mnt/ubuntuiso 2>&1; fi; " +
            "mount | grep /mnt/ubuntuiso; " +
            "echo '=== CASPER CONTENTS ==='; ls -lah /mnt/ubuntuiso/casper 2>&1 | head -80; " +
            "echo '=== CASPER REQUIRED FILES ==='; for f in vmlinuz initrd minimal.squashfs minimal.standard.squashfs; do [ -e /mnt/ubuntuiso/casper/$f ] && ls -lh /mnt/ubuntuiso/casper/$f || echo MISSING:$f; done; " +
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
