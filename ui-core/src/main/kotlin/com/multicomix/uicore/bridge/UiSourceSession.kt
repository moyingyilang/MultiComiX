package com.multicomix.uicore.bridge

import com.multicomix.core.content.Content
import com.multicomix.core.content.ContentDetail
import com.multicomix.core.content.ContentKind
import com.multicomix.core.content.ContentSection
import com.multicomix.core.content.ContentSource
import com.multicomix.core.content.ContentUnit
import com.multicomix.core.content.MediaKind
import com.multicomix.core.content.MediaOption
import com.multicomix.core.content.MediaOptions
import com.multicomix.core.content.MediaRef
import com.multicomix.core.content.MediaRequest
import com.multicomix.core.model.Paged
import com.multicomix.core.model.BandedImageTransform
import com.multicomix.core.model.ImageBand
import com.multicomix.core.source.Capability
import com.multicomix.core.source.CredentialField
import com.multicomix.core.source.SourceCredential
import com.multicomix.uicore.model.UiCapability
import com.multicomix.uicore.model.UiContent
import com.multicomix.uicore.model.UiContentKind
import com.multicomix.uicore.model.UiCredentialField
import com.multicomix.uicore.model.UiDetail
import com.multicomix.uicore.model.UiMedia
import com.multicomix.uicore.model.UiMediaKind
import com.multicomix.uicore.model.UiMediaOption
import com.multicomix.uicore.model.UiPage
import com.multicomix.uicore.model.UiPaged
import com.multicomix.uicore.model.UiPixelTransform
import com.multicomix.uicore.model.UiBandedPixelTransform
import com.multicomix.uicore.model.UiSection
import com.multicomix.uicore.model.UiSession
import com.multicomix.uicore.model.UiSourceInfo
import com.multicomix.uicore.model.UiUnit
import com.multicomix.uicore.preset.UiImageQuality
import com.multicomix.uicore.preset.UiPresets
import com.multicomix.uicore.preset.UiReaderPreset

/** 中转层对界面暴露的失败类型：界面只读 message，不依赖 core 的错误层次。 */
class UiException(message: String) : Exception(message)

/**
 * 阅读/播放会话。媒体项列表与最终媒体解析都在中转层完成，
 * 界面只拿到 [UiPage] 与最终 [UiMedia]，看不到源的 PageRef、算法与请求头。
 */
class UiReader internal constructor(
    val pages: List<UiPage>,
    private val preset: UiReaderPreset,
    private val resolve: suspend (UiPage, UiImageQuality) -> Result<UiMedia>,
    private val resolveOptions: suspend (UiPage) -> Result<List<UiMediaOption>> = {
        Result.success(emptyList())
    },
) {
    suspend fun media(page: UiPage, quality: UiImageQuality? = null): Result<UiMedia> =
        resolve(page, quality ?: preset.imageQuality)

    suspend fun options(page: UiPage): Result<List<UiMediaOption>> = resolveOptions(page)
}

/**
 * 界面唯一依赖的会话接口。实现负责把 [ContentSource] 的通用内容模型映射成
 * UI 展示模型、把能力映射成 UI 能力、包装失败。
 */
interface UiSourceSession {
    val info: UiSourceInfo

    suspend fun home(): Result<List<UiSection>>
    suspend fun search(query: String, page: Int): Result<UiPaged>
    suspend fun favorites(page: Int): Result<UiPaged>
    suspend fun detail(contentId: String): Result<UiDetail>
    suspend fun openReader(unitId: String): Result<UiReader>
    suspend fun toggleFavorite(contentId: String): Result<Unit>
    suspend fun login(values: Map<String, String>): Result<UiSession>
    suspend fun logout()
}

/**
 * ContentSource → UI 模型的唯一中转实现。
 *
 * 中间层在此补全显示文案、把能力与凭据字段转成 UI 定义、把媒体请求转成最终 [UiMedia]；
 * 源与界面互不认识。
 */
