# Target device profile

Only facts observed from the running tablet are recorded here. Unknown values remain unknown.

## Identity and platform

| Property | Value | Evidence |
|---|---|---|
| Android product/model properties | `p50` / `T03S` | Android properties / build fingerprint |
| Board property | `k55v1_64` | `ro.product.board` |
| Device-tree model | `MT6750V/C` | `/proc/device-tree/model` |
| Device-tree compatible | `mediatek,MT6755` | `/proc/device-tree/compatible` |
| SoC platform properties | `mt6755` | Android properties |
| Kernel | `3.18.79` | `uname -a` |
| Kernel architecture | `aarch64` | `uname -a` |
| Android release property | `8.1.0` | Android property |
| Kernel build string | `#2 SMP PREEMPT Thu Aug 24 16:04:12 CST 2023` | `uname -a` |

## CPU and storage

- CPU architecture: ARM64 / AArch64 (Cortex-A53 reported previously).
- CPU cores listed by sysfs: 8; online at the time of inspection: 0-2.
- Internal eMMC block device: `mmcblk0`.
- `/proc/partitions` reports 30,535,680 blocks for `mmcblk0`. Linux reports this column in 1 KiB blocks: approximately 29.1 GiB.
- 32 numbered eMMC partitions were listed.
- `mmcblk0boot0`, `mmcblk0boot1`, and `mmcblk0rpmb` are also present.
- USB mass storage appeared as `sda`, with one partition `sda1`.

## Mounted partitions

Observed mount paths resolve through the MediaTek MSDC controller's `by-name` directory. Names seen mounted: `system`, `vendor`, `protect1`, `protect2`, `nvdata`, and `cache`. `/data` is mounted through device-mapper `dm-0`.

The complete mapping of all 32 numbered partitions to names has not been captured.

## External USB media

The connected USB drive is approximately 29 GiB and contains Ubuntu 26.04.1 LTS "Resolute Raccoon", **Release amd64** media. This is x86-64 media and is not directly bootable as a native ARM64 Linux system on this tablet.

## Unresolved

- Exact commercial tablet model and board revision.
- Display panel / DSI configuration and touch controller.
- Wi-Fi / Bluetooth combo chip and firmware/NVRAM requirements.
- USB controller mode and whether bootloader-level USB-host boot is supported.
- Bootloader (LK) version and unlock state.
- Complete partition-name map and safe stock recovery procedure.
- Availability of matching vendor kernel source, defconfig, DTS, and ODM overlay.

## Safety

No partition contents have been read or backed up in this profile. Do not write to eMMC partitions based on partition numbers alone.
