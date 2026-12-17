package com.multicomix.android.ui.screens

import androidx.annotation.StringRes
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.multicomix.android.R
import com.multicomix.android.ui.SearchHistory
import com.multicomix.android.ui.capabilityHintText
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
import kotlinx.coroutines.launch

/** 底部导航的三个页签（对应源的三类列表）。 */
enum class SearchTab(@StringRes val labelRes: Int) {
    Home(R.string.mc_cap_home),
    Search(R.string.mc_cap_search),
    Favorites(R.string.mc_cap_favorites),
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
    val context = LocalContext.current
    var tab by remember { mutableStateOf(SearchTab.Home) }
    var query by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(context.getString(R.string.mc_search_loading_home)) }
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
        status = context.getString(R.string.mc_search_loading_home_short)
        scope.launch {
            try {
                source.home().fold(
                    onSuccess = { secs ->
                        sections = secs
                        results = secs.flatMap { it.items }
                        page = 1
                        hasMore = false
                        status = context.getString(
                            R.string.mc_search_home_count,
                            results.size,
                            secs.size,
                        )
                    },
                    onFailure = {
                        failed = true
                        status = context.getString(R.string.mc_search_home_failed, it.message.orEmpty())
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
        status = context.getString(R.string.mc_search_loading_favorites)
        scope.launch {
            try {
                source.favorites(1).fold(
                    onSuccess = { paged ->
                        sections = emptyList()
                        results = paged.items
                        page = paged.page
                        hasMore = paged.hasMore
                        status = context.getString(R.string.mc_search_favorites_count, results.size)
                    },
                    onFailure = {
                        failed = true
                        status = context.getString(R.string.mc_search_favorites_failed, it.message.orEmpty())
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
        status = context.getString(
            if (append) R.string.mc_search_loading_more else R.string.mc_search_loading_search,
        )
        scope.launch {
            try {
                source.search(q, pageNo).fold(
                    onSuccess = { paged ->
                        sections = emptyList()
                        results = if (paged.page <= 1) paged.items else results + paged.items
                        page = paged.page
                        hasMore = paged.hasMore
                        status = context.getString(R.string.mc_search_count, results.size, paged.page)
                    },
                    onFailure = {
                        failed = true
                        status = context.getString(R.string.mc_search_failed, it.message.orEmpty())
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
            SearchTab.Home -> if (caps.contains(UiCapability.HOME)) {
                loadHome()
            } else {
                status = context.getString(R.string.mc_source_no_home)
            }
            SearchTab.Favorites -> if (caps.contains(UiCapability.FAVORITES)) {
                loadFavorites()
            } else {
                status = context.getString(R.string.mc_source_no_favorites)
            }
            SearchTab.Search -> status = context.getString(R.string.mc_search_enter_keyword)
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (tab == SearchTab.Search) login()

        if (tab == SearchTab.Search) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.mc_search_keyword)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            recents.take(5).takeIf { it.isNotEmpty() }?.let { words ->
                Text(
                    stringResource(R.string.mc_search_recent_inline) + words.joinToString(" · "),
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
                ) { Text(stringResource(R.string.search_title)) }
                if (recents.isNotEmpty()) {
                    Button(onClick = { history.clear(); recents = emptyList(); onRecentsChanged() }) {
                        Text(stringResource(R.string.mc_search_clear_history))
                    }
                }
            }
        }

        if (busy) LoadingBox(Modifier.padding(top = 8.dp))
        if (failed) {
            ErrorBox(message = status)
        } else {
            Text(status, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
        }
        capabilityHintText(caps).takeIf { it.isNotEmpty() }?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }

        Box(Modifier.weight(1f)) {
            when {
                !caps.contains(tab.capability()) && tab != SearchTab.Search ->
                    MessageState(
                        title = stringResource(R.string.mc_source_unsupported_tab, stringResource(tab.labelRes)),
                        description = stringResource(R.string.mc_search_switch_tab_or_source),
                    )
                results.isEmpty() && sections.isEmpty() && !busy && tab == SearchTab.Search ->
                    MessageState(
                        title = stringResource(R.string.mc_empty_content),
                        description = stringResource(R.string.mc_search_try_other),
                    )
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
                BottomBarItem(stringResource(R.string.mc_cap_home), Icons.Filled.Home),
                BottomBarItem(stringResource(R.string.mc_cap_search), Icons.Filled.Search),
                BottomBarItem(stringResource(R.string.mc_cap_favorites), Icons.Filled.Favorite),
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