class ContentSourceBridge(
    private val source: ContentSource,
    private val presets: UiPresets = UiPresets(),
) : UiSourceSession {

    override val info: UiSourceInfo = UiSourceInfo(
        id = source.id,
        displayName = source.displayName,
        capabilities = source.capabilities.map { it.toUi() }.toSet(),
        credentialFields = source.credentialFields.map { it.toUi() },
    )

    override suspend fun home(): Result<List<UiSection>> {
        if (!source.capabilities.contains(Capability.HOME)) return unsupported("首页")
        return source.home().mapUi { sections -> sections.map { it.toUi() } }
    }

    override suspend fun search(query: String, page: Int): Result<UiPaged> {
        if (!source.capabilities.contains(Capability.SEARCH)) return unsupported("搜索")
        return source.search(query, page).mapUi { it.toUi() }
    }

    override suspend fun favorites(page: Int): Result<UiPaged> {
        if (!source.capabilities.contains(Capability.FAVORITES)) return unsupported("收藏")
        return source.favorites(page).mapUi { it.toUi() }
    }

    override suspend fun detail(contentId: String): Result<UiDetail> =
        source.detail(contentId).mapUi { it.toUi() }

    override suspend fun openReader(unitId: String): Result<UiReader> =
        source.media(unitId).fold(
            onSuccess = { refs ->
                val byIndex = refs.associateBy { it.index }
                Result.success(
                    UiReader(
                        pages = refs.map { UiPage(it.index) },
                        preset = presets.reader,
                        resolve = { page, quality ->
                            val ref = byIndex[page.index]
                            if (ref == null) {
                                Result.failure(UiException("媒体项不存在：${page.index}"))
                            } else {
                                source.mediaRequest(ref, quality.toOptionId()).mapUi { it.toUi() }
                            }
                        },
                        resolveOptions = { page ->
                            val ref = byIndex[page.index]
                            if (ref == null) {
                                Result.failure(UiException("媒体项不存在：${page.index}"))
                            } else {
                                source.mediaOptions(ref).mapUi { options -> options.map { it.toUi() } }
                            }
                        },
                    ),
                )
            },
            onFailure = { Result.failure(UiException(it.message ?: "取媒体列表失败")) },
        )

    override suspend fun toggleFavorite(contentId: String): Result<Unit> {
        if (!source.capabilities.contains(Capability.FAVORITE_WRITE)) return unsupported("收藏写入")
        return source.toggleFavorite(contentId).mapUi { Unit }
    }

    override suspend fun login(values: Map<String, String>): Result<UiSession> {
        if (!source.capabilities.contains(Capability.LOGIN)) return unsupported("登录")
        return source.login(SourceCredential(values)).mapUi { session ->
            UiSession(
                displayName = session.fields["username"]
                    ?: session.fields["name"]
                    ?: session.fields["displayName"],
            )
        }
    }

    override suspend fun logout() {
        source.logout()
    }

    private fun unsupported(what: String): Result<Nothing> =
        Result.failure(UiException("该源不支持$what"))

    private fun <T, R> Result<T>.mapUi(transform: (T) -> R): Result<R> = fold(
        onSuccess = { Result.success(transform(it)) },
        onFailure = { Result.failure(UiException(it.message ?: "操作失败")) },
    )
}

private fun Capability.toUi(): UiCapability = when (this) {
    Capability.LOGIN -> UiCapability.LOGIN
    Capability.SEARCH -> UiCapability.SEARCH
    Capability.FAVORITES -> UiCapability.FAVORITES
    Capability.HISTORY -> UiCapability.HISTORY
    Capability.HOME -> UiCapability.HOME
    Capability.DOWNLOAD -> UiCapability.DOWNLOAD
    Capability.FAVORITE_WRITE -> UiCapability.FAVORITE_WRITE
    Capability.FOLLOW -> UiCapability.FOLLOW
    Capability.LYRICS -> UiCapability.LYRICS
    Capability.COMMENTS -> UiCapability.COMMENTS
}

private fun CredentialField.toUi(): UiCredentialField =
    UiCredentialField(key = key, label = label, secret = secret)

