package com.multicomix.android.sources

import android.content.Context
import com.multicomix.android.JmSources
import com.multicomix.android.LiteFeatures
import com.multicomix.eh.EhClient
import com.multicomix.eh.EhHost
import com.multicomix.eh.EhSource
import com.multicomix.pica.PicaSource
import com.multicomix.core.content.LegacyComicSourceAdapter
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
        // 旧 LegacyComicSource 是 JMNeXt 留下的漫画单源接口；统一包成通用 ContentSource 再交给中间层。
        return sources.map { ContentSourceBridge(LegacyComicSourceAdapter(it), presets) }
    }
}
