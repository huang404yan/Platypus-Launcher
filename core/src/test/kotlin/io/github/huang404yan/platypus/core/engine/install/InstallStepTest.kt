package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 步骤名与失败原因 stage 的对应关系。
 *
 * [OneClickInstaller] 失败时把 [InstallStep.name] 写进 FailureReason.stage，
 * 界面再用 [InstallStep.fromName] 反查回那一格去打红勾。这条往返一旦断了，
 * 界面上就会出现「失败了，但不知道卡在哪一步」—— 所以单独钉住。
 */
class InstallStepTest {

    private val locales: List<UiStrings> = listOf(UiStringsZhCn, UiStringsEnUs)

    @Test
    fun 每个步骤名都能反查回它自己() {
        for (step in InstallStep.entries) {
            assertEquals(step, InstallStep.fromName(step.name), "反查不到：" + step.name)
        }
    }

    @Test
    fun 步骤名互不重复() {
        for (strings in locales) {
            val labels = InstallStep.entries.map { it.labelOf(strings) }
            assertEquals(labels.size, labels.distinct().size, "有重名步骤：" + labels)
        }
    }

    @Test
    fun 认不出来的步骤名返回空而不是猜一个() {
        // 外层更早的失败（例如参数校验）不属于任何一步，硬猜一格会在界面上打错红勾。
        assertNull(InstallStep.fromName(""))
        assertNull(InstallStep.fromName("STEP_03"))
        assertNull(InstallStep.fromName("下载游戏文件 "))
    }

    @Test
    fun 枚举名不是给人看的步骤名() {
        for (step in InstallStep.entries) {
            assertTrue(
                step.labelOf(UiStringsZhCn).any { it.code > 127 },
                step.name + " 的中文步骤名是英文：" + step.labelOf(UiStringsZhCn),
            )
            assertTrue(
                step.labelOf(UiStringsEnUs).all { it.code < 128 },
                step.name + " 的英文步骤名夹了中文：" + step.labelOf(UiStringsEnUs),
            )
        }
    }
}