private fun Content.toUi(): UiContent = UiContent(
    id = id,
    sourceId = sourceId,
    kind = kind.toUi(),
    title = title.ifBlank { "(无标题)" },
    originalTitle = originalTitle?.takeIf { it.isNotBlank() },
    creators = creators.mapNotNull { it.takeIf(String::isNotBlank) },
    uploader = uploader?.takeIf { it.isNotBlank() },
    coverUrl = coverUrl?.takeIf { it.isNotBlank() },
    description = description?.takeIf { it.isNotBlank() },
    tags = tags,
    language = language?.takeIf { it.isNotBlank() },
    durationText = durationText,
    finished = finished,
    pageCount = pageCount,
    unitCount = unitCount,
    rating = rating,
    ratingCount = ratingCount,
    viewCount = viewCount,
    likeCount = likeCount,
    commentCount = commentCount,
    favoriteCount = favoriteCount,
    isFavorite = isFavorite,
    liked = liked,
)

private fun ContentKind.toUi(): UiContentKind = when (this) {
    ContentKind.COMIC -> UiContentKind.COMIC
    ContentKind.NOVEL -> UiContentKind.NOVEL
    ContentKind.MUSIC -> UiContentKind.MUSIC
    ContentKind.VIDEO -> UiContentKind.VIDEO
    ContentKind.OTHER -> UiContentKind.OTHER
}

private fun MediaKind.toUi(): UiMediaKind = when (this) {
    MediaKind.IMAGE -> UiMediaKind.IMAGE
    MediaKind.AUDIO -> UiMediaKind.AUDIO
    MediaKind.VIDEO -> UiMediaKind.VIDEO
    MediaKind.TEXT -> UiMediaKind.TEXT
}

private fun ContentSection.toUi(): UiSection =
    UiSection(title = title.ifBlank { "未命名分区" }, items = items.map { it.toUi() })

private fun Paged<Content>.toUi(): UiPaged =
    UiPaged(items = items.map { it.toUi() }, page = page, hasMore = hasMore)

private fun ContentDetail.toUi(): UiDetail = UiDetail(
    content = content.toUi(),
    creators = creators.ifEmpty { content.creators },
    tags = tags.ifEmpty { content.tags },
    description = description?.takeIf { it.isNotBlank() } ?: content.description,
    units = units.map { it.toUi() },
    isFavorite = isFavorite || content.isFavorite,
    liked = liked || content.liked,
    likeCount = likeCount,
    commentCount = commentCount,
    favoriteCount = favoriteCount,
    rating = rating,
    ratingCount = ratingCount,
)

private fun ContentUnit.toUi(): UiUnit = UiUnit(
    id = id,
    title = title?.takeIf { it.isNotBlank() } ?: "第 ${order + 1} 项",
    order = order,
    mediaKind = mediaKind.toUi(),
)

private fun MediaOption.toUi(): UiMediaOption = UiMediaOption(
    id = id,
    label = label,
    group = group,
)

private fun MediaRequest.toUi(): UiMedia = when (this) {
    is MediaRequest.Image -> UiMedia(
        kind = UiMediaKind.IMAGE,
        url = url,
        headers = headers,
        transform = transform?.let { coreTransform ->
            if (coreTransform is BandedImageTransform) {
                object : UiBandedPixelTransform {
                    override fun bands(width: Int, height: Int): List<ImageBand> =
                        coreTransform.bands(width, height)
                }
            } else {
                UiPixelTransform { pixels, width, height ->
                    coreTransform.apply(pixels, width, height)
                }
            }
        },
    )

    is MediaRequest.Audio -> UiMedia(
        kind = UiMediaKind.AUDIO,
        url = url,
        headers = headers,
        mime = mime,
    )

    is MediaRequest.Video -> UiMedia(
        kind = UiMediaKind.VIDEO,
        url = url,
        headers = headers,
        mime = mime,
    )

    is MediaRequest.Text -> UiMedia(
        kind = UiMediaKind.TEXT,
        text = text,
        mime = format,
    )
}

private fun UiImageQuality.toOptionId(): String = when (this) {
    UiImageQuality.LOW -> MediaOptions.LOW
    UiImageQuality.MEDIUM -> MediaOptions.MEDIUM
    UiImageQuality.HIGH -> MediaOptions.HIGH
    UiImageQuality.ORIGINAL -> MediaOptions.ORIGINAL
}
