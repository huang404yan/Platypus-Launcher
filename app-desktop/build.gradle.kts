import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.util.UUID

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":ui"))
    implementation(project(":core"))
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing)

    // 深色标题栏：Windows 只给了 DwmSetWindowAttribute 这个口子，JDK 没有对等 API。
    // 只在 app-desktop 里用，不进 core / ui（那两块不该知道宿主是什么系统）。
    implementation(libs.jna)

    // 只有开发期无头验收与 JUnit 单测用得到，不进发行包。
    testImplementation(project(":ui"))
    testImplementation(project(":core"))
    testImplementation(libs.kotlinx.coroutines.swing)
    testImplementation(kotlin("test"))
    testImplementation(kotlin("test-junit"))
}

// src/test 是无头冒烟（main 入口，由下面的 JavaExec 任务按需启动），没有 JUnit 测试。
// Gradle 9 的 test 任务默认在「有测试源码但没发现测试」时失败，这里显式关掉；
// 否则 :app-desktop:check 永远红。以后加了 JUnit 测试仍会照常发现并执行。
tasks.test {
    failOnNoDiscoveredTests.set(false)
}

// ─────────────────────────────────────────────────────────────────────────────
// 开发期无头验收
//
// 把「下载 → 补 Java → 登记实例 → 启动进主菜单」整条链路在一个真实目录上跑一遍，
// 调用的就是界面按钮背后那几个函数，只是没有鼠标点击。产物落 test-artifacts/_e2e-logs/。
//
//   gradle :app-desktop:e2eInstall -Pe2eDir=test-artifacts/_test-mc/_e2e-YYYYMMDD [-Pe2eVersion=1.20.1]
//
// 注意：不要把宿主机 %APPDATA%/.minecraft 里已有的运行时算进来，驱动里已显式关掉
// 全局启动器扫描，否则自动下载那段代码根本不会被走到。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("e2eInstall") {
    group = "verification"
    description = "无头验收：在干净目录上从零走到主菜单（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.E2eInstallKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("e2eDir").orNull
                ?: error("缺少 -Pe2eDir=<游戏目录>（建议 test-artifacts/_test-mc/_e2e-<日期>）")
            listOf(
                rootProject.file(dir).absolutePath,
                providers.gradleProperty("e2eVersion").orElse("1.20.1").get(),
                providers.gradleProperty("e2eUser").orElse("Dev").get(),
                providers.gradleProperty("e2eTimeoutMs").orElse("300000").get(),
            )
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 开发期设置持久化冒烟
//
// 验证「界面保存 → 落盘 → 重新装配读回」这条真实链路，走的是 DesktopServices.create
// 这个唯一装配点。产物只在临时目录里，不碰用户真实的 .minecraft。
//
//   gradle :app-desktop:settingsSmoke -PsmokeDir=test-artifacts/_settings-smoke
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("settingsSmoke") {
    group = "verification"
    description = "无头冒烟：设置文件落盘位置与读回（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.SettingsSmokeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("smokeDir").orElse("test-artifacts/_settings-smoke").get()
            listOf(rootProject.file(dir).absolutePath)
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 开发期实例页链路冒烟
//
// 实例页的每个按钮背后只有几步：认养/新建 → 写登记 → 扫描 → 合并 → 改内存 → 移除登记。
// 界面本身跑不了无头，但这几步都在 DesktopServices 装配出来的真实仓库上跑一遍，
// 走的路径与界面完全相同（界面里也是调 backend.instances.save）。
//
//   gradle :app-desktop:instanceFlowSmoke -PinstanceDir=test-artifacts/_instance-smoke
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("instanceFlowSmoke") {
    group = "verification"
    description = "无头冒烟：实例认养、登记、合并、改内存、移除（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.InstanceFlowSmokeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("instanceDir").orElse("test-artifacts/_instance-smoke").get()
            // 第二个参数可选：给一个真实的 .minecraft，就在它上面做一次只读认养验证。
            val real = providers.gradleProperty("instanceRealDir").orNull
            listOf(rootProject.file(dir).absolutePath) +
                listOfNotNull(real?.takeIf { it.isNotBlank() }?.let { rootProject.file(it).absolutePath })
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 开发期实例删除冒烟
//
// 实例页的「删除文件…」背后只有 inspect（算计划）与 delete（动盘）两步。这个任务在
// 临时目录里造版本目录，把两条路径都跑一遍：正常删除（存档搬家）、目录不存在、
// 多实例共用拒绝、../ 越界拒绝、连存档一起删、只改名不递归删。
//
//   gradle :app-desktop:deleteSmoke -PdeleteDir=test-artifacts/_delete-smoke
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("deleteSmoke") {
    group = "verification"
    description = "无头冒烟：实例删除的 inspect/delete 与三种拒绝（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.InstanceDeleteSmokeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("deleteDir").orElse("test-artifacts/_delete-smoke").get()
            listOf(rootProject.file(dir).absolutePath)
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 开发期真实网络续传冒烟（需要联网）
//
// 单测里的续传跑的是本地 HttpServer，伪造得了 206 / 200 / 416 / 提前 EOF，
// 但证明不了**真实 CDN 真的配合 Range**。这个任务拿 Mojang 官方 CDN 上不可变的
// 文件跑三件事：全新下载对 sha1、预置 10 MB 半成品后只下剩下的、坏半成品自愈。
//
//   gradle :app-desktop:resumeSmoke -PresumeDir=test-artifacts/_resume-smoke
//
// 断网时不跑它就行；它不在 test 依赖链上，不会拖慢常规构建。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("resumeSmoke") {
    group = "verification"
    description = "无头冒烟：真实 CDN 上的断点续传（开发期用，需联网）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.ResumeSmokeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("resumeDir").orElse("test-artifacts/_resume-smoke").get()
            listOf(rootProject.file(dir).absolutePath)
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 开发期 Fabric 一键装验收（需要联网）
//
// 与 e2eInstall 走同一条 OneClickInstaller.install，只是额外给了 LoaderChoice.Fabric，
// 也就是 DownloadsPage 勾上「顺带装 Fabric」之后执行的那条路：原版文件 → Fabric 库 →
// 补 Java → 登记实例 → 启动进主菜单。日志落在 test-artifacts/_e2e-logs/fabric-*.log。
//
//   gradle :app-desktop:fabricE2e -PfabricDir=test-artifacts/_fabric-e2e [-Pgv=1.20.1]
//          [-PfabricLoader=0.16.14] [-PskipOrig=true] [-PinstallMod=sodium]
//
// skipOrig=true 时假定该目录里原版已经装好，只走 FabricInstaller 那一段。
// installMod 给了就从 Modrinth 真装一个模组进实例目录的 mods/ 再启动，
// 用来验「装 Fabric → 装模组 → 一起启动」这条链路（缺省不装）。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("fabricE2e") {
    group = "verification"
    description = "无头验收：干净目录装 1.20.1 + Fabric 并启动进主菜单（开发期用，需联网）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.FabricE2eKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("fabricDir").orNull
                ?: error("缺少 -PfabricDir=<游戏目录>（建议 test-artifacts/_fabric-e2e）")
            listOf(
                rootProject.file(dir).absolutePath,
                providers.gradleProperty("gv").orElse("1.20.1").get(),
                providers.gradleProperty("fabricLoader").orElse("").get(),
                providers.gradleProperty("e2eUser").orElse("Dev").get(),
                providers.gradleProperty("e2eTimeoutMs").orElse("300000").get(),
                providers.gradleProperty("skipOrig").orElse("false").get(),
                providers.gradleProperty("installMod").orElse("").get(),
            )
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 开发期整合包导入验收（需要联网）
//
// 现场按 mrpack 规范造一个真包（含两层 overrides），走 ModpackImporter.import：
// 解析 → 装原版 + Fabric（复用 OneClickInstaller）→ 下包内文件 → 解 overrides →
// 登记实例 → 启动进主菜单。包内模组指向 Modrinth 上的真文件，sha1 真的会校验。
//
//   gradle :app-desktop:modpackE2e -PmodpackDir=test-artifacts/_modpack-e2e
//
// 退出码：0 通过 / 2 解析 / 3 导入 / 4 产物校验 / 5 没进主菜单。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("modpackE2e") {
    group = "verification"
    description = "无头验收：造 mrpack → 导入 → 启动进主菜单（开发期用，需联网）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.ModpackE2eKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("modpackDir").orElse("test-artifacts/_modpack-e2e").get()
            val packDir = providers.gradleProperty("modpackPackDir").orElse("test-artifacts/_modpack-e2e-packs").get()
            val timeout = providers.gradleProperty("e2eTimeoutMs").orElse("300000").get()
            listOf(
                rootProject.file(dir).absolutePath,
                rootProject.file(packDir).absolutePath,
                timeout,
            )
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 开发期 Forge 一键装验收（需要联网）
//
// 与 fabricE2e 同形，只是把 LoaderChoice.Fabric 换成 LoaderChoice.Forge：
// 原版文件 → 补 Java → 跑官方 installer（约 3 分钟）→ 登记实例 → 启动进主菜单。
// 日志落在 test-artifacts/_e2e-logs/forge-*.log，installer 自己的日志在 <游戏目录>/forge-installers/。
//
//   gradle :app-desktop:forgeE2e -PforgeDir=test-artifacts/_forge-e2e [-Pgv=1.20.1]
//          [-PforgeVersion=47.4.0] [-PskipOrig=true]
//
// skipOrig=true 时假定该目录里原版已经装好，只走 ForgeInstaller 那一段。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("forgeE2e") {
    group = "verification"
    description = "无头验收：干净目录装 1.20.1 + Forge 并启动进主菜单（开发期用，需联网）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.ForgeE2eKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("forgeDir").orNull
                ?: error("缺少 -PforgeDir=<游戏目录>（建议 test-artifacts/_forge-e2e）")
            listOf(
                rootProject.file(dir).absolutePath,
                providers.gradleProperty("gv").orElse("1.20.1").get(),
                providers.gradleProperty("forgeVersion").orElse("").get(),
                providers.gradleProperty("e2eUser").orElse("Dev").get(),
                providers.gradleProperty("e2eTimeoutMs").orElse("300000").get(),
                providers.gradleProperty("skipOrig").orElse("false").get(),
            )
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 开发期 NeoForge 验收（需要联网，安装器来自 BMCLAPI 镜像）
//
//   gradle :app-desktop:neoForgeE2e -PnfDir=test-artifacts/_neoforge-e2e [-Pgv=1.21.1]
//          [-PneoforgeVersion=21.1.265] [-PskipOrig=true]
//
// skipOrig=true 时假定该目录里原版已经装好，只走 NeoForgeInstaller 那一段。
// 日志落在 test-artifacts/_e2e-logs/neoforge-e2e-*.log（安装器自己的日志在 <游戏目录>/neoforge-installers/）。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("neoForgeE2e") {
    group = "verification"
    description = "无头验收：干净目录装 1.21.1 + NeoForge 并启动进主菜单（开发期用，需联网）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.NeoForgeE2eKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("nfDir").orNull
                ?: error("缺少 -PnfDir=<游戏目录>（建议 test-artifacts/_neoforge-e2e）")
            listOf(
                rootProject.file(dir).absolutePath,
                providers.gradleProperty("gv").orElse("1.21.1").get(),
                providers.gradleProperty("neoforgeVersion").orElse("").get(),
                providers.gradleProperty("e2eUser").orElse("Dev").get(),
                providers.gradleProperty("e2eTimeoutMs").orElse("300000").get(),
                providers.gradleProperty("skipOrig").orElse("false").get(),
            )
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 开发期 Quilt 验收（需要联网，元数据来自 meta.quiltmc.org）
//
// 与 fabricE2e 同形，只是把 LoaderChoice.Fabric 换成 LoaderChoice.Quilt：
// 原版 → Quilt profile json → Quilt 库 → 补 Java → 登记实例 → 启动进主菜单。
// 它要证明的是 Quilt 的 profile 真能起得来 —— 单测只证明解析对，证明不了库一个不缺。
//
//   gradle :app-desktop:quiltE2e -PquiltDir=test-artifacts/_quilt-e2e [-Pgv=1.20.1]
//          [-PquiltLoader=0.24.0] [-PskipOrig=true]
//
// skipOrig=true 时假定该目录里原版已经装好，只走 QuiltInstaller 那一段。
// 日志落在 test-artifacts/_e2e-logs/quilt-e2e-*.log。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("quiltE2e") {
    group = "verification"
    description = "无头验收：干净目录装 1.20.1 + Quilt 并启动进主菜单（开发期用，需联网）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.QuiltE2eKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("quiltDir").orNull
                ?: error("缺少 -PquiltDir=<游戏目录>（建议 test-artifacts/_quilt-e2e）")
            listOf(
                rootProject.file(dir).absolutePath,
                providers.gradleProperty("gv").orElse("1.20.1").get(),
                providers.gradleProperty("quiltLoader").orElse("").get(),
                providers.gradleProperty("e2eUser").orElse("Dev").get(),
                providers.gradleProperty("e2eTimeoutMs").orElse("300000").get(),
                providers.gradleProperty("skipOrig").orElse("false").get(),
            )
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 开发期 模组 验收（需要联网，走 Modrinth 公共 API）
//
//   gradle :app-desktop:modsE2e -PmodsDir=test-artifacts/_mods-e2e [-PmodQuery=sodium]
//          [-Pgv=1.20.1] [-PmodsLoader=fabric] [-Pe2eTimeoutMs=60000]
//
// 真下一个模组进 <游戏目录>/mods/，再用 ModScanner 扫一遍确认元数据读得出来。
// 日志落在 test-artifacts/_e2e-logs/mods-e2e-*.log。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("modsE2e") {
    group = "verification"
    description = "无头验收：从 Modrinth 下一个模组进 mods/ 并扫描（开发期用，需联网）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.ModsE2eKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("modsDir").orNull
                ?: error("缺少 -PmodsDir=<游戏目录>（建议 test-artifacts/_mods-e2e）")
            listOf(
                rootProject.file(dir).absolutePath,
                providers.gradleProperty("modQuery").orElse("sodium").get(),
                providers.gradleProperty("gv").orElse("1.20.1").get(),
                providers.gradleProperty("modsLoader").orElse("fabric").get(),
                providers.gradleProperty("e2eTimeoutMs").orElse("60000").get(),
            )
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 开发期 模组管理验收（P2，需要联网）：启用 / 停用 / 检查更新 / 删除 一圈真跑
//
//   gradle :app-desktop:modUpdateE2e -PupdDir=test-artifacts/_test-mc/_nf1211/versions/neoforge-21.1.265
//          [-Pgv=1.21.1] [-PupdLoader=neoforge] [-PupdMod=iris]
//
// 默认装 iris：它有硬前置 Sodium，能顺手验证「缺前置」这条链路。
// 跑完会把碰过的文件清干净，目录恢复原样。日志落在 test-artifacts/_e2e-logs/mod-update-e2e-*.log。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("modUpdateE2e") {
    group = "verification"
    description = "无头验收：模组启用/停用/检查更新/删除（开发期用，需联网）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.ModUpdateE2eKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("updDir").orNull
                ?: error("缺少 -PupdDir=<实例目录>（建议 test-artifacts/_test-mc/_nf1211/versions/neoforge-21.1.265）")
            listOf(
                rootProject.file(dir).absolutePath,
                providers.gradleProperty("gv").orElse("1.21.1").get(),
                providers.gradleProperty("updLoader").orElse("neoforge").get(),
                providers.gradleProperty("updMod").orElse("iris").get(),
            )
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 实例隔离验收（P1）：证明游戏把存档 / 模组 / 日志写进实例自己的目录
//
//   gradle :app-desktop:isolationSmoke -PisoDir=test-artifacts/_test-mc/_nf1211 [-PisoInstance=neoforge-21.1.265]
//          [-PisoUser=Dev] [-Pe2eTimeoutMs=300000]
//
// 只启动、不装东西，所以能在已经装好的目录上反复跑。断言全在磁盘上：
// 实例目录有 logs/latest.log，共享 <游戏目录>/logs/latest.log 的修改时间没变。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("isolationSmoke") {
    group = "verification"
    description = "无头验收：启动实例，证明存档模组日志落在实例自己的目录里"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.InstanceIsolationSmokeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("isoDir").orNull
                ?: error("缺少 -PisoDir=<游戏目录>（建议用装好的 test-artifacts/_test-mc/_nf1211）")
            listOf(
                rootProject.file(dir).absolutePath,
                providers.gradleProperty("isoInstance").orElse("").get(),
                providers.gradleProperty("isoUser").orElse("Dev").get(),
                providers.gradleProperty("e2eTimeoutMs").orElse("300000").get(),
            )
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 重复导入验收：同一个（游戏版本, 加载器）连导入两个包，必须落成两条实例
//
//   gradle :app-desktop:duplicateImportSmoke [-PdupDir=test-artifacts/_dup-import-smoke-<时间戳>]
//          [-PdupLoader=0.15.11]
// 省略 -PdupDir 时默认用 test-artifacts/_dup-import-smoke-<时间戳>，不复用旧目录；
// 显式传入的验收目录不能复用：versions/ 里已有内容会立即以退出码 5 失败。
//
// 现场造两个 .mrpack（各带一个模组，游戏版本与 loader 版本完全相同），
// 连续导入两次，断言第二个落在带 _2 后缀的新目录里、两边 mods/ 互不污染、
// 副本 json 的 id 已改写成新目录名。不启动游戏，需要联网下载两个小 jar。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("duplicateImportSmoke") {
    group = "verification"
    description = "无头验收：同版本同加载器连导两个整合包，验证不覆盖而是新建（开发期用，需联网）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.DuplicateImportSmokeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("dupDir").orNull
            listOf(
                dir?.let { rootProject.file(it).absolutePath }.orEmpty(),
                providers.gradleProperty("dupLoader").orElse("0.15.11").get(),
            )
        },
    )
}

