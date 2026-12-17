package com.multicomix.android

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.multicomix.android.data.ReadProgressStore
import com.multicomix.android.data.StartupUpdateCheck
import com.multicomix.android.data.sync.AutoSyncRunner
import com.multicomix.android.data.prefs.SharedPrefsKeyValueStore
import com.multicomix.android.data.wallpaper.WallpaperMode
import com.multicomix.android.data.wallpaper.WallpaperState
import com.multicomix.android.sources.AppSources
import com.multicomix.android.ui.GlassSideNav
import com.multicomix.android.ui.ComicActionDialog
import com.multicomix.android.ui.ComicActions
import com.multicomix.android.ui.DevVerificationWarning
import com.multicomix.android.ui.DevVerificationWarningDialog
import com.multicomix.android.ui.LocalComicActions
import com.multicomix.android.ui.LocalRepository
import com.multicomix.android.ui.LocalTagBlocker
import com.multicomix.android.ui.LocalTagDisplay
import com.multicomix.android.ui.LocalUiOptions
import com.multicomix.android.ui.LocalWallpaper
import com.multicomix.android.ui.LocalWallpaperStore
import com.multicomix.android.ui.NoticeHost
import com.multicomix.android.ui.Notices
import com.multicomix.android.ui.UiOptions
import com.multicomix.android.ui.SearchHistory
import com.multicomix.android.ui.components.GlassTopBar
import com.multicomix.android.ui.components.GlassHost
import com.multicomix.android.ui.components.glassSource
import com.multicomix.android.ui.components.rememberGlassState
import com.multicomix.android.ui.components.ambientBase
import com.multicomix.android.ui.screens.DetailRoute
import com.multicomix.android.ui.screens.LoginForm
import com.multicomix.android.ui.screens.ReaderRoute
import com.multicomix.android.ui.screens.SearchRoute
import com.multicomix.android.ui.screens.SearchTab
import com.multicomix.android.ui.screens.about.AboutScreen
import com.multicomix.android.ui.screens.downloads.DownloadsScreen
import com.multicomix.android.ui.screens.settings.BlockSettingsScreen
import com.multicomix.android.ui.screens.settings.WebDavScreen
import com.multicomix.uicore.bridge.UiReader
import com.multicomix.uicore.bridge.UiSourceSession
import com.multicomix.uicore.model.UiCapability
import com.multicomix.uicore.model.UiContent
import com.multicomix.uicore.model.UiDetail
import com.multicomix.uicore.model.UiUnit
import com.multicomix.jm.data.prefs.libraryKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * MultiComiX 的界面入口 / 组成根。
 *
 * 三层在这里接线：
 * - 输入：组成根里构造具体源（[AppSources]），经 legacy 适配器接入通用接口；
 * - 中间：`ComicSourceBridge` 把源模型转成 `Ui*` 模型，并给出预设（[AppSources.presets]）；
 * - 底层：各屏幕与 [com.multicomix.android.ui.media.ImageMediaPlayer] 只消费 UI 模型，
 *   不认识任何具体源。
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val presets = AppSources.presets()
        setContent {
            com.multicomix.android.ui.theme.JmTheme(theme = presets.theme) {
                Box {
                    App()
                    NoticeHost()
                }
            }
        }
    }
}

private sealed interface Screen {
    data object Search : Screen
    data class Detail(val detail: UiDetail) : Screen
    data class Reader(val chapter: UiUnit, val reader: UiReader) : Screen
    data object About : Screen
    data object Downloads : Screen
    data object BlockSettings : Screen
    data object WebDav : Screen
}

