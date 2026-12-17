package com.multicomix.android.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.multicomix.android.R
import com.multicomix.android.ui.capabilityHintText
import com.multicomix.uicore.bridge.UiReader
import com.multicomix.uicore.bridge.UiSourceSession
import com.multicomix.uicore.model.UiCapability
import com.multicomix.uicore.model.UiContent
import com.multicomix.uicore.model.UiDetail
import com.multicomix.uicore.model.UiUnit
import kotlinx.coroutines.launch

/**
 * 详情屏（搬迁自 JMNeXt 的 `DetailScreen`，按 `docs/ui-port-plan.md` 第九节的清单适配）。
 *
 * 只认中间 UI 层的 [UiDetail] 与 [UiSourceSession]。章节归一（单篇合成章节）已在源适配器完成，
 * 取图/阅读会话由中转层创建；原实现里的跟踪、点赞、下载、收藏夹等未进入统一接口，
 * 因此这里不显示对应入口。
 */
@Composable
fun DetailRoute(
    detail: UiDetail,
    lastChapterId: String? = null,
    source: UiSourceSession,
    onBack: () -> Unit,
    onOpenReader: (UiContent, UiUnit, UiReader) -> Unit,
    onStatus: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    val comic = detail.content
    val chapters = detail.units

    fun open(chapter: UiUnit) {
        busy = true
        onStatus(context.getString(R.string.mc_detail_loading_pages))
        scope.launch {
            source.openReader(chapter.id).fold(
                onSuccess = { reader ->
                    onStatus(context.getString(R.string.mc_detail_pages_count, reader.pages.size))
                    onOpenReader(comic, chapter, reader)
                },
                onFailure = { onStatus(context.getString(R.string.mc_detail_pages_failed, it.message.orEmpty())) },
            )
            busy = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onBack) { Text(stringResource(R.string.detail_back)) }
            if (source.info.capabilities.contains(UiCapability.FAVORITE_WRITE)) {
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            source.toggleFavorite(comic.id).fold(
                                onSuccess = { onStatus(context.getString(R.string.mc_favorite_updated)) },
                                onFailure = {
                                    onStatus(context.getString(R.string.mc_favorite_failed, it.message.orEmpty()))
                                },
                            )
                            busy = false
                        }
                    },
                ) { Text(stringResource(R.string.mc_favorite_toggle)) }
            }
            if (chapters.isNotEmpty()) {
                Button(enabled = !busy, onClick = { open(chapters.first()) }) {
                    Text(stringResource(R.string.mc_start_from_beginning))
                }
                chapters.firstOrNull { it.id == lastChapterId }?.let { last ->
                    Button(enabled = !busy, onClick = { open(last) }) {
                        Text(stringResource(R.string.mc_continue_reading))
                    }
                }
            }
        }

        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "header") {
                comic.coverUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = comic.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    )
                }
                Text(
                    comic.title.ifBlank { stringResource(R.string.mc_untitled) },
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
                detail.creators.ifEmpty { comic.creators }.forEach { author ->
                    Text(author, style = MaterialTheme.typography.bodyMedium)
                }
                (detail.description ?: comic.description)?.takeIf { it.isNotBlank() }?.let { desc ->
                    Text(desc, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                }
                detail.tags.ifEmpty { comic.tags }.takeIf { it.isNotEmpty() }?.let { tags ->
                    Text(tags.joinToString("　"), style = MaterialTheme.typography.bodySmall)
                }
                // 该源缺什么能力就写出来（目标要求"按能力显隐，或明确提示该源不支持"）
                Text(
                    stringResource(R.string.mc_detail_chapters_count, chapters.size),
                    style = MaterialTheme.typography.labelSmall,
                )
                capabilityHintText(source.info.capabilities).takeIf { it.isNotEmpty() }?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                if (busy) CircularProgressIndicator(Modifier.padding(vertical = 6.dp))
                Divider(Modifier.padding(vertical = 8.dp))
            }

            if (chapters.isEmpty()) {
                item(key = "no-chapter") { Text(stringResource(R.string.mc_no_chapters)) }
            } else {
                items(chapters, key = { it.id }) { chapter ->
                    Column(
                        Modifier.fillMaxWidth().clickable(enabled = !busy) { open(chapter) }.padding(12.dp),
                    ) {
                        Text(chapter.title)
                    }
                    Divider()
                }
            }
        }
    }
}
