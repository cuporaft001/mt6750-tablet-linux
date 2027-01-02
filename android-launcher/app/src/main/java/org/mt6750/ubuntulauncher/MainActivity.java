package org.mt6750.ubuntulauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Typeface;
import android.widget.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.concurrent.TimeUnit;
import java.util.regex.*;

public class MainActivity extends Activity {
    private TextView output;
    private Button checkButton, launchButton, installerLaunchButton;
    private File payloadDir;

    private LinearLayout content;
    private TextView status;
    private String currentPage = "Главная";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFF101820);
        getWindow().setNavigationBarColor(0xFF101820);
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(18, 18, 18, 10);
        shell.setBackgroundColor(0xFF101820);

        TextView title = new TextView(this);
        title.setText("P50 LINUX MANAGER");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(21);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        shell.addView(title);

        status = new TextView(this);
        status.setText("MT6755 • k55v1_64 • режим READ-ONLY");
        status.setTextColor(0xFF9FB2C2);
        status.setTextSize(12);
        status.setPadding(0, 5, 0, 10);
        shell.addView(status);

        HorizontalScrollView tabs = new HorizontalScrollView(this);
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] pages = {"Главная","Устройство","Память","Загрузка","Ubuntu","Журналы","Безопасность"};
        for (String page : pages) {
            Button tab = makeButton(page);
            tab.setTextSize(11);
            tab.setOnClickListener(v -> showPage(page));
            tabRow.addView(tab);
        }
        tabs.addView(tabRow);
        shell.addView(tabs);

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 12, 0, 16);
        scroll.addView(content);
        shell.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(shell);
        showPage("Главная");
    }

    private void card(String heading, String body) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(14, 12, 14, 12);
        box.setBackgroundColor(0xFF1B2935);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = 10;
        TextView h = new TextView(this);
        h.setText(heading);
        h.setTextColor(0xFF66D9A8);
        h.setTextSize(16);
        h.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        box.addView(h);
        TextView bodyView = new TextView(this);
        bodyView.setText(body);
        bodyView.setTextColor(0xFFE2EAF0);
        bodyView.setTextSize(13);
        bodyView.setPadding(0, 6, 0, 0);
        box.addView(bodyView);
        content.addView(box, lp);
    }

    private void action(String label, Task task) {
        Button b = makeButton(label);
        b.setOnClickListener(v -> runTask(b, task));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = 7;
        content.addView(b, lp);
    }

    private void showPage(String page) {
        currentPage = page;
        content.removeAllViews();
        if (page.equals("Главная")) {
            card("P50 Linux Manager", "Единая панель диагностики и подготовки Ubuntu 26.04 ARM64 для планшета MediaTek MT6755.");
            card("Платформа", "Плата: k55v1_64\nSoC: MT6755 / Helio P10\nCPU: 8 × Cortex-A53\nGPU: Mali-T860 MP2\nAndroid kernel: 3.18.79\nЦелевое Rescue kernel: 3.18.119");
            card("Текущий этап", "LK уже передавал управление Rescue-ядру. По expdb после передачи фиксировался ранний тайм-аут. Запуск Ubuntu пока не подтверждён.");
            action("Проверить root и USB", () -> checkUsb());
            action("Быстрая диагностика", () -> runRoot("echo '=== ROOT ==='; id; echo '=== DEVICE ==='; getprop ro.product.model; getprop ro.product.board; getprop ro.hardware; echo '=== KERNEL ==='; uname -a; echo '=== MEMORY ==='; grep -E 'MemTotal|MemFree|MemAvailable' /proc/meminfo; echo '=== STORAGE ==='; df -h /data; echo '=== USB ==='; ls -l /sys/bus/usb/devices 2>/dev/null", 90));
        } else if (page.equals("Устройство")) {
            card("Аппаратная диагностика", "Сведения читаются непосредственно из Android. Неизвестные параметры не подменяются догадками.");
            action("Сканировать устройство", () -> runRoot("echo '=== DEVICE ==='; getprop ro.product.model; getprop ro.product.board; getprop ro.hardware; getprop ro.build.version.release; echo '=== KERNEL ==='; uname -a; cat /proc/version; echo '=== CPU ==='; cat /proc/cpuinfo; echo '=== MEMORY ==='; cat /proc/meminfo | head -n 30; echo '=== DISPLAY ==='; getprop | grep -Ei 'lcd|lcm|display|density'; echo '=== USB ==='; ls -l /sys/bus/usb/devices 2>/dev/null; echo '=== BATTERY ==='; dumpsys battery 2>/dev/null", 120));
            action("Проверить root", () -> runRoot("id; echo '---'; getenforce 2>/dev/null || true; echo '---'; su -c id 2>&1", 30));
        } else if (page.equals("Память")) {
            card("eMMC и разделы", "Только чтение. Команды записи в блочные устройства отсутствуют.");
            action("Прочитать разделы", () -> runRoot("echo '=== BY-NAME ==='; ls -l /dev/block/platform/mtk-msdc.0/11230000.msdc0/by-name 2>/dev/null; echo '=== PARTITIONS ==='; cat /proc/partitions; echo '=== EMMC SIZE ==='; cat /sys/block/mmcblk0/size 2>/dev/null; echo '=== FILESYSTEMS ==='; cat /proc/filesystems", 90));
            action("Свободное место", () -> runRoot("df -h; echo '=== MOUNTS ==='; mount | head -n 80", 30));
            card("Резервное копирование", "Разделы ещё не копируются автоматически. Перед любыми будущими изменениями сначала подготовим и проверим резервные копии.");
        } else if (page.equals("Загрузка")) {
            card("Boot / Recovery / DTB", "Проверка встроенного Rescue payload и его SHA-256. Никаких прошивок или перезапуска загрузчика.");
            action("Проверить встроенные образы", () -> {
                File dir = installPayload();
                return "PAYLOAD_DIRECTORY=" + dir.getAbsolutePath() + "\n" + runRoot("ls -lh " + q(dir.getAbsolutePath()) + "; sha256sum " + q(dir.getAbsolutePath()) + "/* 2>/dev/null", 60);
            });
            action("Показать параметры загрузки", () -> runRoot("echo '=== CMDLINE ==='; cat /proc/cmdline; echo '=== BOOT PROPERTIES ==='; getprop | grep -Ei 'boot|board|hardware|platform|model'; echo '=== DEVICE TREE ==='; tr '\\000' '\\n' </proc/device-tree/compatible 2>/dev/null || true", 45));
            card("Запуск Rescue", "Пока заблокирован: штатное Android-ядро 3.18.79 вернуло kexec_load: Function not implemented (ENOSYS). Повторный запуск kexec не выполняется.");
        } else if (page.equals("Ubuntu")) {
            card("Ubuntu 26.04 ARM64", "Для этого планшета нужен ARM64 rootfs. AMD64/x86_64 установщик не запустится на Cortex-A53.");
            action("Проверить USB и Ubuntu", () -> checkUbuntu());
            card("Состояние", "Проверка USB выполняется read-only. Приложение не форматирует флешку, не создаёт разделы и не устанавливает Ubuntu.");
        } else if (page.equals("Журналы")) {
            card("Фильтр системных сообщений", "Вместо отправки полного dmesg выводятся только диагностические строки.");
            action("Ошибки ядра", () -> runRoot("dmesg 2>/dev/null | grep -Ei 'err|fail|mtk|mmc|lcm|drm|gpu|pinctrl|regulator|watchdog|timeout|panic' | tail -n 300", 60));
            action("Состояние загрузки", () -> runRoot("getprop | grep -Ei 'boot|board|hardware|platform|model'; echo '=== LAST_KMSG / PSTORE ==='; ls -lah /sys/fs/pstore /proc/last_kmsg 2>/dev/null", 45));
            action("Трассировка SMP / WDT (pstore + expdb)", () -> runRoot(
                "set +e; echo '=== PSTORE / LAST_KMSG TRACE ==='; " +
                "for f in /sys/fs/pstore/* /proc/last_kmsg; do [ -f \"$f\" ] || continue; " +
                "echo \"--- $f ---\"; grep -aE 'TRACE:|inter-cpu call|Kernel WDT not ready|Wait until cpu|watchdog|CPU[0-7]' \"$f\" | tail -n 250 || true; done; " +
                "echo '=== EXPDB BY-NAME (READ ONLY) ==='; " +
                "for base in /dev/block/by-name /dev/block/platform/mtk-msdc.0/11230000.msdc0/by-name; do " +
                "f=\"$base/expdb\"; [ -r \"$f\" ] || continue; ls -l \"$f\"; " +
                "grep -a -o -E '.{0,80}(TRACE:|inter-cpu call|Kernel WDT not ready|Wait until cpu).{0,80}' \"$f\" | tail -n 250 || true; done; " +
                "echo '=== TRACE COLLECTION END ==='", 180));
            action("Поиск сообщений в tee1 / tee2 / LK", () -> runRoot(
                "set +e; for name in tee1 tee2 lk; do found=0; " +
                "for base in /dev/block/by-name /dev/block/platform/mtk-msdc.0/11230000.msdc0/by-name; do " +
                "f=\"$base/$name\"; [ -r \"$f\" ] || continue; found=1; echo \"=== $f ===\"; " +
                "grep -a -o -E '.{0,60}(inter-cpu call|Kernel WDT not ready|Wait until cpu).{0,60}' \"$f\" | head -n 80 || true; done; " +
                "[ \"$found\" = 1 ] || echo \"$name: by-name entry not found\"; done", 180));
        } else {
            card("Защита устройства", "По умолчанию READ-ONLY. Приложение не изменяет VPN, сеть, загрузчик, LK, preloader, NVRAM или разделы eMMC.");
            card("Заблокированные операции", "Нет автоматической прошивки, форматирования, изменения таблицы разделов или запуска kexec. Эти функции нельзя включать до проверки способа восстановления и успешной загрузки ядра.");
            card("Версия", "P50 Linux Manager 0.3.1 (SMP trace)\nAndroid 8.1+\nRoot через Magisk нужен для расширенной диагностики.");
        }
    }

    private Button makeButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        return b;
    }

    private interface Task { String run() throws Exception; }

    private void runTask(Button button, Task task) {
        button.setEnabled(false);
        status.setText("Выполняется: " + currentPage + " …");
        output = new TextView(this);
        output.setTextColor(0xFFE5E7EB);
        output.setTextSize(12);
        output.setTypeface(Typeface.MONOSPACE);
        output.setText("Сбор данных…");
        content.addView(output);
        new Thread(() -> {
            String result;
            try { result = task.run(); }
            catch (Exception e) { result = "ОШИБКА: " + e.getClass().getSimpleName() + ": " + e.getMessage(); }
            final String text = result;
            runOnUiThread(() -> {
                output.setText(text);
                status.setText("Готово • " + currentPage + " • READ-ONLY");
                button.setEnabled(true);
            });
        }).start();
    }

    private File installPayload() throws Exception {
        payloadDir = new File(getFilesDir(), "linux-payload");
        if (!payloadDir.exists() && !payloadDir.mkdirs()) throw new IOException("Не удалось создать каталог payload");
        String[] names = {"Image", "board.dtb", "initramfs.cpio.gzdata", "kexec", "BUILD-INFO.txt", "SHA256SUMS.txt", "KEXEC-LICENSE.txt"};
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
        String[] required = {"Image", "board.dtb", "initramfs.cpio.gzdata", "kexec"};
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
        Thread reader = new Thread(() -> {
            try {
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) != -1) {
                    synchronized (bytes) { bytes.write(buffer, 0, n); }
                }
            } catch (IOException ignored) { }
        }, "root-output-reader");
        reader.start();
        boolean finished = p.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        if (!finished) {
            p.destroy();
            if (p.isAlive()) p.destroyForcibly();
            reader.join(1500);
            return "ROOT_COMMAND_STATUS=TIMEOUT\n" + readCaptured(bytes);
        }
        reader.join(1500);
        return "ROOT_COMMAND_EXIT=" + p.exitValue() + "\n" + readCaptured(bytes);
    }

    private String readCaptured(ByteArrayOutputStream bytes) throws Exception {
        synchronized (bytes) { return bytes.toString("UTF-8"); }
    }

    private String commonChecks(String dir) {
        String source = q(dir);
        return "set -eu\nSRC=" + source + "\nSTAGE=/data/local/tmp/k55-linux\nmkdir -p \"$STAGE\"\n" +
            "for f in Image board.dtb initramfs.cpio.gzdata kexec; do cp \"$SRC/$f\" \"$STAGE/$f\"; done\n" +
            "chmod 700 \"$STAGE/kexec\"\nP=\"$STAGE\"\nKEXEC=\"$P/kexec\"\n" +
            "echo '=== ROOT ==='; id; test \"$(id -u)\" = 0 || { echo ROOT_REQUIRED; exit 20; }\n" +
            "echo '=== DEVICE ==='; echo BOARD=$(getprop ro.product.board); echo MODEL=$(getprop ro.product.model); echo KERNEL=$(uname -a)\n" +
            "RUNNING=$(uname -r); echo \"RUNNING_KERNEL=$RUNNING; PAYLOAD_KERNEL=3.18.119\"; case \"$RUNNING\" in 3.18.119*) echo KERNEL_RELEASE_MATCH;; *) echo KERNEL_RELEASE_DIFFERS_KEXEC_REQUIRED;; esac; " +
            "echo \"=== RUNNING KERNEL KEXEC CONFIG ===\"; KCFG=UNKNOWN; if [ -r /proc/config.gz ]; then KCFG=$(zcat /proc/config.gz 2>/dev/null | grep -E \"^CONFIG_KEXEC(=|_FILE=)\" | tr \"\\n\" \" \" || true); elif [ -r \"/boot/config-$RUNNING\" ]; then KCFG=$(grep -E \"^CONFIG_KEXEC(=|_FILE=)\" \"/boot/config-$RUNNING\" | tr \"\\n\" \" \" || true); fi; if [ -n \"$KCFG\" ]; then echo \"$KCFG\"; else echo KEXEC_CONFIG_NOT_EXPOSED; fi; " +
            "case \" $KCFG \" in *\"CONFIG_KEXEC=y\"*) echo RUNNING_KERNEL_CONFIG_KEXEC_ENABLED;; *) if [ \"$KCFG\" = UNKNOWN ]; then echo RUNNING_KERNEL_KEXEC_SUPPORT_UNCONFIRMED; else echo RUNNING_KERNEL_KEXEC_CONFIG_NOT_CONFIRMED; fi;; esac\n" +
            "BOARD=$(getprop ro.product.board); case \"$BOARD\" in *k55v1_64*) ;; *) echo WRONG_BOARD_expected_k55v1_64; exit 21;; esac\n" +
            "COMPAT=$(tr '\\000' '\\n' </proc/device-tree/compatible 2>/dev/null || true); echo \"$COMPAT\"; echo \"$COMPAT\" | grep -q 'mediatek,MT6755' || { echo WRONG_DEVICE_TREE_COMPATIBLE; exit 22; }\n" +
            "for f in Image board.dtb initramfs.cpio.gzdata kexec; do test -s \"$P/$f\" || { echo MISSING:$f; exit 23; }; done\n" +
            "echo '=== USB DEVICE ==='; test -b /dev/block/sda || test -b /dev/sda || { echo USB_DISK_NOT_FOUND; exit 24; }; " +
            "test \"$(cat /sys/block/sda/removable 2>/dev/null || echo 0)\" = 1 || { echo sda_is_not_removable; exit 25; }; " +
            "echo 'Removable USB detected; no writes will be performed.'\n";
    }

    private String scanScript(String dir) {
        return commonChecks(dir) +
            "MNT=/data/local/tmp/k55-linux/scan; mkdir -p \"$MNT\"; FOUND=''; FOUND_INIT=''; SEEN=' '; PART_COUNT=0; MEDIA_ARM64=0; MEDIA_X86=0; CASPER_MEDIA=0; " +
            "echo '=== USB BLOCK NODES (READ ONLY) ==='; ls -l /dev/block/sda* /dev/sda* 2>/dev/null || true; " +
            "echo '=== SCAN WHOLE DISK AND PARTITIONS FOR UBUNTU ROOT ==='; " +
            "for PART in /dev/block/sda /dev/sda /dev/block/sda[0-9]* /dev/sda[0-9]*; do " +
            "[ -b \"$PART\" ] || continue; BASE=$(basename \"$PART\"); " +
            "case \"$SEEN\" in *\" $BASE \"*) continue;; esac; SEEN=\"$SEEN$BASE \"; PART_COUNT=$((PART_COUNT+1)); " +
            "echo \"CHECK_BLOCK_DEVICE=$PART\"; " +
            "if mount -t ext4 -o ro,noload \"$PART\" \"$MNT\"; then " +
            "echo \"EXT4_MOUNT_OK=$PART\"; " +
            "if [ -f \"$MNT/etc/os-release\" ] && grep -qi '^ID=ubuntu$' \"$MNT/etc/os-release\"; then " +
            "for INIT in \"$MNT/sbin/init\" \"$MNT/lib/systemd/systemd\" \"$MNT/usr/lib/systemd/systemd\"; do " +
            "[ -f \"$INIT\" ] || continue; " +
            "if [ -L \"$INIT\" ]; then echo \"INIT_SYMLINK_SKIPPED=$INIT\"; continue; fi; " +
            "MAGIC=$(od -An -tx1 -j0 -N4 \"$INIT\" 2>/dev/null | tr -d ' '); " +
            "CLASS=$(od -An -tu1 -j4 -N1 \"$INIT\" 2>/dev/null | tr -d ' '); " +
            "MACH=$(od -An -tu2 -j18 -N2 \"$INIT\" 2>/dev/null | tr -d ' '); " +
            "echo \"INIT_CANDIDATE=$INIT ELF_MAGIC=$MAGIC ELF_CLASS=$CLASS ELF_MACHINE=$MACH\"; " +
            "if [ \"$MAGIC\" = '7f454c46' ] && [ \"$CLASS\" = '2' ] && [ \"$MACH\" = '183' ]; then " +
            "FOUND=\"$PART\"; FOUND_INIT=\"$INIT\"; break; fi; " +
            "if [ \"$MACH\" = '62' ]; then echo \"X86_64_UBUNTU_ROOT_NOT_SUPPORTED=$PART\"; fi; " +
            "done; else echo \"NOT_UBUNTU_ROOT=$PART\"; fi; " +
            "umount \"$MNT\" || true; else echo \"EXT4_MOUNT_FAILED=$PART\"; fi; " +
            "if [ -n \"$FOUND\" ]; then break; fi; done; " +
            "if [ -n \"$FOUND\" ]; then echo \"ARM64_UBUNTU_ROOT=$FOUND\"; echo \"ARM64_UBUNTU_INIT=$FOUND_INIT\"; " +
            "echo 'ROOTFS_CHECK=Ubuntu ext4 with ELF64 AArch64 init'; exit 0; fi; " +
            "echo '=== CHECK INSTALLER MEDIA (ISO9660/VFAT) ==='; SEEN=' '; " +
            "for PART in /dev/block/sda /dev/sda /dev/block/sda[0-9]* /dev/sda[0-9]*; do " +
            "[ -b \"$PART\" ] || continue; BASE=$(basename \"$PART\"); " +
            "case \"$SEEN\" in *\" $BASE \"*) continue;; esac; SEEN=\"$SEEN$BASE \"; " +
            "for TYPE in vfat iso9660; do " +
            "if mount -t \"$TYPE\" -o ro \"$PART\" \"$MNT\"; then " +
            "if [ -e \"$MNT/EFI/BOOT/BOOTAA64.EFI\" ]; then MEDIA_ARM64=1; echo \"ARM64_INSTALLER_EFI_FOUND=$PART\"; fi; " +
            "if [ -e \"$MNT/EFI/BOOT/BOOTX64.EFI\" ]; then MEDIA_X86=1; echo \"X86_64_INSTALLER_EFI_FOUND=$PART\"; fi; " +
            "if [ -e \"$MNT/casper/filesystem.squashfs\" ]; then CASPER_MEDIA=1; echo \"UBUNTU_CASPER_SQUASHFS_FOUND=$PART\"; fi; " +
            "if [ -s \"$MNT/casper/initrd\" ]; then echo \"UBUNTU_CASPER_INITRD_FOUND=$PART\"; fi; " +
            "umount \"$MNT\" || true; else echo \"$TYPE mount failed: $PART\"; fi; " +
            "done; done; " +
            "echo '=== SCAN RESULT ==='; echo \"USB_BLOCK_NODES_SCANNED=$PART_COUNT\"; " +
            "if [ \"$MEDIA_ARM64\" = '1' ] && [ \"$CASPER_MEDIA\" = '1' ]; then " +
            "echo 'ARM64_UBUNTU_INSTALL_MEDIA_FOUND_NOT_INSTALLED_ROOTFS'; " +
            "elif [ \"$MEDIA_X86\" = '1' ] || [ \"$CASPER_MEDIA\" = '1' ]; then " +
            "echo 'UBUNTU_INSTALL_MEDIA_FOUND_ARCH_OR_ROOTFS_NOT_CONFIRMED'; " +
            "else echo 'NO_SUPPORTED_UBUNTU_ROOT_OR_INSTALLER_MEDIA_FOUND'; fi; " +
            "echo 'NO_ARM64_EXT4_ROOT_FOUND'; exit 41\n";
    }

    private String installerScript(String dir, boolean execute) {
        String finish;
        if (execute) {
            finish = "\"$KEXEC\" -l \"$P/Image\" --initrd=\"$INITRD\" --dtb=\"$P/board.dtb\" --command-line=\"$CMDLINE\"; " +
                "sync; echo '=== EXECUTING UBUNTU INITRD ON K55 KERNEL: ANDROID WILL STOP ==='; \"$KEXEC\" -e\n";
        } else {
            finish = "echo '=== KEXEC PRE-FLIGHT: K55 IMAGE + K55 DTB + UBUNTU INITRD ==='; " +
                "\"$KEXEC\" -l \"$P/Image\" --initrd=\"$INITRD\" --dtb=\"$P/board.dtb\" --command-line=\"$CMDLINE\"; " +
                "\"$KEXEC\" -u; echo INSTALLER_KEXEC_TEST_OK\n";
        }
        return commonChecks(dir) +
            "MNT=/data/local/tmp/k55-linux/installer-mnt; mkdir -p \"$MNT\"; INITRD=/data/local/tmp/k55-linux/installer-initrd; FOUND=0; ARM64_EFI=0; X86_EFI=0; " +
            "echo '=== FIND ARM64 UBUNTU CASPER INITRD ON USB (READ ONLY) ==='; " +
            "for PART in /dev/block/sda /dev/sda /dev/block/sda[0-9]* /dev/sda[0-9]*; do [ -b \"$PART\" ] || continue; " +
            "for TYPE in iso9660 vfat ext4; do OPT=ro; [ \"$TYPE\" = ext4 ] && OPT=ro,noload; " +
            "if mount -t \"$TYPE\" -o \"$OPT\" \"$PART\" \"$MNT\"; then " +
            "[ -e \"$MNT/EFI/BOOT/BOOTAA64.EFI\" ] && ARM64_EFI=1; " +
            "[ -e \"$MNT/EFI/BOOT/BOOTX64.EFI\" ] && X86_EFI=1; " +
            "if [ \"$X86_EFI\" = 1 ] && [ \"$ARM64_EFI\" = 0 ]; then echo X86_64_INSTALLER_NOT_SUPPORTED; " +
            "elif [ \"$ARM64_EFI\" = 1 ] && [ -s \"$MNT/casper/initrd\" ] && [ -s \"$MNT/casper/filesystem.squashfs\" ]; then " +
            "cp \"$MNT/casper/initrd\" \"$INITRD\"; FOUND=1; echo \"ARM64_UBUNTU_CASPER_FOUND=$PART\"; " +
            "else echo \"CASPER_OR_ARM64_MARKERS_MISSING=$PART\"; fi; " +
            "umount \"$MNT\" || true; [ \"$FOUND\" = 1 ] && break; " +
            "else echo \"$TYPE mount failed: $PART\"; fi; done; [ \"$FOUND\" = 1 ] && break; done; " +
            "test \"$FOUND\" = 1 || { echo ARM64_UBUNTU_CASPER_INITRD_NOT_FOUND; exit 43; }; " +
            "test -s \"$P/Image\" && test -s \"$P/board.dtb\" || { echo K55_KERNEL_OR_DTB_MISSING; exit 44; }; " +
            "echo 'KERNEL_SOURCE=embedded_K55_Image_3.18.119'; echo 'DTB_SOURCE=embedded_k55v1_64_bsp.dtb'; " +
            "echo 'CASPER_VMLINUZ_IGNORED=1 (generic installer kernel is not used)'; " +
            "echo '=== UBUNTU INITRD AND K55 KERNEL COMPATIBILITY IS NOT YET HARDWARE-VALIDATED ==='; " +
            "CMDLINE='boot=casper rootwait ro console=tty0 loglevel=7'; " +
            "echo \"INSTALLER_CMDLINE=$CMDLINE\"; " + finish;
    }

    private String checkUsb() throws Exception {
        File dir = installPayload();
        String rootfs = runRoot(scanScript(dir.getAbsolutePath()), 180);
        return "Встроенные компоненты проверены по SHA-256. USB не изменяется.\n" +
            "Запуск kexec отключён: ядро Android 3.18.79 ранее вернуло ENOSYS.\n" +
            "========== ПРОВЕРКА USB ==========\n" + rootfs;
    }

    private String launchUbuntuInstaller() throws Exception {
        File dir = installPayload();
        String preflight = runRoot(installerScript(dir.getAbsolutePath(), false), 240);
        if (!preflight.contains("INSTALLER_KEXEC_TEST_OK")) {
            throw new IOException("Проверка ARM64-установщика или kexec не прошла. Запуск отменён.\n" + preflight);
        }
        throw new IOException("K55_BOOT_HANDOFF_NOT_VALIDATED: kexec load/unload test passed, but the previous P50 recovery boot stopped during early CPU bring-up. Execution is intentionally withheld until that kernel boot is validated.\n" + preflight);
    }

    private String checkUbuntu() throws Exception {
        File dir = installPayload();
        return "Встроенные компоненты проверены по SHA-256.\nФлешка используется только для чтения.\n" +
            runRoot(scanScript(dir.getAbsolutePath()), 180);
    }

    private String findRootPartition(String output) throws Exception {
        Matcher m = Pattern.compile("ARM64_UBUNTU_ROOT=(/dev/(?:block/)?sda(?:[0-9]+)?)").matcher(output);
        if (!m.find()) throw new IOException("Не найден существующий ARM64 Ubuntu root-раздел. Проверь архитектуру и разметку флешки.\n" + output);
        return m.group(1);
    }

    private String launchUbuntu() throws Exception {
        File dir = installPayload();
        String scan = runRoot(scanScript(dir.getAbsolutePath()), 180);
        if (!scan.contains("ARM64_UBUNTU_ROOT=")) {
            throw new IOException("Не найден установленный Ubuntu ARM64 root-раздел.\n" + scan);
        }
        String part = findRootPartition(scan);
        String probeScript = commonChecks(dir.getAbsolutePath()) +
            "CMDLINE=" + q("console=tty0 root=" + part + " rootfstype=ext4 rootwait rw loglevel=7") + "\n" +
            "\"$KEXEC\" -l \"$P/Image\" --initrd=\"$P/initramfs.cpio.gzdata\" --dtb=\"$P/board.dtb\" --command-line=\"$CMDLINE\"; " +
            "\"$KEXEC\" -u; echo KEXEC_TEST_OK\n";
        String probe = runRoot(probeScript, 120);
        if (!probe.contains("KEXEC_TEST_OK")) {
            throw new IOException("KEXEC_LOAD_PREFLIGHT_FAILED: Android kernel не принял загрузку ядра.\n" + probe);
        }
        throw new IOException("K55_BOOT_HANDOFF_NOT_VALIDATED: проверка kexec прошла, но прежняя загрузка P50 остановилась на раннем запуске CPU. Передача управления не выполнена.");
    }

    private String rebootBootloader() throws Exception {
        String script = "set -eu; test \"$(id -u)\" = 0; " +
            "echo '=== BOOTLOADER REQUEST ==='; " +
            "echo MODEL=$(getprop ro.product.model); echo BOARD=$(getprop ro.product.board); " +
            "echo BOOTMODE=$(getprop ro.bootmode); echo SLOT=$(getprop ro.boot.slot_suffix); " +
            "echo 'Requesting Android reboot bootloader; no partitions will be written.'; " +
            "sync; reboot bootloader";
        return runRoot(script, 8);
    }
}
