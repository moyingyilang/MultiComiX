package com.multicomix.android.data

import android.content.Context
import com.multicomix.android.BuildConfig
import com.multicomix.android.MultiComiXApp
import com.multicomix.android.R
import com.multicomix.android.ui.Notices
import com.multicomix.core.tech.UpdateChannel
import com.multicomix.jm.data.UpdateCheck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 启动时检查一次更新：每天最多一次，只在有新版本时通过 [Notices] 提示。
 * 检查通过通用的 [com.multicomix.core.tech.UpdateService] 完成。
 */
object StartupUpdateCheck {

    private const val PREFS = "multicomix_update_check"
    private const val KEY_LAST_AT = "last_check_at"
    private const val KEY_LAST_TAG = "last_notified_tag"
    private const val MIN_INTERVAL_MS = 24L * 60 * 60 * 1000

    fun shouldCheck(context: Context, now: Long = System.currentTimeMillis(), force: Boolean = false): Boolean {
        if (force) return true
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return now - sp.getLong(KEY_LAST_AT, 0L) >= MIN_INTERVAL_MS
    }

    /** 执行检查；有新版本返回 tag，否则 null。 */
    suspend fun run(app: MultiComiXApp, force: Boolean = false): String? = withContext(Dispatchers.IO) {
        if (!shouldCheck(app, force = force)) return@withContext null
        val sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val nightly = UpdateCheck.isNightlyBuild(BuildConfig.APPLICATION_ID)
        val channel = if (nightly) UpdateChannel.NIGHTLY else UpdateChannel.STABLE
        val release = app.updateService.latest(channel).getOrNull()
        // 成功失败都记时间：失败时也不该频繁重试，避免离线用户被反复请求
        sp.edit().putLong(KEY_LAST_AT, System.currentTimeMillis()).apply()
        val tag = release?.tag ?: return@withContext null
        val newer = if (nightly) {
            UpdateCheck.isNightlyNewer(tag, BuildConfig.VERSION_NAME)
        } else {
            UpdateCheck.isNewer(tag, BuildConfig.VERSION_NAME)
        }
        if (!newer) return@withContext null
        if (sp.getString(KEY_LAST_TAG, null) == tag) return@withContext null
        sp.edit().putString(KEY_LAST_TAG, tag).apply()
        withContext(Dispatchers.Main) {
            Notices.show(
                app.getString(R.string.mc_update_available, tag, BuildConfig.VERSION_NAME),
            )
        }
        tag
    }
}
