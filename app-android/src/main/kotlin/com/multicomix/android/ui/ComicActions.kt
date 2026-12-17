package com.multicomix.android.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.multicomix.android.R
import com.multicomix.android.ui.theme.JmTheme
import com.multicomix.uicore.model.UiContent

/** 列表卡片长按后的全局动作入口（只吃统一 UI 模型，不绑定具体源）。 */
class ComicActions(private val onShow: (UiContent) -> Unit) {
    fun show(content: UiContent) = onShow(content)
}

val LocalComicActions = staticCompositionLocalOf<ComicActions?> { null }

@Composable
fun rememberComicLongPress(content: UiContent): () -> Unit {
    val actions = LocalComicActions.current
    return remember(content, actions) { { actions?.show(content) } }
}

@Composable
fun ComicActionDialog(
    content: UiContent,
    onBlockWork: () -> Unit,
    onBlockAuthor: () -> Unit,
    onDismiss: () -> Unit,
) {
    val author = content.creators.firstOrNull().orEmpty().substringBefore(',').trim()
    val surfaces = JmTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surfaces.surface1,
        title = {
            Text(
                text = content.title.ifBlank { content.id },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Text(
                buildString {
                    append(stringResource(R.string.block_work_id_fmt, content.id))
                    if (author.isNotEmpty()) {
                        append("\n")
                        append(stringResource(R.string.block_author_fmt, author))
                    }
                },
                style = MaterialTheme.typography.bodySmall,
            )
        },
        confirmButton = {
            TextButton(onClick = onBlockWork) {
                Text(stringResource(R.string.block_action_work))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.block_cancel))
                }
                if (author.isNotEmpty()) {
                    TextButton(onClick = onBlockAuthor) {
                        Text(stringResource(R.string.block_action_author))
                    }
                }
            }
        },
    )
}
