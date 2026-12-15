package io.github.huang404yan.platypus.desktop

import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import java.awt.AWTException
import java.awt.Component
import java.awt.Dialog
import java.awt.Dimension
import java.awt.Font
import java.awt.Frame
import java.awt.Graphics
import java.awt.Image
import java.awt.GraphicsEnvironment
import java.awt.KeyboardFocusManager
import java.awt.Point
import java.awt.Toolkit
import java.awt.MouseInfo
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.Window
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import javax.swing.Icon
import javax.swing.JDialog
import javax.swing.JMenuItem
import javax.swing.JPopupMenu
import javax.swing.SwingUtilities
import javax.swing.UIManager
import javax.swing.event.PopupMenuEvent
import javax.swing.event.PopupMenuListener

/**
 * 托盘菜单用的字体。
 *
 * 为什么不是「给 AWT 菜单设个中文字体」：那条路 2026-11-22 实测走不通。
 * `java.awt.PopupMenu` 的 `setFont` 在 Windows 上只改了 Java 侧的模型 ——
 * `getFont()` 能回读出 Dialog，屏幕上渲染出来的仍是方块 □。换 `Microsoft YaHei UI`
 * `SimSun` 甚至不设字体，截图逐个看过，全是方块。根因在
 * `sun.awt.windows.WMenuItemPeer._setFont` 这个 native 调用并没有把字体交给 Win32
 * 的原生菜单，AWT 弹菜单在 Windows 上就是固定用系统菜单字体（Segoe UI，没有汉字）。
 *
 * 同一台机器上换成 Swing 的 `JPopupMenu` + `JMenuItem` 再挂同一个字体，中文立刻正常。
 * 所以菜单改由 Swing 画，这个常量只服务于 Swing 那一套。
 *
 * 用 Java 的逻辑字体 Dialog 而不是「微软雅黑」：没装那套字体的机器上照样回方块，
 * 而 Dialog 是 JRE 自带的逻辑名，永远存在，按字符挑能显示的物理字体
 * （本机实测对中文 `canDisplayUpTo` 返回 -1）。
 *
 * 提成常量是为了让 [TraySmoke] 能直接对这个字体断言，不再靠肉眼截屏。
 */
internal val TRAY_MENU_FONT: Font = Font(Font.DIALOG, Font.PLAIN, 12)

/**
 * 零宽图标，用来顶掉 `MenuItem.checkIcon` / `MenuItem.arrowIcon` 的默认槽位。
 *
 * Windows 外观给菜单项左边留了一个 22×22 的勾选槽和一个 4×8 的箭头槽，托盘菜单没有
 * 勾选也没有子菜单，那两个槽就是纯空白 —— 用户 2026-11-22 反馈的「文字偏右、
 * 左边一大块空」就是它们。给一个宽高都是 0 的图标，槽位就不占地方了。
 */
private val ZERO_ICON: Icon = object : Icon {
    override fun paintIcon(c: Component?, g: Graphics?, x: Int, y: Int) = Unit
    override fun getIconWidth(): Int = 0
    override fun getIconHeight(): Int = 0
}

/**
 * 把菜单项左边那几道缩进压掉。
 *
 * 四个键缺一不可，2026-11-22 在 Windows 外观下逐个减出来的（`leftInset` 是菜单项
 * 文字到菜单左边缘的距离）：
 *
 * | 改动 | leftInset |
 * | --- | --- |
 * | 什么都不动 | 49 |
 * | 只把 `checkIcon` 换成零宽、`afterCheckIconGap` 归零 | 45 |
 * | 再把 `arrowIcon` 换成零宽 | 37 |
 * | 再把 `minimumTextOffset` 从 31 改成 8 | 15 |
 *
 * 换 `setMargin` / `setBorder(EmptyBorder)` / `setUI(BasicMenuItemUI())` 都不行 ——
 * 那几条 2026-11-22 全试过，`leftInset` 一动不动（BasicMenuItemUI 与
 * WindowsMenuItemUI 读的是同一批 UIManager 默认值）。
 *
 * 为什么每次建菜单都重新 put 一次，而不是进程启动时 put 一次：
 * `ui` 模块选目录 / 选文件时会 `UIManager.setLookAndFeel(系统外观)`（
 * DirectoryPicker.kt、FileDialogs.kt），那一下会把这里覆盖的值整体换掉。用户只要点过
 * 一次「选择目录」，托盘菜单就退回 49 像素的缩进 —— 所以每次弹菜单前重新压一遍。
 */
