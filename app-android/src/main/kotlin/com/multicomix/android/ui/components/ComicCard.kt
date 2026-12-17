package com.multicomix.android.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.multicomix.android.R
import com.multicomix.android.ui.theme.jmShape
import com.multicomix.uicore.model.UiContent

/**
 * 列表里的作品卡片。
 *
 * **这是"底层可切换"的关键接口面**：它只吃中间 UI 层的 [UiContent]，
 * 不认识任何图源，也不认识 core 的源模型。
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun ComicCard(
    comic: UiContent,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(8.dp),
    ) {
        AsyncImage(
            model = comic.coverUrl,
            contentDescription = comic.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(jmShape(12.dp)),
        )
        Text(
            text = comic.title.ifBlank { stringResource(R.string.mc_untitled) },
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = comic.creators.joinToString(" / ").ifBlank { comic.tags.take(2).joinToString(" / ") },
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
