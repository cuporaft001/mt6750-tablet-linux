# Reference project audit: pminervini/linux-mt6750-tablet

Audit date: 2026-12-17

## Result

The reference is technically valuable but is **not a drop-in port** for this tablet.

Its README documents:
- SoC family: MT6750 / MT6755 family
- Board: `k50v1`
- PMIC: MT6353
- Display: 800x1280 JD9365D DSI
- Connectivity: MT6625L
- Boot method: stock MediaTek LK boots an Android-v0-header image from the `recovery` partition
- Root filesystem: Debian on internal userdata in that implementation, with Android retained as fallback

Our tablet reports:
- `ro.product.board=k55v1_64`
- Device-tree model: `MT6750V/C`
- Device-tree compatible: `mediatek,MT6755`
- Android kernel: `3.18.79`
- Product identifiers: `p50` / `T03S`

The SoC-family match is encouraging, but the board identifiers differ. No evidence currently proves the reference project's panel, touch controller, PMIC wiring, pinmux, regulators, memory reservations, ODM overlay, or bootloader assumptions match our device.

## What we can reuse as engineering guidance

1. The overall architecture: stock LK loads an Android-format kernel image, while Linux userspace can live separately.
2. The need for a board-specific Device Tree and the board's own ODM DT overlay.
3. The build pipeline concepts: stable Linux source + patch series + config + Android boot-image wrapper + DTB validation.
4. The list of hardware areas that require dedicated bring-up: display, touch, USB OTG, Wi-Fi/BT firmware, battery/charging, sensors.

## What must NOT be copied or flashed

- The reference `k50v1` DTB.
- Its recovery image or generated boot image.
- Its panel/touch configuration.
- Its power, PMIC, pinctrl, memory-reservation, or USB-host assumptions.
- Its boot-selection scripts or writes to BCB / LK RTC flags.

The reference README explicitly says its DTB validation depends on the target device's own `odmdtbo` partition. We have not extracted or validated that data.

## Key architecture correction for our target

The reference project does **not** establish that the tablet can boot a kernel directly from USB OTG. Its LK loads the kernel image from the internal `recovery` partition; its initramfs then switches root to a filesystem stored elsewhere. We must first determine whether our bootloader has a safe compatible path. A realistic first milestone may be: kernel/boot image in a verified alternate boot slot or recovery mechanism, ARM64 root filesystem on USB. Direct USB boot is not assumed.

## Next technical blockers

1. Obtain exact board DTS / stock DTB and ODM overlay from this tablet, plus the stock boot and recovery images, without writing to eMMC.
2. Identify the actual display, touch, PMIC, Wi-Fi/BT combo chip, and USB controller.
3. Determine whether the device's LK accepts a test Android-v0 boot image and how to return to stock safely.
4. Compare those facts against `k50v1` before porting any patch.
5. Establish a reproducible cloud build; the user has only this Android tablet locally.

## Safety gate

No image from the reference project is approved for flashing. No eMMC write is approved. The project remains at research stage until the exact board and a verified recovery route are known.

## Source

- https://github.com/pminervini/linux-mt6750-tablet (README inspected through GitHub integration)
