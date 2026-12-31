import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

// 版本号只有一个真源：根 build.gradle.kts 的 version。
// 这里生成 BuildInfo.kt，界面上的版本号就不会和构建版本漂移。
val buildInfoDir = layout.buildDirectory.dir("generated/platypus/kotlin")

// 微软应用 ID（公共客户端）**不进仓库**：源码里恒为空串，打包的人在自己的机器上
// 用 -Pplatypus.msClientId=… 或环境变量 PLATYPUS_MS_CLIENT_ID 传进来，只写进构建产物。
// 正式版靠这一条把 ID 带进包里，下载的人不用做任何事；孵化版不传，包里的就是空串，
// 用户想用正版账号就在设置里填自己注册的那个（见 core/auth/ClientIds.kt）。
// 这与 PCL / PCL-CE / HMCL 的做法一致：公共 ID 随包发出去等于让所有下载者共用一份
// 别人名下的应用注册，被限流、被收紧都不是拿到包的人能处理的。
val msClientIdValue = providers.gradleProperty("platypus.msClientId")
    .orElse(providers.environmentVariable("PLATYPUS_MS_CLIENT_ID"))
    .getOrElse("")
    .trim()

// CurseForge API Key 同一条路：**不进仓库**，正式版打包的人用 -Pplatypus.cfApiKey=…
// 或环境变量 PLATYPUS_CF_API_KEY 传进来，加密后写进构建产物；孵化版与仓库源码恒为空串，
// 用户在「设置 → 下载」里自己填（见 core/engine/mods/CurseForgeLookup.kt）。密文注入后
// 「内置 Key 会随源码公开」的顾虑不再成立，但源码里依旧没有，只有包里有密文。
val cfApiKeyValue = providers.gradleProperty("platypus.cfApiKey")
    .orElse(providers.environmentVariable("PLATYPUS_CF_API_KEY"))
    .getOrElse("")
    .trim()

// 正式版把注入的 ID 以 AES-256-GCM 密文写进 BuildInfo，包里不留明文（grep、反编译
// 常量池都搜不到）。解密密钥同样必须随包带，但拆成三段随机掩码分别存放，运行时重组
// —— 离线包做不到「不带上钥匙」，这是能做到的最高强度：算法与账号令牌同级
// （core/platform/crypto/LocalSecrets，sealed: 格式），明文只在运行时取值器里短暂存在。
data class SealedClient(val sealed: String, val keyA: String, val keyB: String, val keyC: String)

