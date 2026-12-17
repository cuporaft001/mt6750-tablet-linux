# MT6750 Ubuntu Launcher — 0.1-alpha

Diagnostic Android companion for the MT6750V/C tablet project.

## Current functionality
- Requests root using `su`.
- Reports device/kernel details, selected kernel configuration, supported filesystems, kexec availability, USB block devices and Ubuntu ISO mount.
- Saves a diagnostic report in the app's external-files directory.

## Safety
This alpha does **not** write boot, recovery, LK, or eMMC partitions. It does not reboot or invoke kexec. It is not yet a Linux bootloader and does not claim that Ubuntu can boot.

The currently observed Android kernel lacks SquashFS support, while Ubuntu Live uses layered SquashFS files. A safe handoff needs a compatible MT6750 kernel/initramfs and verified boot method first.

## Build
Requires JDK 17, Android SDK 35, Gradle 8.7 and Android Gradle Plugin 8.6.1.

```sh
gradle assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`
