package com.multicomix.android.ui.screens.downloads

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.multicomix.android.icons.filled.FolderOpen
import com.multicomix.android.icons.filled.OpenInNew
import com.multicomix.android.icons.filled.SettingsBackupRestore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.multicomix.android.R
import com.multicomix.android.data.download.BuiltInDownloader
import com.multicomix.android.ui.components.GlassLevel
import com.multicomix.android.ui.components.GlassSurface
import com.multicomix.android.ui.components.GlassTopBar
import com.multicomix.android.ui.theme.JmTheme
import com.multicomix.android.ui.theme.Spacing

/**
 * 下载页（2.4.0）。底栏一级入口。
 *
 * 列表是**平铺**的（无圆角背景层）：它占满整屏、前面是 Tab，圆角容器会显得像悬浮卡片；
 * 只需要行分隔线来读行。
 */
@Composable
fun DownloadsScreen(
    downloader: BuiltInDownloader,
    onBack: (() -> Unit)? = null,
) {
    val tasks by downloader.tasks.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = JmTheme.colors

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(
            title = stringResource(R.string.nav_downloads),
            subtitle = if (tasks.isEmpty()) null else {
                stringResource(
                    R.string.mc_download_summary,
                    tasks.count { it.state == BuiltInDownloader.State.Done },
                    tasks.size,
                )
            },
            navigation = onBack?.let { back ->
                {
                    IconButton(onClick = back) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.about_back),
                            tint = c.accent,
                        )
                    }
                }
            },
            actions = {
                if (tasks.any { it.state == BuiltInDownloader.State.Done || it.state == BuiltInDownloader.State.Failed }) {
                    TextButton(onClick = { downloader.clearFinished() }) {
                        Text(
                            stringResource(R.string.mc_download_clear_finished),
                            color = c.accent,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            },
        )

        if (tasks.isEmpty()) {
            com.multicomix.android.ui.components.MessageState(
                title = stringResource(R.string.mc_download_empty_title),
                description = stringResource(R.string.mc_download_empty_desc),
            )
        } else {
            // 平铺：不画圆角容器，只保留行与分隔线
            Column(Modifier.fillMaxSize().padding(horizontal = Spacing.md)) {
                LazyColumn(contentPadding = PaddingValues(vertical = Spacing.sm)) {
                    items(tasks, key = { it.id }) { task ->
                        DownloadRow(
                            task = task,
                            context = context,
                            downloader = downloader,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(
    task: BuiltInDownloader.Task,
    context: Context,
    downloader: BuiltInDownloader,
) {
    val c = JmTheme.colors
    Column(Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(vertical = Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                // 标题两行，再多才省略（整部作品名常常很长）
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when (task.state) {
                        BuiltInDownloader.State.Queued -> stringResource(R.string.mc_download_queued)
                        BuiltInDownloader.State.Running -> stringResource(
                            R.string.mc_download_progress,
                            (task.progress * 100).toInt(),
                        )
                        BuiltInDownloader.State.Done -> stringResource(R.string.mc_download_done)
                        BuiltInDownloader.State.Converting -> stringResource(R.string.mc_download_converting)
                        BuiltInDownloader.State.Failed -> stringResource(
                            R.string.mc_download_failed_fmt,
                            task.error.orEmpty(),
                        )
                        BuiltInDownloader.State.Canceled -> stringResource(R.string.mc_download_canceled)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (task.state == BuiltInDownloader.State.Failed) c.accent else c.textTertiary,
                )
            }
            when (task.state) {
                BuiltInDownloader.State.Queued,
                BuiltInDownloader.State.Running,
                -> TextButton(onClick = { downloader.cancel(task.id) }) {
                    Text(stringResource(R.string.folder_cancel))
                }
                BuiltInDownloader.State.Failed,
                BuiltInDownloader.State.Canceled,
                -> TextButton(onClick = { downloader.retry(task.id) }) {
                    Text(stringResource(R.string.common_retry))
                }
                BuiltInDownloader.State.Done -> {
                    // 在文件夹中打开
                    IconButton(onClick = {
                        val dir = downloader.dir()
                        runCatching {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.files",
                                dir,
                            )
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "resource/folder")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(intent)
                        }.onFailure {
                            // 系统没有支持"打开文件夹"的应用时，退到打开文件本身
                            openPath(context, task.path)
                        }
                    }) {
                        Icon(
                            Icons.Filled.FolderOpen,
                            contentDescription = stringResource(R.string.mc_download_open_folder),
                            tint = c.accent,
                        )
                    }
                    // 转标准 zip：只对已完成的包显示（转换后显示"打开转换包"）
                    if (task.convertedPath != null) {
                        IconButton(onClick = { openPath(context, task.convertedPath) }) {
                            Icon(
                                Icons.Filled.OpenInNew,
                                contentDescription = stringResource(R.string.mc_download_open_converted),
                                tint = c.accent,
                            )
                        }
                    } else {
                        IconButton(onClick = { downloader.convertToStandardZip(task.id) }) {
                            Icon(
                                Icons.Filled.SettingsBackupRestore,
                                contentDescription = stringResource(R.string.mc_download_convert_zip),
                                tint = c.accent,
                            )
                        }
                    }
                }
                else -> Unit
            }
        }
        if (task.state == BuiltInDownloader.State.Running) {
            LinearProgressIndicator(
                progress = { task.progress },
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs),
            )
        }
    }
}

private fun openPath(context: Context, path: String?) {
    val file = path?.let { java.io.File(it) }?.takeIf { it.exists() } ?: return
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/zip")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
        )
    }
}
