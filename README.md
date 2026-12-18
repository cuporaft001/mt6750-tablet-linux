# MT6750 Tablet Linux

Experimental native ARM64 Linux bring-up for a MediaTek MT6750V/C tablet.

**Current status: experimental kexec-based ARM64 boot package is implemented; physical boot on the tablet has not yet been validated. No conventional flashable Android boot.img is produced.**

## Target device (observed)

| Item | Observed value |
|---|---|
| Android product/model properties | `p50` / `T03S` |
| Board property | `k55v1_64` |
| Device-tree model | `MT6750V/C` |
| Device-tree compatible | `mediatek,MT6755` |
| CPU architecture | AArch64 |
| Android release property | 8.1.0 |
| Existing kernel | Linux 3.18.79, Android build |
| Internal eMMC | `/proc/partitions` reports 30,535,680 blocks of 1 KiB (~29.1 GiB) |
| eMMC partition count | 32 numbered partitions |
| External USB storage | ~30 GiB; currently contains Ubuntu 26.04.1 LTS AMD64 media |

These are observations from the running Android system, not a complete hardware specification. Some device-identification apps reported conflicting values; those are not treated as authoritative.

## Project goal

Develop a device-specific boot path and ARM64 Linux userspace that can eventually run from external USB storage while leaving the stock Android installation intact and recoverable.

This is a development goal, **not a confirmed capability**. The tablet has a MediaTek boot chain rather than PC UEFI. USB boot, recovery-based chainloading, and the required board-specific kernel/DTB support must be investigated before any boot attempt.

## Safety rules

- Never write to eMMC, boot partitions, preloader, LK, NVRAM/NVDATA, or RPMB during the research phase.
- Never flash a kernel or DTB built for a different board.
- Keep verified stock boot/recovery images and a tested recovery path before any future boot-chain experiment.
- Treat the existing MT6750-family Linux port as a reference, not as a drop-in image for this device.
- Do not claim a feature works until it has been tested on this exact tablet.

## Repository layout

- `docs/device-profile.md` — observed hardware and software facts.
- `docs/roadmap.md` — staged bring-up plan and acceptance criteria.
- `kernel/` — future kernel source/configuration integration.
- `device/` — future board-specific DTS and configuration.
- `boot/` — future boot-image tooling and notes.
- `rootfs/` — future ARM64 root filesystem configuration.
- `scripts/` — reproducible build and validation scripts.

## Reference implementation

The project discussed during initial research is [pminervini/linux-mt6750-tablet](https://github.com/pminervini/linux-mt6750-tablet). Its documented target is board `k50v1`; this tablet reports `k55v1_64` as its board property and `mediatek,MT6755` in its device tree. Board compatibility has **not** been established. Do not flash its artifacts on this tablet.


## Integrated Android / USB boot prototype

The `.github/workflows/build-integrated-linux-launcher.yml` workflow builds an APK containing the K55 ARM64 kernel Image, reference K55 DTB, Alpine ARM64 initramfs, a raw ext4 USB root filesystem image, and an ARM64 Android `kexec` helper.

The app:
- verifies its embedded files with SHA-256;
- checks root access, board property `k55v1_64`, device-tree compatible `mediatek,MT6755`, removable USB storage and a real kexec load/unload test;
- can write the Alpine ext4 image to removable `/dev/block/sda` after a separate destructive-operation confirmation;
- can load the K55 kernel and initramfs with kexec.

This route does **not** unlock or write the Android bootloader, and it does not write internal `boot`, `recovery`, preloader, LK, NVRAM/NVDATA, or RPMB partitions. The running Android kernel must already support kexec; when the runtime test fails, the app stops before erasing the USB drive.

The package is still experimental. The reference DTB and display/touch/network drivers have not been validated on the physical tablet. The initial root filesystem is a minimal Alpine ARM64 system, not an Ubuntu desktop. The USB preparation step completely erases the selected removable USB disk.

## Current milestone

Milestone 0: capture reliable device facts and determine the exact board / bootloader compatibility. No partition writes are part of this milestone.