@Composable
private fun App() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("multicomix_ui", Context.MODE_PRIVATE)
    }
    val sessions = remember { AppSources.create(context) }
    val presets = remember { AppSources.presets() }
    val app = context.applicationContext as MultiComiXApp
    val uiOptions = remember { app.appPrefs.uiOptions }
    val hazeState = rememberGlassState()
    SideEffect { GlassHost.state = hazeState }
    var showDevWarn by remember {
        mutableStateOf(DevVerificationWarning.shouldShow(context, BuildConfig.VERSION_CODE))
    }
    val tagNamesFlow = remember(app) { app.tagLibrary.names }
    val tagNames by tagNamesFlow.collectAsStateWithLifecycle()
    val wallpaperFlow = remember(app) { app.wallpaperStore.state }
    val wallpaper by wallpaperFlow.collectAsStateWithLifecycle()
    var comicActionContent by remember { mutableStateOf<UiContent?>(null) }
    val comicActions = remember { ComicActions { comicActionContent = it } }

    LaunchedEffect(Unit) {
        runCatching { app.tagLibrary.syncOnLaunch() }
    }

    val wallScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, wallpaper.mode) {
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver
            if (wallpaper.mode == WallpaperMode.SystemWallpaper) {
                wallScope.launch { app.wallpaperStore.next(force = true) }
            }
            wallScope.launch { AutoSyncRunner.maybeRun(app) }
            wallScope.launch {
                delay(5_000)
                runCatching { StartupUpdateCheck.run(app) }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(wallpaper.mode, wallpaper.url == null) {
        if (wallpaper.mode != WallpaperMode.Off && wallpaper.url.isNullOrBlank()) {
            app.wallpaperStore.next()
        }
    }
    LaunchedEffect(wallpaper.mode, wallpaper.intervalSeconds) {
        val seconds = wallpaper.intervalSeconds
        if (seconds > 0 && wallpaper.mode != WallpaperMode.Off) {
            while (true) {
                delay(seconds * 1000L)
                app.wallpaperStore.next()
            }
        }
    }

    // 旧版本存的可能是显示名（EH / Pica / JM），这里兼容并按 id 落盘。
    val initialSourceId = remember {
        val stored = prefs.getString("source", null)
        sessions.firstOrNull { it.info.id == stored }?.info?.id
            ?: sessions.firstOrNull { it.info.displayName == stored }?.info?.id
            ?: sessions.firstOrNull { it.info.id == "eh" }?.info?.id
            ?: sessions.first().info.id
    }
    var sourceId by remember { mutableStateOf(initialSourceId) }
    var screen by remember { mutableStateOf<Screen>(Screen.Search) }
    var status by remember { mutableStateOf(context.getString(R.string.mc_status_select_source)) }
    var navOpen by remember { mutableStateOf(false) }
    var requestedTab by remember { mutableStateOf<SearchTab?>(null) }
    var loginValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var loginStatus by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val history = remember {
        SearchHistory(SharedPrefsKeyValueStore(context, "multicomix_ui"))
    }
    val progress = remember {
        ReadProgressStore(SharedPrefsKeyValueStore(context, "multicomix_ui"))
    }

    val current: UiSourceSession =
        sessions.firstOrNull { it.info.id == sourceId } ?: sessions.first()
    val info = current.info

    fun switchSource(id: String) {
        if (id == sourceId) return
        sourceId = id
        prefs.edit().putString("source", id).apply()
        screen = Screen.Search
        requestedTab = null
        loginValues = emptyMap()
        loginStatus = ""
        status = context.getString(
            R.string.mc_status_source_switched,
            sessions.firstOrNull { it.info.id == id }?.info?.displayName ?: id,
        )
    }

    LaunchedEffect(sourceId) {
        loginValues = emptyMap()
        loginStatus = ""
    }

    CompositionLocalProvider(LocalUiOptions provides uiOptions) {
    CompositionLocalProvider(
        LocalRepository provides app.repository,
        LocalComicActions provides comicActions,
        LocalTagBlocker provides app.tagBlocker,
        LocalTagDisplay provides { raw: String -> tagNames.display(raw) },
        LocalWallpaperStore provides app.wallpaperStore,
        LocalWallpaper provides if (LiteFeatures.ENABLED) WallpaperState() else wallpaper,
    ) {
    if (showDevWarn) {
        DevVerificationWarningDialog(
            onDismiss = {
                DevVerificationWarning.markShown(context, BuildConfig.VERSION_CODE)
                showDevWarn = false
            },
        )
    }
    comicActionContent?.let { content ->
        ComicActionDialog(
            content = content,
            onBlockWork = {
                app.blockStore.addWork(libraryKey(content.sourceId, content.id))
                Notices.success(context.getString(R.string.mc_notice_block_work))
                comicActionContent = null
            },
            onBlockAuthor = {
                val author = content.creators.firstOrNull().orEmpty().substringBefore(',').trim()
                if (author.isNotEmpty()) app.blockStore.addWord(author)
                Notices.success(context.getString(R.string.mc_notice_block_author, author))
                comicActionContent = null
            },
            onDismiss = { comicActionContent = null },
        )
    }
    Scaffold(
        modifier = Modifier.fillMaxSize().glassSource(hazeState),
        topBar = {
            GlassTopBar(
                title = "MultiComiX",
                subtitle = info.displayName,
                actions = {
                    Button(onClick = { navOpen = !navOpen }) {
                        Text(stringResource(if (navOpen) R.string.mc_nav_close else R.string.mc_nav_menu))
                    }
                    Button(onClick = {
                        if (sessions.isEmpty()) return@Button
                        val index = sessions.indexOfFirst { it.info.id == sourceId }
                        val next = sessions[(index + 1) % sessions.size]
                        switchSource(next.info.id)
                    }) { Text(stringResource(R.string.mc_action_switch_source)) }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().ambientBase().padding(padding).padding(12.dp)) {
            if (navOpen) {
                GlassSideNav(
                    sources = sessions.map { it.info },
                    currentSourceId = info.id,
                    caps = info.capabilities,
                    currentRoute = if (screen is Screen.Search) {
                        requestedTab?.name?.lowercase() ?: "search"
                    } else {
                        "reading"
                    },
                    loginLabel = loginStatus.ifBlank { stringResource(R.string.mc_login_not_logged) },
                    onSelectSource = { id -> switchSource(id); navOpen = false },
                    onNavigate = { route ->
                        when (route) {
                            "home", "search", "favorites" -> {
                                requestedTab = when (route) {
                                    "home" -> SearchTab.Home
                                    "favorites" -> SearchTab.Favorites
                                    else -> SearchTab.Search
                                }
                                screen = Screen.Search
                            }
                            "settings", "about" -> status = if (route == "about") {
                                context.getString(R.string.mc_about_status, BuildConfig.VERSION_NAME)
                            } else {
                                context.getString(R.string.mc_settings_status, info.displayName)
                            }
                            "history" -> status = context.getString(R.string.mc_source_no_history)
                            "follow" -> status = context.getString(R.string.mc_source_no_follow)
                        }
                        when (route) {
                            "about" -> screen = Screen.About
                            "downloads" -> screen = Screen.Downloads
                            "block" -> screen = Screen.BlockSettings
                            "webdav" -> screen = Screen.WebDav
                        }
                        navOpen = false
                    },
                    onLoginClick = {
                        requestedTab = SearchTab.Search
                        screen = Screen.Search
                        navOpen = false
                    },
                )
                Divider()
            }
            when (val s = screen) {
                is Screen.Search -> SearchRoute(
                    source = current,
                    requestedTab = requestedTab,
                    history = history,
                    login = {
                        LoginForm(
                            fields = info.credentialFields,
                            values = loginValues,
                            busy = busy,
                            canLogin = info.capabilities.contains(UiCapability.LOGIN) &&
                                info.credentialFields.isNotEmpty() &&
                                info.credentialFields.all { !loginValues[it.key].isNullOrBlank() },
                            status = loginStatus,
                            onValueChange = { key, value ->
                                loginValues = loginValues + (key to value)
                            },
                            onLogin = {
                                busy = true
                                loginStatus = context.getString(R.string.mc_login_in_progress)
                                val target = current
                                scope.launch {
                                    target.login(loginValues).fold(
                                        onSuccess = { session ->
                                            val saved = session.displayName
                                                ?: loginValues.values.firstOrNull().orEmpty()
                                            if (saved.isNotBlank()) {
                                                prefs.edit().putString("user_${target.info.id}", saved).apply()
                                            }
                                            loginStatus = context.getString(R.string.mc_login_success)
                                            loginValues = loginValues.mapValues { (key, value) ->
                                                if (target.info.credentialFields
                                                        .firstOrNull { it.key == key }?.secret == true
                                                ) {
                                                    ""
                                                } else {
                                                    value
                                                }
                                            }
                                        },
                                        onFailure = {
                                            loginStatus = context.getString(R.string.mc_login_failed, it.message.orEmpty())
                                        },
                                    )
                                    busy = false
                                }
                            },
                            onLogout = {
                                scope.launch {
                                    current.logout()
                                    loginStatus = context.getString(R.string.mc_logged_out)
                                }
                            },
                        )
                    },
                    onOpen = { comic ->
                        openDetail(context, comic, current, scope, { status = it }) { screen = it }
                    },
                    onLongClick = { comicActions.show(it) },
                )
                is Screen.Detail -> DetailRoute(
                    detail = s.detail,
                    lastChapterId = progress.lastChapterId(s.detail.content.id),
                    source = current,
                    onBack = { screen = Screen.Search },
                    onOpenReader = { comic, chapter, reader ->
                        progress.record(comic.id, chapter.id)
                        screen = Screen.Reader(chapter, reader)
                    },
                    onStatus = { status = it },
                )
                is Screen.Reader -> ReaderRoute(
                    chapter = s.chapter,
                    reader = s.reader,
                    preset = presets.reader,
                    onBack = { screen = Screen.Search },
                    onStatus = { status = it },
                )
                is Screen.About -> AboutScreen(onBack = { screen = Screen.Search })
                is Screen.Downloads -> DownloadsScreen(
                    downloader = app.downloader,
                    onBack = { screen = Screen.Search },
                )
                is Screen.BlockSettings -> BlockSettingsScreen(onBack = { screen = Screen.Search })
                is Screen.WebDav -> WebDavScreen(app = app, onBack = { screen = Screen.Search })
            }
        }
    }
    }
    }
}

/** 打开详情并把结果交给调用方（失败时写状态，不静默）。 */
private fun openDetail(
    context: Context,
    comic: UiContent,
    source: UiSourceSession,
    scope: CoroutineScope,
    onStatus: (String) -> Unit,
    onOk: (Screen) -> Unit,
) {
    scope.launch {
        source.detail(comic.id).fold(
            onSuccess = { detail -> onOk(Screen.Detail(detail)) },
            onFailure = { onStatus(context.getString(R.string.mc_detail_failed, it.message.orEmpty())) },
        )
    }
}
