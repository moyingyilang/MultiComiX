package com.multicomix.android.data

import android.content.Context
import com.multicomix.core.tech.DiagnosticsService

/** [DiagnosticsService] 的 Android 实现；存储位置与既有崩溃日志保持一致。 */
class AndroidDiagnostics(context: Context) : DiagnosticsService {
    private val appContext = context.applicationContext

    override fun recordCrash(t: Throwable, extra: String?) {
        CrashLogger.record(appContext, t, extra)
    }

    override fun hasUnreadCrash(): Boolean = CrashLogger.hasUnreadCrash(appContext)

    override fun clearCrashes() = CrashLogger.clear(appContext)
}