fun sealSecret(plain: String): SealedClient {
    if (plain.isEmpty()) return SealedClient("", "", "", "")
    val rng = SecureRandom()
    val key = ByteArray(32).also { rng.nextBytes(it) }
    val iv = ByteArray(12).also { rng.nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
    val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
    val b64 = Base64.getEncoder()
    val a = ByteArray(32).also { rng.nextBytes(it) }
    val b = ByteArray(32).also { rng.nextBytes(it) }
    val c = ByteArray(32) { (key[it].toInt() xor a[it].toInt() xor b[it].toInt()).toByte() }
    return SealedClient(
        sealed = "sealed:" + b64.encodeToString(iv + body),
        keyA = b64.encodeToString(a),
        keyB = b64.encodeToString(b),
        keyC = b64.encodeToString(c),
    )
}

// 空壳发布包开关：默认完整（本机调试、自用构建都走完整版），
// 只有出「开源版对外发布包」时才加 -Pplatypus.shell=。。。 见下方注释。
// 为什么用构建开关而不是运行期判 Edition：空壳要保证**包里根本不含**可用的下载地址，
// 运行期再判断的话地址还在 jar 里，改一行常量就绕过去了。
val shellValue = providers.gradleProperty("platypus.shell")
    .orElse(providers.environmentVariable("PLATYPUS_SHELL"))
    .getOrElse("false")
    .trim()
    .toBoolean()

val generateBuildInfo = tasks.register("generateBuildInfo") {
    val versionValue = project.version.toString()
    val groupValue = project.group.toString()
    val clientIdValue = msClientIdValue
    val shell = shellValue
    inputs.property("version", versionValue)
    inputs.property("group", groupValue)
    inputs.property("msClientId", clientIdValue)
    inputs.property("cfApiKey", cfApiKeyValue)
    inputs.property("shell", shell.toString())
    outputs.dir(buildInfoDir)
    doLast {
        val sealedClient = sealSecret(clientIdValue)
        val sealedCf = sealSecret(cfApiKeyValue)
        val file = buildInfoDir.get().file("io/github/huang404yan/platypus/core/BuildInfo.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package io.github.huang404yan.platypus.core

            import io.github.huang404yan.platypus.core.platform.crypto.BuildSeal

            /** 由 Gradle 生成，请勿手改；改版本只改根 build.gradle.kts 的 version。 */
            object BuildInfo {
                const val VERSION: String = "$versionValue"
                const val GROUP: String = "$groupValue"

                /**
                 * 这个包自带的微软应用 ID，AES-256-GCM 密文（sealed: 开头，与账号令牌
                 * 同一格式）；空串表示没带（仓库源码、孵化版就是空串）。明文不进包，
                 * 只有 [msClientId] 现场解出。
                 */
                const val MS_CLIENT_SEALED: String = "${sealedClient.sealed}"

                /** 解密材料的三段随机掩码（Base64）；单独任何一段都不是完整密钥。 */
                const val MS_CLIENT_KEY_A: String = "${sealedClient.keyA}"
                const val MS_CLIENT_KEY_B: String = "${sealedClient.keyB}"
                const val MS_CLIENT_KEY_C: String = "${sealedClient.keyC}"

                /** 这个包自带的微软应用 ID；空串表示没带。每次现解，明文不驻留。 */
                val msClientId: String
                    get() = BuildSeal.open(MS_CLIENT_SEALED, MS_CLIENT_KEY_A, MS_CLIENT_KEY_B, MS_CLIENT_KEY_C)

                /**
                 * 这个包自带的 CurseForge API Key，同样 AES-256-GCM 密文；空串表示没带。
                 * 正式版注入后，导出 CurseForge 包的文件归属核对开箱即用；孵化版仍是空串，
                 * 用户在「设置 → 下载」里自己填。
                 */
                const val CF_API_KEY_SEALED: String = "${sealedCf.sealed}"

                /** 解密材料的三段随机掩码（Base64）；单独任何一段都不是完整密钥。 */
                const val CF_API_KEY_A: String = "${sealedCf.keyA}"
                const val CF_API_KEY_B: String = "${sealedCf.keyB}"
                const val CF_API_KEY_C: String = "${sealedCf.keyC}"

                /** 这个包自带的 CurseForge API Key；空串表示没带。每次现解，明文不驻留。 */
                val cfApiKey: String
                    get() = BuildSeal.open(CF_API_KEY_SEALED, CF_API_KEY_A, CF_API_KEY_B, CF_API_KEY_C)

                /**
                 * 空壳包：默认没有任何可用的下载/搜索服务地址，用户得自己去设置里填一个镜像根地址。
                 *
                 * 只有**对外发布的开源版**打这个包（构建时加 -Pplatypus.shell）。本机调试、
                 * 自用构建、正式版都不打。空壳包里的界面与完整版一模一样，只是数据区
                 * 没有内容，并且在设置 → 下载 里多一组「服务地址」输入框。
                 */
                const val SHELL: Boolean = $shell
            }
            """.trimIndent() + "\n",
        )
    }
}

kotlin.sourceSets.named("main") {
    kotlin.srcDir(generateBuildInfo)
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.json)
    // 安卓端的 Java 运行时是 tar.xz：xz 解压用这个纯 Java 实现，
    // 自己写 LZMA2 解码不值得（几百行还得自己测）。tar 那层是自己解析的，见 TarXz。
    api(libs.tukaani.xz)
    testImplementation(kotlin("test"))
    testImplementation(kotlin("test-junit"))
}
// ---- 契约层边界检查（docs/67 §一.6 的前两条，挂在 check 上） ----
//
// 目的很单纯：contract/ 是「只描述是什么、不做任何事」的那一层。它一旦 import 了
// java.* / javax.* / android.*，就再也没法被安卓端原样复用，分层也就白分了。
// 这类规矩只靠人记必然失守 —— 一次「先把 File 传进来省事」就能破窗，所以写成任务。
//
// 为什么不用 detekt/ktlint：全仓本来没有静态检查工具链，为一个规则引一套框架，
// 升级 Kotlin 时要跟着升、报错信息还是它自己的方言。这里只有两条 grep 能表达的事。
val contractDir = layout.projectDirectory.dir("src/main/kotlin/io/github/huang404yan/platypus/core/contract")

val checkContractBoundaries = tasks.register("checkContractBoundaries") {
    group = "verification"
    description = "契约层不许出现平台类型，也不许有 object 与可变全局状态"
    // 目录还不存在时（刚 clone 下来的旧提交）视为通过：这条任务只管「建了以后不许破」。
    val dir = contractDir.asFile
    inputs.files(fileTree(dir) { include("**/*.kt") })
    doLast {
        if (!dir.isDirectory) {
            logger.lifecycle("[contract] 还没有 contract/ 目录，跳过")
            return@doLast
        }
        val files = dir.walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }.toList()
        val problems = mutableListOf<String>()
        val platformImport = Regex("""^\s*import\s+(java|javax|android)\.""")
        // 反过来这一条：契约层是被实现方依赖的，它自己不许认识实现。
        // 现在靠人守（docs/70 §六 把这条列成「顺带要加」），一旦有人图省事在契约里
        // import 一个 JvmHttp 当默认值，平台能力就会从接口漏回契约，三区的隔离从这里开始塌。
        val engineImport = Regex("""^\s*import\s+io\.github\.huang404yan\.platypus\.core\.(engine|platform)\.""")
        val objectDecl = Regex("""^\s*(internal\s+|private\s+)?object\s+\w+""")
        val topLevelVar = Regex("""^(internal\s+|private\s+)?var\s+\w+""")
        for (file in files) {
            val rel = file.relativeTo(dir).invariantSeparatorsPath
            file.readLines().forEachIndexed { index, line ->
                val at = rel + ":" + (index + 1) + "  " + line.trim()
                if (platformImport.containsMatchIn(line)) problems += "[平台类型进契约] " + at
                if (engineImport.containsMatchIn(line)) problems += "[契约层反引实现] " + at
                if (objectDecl.containsMatchIn(line)) problems += "[契约里不许有 object] " + at
                if (topLevelVar.containsMatchIn(line)) problems += "[契约里不许有可变全局状态] " + at
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "契约层边界被破坏（" + problems.size + " 处）：\n" + problems.joinToString("\n") +
                    "\n\n契约层只放 interface、跨层 data class、失败与事件类型、描述性枚举。" +
                    "要碰文件/网络/进程，把能力写成接口，实现放 engine/ 或 platform/；契约层反过来 import 实现同样不行。" +
                    "详见 docs/67 §一。",
            )
        }
        logger.lifecycle("[contract] 检查通过：" + files.size + " 个文件")
    }
}

tasks.named("check") { dependsOn(checkContractBoundaries) }

// 并发下载基线探针（开发期手工任务，不进 check、不设阈值）：
//   gradlew :core:downloadProbe -PdownloadProbePasses=5
tasks.register<JavaExec>("downloadProbe") {
    group = "verification"
    description = "本地 HttpServer 并发下载基线：1/4/16/64 并发各跑 N 遍，打印耗时与吞吐（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.core.engine.download.DownloadProbeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")
    argumentProviders.add(
        CommandLineArgumentProvider {
            val passes = providers.gradleProperty("downloadProbePasses").orNull
            if (passes.isNullOrBlank()) emptyList() else listOf(passes)
        },
    )
}

// 真实杀进程恢复探针（开发期手工任务，不进 check；只在系统临时目录操作）：
//   gradlew :core:killProbe -PkillProbeRounds=3
tasks.register<JavaExec>("killProbe") {
    group = "verification"
    description = "子进程 kill 恢复探针：原子写 / 下载续传 / 任务失败表，新 JVM 验证（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.core.engine.fault.KillProbeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")
    argumentProviders.add(
        CommandLineArgumentProvider {
            val rounds = providers.gradleProperty("killProbeRounds").orNull
            if (rounds.isNullOrBlank()) emptyList() else listOf(rounds)
        },
    )
}

// 离线一键安装→落盘→新进程读回探针（开发期手工任务，不进 check；只连本机 127.0.0.1）：
//   gradlew :core:installProbe
tasks.register<JavaExec>("installProbe") {
    group = "verification"
    description = "离线 OneClickInstaller 验收：本地 HttpServer 夹具 → 落盘 → 新子 JVM 读回（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.core.engine.install.OfflineInstallProbeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")
}

// 真实小卷 ENOSPC / 断电恢复探针（开发期手工任务，不进 check；只在 <=256MB 小卷目录操作）：
//   gradlew :core:diskFullProbe -PdiskFullTarget=F:\\pt_enospc
tasks.register<JavaExec>("diskFullProbe") {
    group = "verification"
    description = "真实小卷 ENOSPC 与断电恢复探针：AtomicFiles/HttpDownloader/FileTaskFailureStore/OneClickInstaller（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.core.engine.fault.DiskFullProbeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")
    argumentProviders.add(
        CommandLineArgumentProvider {
            val target = providers.gradleProperty("diskFullTarget").orNull
            if (target.isNullOrBlank()) emptyList() else listOf(target)
        },
    )
}

// 离线 mrpack 导入探针（开发期手工任务，不进 check；只连本机 127.0.0.1）：
//   gradlew :core:modpackProbe
tasks.register<JavaExec>("modpackProbe") {
    group = "verification"
    description = "mrpack 离线导入验收：本地 HttpServer 夹具 → ModpackImporter.import → 新子 JVM 读回（开发期用）"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("io.github.huang404yan.platypus.core.engine.install.ModpackInstallProbeKt")
    classpath = sourceSets["test"].runtimeClasspath
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")
}
