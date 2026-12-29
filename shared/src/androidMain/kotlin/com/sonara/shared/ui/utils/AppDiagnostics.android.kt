package com.sonara.shared.ui.utils

import android.os.Build
import com.sonara.shared.crash.FileCrashStore
import com.sonara.shared.generated.resources.Res
import com.sonara.shared.generated.resources.diagnostics_android
import com.sonara.shared.youtube.playback.AndroidContextProvider
import org.jetbrains.compose.resources.getString
import java.io.File

internal actual suspend fun diagnosticDeviceInfo(): DiagnosticDeviceInfo =
    DiagnosticDeviceInfo(
        platform = getString(Res.string.diagnostics_android),
        version = "${Build.VERSION.RELEASE} (${Build.ID})",
        device = Build.MODEL,
        crashes =
            runCatching {
                FileCrashStore(File(AndroidContextProvider.applicationContext.filesDir, "crashes")).count()
            }.getOrNull(),
    )
