# Bring-up roadmap

## Milestone 0 — identify the board safely

- [x] Record SoC/device-tree compatible and running kernel.
- [x] Record eMMC geometry and mounted named partitions.
- [x] Identify the USB Ubuntu media as AMD64, not ARM64.
- [ ] Establish exact board identity and revision.
- [ ] Identify bootloader generation and supported boot/recovery interfaces.
- [ ] Locate a documented stock backup and recovery path.

**Exit condition:** a board-specific boot strategy is supported by evidence, with a credible way back to stock Android.

## Milestone 1 — source and compatibility audit

- [ ] Audit the MT6750-family reference project and its license.
- [ ] Compare its DTS, panel, touch, PMIC, storage, and connectivity assumptions against this tablet.
- [ ] Identify vendor kernel source / defconfig if available.
- [ ] Inventory firmware blobs and redistribution constraints.

**Exit condition:** a documented compatibility matrix. A related SoC does not prove board compatibility.

## Milestone 2 — reproducible build infrastructure

- [ ] Select an AArch64 cross-build environment (cloud build is likely necessary because the only local computer is the tablet).
- [ ] Pin source revisions and toolchain versions.
- [ ] Build an unmodified reference kernel first.
- [ ] Add checks for architecture, kernel image format, DTB compatibility, and artifact hashes.

**Exit condition:** reproducible build artifacts, not yet flashed.

## Milestone 3 — board-specific kernel bring-up

- [ ] Establish a practical logging strategy.
- [ ] Adapt the device tree only from verified board data.
- [ ] Validate eMMC, USB host, display, touch, regulators, and power management in stages.
- [ ] Keep experiments non-destructive until recovery is proven.

**Exit condition:** a kernel/DTB pair demonstrably boots on this exact board.

## Milestone 4 — external root filesystem

- [ ] Prepare a minimal ARM64 root filesystem on removable storage.
- [ ] Configure init, console, networking, and logs.
- [ ] Add a graphical desktop only after basic boot and input work.
- [ ] Test USB mouse and Bluetooth keyboard independently.

**Exit condition:** Linux userspace runs from external storage while stock Android remains recoverable.

## Milestone 5 — usability

- [ ] Display and touchscreen.
- [ ] Wi-Fi and Bluetooth.
- [ ] Audio, camera, suspend/resume, charging and battery reporting where feasible.
- [ ] Desktop environment and first-boot setup.

## Explicit non-goals during early development

- No flashing of preloader, LK, boot, recovery, vbmeta, NVRAM/NVDATA, eMMC boot areas, or RPMB.
- No repartitioning or formatting internal eMMC.
- No use of x86_64 Ubuntu media as a tablet boot image.
- No claim of USB boot until the actual bootloader path is proven.
