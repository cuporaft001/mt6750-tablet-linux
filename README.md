# MT6750 Tablet Linux

Experimental native ARM64 Linux bring-up for an unidentified MediaTek tablet.

## Target observed so far

| Item | Observed value |
|---|---|
| Android product/model properties | `p50` / `T03S` |
| Device-tree model | `MT6750V/C` |
| Device-tree compatible | `mediatek,MT6755` |
| CPU architecture | `aarch64` |
| Android kernel | `Linux 3.18.79` |
| Android build fingerprint | `T03S/T03S/T03S:8.1.0/O11019/1609328566:user/release-keys` |
| Internal eMMC | `/proc/partitions` reports `mmcblk0`, 30,535,680 sectors of 512 bytes (about 14.6 GiB) |
| USB storage | `sda`, one partition `sda1` |
| Existing live USB | Ubuntu 26.04.1 LTS, `amd64` (not bootable natively on this ARM64 device) |

> The eMMC size is calculated from the raw kernel block count. Earlier estimates were inconsistent; trust `/proc/partitions`.

## Goal

Boot a native ARM64 Linux userspace from USB storage while keeping the stock Android installation recoverable and untouched.

## Current status

**Research / hardware identification only. No target-specific Linux boot image exists yet.**

The device-tree compatible string identifies the MT6755 family, but does not identify the exact board. The separate MT6750-family Linux project for board `k50v1` is a research reference only. Its kernel, DTB, or boot image must not be flashed here unless board compatibility is proven.

## Safety rules

- Never write to `preloader`, `lk`, `boot`, `recovery`, `nvdata`, eMMC boot areas, or any raw block device during initial research.
- Do not assume the bootloader supports booting a kernel from USB OTG.
- Do not assume the device has UEFI.
- Do not flash a DTB or kernel built for a different board.
- Before any boot-chain modification, obtain verified backups and establish a tested recovery path.

## Planned work

1. Identify the exact board, display, touch controller, storage layout, Wi-Fi/Bluetooth combo chip, and bootloader.
2. Locate stock kernel configuration, device tree, and vendor modules/firmware where available.
3. Evaluate existing MT6750/MT6755 kernel work for reusable pieces.
4. Choose a non-destructive boot method, if the bootloader permits one.
5. Build and validate an ARM64 root filesystem for USB storage.
6. Test peripherals incrementally, preserving Android as fallback.

## Repository layout

- `docs/` — hardware notes, research, and test records
- `device/` — target-specific device tree and configuration (only after identified)
- `kernel/` — kernel source references, patches, and configuration
- `boot/` — boot image tooling and documented boot experiments
- `rootfs/` — ARM64 userspace setup
- `scripts/` — reproducible helper scripts

No binary firmware, proprietary blobs, or third-party kernel source is included until its origin and redistribution terms are reviewed.
