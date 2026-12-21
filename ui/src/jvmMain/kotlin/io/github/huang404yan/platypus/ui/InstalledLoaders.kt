package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.install.FabricInstaller
import io.github.huang404yan.platypus.core.engine.install.ForgeInstaller
import io.github.huang404yan.platypus.core.engine.install.LegacyFabricInstaller
import io.github.huang404yan.platypus.core.engine.install.NeoForgeInstaller
import io.github.huang404yan.platypus.core.engine.install.QuiltInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class InstalledLoaderEntry(val loaderVersion: String, val versionId: String)

internal sealed interface InstalledLoaderState {
    data object Idle : InstalledLoaderState
    data object Loading : InstalledLoaderState
    data class Found(val installations: List<InstalledLoaderEntry>) : InstalledLoaderState
    data class Failed(val detail: String) : InstalledLoaderState
}

internal data class InstalledLoaderInventory(
    val fabric: InstalledLoaderState,
    val forge: InstalledLoaderState,
    val neoforge: InstalledLoaderState,
    val quilt: InstalledLoaderState,
    val legacyFabric: InstalledLoaderState,
)

private fun scanInstalled(block: () -> List<InstalledLoaderEntry>): InstalledLoaderState =
    try {
        InstalledLoaderState.Found(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        InstalledLoaderState.Failed(e.message?.takeIf { it.isNotBlank() } ?: (e::class.simpleName ?: "Error"))
    }

internal suspend fun scanInstalledLoaders(gameRoot: FsPath, vanillaVersion: String): InstalledLoaderInventory =
    withContext(Dispatchers.IO) {
        val fabric = scanInstalled {
            FabricInstaller.installedLoaders(gameRoot, vanillaVersion).map { InstalledLoaderEntry(it.loaderVersion, it.versionId) }
        }
        val forge = scanInstalled {
            ForgeInstaller.installedLoaders(gameRoot, vanillaVersion).map { InstalledLoaderEntry(it.forgeVersion, it.versionId) }
        }
        val neoforge = scanInstalled {
            NeoForgeInstaller.installedLoaders(gameRoot, vanillaVersion).map { InstalledLoaderEntry(it.neoforgeVersion, it.versionId) }
        }
        val quilt = scanInstalled {
            QuiltInstaller.installedLoaders(gameRoot, vanillaVersion).map { InstalledLoaderEntry(it.loaderVersion, it.versionId) }
        }
        val legacyFabric = scanInstalled {
            LegacyFabricInstaller.installedLoaders(gameRoot, vanillaVersion).map { InstalledLoaderEntry(it.loaderVersion, it.versionId) }
        }
        InstalledLoaderInventory(fabric, forge, neoforge, quilt, legacyFabric)
    }

internal fun installedLoaderNote(state: InstalledLoaderState, label: String, strings: UiStrings): String? =
    when (state) {
        InstalledLoaderState.Idle -> null
        InstalledLoaderState.Loading -> strings.downloadsLoaderInstalledChecking(label)
        is InstalledLoaderState.Failed -> strings.downloadsLoaderInstalledFailed(label, state.detail)
        is InstalledLoaderState.Found -> {
            val versions = state.installations.map { it.loaderVersion }.distinct()
            if (versions.isEmpty()) {
                strings.downloadsLoaderInstalledNone(label)
            } else {
                strings.downloadsLoaderInstalledFound(label, versions.take(3).joinToString(" / "), versions.size)
            }
        }
    }
