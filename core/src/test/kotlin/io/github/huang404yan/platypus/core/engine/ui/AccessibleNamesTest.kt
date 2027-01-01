package io.github.huang404yan.platypus.core.engine.ui

import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [AccessibleNames] 钉的是几件容易悄悄坏掉的事：两态说的话不一样、没东西时不念噪音、
 * 点一下就生效的动作在话里说清楚。
 *
 * 这些断言看着琐碎，但它们防的是一种很难被发现的坏法 —— 标签写错了不会崩、不会报错，
 * 只是屏幕阅读器用户听到一句误导的话，或者什么也听不到。改两态文案时很容易把两支写反，
 * 断言就是这道闸。
 */
class AccessibleNamesTest {

    @Test
    fun pageTabIsTheNameOnScreen() {
        assertEquals("设置", AccessibleNames.pageTab("设置"), "念的就是界面上写的那两个字")
    }

    @Test
    fun searchCarriesShortcut() {
        assertTrue(AccessibleNames.search().contains("搜索"), "得说清这是搜索")
        assertTrue(AccessibleNames.search().contains("Ctrl+F"), "快捷键不念出来，读屏用户没法发现它")
    }

    @Test
    fun labelToggleSaysWhatWillHappen() {
        val expanded = AccessibleNames.labelToggle(expanded = true)
        val collapsed = AccessibleNames.labelToggle(expanded = false)
        assertTrue(expanded.contains("隐藏"), "展开状态下点一下是收起：实际得到「" + expanded + "」")
        assertTrue(collapsed.contains("显示"), "收起状态下点一下是展开：实际得到「" + collapsed + "」")
        assertTrue(expanded != collapsed, "两态必须说得不一样，否则念了等于没念")
    }

    @Test
    fun lockMarkSaysCurrentStateAndWhatClickingDoes() {
        val locked = AccessibleNames.lockMark(locked = true)
        val unlocked = AccessibleNames.lockMark(locked = false)
        assertTrue(locked.startsWith("已锁定"), "先说现在是什么状态：实际得到「" + locked + "」")
        assertTrue(locked.contains("解锁"), "锁着时点一下是解锁")
        assertTrue(unlocked.startsWith("未锁定"), "实际得到「" + unlocked + "」")
        assertTrue(unlocked.contains("锁上"), "没锁时点一下是锁上")
    }

    @Test
    fun pinMarkSaysCurrentStateAndWhatClickingDoes() {
        val pinned = AccessibleNames.pinMark(pinned = true)
        val notPinned = AccessibleNames.pinMark(pinned = false)
        assertTrue(pinned.contains("取消收藏"), "已收藏时点一下是取消：实际得到「" + pinned + "」")
        assertTrue(notPinned.contains("收藏"), "未收藏时点一下是收藏")
        assertTrue(pinned != notPinned, "两态必须不一样")
    }

    @Test
    fun refreshSubNamesTheRow() {
        // 左列十几行，每行右边都是一模一样的那个刷新图标。不带名字，念出来就是十几个「刷新」。
        assertEquals("刷新存档", AccessibleNames.refreshSub("存档"))
    }

    @Test
    fun runningPillPrefersGames() {
        val both = AccessibleNames.runningPill(runningGames = 2, runningTasks = 5)
        assertTrue(both.contains("2 个游戏"), "两边都有时说游戏，与胶囊取数口径一致：实际得到「" + both + "」")
        assertFalse(both.contains("5 个任务"), "不能把任务数也念出来，界面上只显示一个数")
    }

    @Test
    fun runningPillFallsBackToTasks() {
        val tasksOnly = AccessibleNames.runningPill(runningGames = 0, runningTasks = 3)
        assertTrue(tasksOnly.contains("3 个任务"), "只有任务时得说任务：实际得到「" + tasksOnly + "」")
    }

    @Test
    fun runningPillIsSilentWhenNothingRuns() {
        assertEquals("", AccessibleNames.runningPill(0, 0), "什么都没跑时胶囊根本不画，也就不该有标签")
    }

    @Test
    fun brandAndVersionTogglesSayBothStates() {
        assertTrue(AccessibleNames.brandToggle(open = true).contains("收起"), "展开时点一下是收起")
        assertTrue(AccessibleNames.brandToggle(open = false).contains("显示"), "收起时点一下是显示")
        assertTrue(AccessibleNames.versionToggle(open = true).contains("收起"))
        assertTrue(AccessibleNames.versionToggle(open = false).contains("显示"))
    }

    @Test
    fun identityPillPutsDetailInBetween() {
        val withDetail = AccessibleNames.identityPill("Steve", "正版")
        assertEquals("Steve，正版，点一下打开账号设置", withDetail)
    }

    @Test
    fun identityPillDoesNotLeaveADanglingComma() {
        // 没有补充说明时不能念成「Steve，，点一下…」。
        val bare = AccessibleNames.identityPill("Steve", "")
        assertEquals("Steve，点一下打开账号设置", bare)
        assertEquals(bare, AccessibleNames.identityPill("Steve", "   "), "只有空白也算没东西")
    }

    @Test
    fun noticeSpeechJoinsTitleAndBody() {
        assertEquals("搬好了。共 3 个文件", AccessibleNames.noticeSpeech("搬好了", "共 3 个文件"))
    }

    @Test
    fun noticeSpeechSkipsDanglingPunctuation() {
        // 没有正文时只说标题，不要在末尾留一个孤零零的句号。
        assertEquals("删掉了", AccessibleNames.noticeSpeech("删掉了", ""))
    }

    @Test
    fun progressSaysInProgress() {
        val text = AccessibleNames.progress("正在读存档目录")
        assertTrue(text.startsWith("正在读存档目录"), "先说在干什么：实际得到「" + text + "」")
        assertTrue(text.contains("进行中"), "再说它还在进行，念完不会让人以为已经结束")
    }

    @Test
    fun infoHintNamesTheActionInBothLanguages() {
        assertEquals("查看完整说明", AccessibleNames.infoHint())
        assertEquals("Show full description", AccessibleNames.infoHint(UiStringsEnUs))
    }
}
