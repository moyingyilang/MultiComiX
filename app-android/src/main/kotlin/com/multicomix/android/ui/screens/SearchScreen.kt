package com.multicomix.android.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import com.multicomix.android.icons.filled.Favorite
import com.multicomix.android.icons.filled.Home
import com.multicomix.android.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.multicomix.android.ui.SearchHistory
import com.multicomix.android.ui.components.BottomBarItem
import com.multicomix.android.ui.components.ErrorBox
import com.multicomix.android.ui.components.FloatingBottomBar
import com.multicomix.android.ui.components.LoadMoreFooter
import com.multicomix.android.ui.components.LoadingBox
import com.multicomix.android.ui.components.MessageState
import com.multicomix.uicore.bridge.UiSourceSession
import com.multicomix.uicore.model.UiCapability
import com.multicomix.uicore.model.UiContent
import com.multicomix.uicore.model.UiSection
import com.multicomix.uicore.preset.capabilityHint
import kotlinx.coroutines.launch

/** 底部导航的三个页签（对应源的三类列表）。 */
enum class SearchTab(val label: String) {
    Home("首页"),
    Search("搜索"),
    Favorites("收藏"),
}

/**
 * 搜索屏（搬迁自 JMNeXt 的 `SearchScreen`，按 `docs/ui-port-plan.md` 第六节的清单适配）。
 *
 * 只认中间 UI 层的 `UiSourceSession` 与 `Ui*` 模型，不认识具体源 / core 模型；
 * 能力、登录字段、章节与封面都来自中转层。原实现里的排序/日期筛选、热词、随机推荐
 * 在统一接口里没有位置，因此这里不显示。
 */
@Composable
fun SearchRoute(
    source: UiSourceSession,
    history: SearchHistory,
    login: @Composable () -> Unit,
    onOpen: (UiContent) -> Unit,
    onLongClick: (UiContent) -> Unit = {},
    /** 外部（侧栏）请求切换到的页签；为 null 表示由本屏自行决定。 */
    requestedTab: SearchTab? = null,
    onRecentsChanged: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(SearchTab.Home) }
    var query by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("正在载入首页…") }
    var sections by remember { mutableStateOf<List<UiSection>>(emptyList()) }
    var results by remember { mutableStateOf<List<UiContent>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(1) }

    // 侧栏请求切换页签时跟随（否则侧栏点了没反应）
    LaunchedEffect(requestedTab) { requestedTab?.let { tab = it } }
    var hasMore by remember { mutableStateOf(false) }
    var recents by remember { mutableStateOf(history.all()) }
    val caps = source.info.capabilities
    val sourceId = source.info.id

    fun loadHome() {
        busy = true
        failed = false
        status = "首页…"
        scope.launch {
            try {
                source.home().fold(
                    onSuccess = { secs ->
                        sections = secs
                        results = secs.flatMap { it.items }
                        page = 1
                        hasMore = false
                        status = "首页 ${results.size} 条（${secs.size} 个分区）"
                    },
                    onFailure = {
                        failed = true
                        status = "首页失败：${it.message}"
                    },
                )
            } finally {
                busy = false
            }
        }
    }

    fun loadFavorites() {
        busy = true
        failed = false
        status = "收藏…"
        scope.launch {
            try {
                source.favorites(1).fold(
                    onSuccess = { paged ->
                        sections = emptyList()
                        results = paged.items
                        page = paged.page
                        hasMore = paged.hasMore
                        status = "收藏 ${results.size} 条"
                    },
                    onFailure = {
                        failed = true
                        status = "收藏失败：${it.message}"
                    },
                )
            } finally {
                busy = false
            }
        }
    }

    fun loadSearch(pageNo: Int, append: Boolean) {
        val q = query
        busy = true
        failed = false
        status = if (append) "更多…" else "搜索…"
        scope.launch {
            try {
                source.search(q, pageNo).fold(
                    onSuccess = { paged ->
                        sections = emptyList()
                        results = if (paged.page <= 1) paged.items else results + paged.items
                        page = paged.page
                        hasMore = paged.hasMore
                        status = "搜索 ${results.size} 条（第 ${paged.page} 页）"
                    },
                    onFailure = {
                        failed = true
                        status = "搜索失败：${it.message}"
                    },
                )
            } finally {
                busy = false
            }
        }
    }

    // 切页签或切源时按能力取列表（没有该能力的源不会发请求）
    LaunchedEffect(tab, sourceId) {
        sections = emptyList()
        results = emptyList()
        page = 1
        hasMore = false
        failed = false
        when (tab) {
            SearchTab.Home -> if (caps.contains(UiCapability.HOME)) loadHome() else status = "该源不支持首页"
            SearchTab.Favorites -> if (caps.contains(UiCapability.FAVORITES)) loadFavorites() else status = "该源不支持收藏"
            SearchTab.Search -> status = "输入关键词后搜索"
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (tab == SearchTab.Search) login()

        if (tab == SearchTab.Search) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("关键词") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            recents.take(5).takeIf { it.isNotEmpty() }?.let { words ->
                Text(
                    "最近搜索（点一下填入）：" + words.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable { query = words.first() }.padding(top = 4.dp),
                )
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !busy && query.isNotBlank() && caps.contains(UiCapability.SEARCH),
                    onClick = {
                        recents = history.add(query)
                        onRecentsChanged()
                        loadSearch(1, append = false)
                    },
                ) { Text("搜索") }
                if (recents.isNotEmpty()) {
                    Button(onClick = { history.clear(); recents = emptyList(); onRecentsChanged() }) { Text("清历史") }
                }
            }
        }

        if (busy) LoadingBox(Modifier.padding(top = 8.dp))
        if (failed) {
            ErrorBox(message = status)
        } else {
            Text(status, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
        }
        capabilityHint(caps).takeIf { it.isNotEmpty() }?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }

        Box(Modifier.weight(1f)) {
            when {
                !caps.contains(tab.capability()) && tab != SearchTab.Search ->
                    MessageState(title = "该源不支持${tab.label}", description = "换一个页签，或换一个图源")
                results.isEmpty() && sections.isEmpty() && !busy && tab == SearchTab.Search ->
                    MessageState(title = "还没有内容", description = "换个关键词试试")
                else -> ComicResults(
                    sections = sections,
                    results = results,
                    onOpen = onOpen,
                    onLongClick = onLongClick,
                )
            }
        }

        if (tab == SearchTab.Search && (hasMore || !busy)) {
            LoadMoreFooter(
                loading = busy,
                exhausted = !hasMore,
                onLoadMore = { loadSearch(page + 1, append = true) },
            )
        }

        FloatingBottomBar(
            items = listOf(
                BottomBarItem(SearchTab.Home.label, Icons.Filled.Home),
                BottomBarItem(SearchTab.Search.label, Icons.Filled.Search),
                BottomBarItem(SearchTab.Favorites.label, Icons.Filled.Favorite),
            ),
            selectedIndex = tab.ordinal,
            onSelect = { tab = SearchTab.entries[it] },
        )
    }
}

/** 页签对应的能力（搜索页签没有额外能力要求）。 */
private fun SearchTab.capability(): UiCapability = when (this) {
    SearchTab.Home -> UiCapability.HOME
    SearchTab.Favorites -> UiCapability.FAVORITES
    SearchTab.Search -> UiCapability.SEARCH
}
