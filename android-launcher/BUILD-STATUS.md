# P50 Linux Manager — build and boot contract

Target: P50 / MT6755 / board `k55v1_64`, Android 8.1, stock kernel 3.18.79.

## Source fixes in this revision
- USB scan checks the whole removable disk and its partition nodes, not only numbered partitions.
- Ubuntu root detection checks the ELF64 AArch64 systemd binary inside the mounted filesystem. It does not resolve an absolute guest `/sbin/init` symlink in Android's host root.
- Installer-media detection reports ARM64 EFI, x86_64 EFI, Casper squashfs, and Casper initrd separately from an installed Ubuntu root filesystem.
- Root/installer detection is read-only and does not format, partition, or write to the USB drive.
- At boot time, the initramfs translates Android's `/dev/block/sdaN` path to the Linux device node `/dev/sdaN`.
- The actual Ubuntu root is mounted read-write with normal ext4 journal handling when the boot handoff runs; this is distinct from the read-only detection phase.
- Kexec load/unload is only a preflight. The app does not execute a handoff while P50 early-kernel boot remains unvalidated.

## CI output
The integrated GitHub Actions workflow builds the pinned K55-family Linux 3.18.119 kernel, board DTB, ARM64 rescue initramfs, packages the payload into the Android APK, and uploads the APK as a workflow artifact.

## Hard boot constraint
The stock Android kernel returned `kexec_load: Function not implemented` (ENOSYS). The app must not call kexec on this kernel. The fact that LK previously jumped to the rescue kernel entry does not prove the kernel completed early initialization: expdb showed a CPU bring-up/watchdog timeout and no confirmed Linux init.

## Safety contract
- Build and package only; do not flash any eMMC partition.
- Do not write to USB during detection or validation.
- The installed USB Ubuntu filesystem is mounted read-write only during an explicitly invoked Linux boot; ext4 may replay its journal at that point.
- Do not execute kexec from Android 3.18.79.
- Do not change VPN, network, bootloader, LK, preloader, NVRAM/NVDATA, or RPMB.
- Treat a successful GitHub build as compile/package validation only, never as proof of physical boot.

## Next technical gate
Resolve early kernel boot/SMP on the exact board using the observed P50 boot/recovery images, board DTB/DTBO and captured logs. Only after a verified boot path exists should the app expose an explicit Rescue/Linux handoff action.

## SMP / WDT trace build (2027-01-02)

The diagnostic workflow now applies a checked source patch to the pinned kernel before configuration/build:
- `mt_psci_cpu_boot()`: markers before/after the PSCI CPU boot callback and before/after the SPM MTCMOS call, with the logical CPU number.
- `spm_mtcmos_ctrl_cpu1()`: MP0 power-status snapshot, entry/return around `spm_mtcmos_ctrl_cpusys0()`, and markers before/after both CPU1 power-status and SRAM-PDN-ACK waits.
- `wd_common_drv.c:start_kicker()`: entry and successful-completion markers.
- The patch script fails the workflow if any expected source fragment is missing or ambiguous.

The Android app's Журналы page now has read-only collection actions for:
- TRACE / SMP / watchdog lines from `/sys/fs/pstore` and `/proc/last_kmsg`;
- matching strings from an expdb by-name node, if exposed;
- matching strings from tee1, tee2 and LK by-name nodes, if exposed.

These are read-only scans. They do not write to, erase, or flash any block device. Missing by-name entries are reported rather than guessed. The app remains a diagnostic companion; the Linux handoff stays disabled.

- CI guard caught that the MP0 cluster power-up condition is shared by four CPU functions; the trace patch is now scoped strictly to `spm_mtcmos_ctrl_cpu1()`, preventing accidental instrumentation of CPU0/2/3.
- C string newline escapes in the patch generator were corrected before the latest rebuild.

- The first scoped-patch CI rerun exposed a second patch-template escaping issue in the WDT completion marker. The Python template now preserves the C `\\n` escape; the next run is the first one using the corrected full patch.