// `gradle :app-desktop:portableSmoke [-PportableDir=test-artifacts/_portable-smoke]`
//
// 便携模式的装配点验收：造一个带 portable.txt 的启动器目录 + 一个游戏目录，走一遍
// DesktopServices.create（含 homeDir），断言设置落在 <启动器目录>/data/platypus/ 下、
// 游戏目录里没被写一份、重开后能读回、以及不传 homeDir 时仍回老位置。
// 纯本地文件操作，不联网不起游戏。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("portableSmoke") {
    group = "verification"
    description = "无头验收：便携模式把启动器数据放在 <启动器目录>/data，不写进游戏目录（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.PortableSmokeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("portableDir").orElse("test-artifacts/_portable-smoke").get()
            listOf(rootProject.file(dir).absolutePath)
        },
    )
}

// `gradle :app-desktop:traySmoke`
//
// 托盘开关的无头验收：装上 / 重复装 / 卸掉 / 再装上四条路，外加菜单字体能不能显示中文。
// 关掉开关时 dispose 必须真的把图标摘掉 —— 那是「关了就是彻底关闭」的判据。
// 这台机器没有通知区时退出码 2（跳过），不算失败。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("traySmoke") {
    group = "verification"
    description = "无头验收：托盘能装上、能卸掉，菜单中文不会变方块（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.TraySmokeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")
}

