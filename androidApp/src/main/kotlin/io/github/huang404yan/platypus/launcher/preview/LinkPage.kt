package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.lan.LanDiscovery
import io.github.huang404yan.platypus.core.engine.lan.LanScanResult
import io.github.huang404yan.platypus.core.engine.lan.LanWorld
import io.github.huang404yan.platypus.core.engine.lan.LocalAddresses
import io.github.huang404yan.platypus.core.engine.lan.LocalBinding
import kotlinx.coroutines.launch

/**
 * 联机页（手机）。
 *
 * 与桌面 LinkPage 同一套 [LanDiscovery]：听 Minecraft 的组播广播（224.0.2.60:4445），
 * 把「[MOTD]…[/MOTD][AD]端口[/AD]」拆成可复制的地址。
 *
 * 手机上没有「把地址填进游戏」这回事——进入游戏仍然是启动器自己做不了的事
 * （要在应用内起 JVM，那是 S1 spike 的范围）。这里只负责**把地址找出来**，
 * 用户复制后进游戏「多人游戏 → 直接连接」粘贴。
 *
 * 与桌面的两处差别：① 剪贴板走 Android 的 ClipboardManager，不能用 java.awt；
 * ② Android 11+ 的组播要拿着 WifiManager 的 MulticastLock 才收得到包，
 *    这里在扫描前后各拿一次、放开一次（见 [acquireMulticastLock] 的注释）。
 */
@Composable
internal fun LinkPage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalUiStrings.current

    var scanning by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<LanScanResult?>(null) }
    var manual by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }

    // 本机地址：点「重新读取」换 key 触发重算，平时不反复扫网卡。
    var addressNonce by remember { mutableStateOf(0) }
    val addresses = remember(addressNonce) { LocalAddresses.list() }
    var portText by remember { mutableStateOf("25565") }

    fun scan() {
        if (scanning) return
        scanning = true
        notice = ""
        scope.launch {
            val lock = acquireMulticastLock(context)
            val r = try {
                LanDiscovery.listen(strings = strings)
            } finally {
                lock?.release()
            }
            result = r
            scanning = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(strings[UiText.ANDROID_TAB_LINK], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    strings.androidLinkIntro,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                Button(onClick = { scan() }, enabled = !scanning) {
                    Text(if (scanning) strings.androidLinkScanning else strings.androidLinkScan)
                }
                Text(
                    scanningText(result, scanning, strings),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (notice.isNotBlank()) {
            item { Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }

        item {
            Text(strings.androidLinkWorldsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }

        val current = result
        when {
            current == null -> item {
                Text(
                    strings.androidLinkIdleHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // 先把 error 取成局部不可空串：它是跨模块 public 属性，Kotlin 既不做智能转换，
            // 也不能靠 != null 判断让下一行变成 String。
            current.error != null -> item {
                val message = current.error ?: ""
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        Text(strings.androidLinkErrorTitle, fontWeight = FontWeight.SemiBold)
                        Text(message, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            current.worlds.isEmpty() -> item {
                Text(
                    strings.androidLinkNoWorld,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> items(current.worlds, key = { it.key }) { world ->
                WorldCard(world) { notice = copyToClipboard(context, world.address, strings) }
            }
        }

        item {
            Text(strings.androidLinkManualTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                strings.androidLinkManualIntro,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                OutlinedTextField(
                    value = manual,
                    onValueChange = { manual = it },
                    modifier = Modifier.weight(1f),
                    label = { Text(strings.androidLinkAddrLabel) },
                    singleLine = true,
                )
                OutlinedButton(
                    onClick = {
                        val parsed = LanDiscovery.parseAddress(manual)
                        if (parsed == null) {
                            notice = strings.androidLinkAddrInvalid
                        } else {
                            notice = copyToClipboard(context, parsed.text, strings)
                        }
                    },
                    enabled = manual.isNotBlank(),
                ) { Text(strings[UiText.LINK_ADDR_RESOLVE]) }
            }
        }

        item {
            Text(strings.androidLinkHostTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                strings.androidLinkHostNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { input -> portText = input.filter { it.isDigit() }.take(5) },
                            modifier = Modifier.weight(1f),
                            label = { Text(strings.androidLinkPortLabel) },
                            singleLine = true,
                        )
                        OutlinedButton(onClick = { addressNonce++ }) { Text(strings.androidLinkReload) }
                    }
                    val port = portText.toIntOrNull()?.takeIf { it in 1..65535 }
                    if (port == null) {
                        Text(
                            strings[UiText.LINK_PORT_INVALID],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else if (addresses.isEmpty()) {
                        Text(
                            strings.androidLinkNoAddr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        for (binding in addresses) {
                            val text = binding.withPort(port)
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Space.SM),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        kindLabelOf(binding.kind, strings),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                OutlinedButton(onClick = { notice = copyToClipboard(context, text, strings) }) {
                                    Text(strings[UiText.LINK_COPY_ADDR])
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    Text(strings.androidLinkWhyTitle, fontWeight = FontWeight.SemiBold)
                    Text(
                        strings.androidLinkWhyBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        strings.androidLinkWhyCross,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * 地址种类的白话说明。
 *
 * 分类只按地址段判断，不代表真的能连通 —— 文案说的是「能用在哪」，不是「一定能连」。
 */
private fun kindLabelOf(kind: LocalBinding.Kind, strings: UiStrings = UiStringsZhCn): String = when (kind) {
    LocalBinding.Kind.LAN -> strings.androidLinkKindLan
    LocalBinding.Kind.IPV6 -> strings.androidLinkKindIpv6
    LocalBinding.Kind.OTHER -> strings.androidLinkKindOther
}

private fun scanningText(
    result: LanScanResult?,
    scanning: Boolean,
    strings: UiStrings = UiStringsZhCn,
): String {
    if (scanning) return strings.androidLinkScanningHint((LanDiscovery.DEFAULT_LISTEN_MS / 1000).toInt())
    val current = result ?: return ""
    val seconds = String.format("%.1f", current.durationMs / 1000.0)
    return strings.androidLinkScannedHint(seconds, current.worlds.size)
}

@Composable
private fun WorldCard(world: LanWorld, onCopy: () -> Unit) {
    val strings = LocalUiStrings.current
    Card {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Text(world.motd, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    world.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = onCopy) { Text(strings[UiText.LINK_COPY_ADDR]) }
            }
        }
    }
}

/**
 * 拿一个 Wi-Fi 组播锁。
 *
 * Android 在 Wi-Fi 上默认把组播包丢掉（省电），不拿 MulticastLock 的话
 * [LanDiscovery.listen] 会一直听到 0 个世界——看起来像「房主没开局域网」，
 * 实际是本机根本没收到。锁要 CHANGE_WIFI_MULTICAST_STATE 权限（Manifest 已声明）。
 *
 * 拿不到（比如用移动数据、或系统不给锁）就返回 null，扫描照常进行——
 * 有线 / 部分机型本来就不需要它。
 */
private fun acquireMulticastLock(context: android.content.Context): android.net.wifi.WifiManager.MulticastLock? {
    return runCatching {
        val wifi = context.applicationContext.getSystemService(android.content.Context.WIFI_SERVICE)
            as? android.net.wifi.WifiManager ?: return null
        wifi.createMulticastLock("platypus-lan-scan").apply {
            setReferenceCounted(false)
            acquire()
        }
    }.getOrNull()
}
