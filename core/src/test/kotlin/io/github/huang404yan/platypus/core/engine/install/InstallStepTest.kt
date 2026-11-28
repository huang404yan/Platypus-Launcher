package io.github.huang404yan.platypus.core.engine.install

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 步骤名与失败原因 stage 的对应关系。
 *
 * [OneClickInstaller] 失败时把 [InstallStep.label] 原样写进 FailureReason.stage，
 * 界面再用 [InstallStep.fromLabel] 反查回那一格去打红勾。这条往返一旦断了，
 * 界面上就会出现「失败了，但不知道卡在哪一步」—— 所以单独钉住。
 */
class InstallStepTest {

    @Test
    fun 每个步骤名都能反查回它自己() {
        for (step in InstallStep.entries) {
            assertEquals(step, InstallStep.fromLabel(step.label), "反查不到：" + step.label)
        }
    }

    @Test
    fun 步骤名互不重复() {
        val labels = InstallStep.entries.map { it.label }
        assertEquals(labels.size, labels.distinct().size, "有重名步骤：" + labels)
    }

    @Test
    fun 认不出来的步骤名返回空而不是猜一个() {
        // 外层更早的失败（例如参数校验）不属于任何一步，硬猜一格会在界面上打错红勾。
        assertNull(InstallStep.fromLabel(""))
        assertNull(InstallStep.fromLabel("STEP_03"))
        assertNull(InstallStep.fromLabel("下载游戏文件 "))
    }

    @Test
    fun 步骤名是给人看的中文而不是枚举名() {
        for (step in InstallStep.entries) {
            assertTrue(step.label.isNotBlank(), step.name + " 没有步骤名")
            assertTrue(
                step.label.any { it.code > 127 },
                step.name + " 的步骤名是英文：" + step.label + "（界面直接显示它，不该出现枚举名）",
            )
        }
    }
}
