# P50 Linux Manager — build and boot contract

Target: P50 / MT6755 / board `k55v1_64`, Android 8.1, stock kernel 3.18.79.

## Source fixes in this revision
- USB scan checks the whole removable disk and its partition nodes, not only numbered partitions.
- Ubuntu root detection checks the ELF64 AArch64 systemd binary inside the mounted filesystem. It no longer resolves an absolute guest `/sbin/init` symlink in Android's host root.
- Installer-media detection reports ARM64 EFI, x86_64 EFI, Casper squashfs, and Casper initrd separately from an installed Ubuntu root filesystem.
- Root/installer scan remains read-only. No format, partition creation, or block-device writes are performed.
- Kexec load/unload is only a preflight. The app does not execute a handoff while P50 early-kernel boot remains unvalidated.

## CI output
The integrated GitHub Actions workflow builds the pinned K55-family Linux 3.18.119 kernel, board DTB, ARM64 rescue initramfs, packages the payload into the Android APK, and uploads the APK as a workflow artifact.

## Hard boot constraint
The stock Android kernel returned `kexec_load: Function not implemented` (ENOSYS). The app must not call kexec on this kernel. The fact that LK previously jumped to the rescue kernel entry does not prove the kernel completed early initialization: expdb showed a CPU bring-up/watchdog timeout and no confirmed Linux init.

## Safety contract
- Build and package only; do not flash any eMMC partition.
- Do not write to USB during detection or validation.
- Do not execute kexec from Android 3.18.79.
- Do not change VPN, network, bootloader, LK, preloader, NVRAM/NVDATA, or RPMB.
- Treat a successful GitHub build as compile/package validation only, never as proof of physical boot.

## Next technical gate
Resolve early kernel boot/SMP on the exact board using the observed P50 boot/recovery images, board DTB/DTBO and captured logs. Only after a verified boot path exists should the app expose an explicit Rescue/Linux handoff action.
