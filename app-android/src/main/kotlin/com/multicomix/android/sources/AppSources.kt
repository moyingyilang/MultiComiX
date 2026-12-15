package com.multicomix.android.sources

import android.content.Context
import com.multicomix.android.JmSources
import com.multicomix.android.LiteFeatures
import com.multicomix.eh.EhClient
import com.multicomix.eh.EhHost
import com.multicomix.eh.EhSource
import com.multicomix.pica.PicaSource
import com.multicomix.uicore.bridge.ContentSourceBridge
import com.multicomix.uicore.bridge.UiSourceSession
import com.multicomix.uicore.preset.UiImageQuality
import com.multicomix.uicore.preset.UiPresets
import com.multicomix.uicore.preset.UiReaderPreset

/**
 * 组成根：只有这里知道三个具体源类怎么构造。
 * 界面只拿到中转层包装好的 [UiSourceSession]。
 */
object AppSources {

    fun presets(): UiPresets = UiPresets(
        reader = UiReaderPreset(
            imageQuality = UiImageQuality.HIGH,
            prefetchBefore = LiteFeatures.prefetchBefore,
            prefetchAfter = LiteFeatures.prefetchAfter,
        ),
    )

    fun create(context: Context): List<UiSourceSession> {
        val presets = presets()
        val sources = listOf(
            JmSources.create(context.applicationContext),
            PicaSource(),
            EhSource(EhClient(), EhHost.E_HENTAI),
        )
        // 三源已直接实现通用漫画标准接口 ComicSource，不再经过 legacy 适配器。
        return sources.map { ContentSourceBridge(it, presets) }
    }
}
