package com.multicomix.jm.source

import com.multicomix.core.comic.ComicSource
import com.multicomix.core.content.Content
import com.multicomix.core.content.ContentDetail
import com.multicomix.core.content.ContentKind
import com.multicomix.core.content.ContentSection
import com.multicomix.core.content.ContentUnit
import com.multicomix.core.content.MediaKind
import com.multicomix.core.content.MediaOption
import com.multicomix.core.content.MediaOptions
import com.multicomix.core.content.MediaRef
import com.multicomix.core.content.MediaRequest
import com.multicomix.core.model.ImageTransform
import com.multicomix.core.model.BandedImageTransform
import com.multicomix.core.model.ImageBand
import com.multicomix.core.model.Paged
import com.multicomix.core.source.Capability
import com.multicomix.core.source.CredentialField
import com.multicomix.core.source.Session
import com.multicomix.core.source.SourceCredential
import com.multicomix.core.source.SourceError
import com.multicomix.jm.data.JmRepository
import com.multicomix.jm.data.image.ImageUnscramble
import com.multicomix.jm.data.remote.dto.ListItem

/**
 * JM 漫画源，实现通用漫画标准接口 [ComicSource]。
 *
 * `JmRepository` 的行为一律不动，只做 DTO → 通用 [Content]/[MediaRequest] 的映射；
 * 单篇作品在详情里合成一个以作品 id 为 id 的单元，上层不再按源回退。
 */
class JmSource(private val repo: JmRepository) : ComicSource {

    override val id: String = "jm"
    override val displayName: String = "JMComic"
    override val capabilities: Set<Capability> =
        setOf(Capability.LOGIN, Capability.SEARCH, Capability.HOME, Capability.FAVORITE_WRITE)

    override val credentialFields: List<CredentialField> = listOf(
        CredentialField(key = "username", label = "用户名"),
        CredentialField(key = "password", label = "密码", secret = true),
    )

    override suspend fun login(credential: SourceCredential): Result<Session> = src {
        val u = credential.fields["username"] ?: throw SourceError.Auth("缺少 username")
        val p = credential.fields["password"] ?: throw SourceError.Auth("缺少 password")
        repo.login(u, p)
        Session(emptyMap())
    }

    override suspend fun logout() {
        runCatching { repo.logout() }
    }

    override suspend fun home(): Result<List<ContentSection>> = src {
        val latest = repo.latest(1)
        listOf(ContentSection(title = "最新", items = latest.items.map { it.toContent(repo) }))
    }

    override suspend fun search(query: String, page: Int): Result<Paged<Content>> = src {
        val result = repo.search(query = query, page = page)
        val pl = result.page
        Paged(items = pl.items.map { it.toContent(repo) }, page = page, hasMore = pl.items.isNotEmpty())
    }

    override suspend fun detail(contentId: String): Result<ContentDetail> = src {
        val a = repo.album(contentId)
        val units = if (a.series.isEmpty()) {
            listOf(
                ContentUnit(
                    id = a.id,
                    title = a.name?.takeIf { it.isNotBlank() } ?: "第 1 话",
                    order = 0,
                    mediaKind = MediaKind.IMAGE,
                ),
            )
        } else {
            a.series.mapIndexed { i, s ->
                ContentUnit(
                    id = s.id,
                    title = s.name ?: "第 ${i + 1} 话",
                    order = i,
                    mediaKind = MediaKind.IMAGE,
                )
            }
        }
        ContentDetail(
            content = Content(
                sourceId = id,
                id = a.id,
                kind = ContentKind.COMIC,
                title = a.name.orEmpty(),
                creators = a.author,
                coverUrl = repo.coverUrl(a.id),
                description = a.description,
                tags = a.tags,
            ),
            creators = a.author,
            tags = a.tags,
            description = a.description,
            units = units,
        )
    }

    override suspend fun units(contentId: String): Result<List<ContentUnit>> =
        detail(contentId).map { it.units }

    override suspend fun media(unitId: String): Result<List<MediaRef>> = src {
        val payload = repo.read(unitId)
        payload.images.mapIndexed { i, img ->
            MediaRef(
                unitId = unitId,
                index = i,
                kind = MediaKind.IMAGE,
                extra = mapOf(
                    "url" to img.image,
                    "aid" to payload.id.toString(),
                    "scrambleId" to payload.scrambleId.toString(),
                ),
            )
        }
    }

    override suspend fun mediaOptions(ref: MediaRef): Result<List<MediaOption>> =
        Result.success(MediaOptions.image)

    override suspend fun mediaRequest(ref: MediaRef, optionId: String?): Result<MediaRequest> = src {
        val url = ref.extra["url"]
            ?: throw SourceError.Parse("MediaRef 缺少 url（是否用了别的源产生的 MediaRef？）")
        val aid = ref.extra["aid"]?.toIntOrNull()
        val scrambleId = ref.extra["scrambleId"]?.toIntOrNull()
        val transform: ImageTransform? = if (aid != null && scrambleId != null && repo.needsUnscramble(url, aid, scrambleId)) {
            // JMNeXt 传的是 image.fileNameStem（文件名去扩展名，如 "00001"）：
            // 每一页的切片方式由 md5(aid + 该字符串) 决定，用 aid 当 seed 会还原失败。
            val seed = url.substringAfterLast('/').substringBeforeLast('.')
            object : BandedImageTransform {
                override fun bands(width: Int, height: Int): List<ImageBand> =
                    ImageUnscramble.bandsFor(width, height, aid, seed).map {
                        ImageBand(it.srcY, it.dstY, it.height)
                    }
            }
        } else {
            null
        }
        MediaRequest.Image(url = url, transform = transform)
    }

    override suspend fun favorites(page: Int): Result<Paged<Content>> =
        Result.failure(SourceError.Unsupported("JM 源的收藏列表尚未接入（写入已支持，见 toggleFavorite）"))

    override suspend fun toggleFavorite(contentId: String): Result<Unit> = src {
        val r = repo.toggleFavorite(contentId)
        if (!r.isOk) throw SourceError.Unknown(r.msg ?: "JM 收藏操作未成功（status=${r.status}）")
    }

    override suspend fun history(page: Int): Result<Paged<Content>> =
        Result.failure(SourceError.Unsupported("JM 源的历史尚未接入（见 JmSource 注释）"))

    /**
     * 主机发现是否已完成。
     *
     * JM 的实现要求先做 `bootstrap()`（API 主机发现），否则任何请求都会以
     * "API 主机尚未初始化：请先执行 JmHostDiscovery" 失败。主项目里这是由应用层做的，
     * 迁移过来时漏了 —— 现改为**首次用到时自动完成**，调用方不必知道这件事。
     */
    private var hostsReady: Boolean = false

    private suspend fun ensureReady() {
        if (hostsReady) return
        if (repo.bootstrap()) hostsReady = true
    }

    /** 统一的错误包装：源实现不向界面层抛异常；并在首次使用时完成主机发现。 */
    private suspend inline fun <T> src(crossinline block: suspend () -> T): Result<T> = try {
        ensureReady()
        Result.success(block())
    } catch (e: Throwable) {
        Result.failure(if (e is SourceError) e else SourceError.Unknown(e.message ?: e::class.simpleName ?: "未知错误"))
    }
}

private fun ListItem.toContent(repo: JmRepository): Content = Content(
    sourceId = "jm",
    id = id,
    kind = ContentKind.COMIC,
    title = name.orEmpty(),
    creators = listOfNotNull(author?.takeIf { it.isNotBlank() }),
    coverUrl = repo.coverUrl(this),
    description = description,
)
