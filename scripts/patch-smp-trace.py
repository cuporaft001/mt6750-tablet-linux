#!/usr/bin/env python3
"""Apply narrowly-scoped SMP/MTCMOS/WDT trace markers to the pinned MT6755 kernel."""
from pathlib import Path
import sys

root = Path(sys.argv[1] if len(sys.argv) > 1 else "kernel")

def patch(rel, replacements):
    path = root / rel
    text = path.read_text()
    original = text
    for old, new, label in replacements:
        count = text.count(old)
        if count != 1:
            raise SystemExit(f"{rel}: expected one match for {label}, found {count}")
        text = text.replace(old, new, 1)
    if text == original:
        raise SystemExit(f"{rel}: no changes applied")
    path.write_text(text)
    print(f"PATCHED {rel}")

def patch_scoped(rel, start_marker, end_marker, replacements):
    path = root / rel
    text = path.read_text()
    start = text.find(start_marker)
    if start < 0:
        raise SystemExit(f"{rel}: scope start not found: {start_marker}")
    end = text.find(end_marker, start + len(start_marker))
    if end < 0:
        raise SystemExit(f"{rel}: scope end not found: {end_marker}")
    chunk = text[start:end]
    for old, new, label in replacements:
        count = chunk.count(old)
        if count != 1:
            raise SystemExit(f"{rel}: expected one scoped match for {label}, found {count}")
        chunk = chunk.replace(old, new, 1)
    path.write_text(text[:start] + chunk + text[end:])
    print(f"PATCHED {rel} within {start_marker}")

patch("drivers/misc/mediatek/base/power/mt6755/mt_psci.c", [
(
"""#include <linux/init.h>""",
"""#include <linux/init.h>
#include <linux/printk.h>""",
"PSCI printk include"
),
(
"""static int mt_psci_cpu_boot(unsigned int cpu)
{
	int ret;

	ret = cpu_psci_ops.cpu_boot(cpu);
	if (ret < 0)
		return ret;

	return spm_mtcmos_ctrl_cpu(cpu, STA_POWER_ON, 1);
}""",
"""static int mt_psci_cpu_boot(unsigned int cpu)
{
	int ret;

	pr_emerg("TRACE: PSCI cpu=%u enter\\n", cpu);
	ret = cpu_psci_ops.cpu_boot(cpu);
	pr_emerg("TRACE: PSCI cpu=%u cpu_boot returned %d\\n", cpu, ret);
	if (ret < 0)
		return ret;

	pr_emerg("TRACE: MTCMOS cpu=%u enter\\n", cpu);
	ret = spm_mtcmos_ctrl_cpu(cpu, STA_POWER_ON, 1);
	pr_emerg("TRACE: MTCMOS cpu=%u returned %d\\n", cpu, ret);
	return ret;
}""",
"mt_psci_cpu_boot body"
)
])

patch_scoped("drivers/misc/mediatek/base/power/mt6755/mt_spm_mtcmos.c", "int spm_mtcmos_ctrl_cpu1(", "int spm_mtcmos_ctrl_cpu2(", [
(
"""		if (!(spm_read(PWR_STATUS) & MP0_CPUTOP_PWR_STA_MASK) &&
		    !(spm_read(PWR_STATUS_2ND) & MP0_CPUTOP_PWR_STA_MASK))
			spm_mtcmos_ctrl_cpusys0(state, chkWfiBeforePdn);""",
"""		pr_emerg("TRACE: CPU1 pre-power PWR_STATUS=0x%x PWR_STATUS_2ND=0x%x\\n",
			 spm_read(PWR_STATUS), spm_read(PWR_STATUS_2ND));
		if (!(spm_read(PWR_STATUS) & MP0_CPUTOP_PWR_STA_MASK) &&
		    !(spm_read(PWR_STATUS_2ND) & MP0_CPUTOP_PWR_STA_MASK)) {
			pr_emerg("TRACE: CPU1 calling cpusys0\\n");
			spm_mtcmos_ctrl_cpusys0(state, chkWfiBeforePdn);
			pr_emerg("TRACE: CPU1 cpusys0 returned\\n");
		}""",
"CPU1 cpusys0 call"
),
(
"""		while (!(spm_read(PWR_STATUS) & MP0_CPU1_PWR_STA_MASK)
		       || !(spm_read(PWR_STATUS_2ND) & MP0_CPU1_PWR_STA_MASK)) {
			/* no ops */
			;
		}""",
"""		pr_emerg("TRACE: CPU1 wait PWR_STATUS\\n");
		while (!(spm_read(PWR_STATUS) & MP0_CPU1_PWR_STA_MASK)
		       || !(spm_read(PWR_STATUS_2ND) & MP0_CPU1_PWR_STA_MASK)) {
			/* no ops */
			;
		}
		pr_emerg("TRACE: CPU1 PWR_STATUS ok\\n");""",
"CPU1 PWR_STATUS wait"
),
(
"""		while (spm_read(MP0_CPU1_L1_PDN) & MP0_CPU1_SRAM_PDN_ACK) {
			/* no ops */
			;
		}""",
"""		pr_emerg("TRACE: CPU1 wait SRAM_PDN_ACK\\n");
		while (spm_read(MP0_CPU1_L1_PDN) & MP0_CPU1_SRAM_PDN_ACK) {
			/* no ops */
			;
		}
		pr_emerg("TRACE: CPU1 SRAM_PDN_ACK ok\\n");""",
"CPU1 SRAM_PDN_ACK wait"
)
])

patch("drivers/watchdog/mediatek/wdk/wd_common_drv.c", [
(
"""static int start_kicker(void)
{

	int i;

	wk_cpu_update_bit_flag(0, 1);""",
"""static int start_kicker(void)
{

	int i;

	pr_emerg("TRACE: WDK start_kicker enter CPU_NR=%d\\n", CPU_NR);
	wk_cpu_update_bit_flag(0, 1);""",
"start_kicker entry"
),
(
"""	g_kicker_init = 1;
	pr_alert("[WDK] WDT start kicker done CPU_NR=%d\\n", CPU_NR);""",
"""	g_kicker_init = 1;
	pr_emerg("TRACE: WDK start_kicker complete CPU_NR=%d\\n", CPU_NR);
	pr_alert("[WDK] WDT start kicker done CPU_NR=%d\\n", CPU_NR);""",
"start_kicker completion"
)
])

# Fail closed if any required trace marker was not applied.
checks = {
    "drivers/misc/mediatek/base/power/mt6755/mt_psci.c": [
        "TRACE: PSCI cpu=%u enter", "TRACE: MTCMOS cpu=%u returned"
    ],
    "drivers/misc/mediatek/base/power/mt6755/mt_spm_mtcmos.c": [
        "TRACE: CPU1 pre-power", "TRACE: CPU1 wait PWR_STATUS",
        "TRACE: CPU1 PWR_STATUS ok", "TRACE: CPU1 wait SRAM_PDN_ACK",
        "TRACE: CPU1 SRAM_PDN_ACK ok"
    ],
    "drivers/watchdog/mediatek/wdk/wd_common_drv.c": [
        "TRACE: WDK start_kicker enter", "TRACE: WDK start_kicker complete"
    ]
}
for rel, needles in checks.items():
    data = (root / rel).read_text()
    for needle in needles:
        if needle not in data:
            raise SystemExit(f"TRACE CHECK FAILED: {rel}: {needle}")
print("All SMP/MTCMOS/WDT trace markers verified.")
