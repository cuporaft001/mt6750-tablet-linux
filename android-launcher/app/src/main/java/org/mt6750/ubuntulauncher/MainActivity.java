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

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFF111827);
        getWindow().setNavigationBarColor(0xFF111827);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 28, 24, 20);
        root.setBackgroundColor(0xFF0B1220);

        TextView title = new TextView(this);
        title.setText("K55 Ubuntu USB Boot");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(25);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Запуск ARM64-установщика Ubuntu с USB через kexec. Совместимость с MT6755 требует проверки.");
        subtitle.setTextColor(0xFFB8C4D8);
        subtitle.setTextSize(14);
        subtitle.setPadding(0, 8, 0, 18);
        root.addView(subtitle);

        checkButton = makeButton("1. Проверить USB и встроенное ядро");
        launchButton = makeButton("2. ЗАПУСТИТЬ UBUNTU С USB");
        installerLaunchButton = launchButton;
        
        root.addView(checkButton);
        root.addView(launchButton);



        output = new TextView(this);
        output.setTextColor(0xFFE5E7EB);
        output.setTextSize(13);
        output.setTypeface(Typeface.MONOSPACE);
        output.setText("На USB нужен ARM64-носитель Ubuntu с EFI/BOOT/BOOTAA64.EFI и casper/vmlinuz + casper/initrd. Установка на внутренний накопитель выполняется отдельно установщиком.");
        output.setPadding(0, 18, 0, 0);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        checkButton.setOnClickListener(v -> runTask(checkButton, this::checkUsb));
        launchButton.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Запустить установщик Ubuntu ARM64?")
            .setMessage("Приложение попробует загрузить ядро и initrd установочного носителя через kexec. Android будет остановлен. Совместимость установщика с MT6755 не гарантирована. Не начинайте установку на внутренний накопитель, пока не проверите выбранный диск и резервные копии.")
            .setNegativeButton("Отмена", (d, w) -> {})
            .setPositiveButton("Запустить установщик", (d, w) -> runTask(launchButton, this::launchUbuntuInstaller))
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
        launchButton.setEnabled(enabled);
        installerLaunchButton.setEnabled(enabled);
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
            return "ROOT_COMMAND_STATUS=TIMEOUT\\n" + readCaptured(bytes);
        }
        reader.join(1500);
        return "ROOT_COMMAND_EXIT=" + p.exitValue() + "\\n" + readCaptured(bytes);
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
            "RUNNING=$(uname -r); echo \"RUNNING_KERNEL=$RUNNING; PAYLOAD_KERNEL=3.18.119\"; case \"$RUNNING\" in 3.18.119*) echo KERNEL_RELEASE_MATCH;; *) echo KERNEL_RELEASE_DIFFERS_ATTEMPTING_KEXEC_LOAD_ONLY_NO_FLASH_WRITES;; esac\n" +
            "BOARD=$(getprop ro.product.board); case \"$BOARD\" in *k55v1_64*) ;; *) echo WRONG_BOARD_expected_k55v1_64; exit 21;; esac\n" +
            "COMPAT=$(tr '\\000' '\\n' </proc/device-tree/compatible 2>/dev/null || true); echo \"$COMPAT\"; echo \"$COMPAT\" | grep -q 'mediatek,MT6755' || { echo WRONG_DEVICE_TREE_COMPATIBLE; exit 22; }\n" +
            "for f in Image board.dtb initramfs.cpio.gzdata kexec; do test -s \"$P/$f\" || { echo MISSING:$f; exit 23; }; done\n" +
            "echo '=== USB DEVICE ==='; test -b /dev/block/sda || test -b /dev/sda || { echo USB_DISK_NOT_FOUND; exit 24; }; " +
            "test \"$(cat /sys/block/sda/removable 2>/dev/null || echo 0)\" = 1 || { echo sda_is_not_removable; exit 25; }; " +
            "echo 'Removable USB detected; no writes will be performed.'\n";
    }

    private String scanScript(String dir) {
        return commonChecks(dir) +
            "MNT=/data/local/tmp/k55-linux/scan; mkdir -p \"$MNT\"; FOUND=''; " +
            "echo '=== SCAN EXISTING USB PARTITIONS (READ ONLY) ==='; " +
            "for PART in /dev/block/sda[0-9]* /dev/sda[0-9]*; do " +
            "[ -b \"$PART\" ] || continue; " +
            "if mount -t ext4 -o ro,noload \"$PART\" \"$MNT\" 2>/dev/null; then " +
            "INIT=$(readlink -f \"$MNT/sbin/init\" 2>/dev/null || echo \"$MNT/sbin/init\"); " +
            "if [ -f \"$INIT\" ]; then MACH=$(od -An -tu2 -j18 -N2 \"$INIT\" 2>/dev/null | tr -d ' '); " +
            "if [ \"$MACH\" = 183 ]; then BASE=${PART##*/}; FOUND=/dev/$BASE; echo \"ARM64_UBUNTU_ROOT=$FOUND\"; umount \"$MNT\"; break; " +
            "elif [ \"$MACH\" = 62 ]; then echo \"X86_64_UBUNTU_ROOT_NOT_SUPPORTED=$PART\"; else echo \"NON_ARM64_ROOT=$PART ELF_MACHINE=$MACH\"; fi; fi; umount \"$MNT\"; fi; done; " +
            "if [ -z \"$FOUND\" ]; then " +
            "for PART in /dev/block/sda[0-9]* /dev/sda[0-9]*; do [ -b \"$PART\" ] || continue; " +
            "for TYPE in vfat iso9660; do if mount -t \"$TYPE\" -o ro \"$PART\" \"$MNT\" 2>/dev/null; then " +
            "if [ -e \"$MNT/EFI/BOOT/BOOTX64.EFI\" ]; then echo 'X86_64_UBUNTU_INSTALL_MEDIA detected (not bootable on this ARM64 tablet)'; fi; " +
            "if [ -e \"$MNT/EFI/BOOT/BOOTAA64.EFI\" ]; then echo 'ARM64_UBUNTU_INSTALL_MEDIA detected; this is installer media, not an installed root filesystem'; fi; " +
            "umount \"$MNT\"; fi; done; done; " +
            "echo 'NO_ARM64_EXT4_ROOT_FOUND'; exit 41; fi\n" +
            "echo '=== KEXEC LOAD/UNLOAD TEST ==='; CMDLINE=\"console=tty0 root=$FOUND rootfstype=ext4 rootwait rw loglevel=7\"; " +
            "\"$KEXEC\" -l \"$P/Image\" --initrd=\"$P/initramfs.cpio.gzdata\" --dtb=\"$P/board.dtb\" --command-line=\"$CMDLINE\"; " +
            "\"$KEXEC\" -u; echo KEXEC_TEST_OK\n";
    }


    private String installerScript(String dir, boolean execute) {
        String finish;
        if (execute) {
            finish = "mkdir -p \"$P/kexec-tmp\"; chmod 700 \"$P/kexec-tmp\"; " +
                "export TMPDIR=\"$P/kexec-tmp\" TMP=\"$P/kexec-tmp\" TEMP=\"$P/kexec-tmp\"; " +
                "touch \"$TMPDIR/.write-test\" || { echo KEXEC_TEMP_DIR_NOT_WRITABLE; exit 51; }; rm -f \"$TMPDIR/.write-test\"; " +
                "echo \"KEXEC_TMPDIR=$TMPDIR\"; " +
                "\"$KEXEC\" -l \"$KERNEL\" --initrd=\"$INITRD\" --dtb=\"$P/board.dtb\" --command-line=\"$CMDLINE\"; " +
                "sync; echo '=== EXECUTING UBUNTU INSTALLER: ANDROID WILL STOP ==='; \"$KEXEC\" -e\n";
        } else {
            finish = "mkdir -p \"$P/kexec-tmp\"; chmod 700 \"$P/kexec-tmp\"; " +
                "export TMPDIR=\"$P/kexec-tmp\" TMP=\"$P/kexec-tmp\" TEMP=\"$P/kexec-tmp\"; " +
                "touch \"$TMPDIR/.write-test\" || { echo KEXEC_TEMP_DIR_NOT_WRITABLE; exit 51; }; rm -f \"$TMPDIR/.write-test\"; " +
                "echo \"KEXEC_TMPDIR=$TMPDIR\"; ls -ld \"$TMPDIR\"; " +
                "echo '=== KEXEC INSTALLER PRE-FLIGHT ==='; " +
                "\"$KEXEC\" -l \"$KERNEL\" --initrd=\"$INITRD\" --dtb=\"$P/board.dtb\" --command-line=\"$CMDLINE\"; " +
                "\"$KEXEC\" -u; echo INSTALLER_KEXEC_TEST_OK\n";
        }

        return commonChecks(dir) +
            "MNT=/data/local/tmp/k55-linux/installer-mnt; mkdir -p \"$MNT\"; " +
            "KERNEL=/data/local/tmp/k55-linux/installer-vmlinuz; INITRD=/data/local/tmp/k55-linux/installer-initrd; FOUND=0; ARM64_EFI_SEEN=0; X64_EFI_SEEN=0; " +
            "echo '=== SEARCH ARM64 UBUNTU INSTALLER ACROSS ALL USB PARTITIONS (READ ONLY) ==='; " +
            "for PART in /dev/block/sda[0-9]* /dev/sda[0-9]*; do [ -b \"$PART\" ] || continue; " +
            "for TYPE in vfat iso9660; do if mount -t \"$TYPE\" -o ro \"$PART\" \"$MNT\" 2>/dev/null; then " +
            "[ -e \"$MNT/EFI/BOOT/BOOTAA64.EFI\" ] && ARM64_EFI_SEEN=1; " +
            "[ -e \"$MNT/EFI/BOOT/BOOTX64.EFI\" ] && X64_EFI_SEEN=1; umount \"$MNT\"; fi; done; done; " +
            "echo \"ARM64_EFI_SEEN=$ARM64_EFI_SEEN X64_EFI_SEEN=$X64_EFI_SEEN\"; " +
            "for PART in /dev/block/sda[0-9]* /dev/sda[0-9]*; do " +
            "[ -b \"$PART\" ] || continue; " +
            "for TYPE in iso9660 vfat ext4; do OPT=ro; [ \"$TYPE\" = ext4 ] && OPT=ro,noload; " +
            "if mount -t \"$TYPE\" -o \"$OPT\" \"$PART\" \"$MNT\" 2>/dev/null; then " +
            "if [ -e \"$MNT/EFI/BOOT/BOOTX64.EFI\" ] && [ ! -e \"$MNT/EFI/BOOT/BOOTAA64.EFI\" ]; then " +
            "echo 'X86_64_UBUNTU_INSTALL_MEDIA: AMD64 installer cannot run on this ARM64 tablet'; fi; " +
            "if [ -s \"$MNT/casper/vmlinuz\" ] && [ -s \"$MNT/casper/initrd\" ]; then " +
            "cp \"$MNT/casper/vmlinuz\" \"$KERNEL\"; cp \"$MNT/casper/initrd\" \"$INITRD\"; " +
            "CFG=''; for C in boot/grub/grub.cfg grub/grub.cfg EFI/BOOT/grub.cfg; do " +
            "if [ -s \"$MNT/$C\" ]; then CFG=\"$MNT/$C\"; break; fi; done; " +
            "KLINE=''; if [ -n \"$CFG\" ]; then KLINE=$(grep -m1 -E '^[[:space:]]*linux(efi)?[[:space:]]+.*vmlinuz' \"$CFG\" 2>/dev/null || true); fi; " +
            "ARGS=$(printf '%s\\n' \"$KLINE\" | sed -E 's/^[[:space:]]*linux(efi)?[[:space:]]+[^[:space:]]+[[:space:]]*//'); " +
            "[ -n \"$ARGS\" ] || ARGS='boot=casper'; " +
            "case \" $ARGS \" in *' boot=casper '*) ;; *) ARGS=\"boot=casper $ARGS\";; esac; " +
            "case \" $ARGS \" in *' ip='*) ;; *) ARGS=\"$ARGS ip=dhcp\";; esac; " +
            "printf '%s\\n' \"$ARGS\" > /data/local/tmp/k55-linux/installer-cmdline.txt; " +
            "FOUND=1; echo \"ARM64_INSTALLER_FILES_FOUND on $PART\"; fi; " +
            "umount \"$MNT\"; fi; " +
            "done; [ \"$FOUND\" = 1 ] && break; done; " +
            "test \"$ARM64_EFI_SEEN\" = 1 || { if [ \"$X64_EFI_SEEN\" = 1 ]; then echo 'X86_64_UBUNTU_INSTALL_MEDIA: AMD64 EFI loader found, ARM64 loader missing'; else echo 'ARM64_EFI_LOADER_NOT_FOUND'; fi; exit 43; }; " +
            "test \"$FOUND\" = 1 || { echo 'ARM64_EFI_FOUND_BUT_CASPER_KERNEL_OR_INITRD_MISSING'; exit 43; }; " +
            "MAGIC=$(od -An -tx1 -j56 -N4 \"$KERNEL\" 2>/dev/null | tr -d ' \\n'); " +
            "echo \"Installer kernel header offset 56: $MAGIC; kexec-tools will validate the actual ARM64 image format\"; " +
            "CMDLINE=$(cat /data/local/tmp/k55-linux/installer-cmdline.txt); " +
            "case \" $CMDLINE \" in *' console='*) ;; *) CMDLINE=\"$CMDLINE console=tty0\";; esac; " +
            "echo 'ARM64 installer kernel and initrd copied to Android temporary storage; USB remains read-only.'; " +
            "echo \"INSTALLER_CMDLINE=$CMDLINE\"; " + finish;
    }

    private String checkUsb() throws Exception {
        File dir = installPayload();
        String rootfs = runRoot(scanScript(dir.getAbsolutePath()), 180);
        String installer = runRoot(installerScript(dir.getAbsolutePath(), false), 240);
        return "Встроенные компоненты проверены по SHA-256. USB не изменяется.\n\n" +
            "========== УСТАНОВЛЕННАЯ UBUNTU ==========\n" + rootfs + "\n" +
            "========== УСТАНОВЩИК UBUNTU ARM64 ==========\n" + installer;
    }

    private String launchUbuntuInstaller() throws Exception {
        File dir = installPayload();
        String preflight = runRoot(installerScript(dir.getAbsolutePath(), false), 240);
        if (!preflight.contains("INSTALLER_KEXEC_TEST_OK")) {
            throw new IOException("Проверка ARM64-установщика или kexec не прошла. Запуск отменён.\\n" + preflight);
        }
        String confirmation = "Проверка kexec пройдена. Запускаю найденный ARM64-установщик.\\n" + preflight;
        String execution = runRoot(installerScript(dir.getAbsolutePath(), true), 120);
        return confirmation + "\\n========== ЗАПУСК УСТАНОВЩИКА ==========" + "\\n" + execution;
    }

    private String checkUbuntu() throws Exception {
        File dir = installPayload();
        return "Встроенные компоненты проверены по SHA-256.\nФлешка используется только для чтения.\n" +
            runRoot(scanScript(dir.getAbsolutePath()), 180);
    }

    private String findRootPartition(String output) throws Exception {
        Matcher m = Pattern.compile("ARM64_UBUNTU_ROOT=(/dev/(?:block/)?sda[0-9]+)").matcher(output);
        if (!m.find()) throw new IOException("Не найден существующий ARM64 Ubuntu root-раздел. Проверь архитектуру и разметку флешки.\n" + output);
        return m.group(1);
    }

    private String launchUbuntu() throws Exception {
        File dir = installPayload();
        String scan = runRoot(scanScript(dir.getAbsolutePath()), 180);
        if (!scan.contains("KEXEC_TEST_OK")) throw new IOException("Проверка kexec или Ubuntu не прошла. Запуск отменён.\n" + scan);
        String part = findRootPartition(scan);
        String script = commonChecks(dir.getAbsolutePath()) +
            "ROOTPART=" + q(part) + "\n" +
            "echo '=== FINAL READ-ONLY ROOT CHECK ==='; MNT=/data/local/tmp/k55-linux/final; mkdir -p \"$MNT\"; " +
            "mount -t ext4 -o ro,noload \"$ROOTPART\" \"$MNT\"; INIT=$(readlink -f \"$MNT/sbin/init\"); " +
            "MACH=$(od -An -tu2 -j18 -N2 \"$INIT\" | tr -d ' '); umount \"$MNT\"; " +
            "test \"$MACH\" = 183 || { echo ROOT_ARCH_CHANGED; exit 42; }\n" +
            "echo '=== LOADING K55 KERNEL WITH EXISTING UBUNTU ROOT ==='; " +
            "CMDLINE=\"console=tty0 root=$ROOTPART rootfstype=ext4 rootwait rw loglevel=7\"; " +
            "\"$KEXEC\" -l \"$P/Image\" --initrd=\"$P/initramfs.cpio.gzdata\" --dtb=\"$P/board.dtb\" --command-line=\"$CMDLINE\"; " +
            "sync; echo '=== EXECUTING KEXEC: ANDROID WILL STOP ==='; \"$KEXEC\" -e\n";
        return runRoot(script, 120);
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
