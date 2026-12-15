package com.multicomix.core.content

import com.multicomix.core.comic.ComicSource
import com.multicomix.core.model.Chapter
import com.multicomix.core.model.Comic
import com.multicomix.core.model.ComicDetail
import com.multicomix.core.model.ImageQuality
import com.multicomix.core.model.PageRef
import com.multicomix.core.model.Paged
import com.multicomix.core.source.Capability
import com.multicomix.core.source.LegacyComicSource
import com.multicomix.core.source.CredentialField
import com.multicomix.core.source.Session
import com.multicomix.core.source.SourceCredential
import com.multicomix.core.source.SourceError

/**
 * JMNeXt 时代留下的漫画单源接口（[LegacyComicSource]）与通用 [ContentSource] 之间的适配器。
 *
 * 旧接口的 Comic/Chapter/PageRef/ImageQuality 形态被整体隔离在这里：
 * 新上层只依赖 [ContentSource] 与通用内容模型，后续新增的漫画源也可以直接实现新接口，
 * 不必再沿着 JMNeXt 的特有形状写。
 */
class LegacyComicSourceAdapter(
    private val source: LegacyComicSource,
) : ComicSource {

    override val id: String get() = source.id
    override val displayName: String get() = source.displayName
    override val capabilities: Set<Capability> get() = source.capabilities
    override val credentialFields: List<CredentialField> get() = source.credentialFields

    override suspend fun login(credential: SourceCredential): Result<Session> =
        source.login(credential)

    override suspend fun logout() {
        source.logout()
    }

    override suspend fun home(): Result<List<ContentSection>> =
        source.home().map { sections -> sections.map { section ->
            ContentSection(
                title = section.title,
                items = section.items.map { it.toContent() },
            )
        } }

    override suspend fun search(query: String, page: Int): Result<Paged<Content>> =
        source.search(query, page).map { it.toContentPaged() }

    override suspend fun detail(contentId: String): Result<ContentDetail> =
        source.detail(contentId).map { it.toContentDetail() }

    override suspend fun units(contentId: String): Result<List<ContentUnit>> =
        source.chapters(contentId).map { chapters -> chapters.map { it.toContentUnit() } }

    override suspend fun media(unitId: String): Result<List<MediaRef>> =
        source.pages(unitId).map { pages -> pages.map { page ->
            MediaRef(
                unitId = page.chapterId,
                index = page.index,
                kind = MediaKind.IMAGE,
                extra = page.extra,
            )
        } }

    override suspend fun mediaOptions(ref: MediaRef): Result<List<MediaOption>> =
        Result.success(MediaOptions.image)

    override suspend fun mediaRequest(ref: MediaRef, optionId: String?): Result<MediaRequest> {
        val quality = when (optionId) {
            null -> ImageQuality.HIGH
            MediaOptions.LOW -> ImageQuality.LOW
            MediaOptions.MEDIUM -> ImageQuality.MEDIUM
            MediaOptions.HIGH -> ImageQuality.HIGH
            MediaOptions.ORIGINAL -> ImageQuality.ORIGINAL
            else -> return Result.failure(SourceError.Parse("未知媒体档位：$optionId"))
        }
        val page = PageRef(chapterId = ref.unitId, index = ref.index, extra = ref.extra)
        return source.imageRequest(page, quality).map { request ->
            MediaRequest.Image(
                url = request.url,
                headers = request.headers,
                transform = request.transform,
            )
        }
    }

    override suspend fun favorites(page: Int): Result<Paged<Content>> =
        source.favorites(page).map { it.toContentPaged() }

    override suspend fun history(page: Int): Result<Paged<Content>> =
        source.history(page).map { it.toContentPaged() }

    override suspend fun toggleFavorite(contentId: String): Result<Unit> =
        source.toggleFavorite(contentId)

    private fun Paged<Comic>.toContentPaged(): Paged<Content> =
        Paged(items = items.map { it.toContent() }, page = page, hasMore = hasMore)
}

private fun Comic.toContent(): Content = Content(
    sourceId = sourceId,
    id = id,
    kind = ContentKind.COMIC,
    title = title,
    creators = listOfNotNull(author?.takeIf { it.isNotBlank() }),
    coverUrl = coverUrl,
    description = description,
    tags = tags,
    category = category,
    categorySub = categorySub,
    updateAt = updateAt,
    addDate = addDate,
    isFavorite = isFavorite,
    liked = liked,
    extra = extra,
)

private fun Chapter.toContentUnit(): ContentUnit = ContentUnit(
    id = id,
    title = name,
    order = order,
    mediaKind = MediaKind.IMAGE,
    extra = extra,
)

private fun ComicDetail.toContentDetail(): ContentDetail = ContentDetail(
    content = comic.toContent(),
    creators = authors.ifEmpty { listOfNotNull(comic.author?.takeIf { it.isNotBlank() }) },
    tags = tags.ifEmpty { comic.tags },
    description = description ?: comic.description,
    addTime = addTime,
    commentCount = commentTotal,
    likeCount = likes,
    liked = liked || comic.liked,
    isFavorite = isFavorite || comic.isFavorite,
    totalViews = totalViews,
    totalPhotos = totalPhotos,
    units = series.map { it.toContentUnit() },
    related = related.map { it.toContent() },
    extra = extra,
)
