package com.multicomix.android

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.multicomix.android.data.AppIcons
import com.multicomix.android.data.CrashLogger
import com.multicomix.android.data.GitHubUpdateService
import com.multicomix.android.data.SelfTuner
import com.multicomix.android.data.auth.AndroidKeystoreKeyProvider
import com.multicomix.android.data.download.BuiltInDownloader
import com.multicomix.android.data.prefs.AppPrefs
import com.multicomix.android.data.prefs.SharedPrefsKeyValueStore
import com.multicomix.android.data.prefs.SqliteLibraryBackend
import com.multicomix.android.data.tagdb.TagLibraryStore
import com.multicomix.android.data.tags.TagHarvestStore
import com.multicomix.android.data.tags.TagUploadScheduler
import com.multicomix.android.data.wallpaper.WallpaperStore
import com.multicomix.core.tech.UpdateService
import com.multicomix.jm.data.JmRepository
import com.multicomix.jm.data.TagBlockResolver
import com.multicomix.jm.data.TagCache
import com.multicomix.jm.data.auth.AuthStore
import com.multicomix.jm.data.auth.SecureStore
import com.multicomix.jm.data.prefs.BlockStore
import com.multicomix.jm.data.prefs.FavoriteStore
import com.multicomix.jm.data.prefs.HistoryStore
import com.multicomix.jm.data.prefs.ReadProgressStore
import com.multicomix.jm.data.sync.SyncService
import com.multicomix.jm.data.sync.SyncSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath

/**
 * 应用级技术容器。
 *
 * 技术储备（历史/收藏库、同步、标签、壁纸、下载、自调参、崩溃记录等）在这里统一装配；
 * 界面与内容源只通过这些具体能力接口使用它们，不各自创建第二份实例。
 *
 * 同时它也是 Coil 的全局 [SingletonImageLoader.Factory]：网络取图、内存/磁盘缓存
 * 与业务请求共用同一个 OkHttpClient，避免图片通道绕过阻断与连接池。
 */
class MultiComiXApp : Application(), SingletonImageLoader.Factory {

    val authStore: AuthStore by lazy {
        AuthStore(
            SecureStore(
                SharedPrefsKeyValueStore(this, "multicomix_jm_secure"),
                AndroidKeystoreKeyProvider(),
            ),
        )
    }

    val readProgress: ReadProgressStore by lazy {
        ReadProgressStore(SharedPrefsKeyValueStore(this, "multicomix_read_progress"))
    }

    /** 本地库命名空间：未登录为 local，登录后按 token 哈希隔离。 */
    val accountNamespace: String get() = authStore.token?.hashCode()?.toString() ?: "local"

    val libraryBackend: SqliteLibraryBackend by lazy {
        SqliteLibraryBackend(this).also { it.migrateFromLegacy(this) }
    }

    val historyStore: HistoryStore by lazy { HistoryStore(libraryBackend) }
    val favoriteStore: FavoriteStore by lazy { FavoriteStore(libraryBackend) }
    val blockStore: BlockStore by lazy { BlockStore(libraryBackend) }

    val appPrefs: AppPrefs by lazy {
        AppPrefs(SharedPrefsKeyValueStore(this, "jm_prefs"))
    }

    val syncSettings: SyncSettings by lazy {
        SyncSettings(SharedPrefsKeyValueStore(this, "jm_sync"))
    }

    fun syncService(): SyncService = SyncService(
        history = historyStore,
        favorites = favoriteStore,
        blocks = blockStore,
        settings = syncSettings,
        namespace = { com.multicomix.jm.data.prefs.LOCAL_NAMESPACE },
        device = android.os.Build.MODEL ?: "android",
    )

    val repository: JmRepository by lazy {
        JmRepository.create(
            authStore = authStore,
            blockStore = blockStore,
            debug = BuildConfig.DEBUG,
        )
    }

    val wallpaperStore: WallpaperStore by lazy { WallpaperStore(this, repository.okHttp) }

    val tagLibrary: TagLibraryStore by lazy { TagLibraryStore(this, repository.okHttp) }

    val tagHarvest: TagHarvestStore by lazy {
        TagHarvestStore(this).also { it.enabled = appPrefs.tagHarvest }
    }

    val downloader: BuiltInDownloader by lazy {
        BuiltInDownloader(
            context = this,
            client = repository.okHttp,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        )
    }

    /** 更新检查：通用能力接口，指向 MultiComiX 自己的发布仓库。 */
    val updateService: UpdateService by lazy {
        GitHubUpdateService(repository.okHttp, UPDATE_REPO) { appPrefs.updateSource }
    }

    /** 列表里的标签屏蔽：异步补详情、缓存落盘、规则跟随 BlockStore。 */
    val tagBlocker: TagBlockResolver by lazy {
        val prefs = getSharedPreferences(PREFS_TAG_CACHE, MODE_PRIVATE)
        TagBlockResolver(
            fetchTags = { id -> runCatching { repository.album(id).tags.toSet() }.getOrNull() },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            maxParallel = 3,
            cache = TagCache().apply { load(prefs.getString(KEY_TAG_CACHE, null)) },
            onPersist = { text -> prefs.edit().putString(KEY_TAG_CACHE, text).apply() },
        ).also { resolver ->
            resolver.setRules(blockStore.snapshot())
            CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                blockStore.state.collect { resolver.setRules(it) }
            }
        }
    }

    override fun onCreate() {
        runCatching {
            AppIcons.apply(this, appPrefs.appIcon)
            TagUploadScheduler.syncDaily(this)
        }
        if (BuildConfig.DEBUG) {
            CrashLogger.install(this)
        }
        SelfTuner.init(this)
        super.onCreate()
        instance = this
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .crossfade(LiteFeatures.imageCrossfade)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { repository.okHttp }))
            }
            .fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(fetchParallelism))
            .decoderCoroutineContext(Dispatchers.IO.limitedParallelism(decodeParallelism))
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.25).build() }
            .diskCache {
                val dir = java.io.File(context.cacheDir, "image_cache").toOkioPath()
                val free = java.io.File(dir.toString()).usableSpace.takeIf { it > 0 } ?: 0L
                val cap = if (free > 0) minOf(1L * 1024 * 1024 * 1024, free / 8) else 256L * 1024 * 1024
                DiskCache.Builder()
                    .directory(dir)
                    .maxSizeBytes(cap)
                    .build()
            }
            .build()

    companion object {
        lateinit var instance: MultiComiXApp
            private set

        private const val PREFS_TAG_CACHE = "jm_tag_cache"
        private const val KEY_TAG_CACHE = "tag_cache_v1"
        private const val UPDATE_REPO = "moyingyilang/MultiComiX"

        private val cores: Int = Runtime.getRuntime().availableProcessors()
        private val fetchParallelism: Int = (cores * 2).coerceIn(4, 16)
        private val decodeParallelism: Int = cores.coerceIn(2, 8)
    }
}
