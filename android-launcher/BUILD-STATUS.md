# P50 Linux Manager — build and boot contract

Target: P50 / MT6755 / board `k55v1_64`, Android 8.1, stock kernel 3.18.79.

## What CI is expected to produce
The integrated GitHub Actions workflow builds the pinned K55-family Linux 3.18.119 kernel, board DTB, ARM64 rescue initramfs, packages the payload into the Android APK, and uploads the APK as a workflow artifact.

## Hard boot constraint
The stock Android kernel returned `kexec_load: Function not implemented` (ENOSYS). The app must not call kexec on this kernel. The fact that LK previously jumped to the rescue kernel entry does not prove the kernel completed early initialization: expdb showed a CPU bring-up/watchdog timeout and no confirmed Linux init.

## Safety contract
- Build and package only; do not flash any eMMC partition.
- Do not write to USB during detection or validation.
- Do not invoke kexec from Android 3.18.79.
- Do not change VPN, network, bootloader, LK, preloader, NVRAM/NVDATA, or RPMB.
- Treat a successful GitHub build as compile/package validation only, never as proof of physical boot.

## Next technical gate
Resolve early kernel boot/SMP on the exact board using the observed P50 boot/recovery images, board DTB/DTBO and captured logs. Only after a verified boot path exists should the app expose an explicit Rescue/Linux handoff action. The app must report that USB rootfs launch is unavailable until the handoff mechanism is validated.
