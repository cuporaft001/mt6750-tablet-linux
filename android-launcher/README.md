# P50 Linux Manager — 0.2.0

Single-app Android dashboard for the P50 / MediaTek MT6755 tablet (board `k55v1_64`).

## Interface
- Главная — project state and quick checks.
- Устройство — CPU, RAM, display properties, USB and battery diagnostics.
- Память — eMMC partition map and filesystem information (read-only).
- Загрузка — embedded payload integrity and boot parameters.
- Ubuntu — USB scan for an ARM64 Ubuntu root filesystem.
- Журналы — filtered kernel and boot diagnostics.
- Безопасность — explicit read-only safety status.

## Current verified limitations
- The Android 3.18.79 kernel returned `kexec_load: Function not implemented` (ENOSYS); the app therefore does not attempt kexec.
- LK transfer to the Rescue kernel entry was observed in expdb, but early Linux boot did not reach a confirmed init/shell.
- Physical Ubuntu boot, display, touch, Wi-Fi, GPU and other drivers remain unvalidated on this tablet.
- An AMD64 Ubuntu installer cannot run natively on this ARM64 device. The USB scan checks for an ARM64 ext4 root filesystem.
- No app feature writes to eMMC partitions, formats USB, changes VPN/network settings, or flashes bootloader components.

## Build
Requires JDK 17, Android SDK 35, Gradle 8.7 and Android Gradle Plugin 8.6.1.

```sh
gradle assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions builds a debug APK and the integrated K55 payload as separate workflow artifacts. A successful CI build verifies compilation and packaging, not physical boot on the tablet.