private fun applyTightMenuInsets() {
    UIManager.put("MenuItem.checkIcon", ZERO_ICON)
    UIManager.put("MenuItem.afterCheckIconGap", 0)
    UIManager.put("MenuItem.arrowIcon", ZERO_ICON)
    UIManager.put("MenuItem.minimumTextOffset", 8)
}

/**
 * 托盘图标：把窗口收起来之后，用户还能找回启动器，游戏也继续跑。
 *
 * 为什么要它：这一版支持同时开几个版本，用户中途去干别的、把窗口关掉是常事。
 * 没有托盘的话，关掉窗口＝结束程序，正在跑的游戏就变成「谁也管不着的 java」——
 * 用户下次想停它只能去任务管理器。有了托盘，关窗口只是收起来。
 *
 * 三条约束：
 *  1. **只在系统支持时装**。SystemTray.isSupported 为假（少数精简系统、某些远程会话）
 *     就让 [install] 返回 false，调用方退回「关窗口就是退出」的原行为，不假装支持。
 *  2. **不引第三方托盘库**，图标本体仍用 AWT 的 [TrayIcon]（那是唯一的口子）。
 *     菜单换成 Swing 的 [JPopupMenu]，原因见 [TRAY_MENU_FONT] —— AWT 那条路中文必方块。
 *  3. **图标资源读不到就不装**。宁可没有托盘，也不要一个空白格子在通知区里。
 *
 * 菜单弹出方式跟着换：`TrayIcon` 的两参构造不带原生菜单，右键由我们自己在
 * [MouseAdapter] 里弹 Swing 菜单。菜单要一块窗口当 invoker（[ensureInvoker]），
 * 那块窗口用「有主的无装饰 [JDialog]」而不是 [javax.swing.JWindow]，原因见那里的 KDoc。
 *
 * 线程：AWT 的托盘事件在事件派发线程（EDT）上回调，所以内部一切操作都在 EDT 上发生；
 * [install] 与 [dispose] 可以从任意线程调，它们自己转一手。
 *
 * 装不装由 `LauncherSettings.trayEnabled` 决定，**默认不装**（2026-11-22 用户口径：
 * 「关了就是彻底关闭」）。这里只在被要求装的时候才装，装不上的两条路径（系统不支持、
 * 图标读不出）都返回 false，调用方据此把「×」退回真退出。
 */
