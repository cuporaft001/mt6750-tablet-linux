package org.mt6750.ubuntulauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Typeface;
import android.widget.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {
    private TextView output;
    private Button checkButton, prepareButton, launchButton;
    private File payloadDir;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFF111827);
        getWindow().setNavigationBarColor(0xFF111827);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 28, 24, 20);
        root.setBackgroundColor(0xFF0B1220);

        TextView title = new TextView(this);
        title.setText("K55 Linux Boot");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(25);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Встроенные ARM64 kernel + Alpine Linux. Запуск через kexec, без прошивки внутренних разделов.");
        subtitle.setTextColor(0xFFB8C4D8);
        subtitle.setTextSize(14);
        subtitle.setPadding(0, 8, 0, 18);
        root.addView(subtitle);

        checkButton = makeButton("1. Проверить планшет и kexec");
        prepareButton = makeButton("2. Установить Linux на USB (стирает USB)");
        launchButton = makeButton("3. Перезагрузиться в Linux");
        root.addView(checkButton);
        root.addView(prepareButton);
        root.addView(launchButton);

        output = new TextView(this);
        output.setTextColor(0xFFE5E7EB);
        output.setTextSize(13);
        output.setTypeface(Typeface.MONOSPACE);
        output.setText("Сначала запусти проверку. Внутренние boot/recovery-разделы приложение не изменяет.");
        output.setPadding(0, 18, 0, 0);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        checkButton.setOnClickListener(v -> runTask(checkButton, this::checkDevice));
        prepareButton.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Стереть USB-накопитель?")
            .setMessage("Будет полностью перезаписан только съёмный USB-диск /dev/block/sda. Все файлы на нём, включая текущий Ubuntu ISO, будут удалены. Внутренняя память планшета не затрагивается.")
            .setNegativeButton("Отмена", (d, w) -> {})
            .setPositiveButton("Стереть и установить Linux", (d, w) ->
                runTask(prepareButton, this::prepareUsb))
            .show());
        launchButton.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Запустить Linux?")
            .setMessage("Android будет остановлен, и управление перейдёт ARM64-ядру через kexec. Для возврата в Android понадобится аппаратная перезагрузка.")
            .setNegativeButton("Отмена", (d, w) -> {})
            .setPositiveButton("Загрузить Linux", (d, w) ->
                runTask(launchButton, this::launchLinux))
            .show());
    }

    private Button makeButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        return b;
    }

    private interface Task { String run() throws Exception; }

    private void runTask(Button button, Task task) {
        setButtons(false);
        output.setText("Выполняется…\n");
        new Thread(() -> {
            String result;
            try { result = task.run(); }
            catch (Exception e) { result = "ОШИБКА: " + e.getClass().getSimpleName() + ": " + e.getMessage(); }
            final String text = result;
            runOnUiThread(() -> { output.setText(text); setButtons(true); });
        }).start();
    }

    private void setButtons(boolean enabled) {
        checkButton.setEnabled(enabled);
        prepareButton.setEnabled(enabled);
        launchButton.setEnabled(enabled);
    }

    private File installPayload() throws Exception {
        payloadDir = new File(getFilesDir(), "linux-payload");
        if (!payloadDir.exists() && !payloadDir.mkdirs()) throw new IOException("Не удалось создать каталог payload");
        String[] names = {"Image", "board.dtb", "initramfs.cpio.gzdatadata", "linux-usb.img.gzdatadata", "kexec", "BUILD-INFO.txt", "SHA256SUMS.txt", "KEXEC-LICENSE.txt"};
        for (String name : names) {
            File dest = new File(payloadDir, name);
            try (InputStream in = getAssets().open("linux/" + name);
                 FileOutputStream out = new FileOutputStream(dest)) {
                byte[] buffer = new byte[131072];
                int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                out.getFD().sync();
            }
            if (name.equals("kexec") && !dest.setExecutable(true, true))
                throw new IOException("Не удалось выставить executable для kexec");
        }
        verifyPayload(payloadDir);
        return payloadDir;
    }

    private void verifyPayload(File dir) throws Exception {
        java.util.HashMap<String, String> sums = new java.util.HashMap<>();
        try (BufferedReader r = new BufferedReader(new FileReader(new File(dir, "SHA256SUMS.txt")))) {
            String line;
            while ((line = r.readLine()) != null) {
                String[] parts = line.trim().split("\\s+", 2);
                if (parts.length == 2) sums.put(parts[1].trim().replaceFirst("^\\*", ""), parts[0]);
            }
        }
        String[] required = {"Image", "board.dtb", "initramfs.cpio.gzdatadata", "linux-usb.img.gzdatadata", "kexec"};
        for (String name : required) {
            String expected = sums.get(name);
            if (expected == null) throw new IOException("Нет SHA256 для " + name);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (InputStream in = new FileInputStream(new File(dir, name))) {
                byte[] b = new byte[131072];
                int n;
                while ((n = in.read(b)) != -1) md.update(b, 0, n);
            }
            StringBuilder actual = new StringBuilder();
            for (byte b : md.digest()) actual.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
            if (!expected.equalsIgnoreCase(actual.toString())) throw new IOException("SHA256 не совпадает: " + name);
        }
    }

    private String q(String value) { return "'" + value.replace("'", "'\\''") + "'"; }

    private String runRoot(String script, long timeoutSeconds) throws Exception {
        Process p = new ProcessBuilder("su", "-c", script).redirectErrorStream(true).start();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        InputStream in = p.getInputStream();
        byte[] buffer = new byte[8192];
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds);
        while (p.isAlive() && System.nanoTime() < deadline) {
            while (in.available() > 0) {
                int n = in.read(buffer);
                if (n > 0) bytes.write(buffer, 0, n);
            }
            Thread.sleep(100);
        }
        if (p.isAlive()) {
            p.destroy();
            return "Тайм-аут root-команды.\n" + bytes.toString("UTF-8");
        }
        while (in.available() > 0) {
            int n = in.read(buffer);
            if (n > 0) bytes.write(buffer, 0, n);
        }
        return "Код возврата: " + p.exitValue() + "\n" + bytes.toString("UTF-8");
    }

    private String commonChecks(String dir) {
        String source = q(dir);
        return "set -eu\n" +
            "SRC=" + source + "\nSTAGE=/data/local/tmp/k55-linux\nmkdir -p \"$STAGE\"\n" +
            "for f in Image board.dtb initramfs.cpio.gzdata kexec linux-usb.img.gzdata; do cp \"$SRC/$f\" \"$STAGE/$f\"; done\n" +
            "chmod 700 \"$STAGE/kexec\"\nP=\"$STAGE\"\nKEXEC=\"$P/kexec\"\n" +
            "echo '=== ROOT ==='; id\n" +
            "test \"$(id -u)\" = 0 || { echo 'ROOT_REQUIRED'; exit 20; }\n" +
            "echo '=== DEVICE ==='; echo BOARD=$(getprop ro.product.board); echo MODEL=$(getprop ro.product.model); echo KERNEL=$(uname -a)\n" +
            "BOARD=$(getprop ro.product.board); case \"$BOARD\" in *k55v1_64*) ;; *) echo 'WRONG_BOARD: expected k55v1_64'; exit 21;; esac\n" +
            "COMPAT=$(tr '\\000' '\\n' </proc/device-tree/compatible 2>/dev/null || true); echo \"$COMPAT\"; echo \"$COMPAT\" | grep -q 'mediatek,MT6755' || { echo 'WRONG_DEVICE_TREE_COMPATIBLE'; exit 22; }\n" +
            "echo '=== EMBEDDED FILES ==='; for f in Image board.dtb initramfs.cpio.gzdata linux-usb.img.gzdata kexec; do test -s \"$P/$f\" || { echo MISSING:$f; exit 23; }; done\n" +
            "echo '=== HOST KEXEC CONFIG ==='; CFG=''; if [ -r /proc/config.gz ]; then CFG=$(gzip -dc /proc/config.gz 2>/dev/null || true); elif [ -r /proc/config ]; then CFG=$(cat /proc/config); fi; echo \"$CFG\" | grep -E '^CONFIG_KEXEC(_FILE)?=y$' || echo 'CONFIG_NOT_EXPOSED_OR_DISABLED (runtime load test follows)'\n" +
            "echo '=== USB DEVICE ==='; test -b /dev/block/sda || test -b /dev/sda || { echo 'USB_DISK_NOT_FOUND'; exit 24; }; test \"$(cat /sys/block/sda/removable 2>/dev/null || echo 0)\" = 1 || { echo 'sda_is_not_removable'; exit 25; }; SECTORS=$(cat /sys/block/sda/size); echo \"sda sectors=$SECTORS removable=1\"; test \"$SECTORS\" -ge 524288 || { echo 'USB_TOO_SMALL (need at least 256 MiB)'; exit 26; }\n" +
            "echo '=== KEXEC LOAD/UNLOAD TEST ==='; CMDLINE='console=tty0 root=/dev/sda rootfstype=ext4 rootwait rw init=/init loglevel=7'; \"$KEXEC\" -l \"$P/Image\" --initrd=\"$P/initramfs.cpio.gzdata\" --dtb=\"$P/board.dtb\" --command-line=\"$CMDLINE\"; \"$KEXEC\" -u; echo 'KEXEC_TEST_OK'\n";
    }

    private String checkDevice() throws Exception {
        File dir = installPayload();
        return "Встроенные файлы проверены по SHA-256.\nКаталог: " + dir.getAbsolutePath() +
            "\nImage: " + new File(dir, "Image").length() + " bytes\nUSB-образ (gzip): " +
            new File(dir, "linux-usb.img.gzdatadata").length() + " bytes\n\n" +
            runRoot(commonChecks(dir.getAbsolutePath()), 180);
    }

    private String prepareUsb() throws Exception {
        File dir = installPayload();
        String script = commonChecks(dir.getAbsolutePath()) +
            "echo '=== UNMOUNT USB ==='; DEV=/dev/block/sda; [ -b \"$DEV\" ] || DEV=/dev/sda; " +
            "for m in $(awk '$1 ~ /sda/ {print $2}' /proc/mounts); do umount \"$m\" || { echo 'USB_UNMOUNT_FAILED'; exit 30; }; done\n" +
            "echo '=== VERIFY IMAGE ARCHIVE ==='; gzip -t \"$P/linux-usb.img.gzdata\"\n" +
            "echo '=== WRITE LINUX IMAGE TO REMOVABLE USB ONLY ==='; gzip -dc \"$P/linux-usb.img.gzdata\" | dd of=\"$DEV\" bs=4M conv=fsync; sync\n" +
            "echo '=== VERIFY EXT4 SUPERBLOCK ==='; MAGIC=$(dd if=\"$DEV\" bs=1 skip=1080 count=2 2>/dev/null | od -An -tx1 | tr -d ' \\n'); echo \"ext4_magic=$MAGIC\"; test \"$MAGIC\" = '53ef' || { echo 'USB_VERIFY_FAILED'; exit 31; }; echo 'USB_READY';\n";
        return runRoot(script, 900);
    }

    private String launchLinux() throws Exception {
        File dir = installPayload();
        String script = commonChecks(dir.getAbsolutePath()) +
            "DEV=/dev/block/sda; [ -b \"$DEV\" ] || DEV=/dev/sda; MAGIC=$(dd if=\"$DEV\" bs=1 skip=1080 count=2 2>/dev/null | od -An -tx1 | tr -d ' \\n'); test \"$MAGIC\" = '53ef' || { echo 'USB_IMAGE_NOT_PREPARED'; exit 40; }\n" +
            "echo '=== LOADING KERNEL ==='; CMDLINE='console=tty0 root=/dev/sda rootfstype=ext4 rootwait rw init=/init loglevel=7'; \"$KEXEC\" -l \"$P/Image\" --initrd=\"$P/initramfs.cpio.gzdata\" --dtb=\"$P/board.dtb\" --command-line=\"$CMDLINE\"; sync; echo '=== EXECUTING KEXEC: ANDROID WILL STOP ==='; \"$KEXEC\" -e\n";
        return runRoot(script, 120);
    }
}