// `gradle :app-desktop:frameProbe [-PframeDir=test-artifacts/_frame-probe]`
//
// 帧时间探针：用 ImageComposeScene 无头渲染整棵界面树，统计每帧耗时。
// 不起窗口、不需要交互桌面，能进 CI。开发期用，不进发行包。
// ─────────────────────────────────────────────────────────────────────────────
// `gradle :app-desktop:windowProbe [-PwindowDir=test-artifacts/_mc15 -PwindowRounds=20]`
//
// 真窗口探针：开真窗口跑同一棵树，判断无头探针崩掉是环境问题还是产品问题。
// 要交互桌面；不量帧时间（真窗口里量不准），只回答「会不会崩」。
// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("windowProbe") {
    group = "verification"
    description = "真窗口探针：开窗口反复切页，只判断会不会崩（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.WindowProbeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")
    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("windowDir").orElse("test-artifacts/_mc15").get()
            val rounds = providers.gradleProperty("windowRounds").orElse("20").get()
            listOf(rootProject.file(dir).absolutePath, rounds)
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
tasks.register<JavaExec>("frameProbe") {
    group = "verification"
    description = "无头录帧：ImageComposeScene 渲染整棵树，统计每帧耗时（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.desktop.FrameProbeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")
    // -PframePasses=3 连跑三遍：第一遍是真正的冷（类加载 + 首次 JIT），第二遍起
    // 类已加载完。两者之差就是「等一次就好」的一次性成本，剩下的是每次都要付的。
    if (project.hasProperty("framePasses")) {
        jvmArgs("-DframePasses=" + project.property("framePasses").toString())
    }
    // -PframePrebuild 先把每页走一遍再量冷进页：与不加时对比，差多少就是「启动时
    // 预建」能省下的那部分，用来决定这个优化值不值得做。
    if (project.hasProperty("framePrebuild")) {
        jvmArgs("-DframePrebuild=true")
    }
    // -PframeClassLog 把类加载明细记到工作区根：用来确认「第一遍慢五倍」里
    // 到底有多少是类加载、其中有多少是我们自己的类（能预热）而不是 JDK/Compose 的。
    if (project.hasProperty("frameClassLog")) {
        val log = rootProject.file("_cls.log")
        jvmArgs("-Xlog:class+load=info:file=" + log.absolutePath)
    }
    // 怀疑某一帧慢在哪个函数上时，加 -PframeJfr 采一份 JFR 到工作区根，再用
    // `jfr print --events jdk.ExecutionSample _fp.jfr` 看热点。平时不加，别拖慢探针自己。
    if (project.hasProperty("frameJfr")) {
        val jfr = rootProject.file("_fp.jfr")
        jvmArgs("-XX:StartFlightRecording=filename=" + jfr.absolutePath + ",settings=profile,dumponexit=true")
        // 录音时才跑「反复切页」那段，平时省十几秒空转。
        jvmArgs("-DframeFocus=true")
    }

    argumentProviders.add(
        CommandLineArgumentProvider {
            val dir = providers.gradleProperty("frameDir").orElse("test-artifacts/_frame-probe").get()
            listOf(rootProject.file(dir).absolutePath)
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 品牌与打包参数
//
// 版本号唯一真源是根 build.gradle.kts 的 allprojects.version；这里只按「版本号里
// 有没有 -preview」判断走孵化线还是正式线，两条线共用同一份构建脚本。
//
// 文案与 core/src/main/kotlin/io/github/huang404yan/platypus/core/Brand.kt 保持一致
// —— 构建脚本读不到 core 的编译产物（BuildInfo 是编译期生成的），改 Brand.kt 的
// 品牌名/标语时请同步改这里，反之亦然。
// ─────────────────────────────────────────────────────────────────────────────

/** 一条产品线的打包参数。两条线必须互不覆盖。 */
data class ChannelBrand(
    val nameEn: String,
    val nameZh: String,
    val slogan: String,
    /** 相对仓库根；branding/ 不入库，缺失时回退到随源码提交的通用图标。 */
    val windowsIcon: String,
    val linuxIcon: String,
    val linuxPackageName: String,
    /** 安装包的升级标识。两条线必须不同，否则跨通道升级会互相覆盖。 */
    val upgradeUuid: String,
)

val previewBrand = ChannelBrand(
    nameEn = "Platypus Preview",
    nameZh = "鸭嘴兽·孵化版",
    slogan = "自然界早就缝合好了。",
    windowsIcon = "branding/windows/platypus-baby.ico",
    linuxIcon = "branding/linux/baby/platypus-baby.png",
    linuxPackageName = "platypus-preview",
    // 孵化线沿用仓库最早的 UUID，保持既有配置不跳变。
    upgradeUuid = "6d1f3c52-8a4e-4b57-9c1d-2f0a7b6e5d84",
)

val stableBrand = ChannelBrand(
    nameEn = "Platypus Launcher",
    nameZh = "鸭嘴兽启动器",
    slogan = "把好东西，缝在一起。",
    windowsIcon = "branding/windows/platypus-adult.ico",
    linuxIcon = "branding/linux/adult/platypus-adult.png",
    linuxPackageName = "platypus",
    // 正式线独立 UUID：与孵化线并存时不互相抢升级。
    upgradeUuid = "5b2e7d10-9c43-4f68-8a1b-3e6d0f94c275",
)

val fullVersion = project.version.toString()
val isPreviewChannel = fullVersion.contains("-preview")
val brand = if (isPreviewChannel) previewBrand else stableBrand

/**
 * 通用图标跟着通道走：正式版取 adult，孵化版取 baby。
 *
 * 2026-11-16 之前这里写死成一个 `icon/platypus.ico` / `icon/platypus.png`，而那份
 * 被误存成了幼体的图 —— 于是 1.0.0 正式版的安装包与窗口图标都是幼体。现在两份都留在
 * resources/icon 下，按 [isPreviewChannel] 选，branding/ 缺失时也不会串通道。
 */
val fallbackIcon = if (isPreviewChannel)
    "app-desktop/src/main/resources/icon/platypus-baby.ico"
else
    "app-desktop/src/main/resources/icon/platypus-adult.ico"

/** Linux 的 jpackage 只吃 png，不能复用上面那个 .ico。 */
val fallbackIconPng = if (isPreviewChannel)
    "app-desktop/src/main/resources/icon/platypus-baby.png"
else
    "app-desktop/src/main/resources/icon/platypus-adult.png"

/** 首选图标不存在时回退到通用图标；两者都没有就返回 null，让 jpackage 用默认图标。 */
fun resolveIcon(preferred: String, fallback: String): java.io.File? {
    val candidate = rootProject.file(preferred)
    if (candidate.isFile) return candidate
    val fallbackFile = rootProject.file(fallback)
    if (fallbackFile.isFile) {
        logger.info("[package] 图标 {} 不存在，回退到 {}", preferred, fallback)
        return fallbackFile
    }
    logger.warn("[package] 图标 {} 与 {} 都不存在，jpackage 将使用默认图标", preferred, fallback)
    return null
}

// ─────────────────────────────────────────────────────────────────────────────
// 许可文件跟着产物走
//
// 以前 LICENSE 与 NOTICE 只躺在仓库根：装到用户机器上以后，安装目录里一个字的许可
// 都找不到，NOTICE 里那份「本产品包含哪些第三方东西」也就没人看得到。
//
// 走 appResourcesRootDir 而不是 licenseFile：
//   - licenseFile 只有 msi 安装向导里那一步能看到，装完就没了，绿色版（zip）更没有；
//   - appResourcesRootDir 下的 common/ 会被整份复制进 app/resources/，两种形态都在包里。
//
// 只到 app/resources/ 还不够：绿色版用户解压后第一眼看的是贴 exe 那层根目录，不会往
// app/resources/ 里翻，所以下面再给 createDistributable 补一次复制到根目录。
//
// 不设平台子目录（windows/ linux/ macos/），两个文件对所有平台一致。
// ─────────────────────────────────────────────────────────────────────────────
val legalResourcesDir = layout.buildDirectory.dir("legal-resources/common")

val syncLegalResources = tasks.register<Sync>("syncLegalResources") {
    group = "build"
    description = "把 LICENSE / NOTICE 与第三方依赖清单收进 app image 根目录"
    from(rootProject.file("LICENSE"))
    from(rootProject.file("NOTICE"))
    // 第三方依赖清单由根项目的 checkDependencyLicenses 生成（读每个依赖自己的 pom 得到许可证）。
    // 跟着包一起发出去，用户与下游分发者才查得到「这个包里到底带了哪些库、各是什么许可」，
    // 而不是只有一句「见 NOTICE」。任务依赖必须显式挂：不挂的话 Sync 可能在清单生成前就跑，
    // 拿到的是上一次的旧清单，或者干脆缺文件。
    dependsOn(rootProject.tasks.named("checkDependencyLicenses"))
    from(rootProject.layout.buildDirectory.file("platypus/sbom/THIRD-PARTY.txt"))
    into(legalResourcesDir)
}

// prepareAppResources 会把 appResourcesRootDir 当输入读，但它不知道内容是谁写的，
// 所以显式挂上依赖（不挂的话 Gradle 会报「未声明依赖」，也可能读到旧内容）。
tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(syncLegalResources) }

// jpackage 只会把 appResourcesRootDir 的内容放进 app/resources/，产物根目录（贴 exe 那层）
// 拿不到。用户解压绿色版第一眼看的就是根目录，所以在打包结束后再复制一份到根。
tasks.matching { it.name == "createDistributable" }.configureEach {
    doLast {
        val appRoot = layout.buildDirectory.dir("compose/binaries/main/app/" + brand.nameEn).get().asFile
        if (appRoot.isDirectory) {
            listOf("LICENSE", "NOTICE", "THIRD-PARTY.txt").forEach { name ->
                val src = legalResourcesDir.get().asFile.resolve(name)
                if (src.isFile) src.copyTo(appRoot.resolve(name), overwrite = true)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 冷启动：给 app image 录一份 AOT 缓存
//
// 为什么值得做：真实 exe 从双击到窗口出现实测 2.17–2.31 秒（五次），其中一大半是
// 类加载与 JIT。JDK 25 的 AOT 缓存把启动期加载过的类与编译产物整段存盘，下次直接从
// 映射好的镜像里取，同一台机器实测降到 0.86–0.93 秒。
//
// 录制的两个硬约束（都踩过）：
//   1. 缓存必须由「产物自带的 runtime」生成 —— 用外部 JDK 生成的那份在加载时会被
//      拒绝（runtime/lib/modules 的内容与它不匹配），日志是
//      "This file is not the one used while building the AOT cache"。
//      所以先把外部 JDK 的 java.exe/javaw.exe 复制进 runtime/bin（jpackage 的裁剪
//      运行时里没有启动器，只有 dll）。
//   2. 缓存只在 JVM 正常退出时写盘。启动器装了托盘，"点 ×"只是收进托盘；强杀与
//      Ctrl-Break 都录不出来。所以走环境变量 PLATYPUS_AOT_RECORD_MS，让它在窗口
//      显示后等一会儿自己 exitApplication()。
//
// 缓存里记的是启动那条路径上加载过的类，与版本强相关：换一版产物（jar 名里的 hash
// 变了）旧缓存就对不上，JVM 会打一行 "shared class paths mismatch" 然后退回无缓存
// 启动 —— 是降级，不是崩溃，用户那边只是慢一点。所以每次出包都重新录。
// ─────────────────────────────────────────────────────────────────────────────
val aotCache = tasks.register("aotCache") {
    group = "build"
    description = "出包后给绿色版录一份 AOT 缓存（先把 jar 的 mtime 统一，缓存才跟得走）"
    dependsOn(tasks.named("createDistributable"))
    doLast {
        val hostOs = System.getProperty("os.name").orEmpty().lowercase()
        if (!hostOs.contains("win")) {
            logger.lifecycle("[aot] 只在 Windows 上录：其它平台的 jpackage 产物结构不同，未验证")
            return@doLast
        }
        val appRoot = layout.buildDirectory.dir("compose/binaries/main/app/" + brand.nameEn).get().asFile
        val appDir = appRoot.resolve("app")
        val cfg = appDir.resolve(brand.nameEn + ".cfg")
        if (!cfg.isFile) {
            logger.warn("[aot] 找不到启动配置 {}，跳过", cfg)
            return@doLast
        }
        // classpath 从启动配置里读，不自己拼：jar 名带 hash，只有产物自己知道。
        val jars = cfg.readLines(Charsets.UTF_8)
            .filter { it.startsWith("app.classpath=") }
            .map { it.removePrefix("app.classpath=").replace("\$APPDIR", appDir.absolutePath) }
        if (jars.isEmpty()) {
            logger.warn("[aot] 启动配置里没读到 jar，跳过")
            return@doLast
        }
        val javaHome = File(System.getProperty("java.home"))
        val javaExe = javaHome.resolve("bin/java.exe")
        if (!javaExe.isFile) {
            logger.warn("[aot] 找不到 {}，跳过", javaExe)
            return@doLast
        }
        val runtimeBin = appRoot.resolve("runtime/bin")
        listOf("java.exe", "javaw.exe").forEach { name ->
            val src = javaHome.resolve("bin/" + name)
            if (src.isFile) src.copyTo(runtimeBin.resolve(name), overwrite = true)
        }
        // 录之前先把 jar 的修改时间统一成一个固定值，这是缓存能跟着包走的前提。
        //
        // 为什么非得这么做：JVM 校验缓存是否还对得上时，除了比 jar 的名字与大小，还比
        // 文件的修改时间（毫秒级）。实测把 56 个 jar 的 sha256 全部比成一致、只让 mtime
        // 不同，日志就是 "shared class paths mismatch" + "Unable to map shared spaces"，
        // 退回 2.2 秒；只把 mtime 用 copystat 对齐，立刻回到 0.9 秒。所以缓存绑定的是
        // 「名字 + 大小 + mtime」这一组，不是内容 hash。
        //
        // 固定值必须是偶数秒：绿色版走 zip，DOS 时间戳只能存偶数秒。打包/解压链路实测
        // 保留整秒（Compress-Archive + Expand-Archive 后 mtime 一致），但会把毫秒截掉
        // —— 所以不能留毫秒，否则 -0.628 秒的差就让缓存失配。
        //
        // 安装版（msi）这条救不了：jpackage 会把 jar 重新复制到 tmp/packageMsi/libs
        // 再收进 CAB，复制那一刻的 mtime 就被刻进包，安装到用户机上必然与录制时不同。
        // 实测解包出来的 msi 树 mtime 比 image 晚 29 秒，因此 msi 固定退回无缓存启动
        // （降级，不是崩溃）。所以缓存只发给绿色版，msi 里不放，省 15 MB。
        val fixedMillis = 1_700_000_000_000L
        (jars.map { File(it) } + appRoot.resolve("runtime/lib/modules")).forEach { file ->
            if (file.isFile) file.setLastModified(fixedMillis)
        }

        // 缓存在 build/aot 下录，最后再复制进 app image 的 app/resources/。
        // 直接录在 app 目录里不行：那份文件会被下一次 createDistributable 整目录重铺给盖掉。
        val target = layout.buildDirectory.dir("aot").get().asFile.resolve("app.aot")
        val liveResources = appDir.resolve("resources")
        target.parentFile.mkdirs()
        if (target.isFile) target.delete()
        val command = listOf(
            runtimeBin.resolve("java.exe").absolutePath,
            "-XX:AOTCacheOutput=" + target.absolutePath,
            "-Dcompose.application.resources.dir=" + appDir.resolve("resources").absolutePath,
            "-Dcompose.application.configure.swing.globals=true",
            "-Dskiko.library.path=" + appDir.absolutePath,
            "-cp", jars.joinToString(";"),
            "io.github.huang404yan.platypus.desktop.MainKt",
        )
        logger.lifecycle("[aot] 录制中，约 20 秒……")
        val started = System.currentTimeMillis()
        val process = ProcessBuilder(command)
            .directory(appDir)
            .redirectErrorStream(true)
            .apply { environment()["PLATYPUS_AOT_RECORD_MS"] = "12000" }
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val code = process.waitFor()
        val seconds = (System.currentTimeMillis() - started) / 1000.0
        if (code != 0 || !target.isFile) {
            // 录制失败不影响出包：缓存只是加速层，没有它用户照样能用，只是慢一点。
            logger.warn("[aot] 录制失败（exit={}，{} 秒），产物不带缓存", code, seconds)
            output.lines().filter { it.contains("AOT") || it.contains("aot") }
                .take(10).forEach { logger.warn("[aot]   {}", it) }
            return@doLast
        }
        logger.lifecycle("[aot] 缓存 {} 字节，用了 {} 秒", target.length(), seconds)
        // 缓存只放进已经铺好的 app image（app/resources/），也就是绿色版那一份。
        //
        // 为什么不再往 appResourcesRootDir 里放、让 msi 也带上：见上面 mtime 那段 ——
        // 经过 jpackage 收进 CAB 再安装，jar 的 mtime 必然变，缓存必然失配，等于白塞
        // 15 MB 还多一个让用户困惑的 2.2 秒。msi 那份 cfg 里照样带着 -XX:AOTCache 参数，
        // 但文件不存在时 JVM 只打一行 warning 就退回常规启动，不影响使用。
        val dir = liveResources
        dir.mkdirs()
        target.copyTo(dir.resolve("app.aot"), overwrite = true)
        logger.lifecycle("[aot] app.aot 已放进 {}（绿色版会带上，安装版不带）", dir)
    }
}

compose.desktop {
    application {
        mainClass = "io.github.huang404yan.platypus.desktop.MainKt"

        // 启动时加载 AOT 缓存（内容由 aotCache 任务录进 app/resources/，只有绿色版带）。
        // 写成 $APPDIR 而不是绝对路径：jpackage 的启动器会把 $APPDIR 展开到 app 目录，
        // 所以整包搬到别的路径、甚至别的盘，缓存仍然命中（已实测）。
        // 这里声明而不是事后改 cfg，是因为 cfg 由 jpackage 现生成，改 app image 里
        // 那份不会传播到安装包里。
        // 安装版不带缓存（原因见 aotCache 里 mtime 那段），那条路径下 JVM 只打一行
        // warning 然后退回常规启动 —— 是降级不是崩溃，所以这条参数对两种形态都带上。
        //
        // 分隔符用正斜杠，不能写反斜杠：jpackage 写 .cfg 时会解释反斜杠转义，
        // 写成 $APPDIR\resources\app.aot 会让 \r 变成回车、\a 变成响铃，
        // 那一行在 cfg 里被拆成两截（实测出来的坏行是
        // "java-options=-XX:AOTCache=$APPDIR" + "java-options=esourcesapp.aot"），
        // JVM 于是拿到一个不存在的路径，缓存静默失效、退回 2.2 秒。
        // 正斜杠在 Windows 上一样能解析，jpackage 也不会碰它。
        jvmArgs("-XX:AOTCache=\$APPDIR/resources/app.aot")

        // 原生包用 jpackage 打。产物在 app-desktop/build/compose/binaries/main/ 下。
        nativeDistributions {
            // LICENSE 与 NOTICE 复制进 app image 根目录（见上面 syncLegalResources）。
            appResourcesRootDir.set(layout.buildDirectory.dir("legal-resources"))

            // 目标格式跟着构建机走，不能写死 Linux 格式：
            //   Windows → Msi（需要 WiX Toolset；没有 WiX 时用 -PskipWix 跳过下载，
            //             代价是出不了 msi，只能出 createDistributable 的 app-image）
            //   macOS   → Dmg
            //   其它    → Deb / AppImage
            // 在 Windows 上声明 Deb 只会得到「Task not found: packageMsi」之类的空结果。
            val hostOs = System.getProperty("os.name").orEmpty().lowercase()
            val hostTargets = when {
                hostOs.contains("win") -> listOf(TargetFormat.Msi)
                hostOs.contains("mac") -> listOf(TargetFormat.Dmg)
                else -> listOf(TargetFormat.Deb, TargetFormat.AppImage)
            }
            targetFormats(*hostTargets.toTypedArray())

            packageName = brand.nameEn
            // 物理内存探测靠 java.lang.management / com.sun.management.OperatingSystemMXBean。
            // jlink 的精简运行时默认不带这两个模块，缺了 SystemMemory.totalMb 恒为 0，
            // 内存默认值就退成 2 GB（用户实测 2026-12-28）。
            modules("java.management", "jdk.management")
            // jpackage 只接受纯数字版本（主.次.修订），preview 后缀不能进包版本。
            packageVersion = fullVersion.substringBefore("-")
            description =
                brand.nameZh + "（" + brand.nameEn + "）—— 非官方 Minecraft 启动器，" +
                    "与 Mojang Studios 及 Microsoft 无关联。" + brand.slogan
            vendor = "Platypus Launcher"

            windows {
                resolveIcon(brand.windowsIcon, fallbackIcon)
                    ?.let { iconFile.set(it) }
                menuGroup = brand.nameEn
                shortcut = true
                // 允许用户选安装目录，避免默认装进 LocalAppData 让用户找不到。
                dirChooser = true
                perUserInstall = true
                upgradeUuid = brand.upgradeUuid
            }

            linux {
                resolveIcon(brand.linuxIcon, fallbackIconPng)
                    ?.let { iconFile.set(it) }
                menuGroup = brand.nameEn
                appCategory = "Game"
                packageName = brand.linuxPackageName
            }
        }
    }
}


// ─────────────────────────────────────────────────────────────────────────────
// 默认 check 的离线无头验收
//
// 每次运行使用独立目录并重新执行，成功回执绑定本次运行。四个入口只走本地文件与临时夹具，
// 不登录、不下载、不启动游戏。联网 / 真窗口 / 性能探针仍在各自的手工任务里。
// ─────────────────────────────────────────────────────────────────────────────
val headlessAcceptanceRoot = layout.buildDirectory.dir("headless-acceptance")
val headlessAcceptanceRunId = UUID.randomUUID().toString()
val headlessAcceptanceSpecs = listOf(
    Triple("headlessSettingsAcceptance", "settings", "SettingsSmokeKt"),
    Triple("headlessInstanceFlowAcceptance", "instance-flow", "InstanceFlowSmokeKt"),
    Triple("headlessDeleteAcceptance", "delete", "InstanceDeleteSmokeKt"),
    Triple("headlessPortableAcceptance", "portable", "PortableSmokeKt"),
)
val headlessAcceptanceTasks = headlessAcceptanceSpecs.map { (taskName, dirName, mainName) ->
    tasks.register<JavaExec>(taskName) {
        group = "verification"
        description = "默认检查：在干净目录重跑离线无头验收（$dirName）"
        dependsOn(tasks.named("testClasses"))
        mainClass.set("io.github.huang404yan.platypus.desktop.$mainName")
        classpath = sourceSets["test"].runtimeClasspath
        workingDir = rootProject.projectDir
        jvmArgs("-Dfile.encoding=UTF-8")
        outputs.upToDateWhen { false }

        val runDir = File(headlessAcceptanceRoot.get().asFile, dirName)
        argumentProviders.add(CommandLineArgumentProvider { listOf(runDir.absolutePath) })

        doFirst {
            val root = headlessAcceptanceRoot.get().asFile.canonicalFile
            check(root.mkdirs() || root.isDirectory) { "无法建立验收目录：" + root }
            val target = runDir.canonicalFile
            check(target.parentFile == root) { "拒绝清理非专用验收目录：" + target }
            if (target.exists()) {
                val removed = target.deleteRecursively()
                check(removed && !target.exists()) { "无法清空专用验收目录：" + target }
            }
            check(target.mkdirs()) { "无法建立专用验收目录：" + target }
            File(root, ".started-" + dirName).writeText(headlessAcceptanceRunId)
        }

        doLast {
            val root = headlessAcceptanceRoot.get().asFile.canonicalFile
            val target = runDir.canonicalFile
            check(target.parentFile == root && target.isDirectory) { "验收目录不存在或越界：" + target }
            File(target, "accepted.token").writeText(headlessAcceptanceRunId)
        }
    }
}

tasks.register("verifyHeadlessAcceptance") {
    group = "verification"
    description = "核验四个离线无头验收都执行了本轮且成功，防止任务被跳过时 check 假绿"
    dependsOn(headlessAcceptanceTasks)
    outputs.upToDateWhen { false }

    doLast {
        val root = headlessAcceptanceRoot.get().asFile.canonicalFile
        val problems = mutableListOf<String>()
        for ((_, dirName, _) in headlessAcceptanceSpecs) {
            val target = File(root, dirName).canonicalFile
            if (target.parentFile != root) {
                problems += "$dirName：验收目录越界"
                continue
            }
            val started = File(root, ".started-" + dirName)
            if (!started.isFile || started.readText().trim() != headlessAcceptanceRunId) {
                problems += "$dirName：缺少本轮开始标记"
            }
            val receipt = File(target, "accepted.token")
            if (!receipt.isFile) {
                problems += "$dirName：缺少 accepted.token"
            } else if (receipt.readText().trim() != headlessAcceptanceRunId) {
                problems += "$dirName：accepted.token 不属于本轮运行"
            }
        }
        check(problems.isEmpty()) {
            "离线无头验收未完整成功（可能被跳过、提前结束或未运行）：" + problems.joinToString("；")
        }
        logger.lifecycle("离线无头验收 4 / 4 均已重新执行并成功；本次回执 " + headlessAcceptanceRunId)
    }
}

tasks.named("check") {
    dependsOn("verifyHeadlessAcceptance")
}

// 手工验收任务缺参数时各自会报「缺少 -P...」；这里从本文件的任务块实时解析出一份总清单，
// 省得维护者逐个试或另维护一份会过期的参数表。
tasks.register("manualTasks") {
    group = "help"
    description = "列出手工 JavaExec 验收任务及其 -P 参数（不执行）"
    val sourceFile = layout.projectDirectory.file("build.gradle.kts").asFile
    doLast {
        val lines = sourceFile.readLines(Charsets.UTF_8)
        val head = Regex("^tasks\\.register<JavaExec>\\(\"([^\"]+)\"\\)\\s*\\{")
        val prop = Regex("gradleProperty\\(\"([^\"]+)\"\\)")
        var index = 0
        var found = 0
        println("手工 JavaExec 验收任务（不执行）：")
        while (index < lines.size) {
            val match = head.find(lines[index]) ?: run { index++; continue }
            val name = match.groupValues[1]
            val block = mutableListOf<String>()
            index++
            while (index < lines.size && lines[index] != "}") {
                block += lines[index]
                index++
            }
            index++
            val text = block.joinToString("\n")
            val description = block.firstOrNull { it.trimStart().startsWith("description = \"") }
                ?.trim()?.removePrefix("description = \"")?.removeSuffix("\"").orEmpty()
            val properties = prop.findAll(text).map { it.groupValues[1] }.distinct().toList()
            val required = properties.filter { p -> Regex("-P" + p + "(?![A-Za-z0-9])").containsMatchIn(text) }
            val optional = properties.filter { it !in required }
            println(name + " — " + description)
            if (required.isNotEmpty()) println("  必填: " + required.joinToString(" ") { "-P$it=<值>" })
            if (optional.isNotEmpty()) {
                println("  可选: " + optional.joinToString(" ") { p ->
                    val default = Regex("gradleProperty\\(\"$p\"\\)\\.orElse\\(\"([^\"]*)\"\\)").find(text)?.groupValues?.get(1)
                    if (default != null) "-P$p（默认 $default）" else "-P$p"
                })
            }
            found++
        }
        println("共 $found 个手工 JavaExec 任务")
    }
}