internal class TrayController(
    /** 用户单击托盘图标，或点了菜单里的「打开鸭嘴兽」。 */
    private val onOpen: () -> Unit,
    /** 用户点了菜单里的「退出」。这一步之后进程该结束了。 */
    private val onExit: () -> Unit,
    /** 界面语言，跟着设置页走的。传函数而不是值：托盘是 remember 一次的，改语言不会重建它。 */
    private val strings: () -> UiStrings = { UiStringsZhCn },
) {

    private var icon: TrayIcon? = null
    /** 每次收起窗口弹一次提示就够了；弹多了是骚扰。 */
    private var hintShown = false
    /** 菜单每次弹出前重建（见 [applyTightMenuInsets] 里说的外观被换掉的情况）。 */
    private var menu: JPopupMenu? = null
    /** 弹菜单要的 invoker：一块 1×1 的透明无装饰窗口，摆在鼠标位置。 */
    private var invoker: JDialog? = null
    /** invoker 的主人。不可见的 [Frame]，只为了让 dialog「有主」而不进任务栏。 */
    private var owner: Frame? = null
    /** 弹菜单之前谁有焦点。菜单关掉之后还回去，免得用户点完托盘焦点凭空没了。 */
    private var focusBefore: Window? = null
    /** 托盘那张图。提示卡左边也用它，两边是同一只鸭子。 */
    private var image: Image? = null
    /**
     * 自绘提示卡。不用 TrayIcon.displayMessage 的原因见 [ToastCard] 的 KDoc：
     * 系统的通知在 150% 缩放下会把图标切出白缝，停留时长也不归我们管。
     */
    private val toast = ToastCard(onActivate = onOpen)

    /** 装上了没有。false 时调用方必须按「没有托盘」处理，不能调 [hintHidden]。 */
    val installed: Boolean get() = icon != null

    /** 当前那块菜单。只给 [TraySmoke] 的 GUI 段断言用，产品代码不读它。 */
    internal val currentMenu: JPopupMenu? get() = menu

    /** 右下角那张提示卡。同上，只给冒烟断言用。 */
    internal val toastCard: ToastCard get() = toast

    /**
     * 装托盘图标。返回是否装上。
     *
     * @param iconBytes 托盘用的图（png 原始字节）。传 null 或解不出图都算失败。
     * @param tooltip 鼠标悬停时的提示文字。
     */
    fun install(iconBytes: ByteArray?, tooltip: String): Boolean {
        if (icon != null) {
            icon?.toolTip = tooltip
            return true
        }
        if (!SystemTray.isSupported()) {
            println("[tray] 系统不支持托盘，跳过")
            return false
        }
        val image: Image = iconBytes
            ?.let { runCatching { ImageIO.read(ByteArrayInputStream(it)) }.getOrNull() }
            ?: run {
                println("[tray] 图标资源读不出来，跳过")
                return false
            }

        this.image = image
        // 两参构造：不把 AWT 菜单交给系统，右键由下面自己弹 Swing 菜单。
        val trayIcon = TrayIcon(image, tooltip)
        // 让系统按通知区实际大小缩放：各家 DPI 不一样，写死尺寸在 150% 缩放下会糊。
        trayIcon.isImageAutoSize = true
        trayIcon.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                // 单击就打开启动器（2026-11-22 用户口径：「单击托盘不能启动需右键打开才行」）。
                // 判 clickCount == 1 而不是 >= 1：双击时 Windows 会先来一次 clickCount=1、
                // 再来一次 clickCount=2，只认第一次就够，不会开两遍。
                if (e.button == MouseEvent.BUTTON1 && e.clickCount == 1) onOpen()
            }

            override fun mousePressed(e: MouseEvent) {
                if (e.isPopupTrigger) showMenu()
            }

            override fun mouseReleased(e: MouseEvent) {
                // Windows 上 isPopupTrigger 只在 released 这一拍为 true（2026-11-22 用
                // Robot 右键点通知区实测：PRESSED 阶段 popup=false、RELEASED 阶段 true）。
                // pressed 那一处也判一次，是为了接住别的平台上更早报信的情况。
                if (e.isPopupTrigger) showMenu()
            }
        })

        return try {
            SystemTray.getSystemTray().add(trayIcon)
            icon = trayIcon
            println("[tray] 已装上托盘图标")
            true
        } catch (e: AWTException) {
            // 通知区被别的程序占满、或者系统策略不允许。不是错误，退回无托盘。
            println("[tray] 装不上：" + e.message)
            false
        }
    }

    /**
     * 建右键菜单。
     *
     * 为什么非 Swing 不可：见 [TRAY_MENU_FONT] 的 KDoc —— AWT 的 [java.awt.PopupMenu]
     * 在 Windows 上不接受自定义字体，中文必然是方块。这里对每一项都显式设字体：
     * 只给菜单设、不给菜单项设时，Swing 渲染用的是菜单项自己那份（会退回系统默认字族）。
     *
     * `setDefaultLightWeightPopupEnabled(false)` 是静态开关，作用在进程内所有 JPopupMenu 上，
     * 让菜单走重型弹层（自己一个原生窗口，不受任何父窗口裁剪）。托盘菜单只有 1×1 的
     * invoker，非重型的话菜单会被裁成看不见。
     *
     * 提成 internal 是为了让 [TraySmoke] 能直接检查字体与菜单项，不必真去点通知区。
     */
    internal fun buildMenu(): JPopupMenu {
        // 必须在建菜单项之前压缩进：这几个值在创建时被读进布局，建完再改不生效。
        applyTightMenuInsets()
        JPopupMenu.setDefaultLightWeightPopupEnabled(false)

        val popup = JPopupMenu()
        popup.font = TRAY_MENU_FONT

        val open = JMenuItem(strings().trayMenuOpen)
        open.font = TRAY_MENU_FONT
        open.addActionListener { onOpen() }
        popup.add(open)

        popup.addSeparator()

        val exit = JMenuItem(strings().trayMenuExit)
        exit.font = TRAY_MENU_FONT
        exit.addActionListener { onExit() }
        popup.add(exit)

        // 菜单收起时把 invoker 一起藏掉，否则那块窗口会一直挂在鼠标最后停的位置；
        // 顺手把焦点还给弹菜单之前的窗口。
        popup.addPopupMenuListener(object : PopupMenuListener {
            override fun popupMenuWillBecomeVisible(e: PopupMenuEvent) = Unit
            override fun popupMenuWillBecomeInvisible(e: PopupMenuEvent) = dismiss()

            override fun popupMenuCanceled(e: PopupMenuEvent) = dismiss()
        })
        return popup
    }

    /**
     * 在鼠标位置弹出右键菜单。
     *
     * 平时只从托盘图标的事件里调（那时候已经在 EDT 上）。提成 internal 是给
     * [TrayE2E] 用的：端到端验收要能自己触发一次弹出，才好用 Robot 按键验证
     * Esc 关得掉、点别处关得掉、缩进压没压下去。
     */
    internal fun showMenu() {
        val where = MouseInfo.getPointerInfo()?.location ?: return
        SwingUtilities.invokeLater {
            // 重建而不是复用：用户中途可能点过「选择目录」，那一下会换掉整个外观，
            // 复用旧菜单就退回大缩进了（见 [applyTightMenuInsets]）。
            val popup = buildMenu()
            menu = popup
            focusBefore = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
            val holder = ensureInvoker()
            holder.setLocation(placeFor(popup, where))
            holder.isVisible = true
            popup.show(holder, 0, 0)
            // 显式把焦点按到锚点上。setVisible 之后焦点不一定马上落到这个 1×1 的
            // 小窗口（实测连跑三次有两次没落上，表现就是菜单开着、按 Esc 关不掉）。
            // 菜单本身是重型弹层，焦点留在锚点这一侧才收得到按键。
            if (!holder.isFocused) {
                holder.toFront()
                holder.requestFocus()
            }
        }
    }
    /**
     * 菜单该从哪儿长出来。
     *
     * 托盘图标贴着任务栏右下角，菜单往右下展开时下半截会钻到任务栏底下（或者直接出屏）。
     * 2026-11-22 走查 a5 报的就是这个。这里按屏幕**可用区**（扣掉任务栏的 insets）算：
     * 下面放不下就翻到光标上方，右边放不下就往左挪。
     *
     * 尺寸在 show 之前取 `preferredSize` —— JPopupMenu 不显示也能算出来（它只是把
     * 各项的 preferredSize 累加）。万一取到 0（没装 UI 之类的意外），就按原位置弹，
     * 宁可回到老行为也不要弹到屏幕外。
     */
    internal fun placeFor(popup: JPopupMenu, where: Point): Point {
        val size = popup.preferredSize
        if (size.width <= 0 || size.height <= 0) return where
        val gc = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
        val bounds = gc.bounds
        val insets = Toolkit.getDefaultToolkit().getScreenInsets(gc)
        val left = bounds.x + insets.left
        val top = bounds.y + insets.top
        val right = bounds.x + bounds.width - insets.right
        val bottom = bounds.y + bounds.height - insets.bottom
        // 先按「往下往右」算；越界就翻到光标另一侧，两边都放不下时贴住可用区边缘。
        val x = if (where.x + size.width <= right) where.x else maxOf(left, right - size.width)
        val y = if (where.y + size.height <= bottom) where.y else maxOf(top, where.y - size.height)
        return Point(x, y)
    }

    /**
     * 菜单的锚点：1×1 无装饰、**有主**的 [JDialog]。
     *
     * 为什么不是 [javax.swing.JWindow]（上一版用的就是它）：无主的窗口拿不到键盘焦点，
     * 菜单开着时按 Esc 关不掉、点屏幕上别的地方也关不掉（2026-11-22 Robot 实测
     * `escClosed=false outsideClosed=false`），只有点中菜单项才收。换成有主的 dialog
     * 之后三条都成了（`escClosed=true outsideClosed=true itemClickClosed=true`）。
     *
     * 为什么不直接用 [javax.swing.JFrame]：JFrame 会在任务栏多出一个咖啡杯按钮、
     * 并且把焦点从用户正在用的窗口抢走（实测截图确认）。dialog 有主就不进任务栏 ——
     * 上面那个 Frame 永远不 setVisible，它只是给 dialog 一个主人。
     *
     * `setFocusableWindowState(true)` 是 Esc 能生效的前提：不可聚焦的窗口收不到按键。
     */
    private fun ensureInvoker(): JDialog {
        invoker?.let { return it }
        val hiddenOwner = owner ?: Frame().also {
            it.isUndecorated = true
            it.setSize(1, 1)
            it.setLocation(-1000, -1000)
            owner = it
        }
        val holder = JDialog(hiddenOwner, Dialog.ModalityType.MODELESS)
        holder.isUndecorated = true
        holder.setSize(1, 1)
        holder.isAlwaysOnTop = true
        holder.focusableWindowState = true
        invoker = holder
        return holder
    }

    /** 菜单收起了：藏掉锚点窗口，把焦点还给弹菜单之前那个窗口。 */
    private fun dismiss() {
        invoker?.isVisible = false
        val back = focusBefore
        focusBefore = null
        // 只在对方还显示着的时候还焦点：启动器收进托盘之后主窗口是隐藏的，
        // 那时候去 requestFocus 会凭空冒出一个焦点，不如让系统自己决定。
        if (back != null && back !== invoker && back.isShowing) {
            SwingUtilities.invokeLater {
                back.toFront()
                back.requestFocus()
            }
        }
    }

    /**
     * 窗口刚收起来时弹一句「还在后台」，只弹第一次。
     *
     * 为什么只弹一次：用户第一次收起窗口时确实不知道自己去了哪；但只要他知道过一次，
     * 之后每次收起都弹就是噪音了。
     */
    fun hintHidden(gameCount: Int) {
        if (icon == null) return
        if (hintShown) return
        hintShown = true
        val ui = strings()
        val body = if (gameCount > 0) {
            ui.trayHintHiddenWithGames(gameCount)
        } else {
            ui.trayHintHiddenIdle
        }
        toast.show(ui.launcherBrandName(Brand.isPreview), body, image)
    }

    /**
     * 窗口收起时，把界面上发生的完成提示同步成右下角那张提示卡。
     *
     * 窗口藏起来之后界面上那张小卡没人看得见 —— 那正是用户最需要被叫一声的时刻
     * （装完一关窗口走人，提示卡会告诉他可以回来启动）。窗口还在前台时不弹，
     * 界面上那张卡已经把话说完了，再来一个就是双重打扰。
     */
    fun mirror(title: String, body: String) {
        if (icon == null) return
        toast.show(title, body, image)
    }

    /** 退出前把图标摘掉，否则鼠标划过通知区会留一个幽灵格子。 */
    fun dispose() {
        toast.dismiss()
        val trayIcon = icon ?: return
        icon = null
        image = null
        runCatching { SystemTray.getSystemTray().remove(trayIcon) }
        runCatching { invoker?.dispose() }
        invoker = null
        runCatching { owner?.dispose() }
        owner = null
        menu = null
        focusBefore = null
    }
}
