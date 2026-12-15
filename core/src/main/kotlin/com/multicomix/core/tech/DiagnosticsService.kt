package com.multicomix.core.tech

/** 崩溃记录与本地诊断。 */
interface DiagnosticsService {
    fun recordCrash(t: Throwable, extra: String? = null)

    fun hasUnreadCrash(): Boolean

    fun clearCrashes()
}
