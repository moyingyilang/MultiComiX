package com.multicomix.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.multicomix.jm.data.remote.dto.ListItem
import com.multicomix.uicore.model.UiContent

/**
 * 兼容 JMNeXt 列表模型的长按入口。
 *
 * 新界面统一使用 [UiContent]；仍以 [ListItem] 为输入的结构（迁移中的 JM 界面）由这里
 * 转成统一模型，屏蔽动作仍然走同一个全局 ComicActions。
 */
@Composable
fun rememberComicLongPress(item: ListItem): () -> Unit {
    val content = remember(item) {
        UiContent(
            id = item.id,
            sourceId = "jm",
            title = item.name.orEmpty(),
            creators = listOfNotNull(item.author?.takeIf { it.isNotBlank() }),
            coverUrl = item.image,
        )
    }
    return rememberComicLongPress(content)
}
