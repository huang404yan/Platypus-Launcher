package io.github.huang404yan.platypus.ui

import androidx.compose.runtime.saveable.Saver
import io.github.huang404yan.platypus.core.engine.version.VersionScope

internal val VersionScopeSaver: Saver<VersionScope, Any> = Saver(
    save = { listOf(it.snapshots, it.ancient) },
    restore = { raw ->
        val values = raw as List<*>
        VersionScope(values[0] as Boolean, values[1] as Boolean)
    },
)
