package com.multicomix.android.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.multicomix.android.ui.components.ErrorBox
import com.multicomix.android.ui.components.GlassSurface
import com.multicomix.android.ui.components.LoadingBox
import com.multicomix.android.ui.media.ImageMediaPlayer
import com.multicomix.android.data.PageSampler
import com.multicomix.android.data.SelfTuner
import com.multicomix.android.MultiComiXApp
import com.multicomix.android.R
import com.multicomix.android.ui.comicRenderFilter
import com.multicomix.jm.data.prefs.ComicRenderMode
import com.multicomix.uicore.bridge.UiReader
import com.multicomix.uicore.bridge.UiSourceSession
import com.multicomix.uicore.model.UiUnit
import com.multicomix.uicore.model.UiMediaKind
import com.multicomix.uicore.model.UiPage
import com.multicomix.uicore.preset.UiReaderPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 阅读屏（搬迁自 JMNeXt 的 `ReaderScreen`）。
 *
 * 只消费中转层给的 [UiReader] / [UiPage] 与底层图片加载器；反切片、请求头、
 * 章节 id 等源私有细节都在中转/源层处理完，本屏不再认识任何具体源。
 * 交互：左右滑动翻页、按钮翻页、按 [UiReaderPreset] 的窗口预取。
 */
@Composable
fun ReaderRoute(
    chapter: UiUnit,
    reader: UiReader,
    preset: UiReaderPreset,
    onBack: () -> Unit,
    onStatus: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val renderMode = (context.applicationContext as? MultiComiXApp)?.appPrefs?.comicRenderMode
        ?: ComicRenderMode.Color
    val pages = reader.pages
    // 基准预取窗口来自预设；自学习调参器按比例缩放（默认深度 6 时完全不变）。
    val effectivePreset = preset.copy(
        prefetchBefore = scalePrefetch(preset.prefetchBefore),
        prefetchAfter = scalePrefetch(preset.prefetchAfter),
    )
    var index by remember(chapter.id) { mutableStateOf(0) }
    var bitmap by remember(chapter.id, index) { mutableStateOf<ImageBitmap?>(null) }
    var imageError by remember(chapter.id, index) { mutableStateOf<String?>(null) }
    var sampledKey by remember(chapter.id) { mutableStateOf<String?>(null) }
    val pageKey = pages.getOrNull(index)?.let { "${chapter.id}#${it.index}" }

    LaunchedEffect(chapter.id) {
        PageSampler.clear()
        sampledKey = null
    }

    LaunchedEffect(chapter.id, index) {
        val prev = sampledKey
        if (prev != null && prev != pageKey) {
            PageSampler.settle(prev, System.currentTimeMillis())?.let { SelfTuner.onPage(it) }
        }
        if (pageKey != null && pageKey != prev) {
            PageSampler.onPageEntered(pageKey, System.currentTimeMillis())
        }
        sampledKey = pageKey
    }

    fun go(delta: Int) {
        val next = (index + delta).coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        if (next != index) index = next
    }

    Box(Modifier.fillMaxSize()) {
        ReaderBackdrop(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize()) {
    // 控制条包进 JMNeXt 的玻璃容器（GlassSurface），与顶栏质感一致
    GlassSurface(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onBack) { Text(stringResource(R.string.reader_back)) }
            Button(enabled = index > 0, onClick = { go(-1) }) {
                Text(stringResource(R.string.reader_pick_prev))
            }
            Button(enabled = index < pages.size - 1, onClick = { go(1) }) {
                Text(stringResource(R.string.reader_pick_next))
            }
        }
    }
    Text(
        stringResource(
            R.string.mc_reader_page_status,
            index + 1,
            pages.size,
            effectivePreset.prefetchBefore,
            effectivePreset.prefetchAfter,
        ),
        style = MaterialTheme.typography.labelSmall,
    )

    val page = pages.getOrNull(index)
    if (page != null) {
        LaunchedEffect(chapter.id, index) {
            bitmap = null
            imageError = null
            reader.media(page, preset.imageQuality).fold(
                onSuccess = { media ->
                    if (media.kind != UiMediaKind.IMAGE) {
                        imageError = context.getString(R.string.mc_reader_unsupported_media, media.kind.name)
                    } else {
                        val cacheKey = "${chapter.id}#${media.url}"
                        val loaded = ImageMediaPlayer.loadDetailed(media, cacheKey = cacheKey)
                        if (loaded == null) {
                            imageError = context.getString(R.string.mc_reader_image_failed)
                        } else {
                            bitmap = loaded.bitmap
                            PageSampler.onImageReady(
                                key = pageKey ?: "",
                                now = System.currentTimeMillis(),
                                hitCache = loaded.hitCache,
                                bytes = loaded.bytes,
                            )
                            onStatus("${index + 1}/${pages.size}")
                            prefetch(scope, reader, pages, index, chapter.id, effectivePreset)
                        }
                    }
                },
                onFailure = {
                    imageError = context.getString(R.string.mc_reader_media_failed, it.message.orEmpty())
                },
            )
        }
    } else {
        imageError = context.getString(R.string.mc_reader_page_missing)
    }

    when {
        imageError != null -> ErrorBox(message = imageError.orEmpty())
        bitmap == null -> LoadingBox(Modifier.padding(top = 12.dp))
        else -> Image(
            bitmap = bitmap!!,
            contentDescription = stringResource(R.string.reader_page_fmt, index + 1),
            colorFilter = comicRenderFilter(renderMode),
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                // 横向滑动翻页：一次拖动只翻一页（按位移方向判定，阈值避免误触）
                .pointerInput(chapter.id, index, pages.size) {
                    var consumed = false
                    detectHorizontalDragGestures(
                        onDragStart = { consumed = false },
                        onDragEnd = { consumed = false },
                        onHorizontalDrag = { _, dragAmount ->
                            if (!consumed && abs(dragAmount) > 60f) {
                                consumed = true
                                go(if (dragAmount < 0) 1 else -1)
                            }
                        },
                    )
                },
            contentScale = ContentScale.Fit,
        )
    }
        }
    }
}

/** 默认深度 6 时缩放系数为 1；算法学出别的深度时才改变预取窗口。 */
private fun scalePrefetch(base: Int): Int {
    val depth = SelfTuner.prefetchDepth
    return ((base * depth + 3) / 6).coerceIn(1, 12)
}

/** 按预设窗口预取相邻页；失败静默（尽力而为，不打断阅读）。 */
private fun prefetch(
    scope: CoroutineScope,
    reader: UiReader,
    pages: List<UiPage>,
    current: Int,
    chapterId: String,
    preset: UiReaderPreset,
) {
    val targets = ((current - preset.prefetchBefore)..(current + preset.prefetchAfter))
        .filter { it != current && it in pages.indices }
    if (targets.isEmpty()) return
    scope.launch {
        for (i in targets) {
            delay(500)
            val page = pages.getOrNull(i) ?: continue
            runCatching {
                reader.media(page, preset.imageQuality).getOrNull()?.let { media ->
                    if (media.kind == UiMediaKind.IMAGE) {
                        ImageMediaPlayer.load(media, cacheKey = "$chapterId#${media.url}")
                    }
                }
            }
        }
    }
}
