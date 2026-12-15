package com.multicomix.pica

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
import com.multicomix.core.model.Paged
import com.multicomix.core.source.Capability
import com.multicomix.core.source.CredentialField
import com.multicomix.core.source.Session
import com.multicomix.core.source.SourceCredential
import com.multicomix.core.source.SourceError
import kotlinx.serialization.json.JsonElement

/**
 * PicACG 漫画源，实现通用漫画标准接口 [ComicSource]。
 *
 * **未验证**：端点为静态阅读所得（见 [PicaApi]）。
 * 首页/历史端点未确认，因此返回明确 Unsupported，不凭空造。
 */
class PicaSource(val client: PicaClient = PicaClient()) : ComicSource {

    override val id: String = "pica"
    override val displayName: String = "PicACG"
    override val capabilities: Set<Capability> =
        setOf(Capability.LOGIN, Capability.SEARCH, Capability.FAVORITES)

    override val credentialFields: List<CredentialField> = listOf(
        CredentialField(key = "email", label = "邮箱"),
        CredentialField(key = "password", label = "密码", secret = true),
    )

    override suspend fun login(credential: SourceCredential): Result<Session> = src {
        val email = credential.fields["email"] ?: credential.fields["username"]
            ?: throw SourceError.Auth("缺少 email/username")
        val password = credential.fields["password"] ?: throw SourceError.Auth("缺少 password")
        client.signIn(email, password)
        Session(mapOf("token" to (client.token ?: "")))
    }

    override suspend fun logout() {
        client.signOut()
    }

    override suspend fun home(): Result<List<ContentSection>> =
        Result.failure(SourceError.Unsupported("PicACG 的首页/推荐端点未确认，见 PicaSource 注释"))

    override suspend fun search(query: String, page: Int): Result<Paged<Content>> = src {
        val root = client.search(query, page)
        val pageObj = PicaJson.pageOf(root, "comics")
            ?: throw SourceError.Parse("搜索响应缺少 data.comics")
        toPaged(pageObj, page)
    }

    override suspend fun detail(contentId: String): Result<ContentDetail> = src {
        val content = PicaJson.detail(client.comic(contentId)).toContent()
        ContentDetail(
            content = content,
            creators = content.creators,
            tags = content.tags,
            description = content.description,
            units = units(contentId).getOrThrow(),
        )
    }

    /**
     * 章节列表。PicACG 的图片列表端点吃的是**章节序号 order**（不是章节 id），
     * 而接口只给出 unitId，所以把两者编码进 ContentUnit.id：`"<comicId>|<order>"`，
     * 由 [media] 解回。
     */
    override suspend fun units(contentId: String): Result<List<ContentUnit>> = src {
        val root = client.episodes(contentId)
        val pageObj = PicaJson.pageOf(root, "eps")
            ?: throw SourceError.Parse("章节响应缺少 data.eps")
        val page = PicaJson.json.decodeFromJsonElement(
            kotlinx.serialization.builtins.ListSerializer(PicaEpisode.serializer()),
            pageObj["docs"] ?: kotlinx.serialization.json.JsonArray(emptyList()),
        )
        page.map {
            ContentUnit(
                id = "$contentId|${it.order}",
                title = it.title,
                order = it.order,
                mediaKind = MediaKind.IMAGE,
            )
        }
    }

    override suspend fun media(unitId: String): Result<List<MediaRef>> = src {
        val (comicId, order) = parseChapterId(unitId)
        val root = client.pages(comicId, order)
        val pageObj = PicaJson.pageOf(root, "pages")
            ?: throw SourceError.Parse("图片列表响应缺少 data.pages")
        val docs = PicaJson.json.decodeFromJsonElement(
            kotlinx.serialization.builtins.ListSerializer(PicaPageDoc.serializer()),
            pageObj["docs"] ?: kotlinx.serialization.json.JsonArray(emptyList()),
        )
        docs.mapIndexed { i, doc ->
            MediaRef(
                unitId = unitId,
                index = i,
                kind = MediaKind.IMAGE,
                extra = buildMap {
                    doc.media?.url()?.let { put("url", it) }
                },
            )
        }
    }

    override suspend fun mediaOptions(ref: MediaRef): Result<List<MediaOption>> =
        Result.success(MediaOptions.image)

    override suspend fun mediaRequest(ref: MediaRef, optionId: String?): Result<MediaRequest> = src {
        val url = ref.extra["url"] ?: throw SourceError.Parse("MediaRef 缺少 url")
        // 档位在 PicACG 是 `image-quality` 请求头，属于请求层而不是 URL 层。
        val picaQuality = toPicaQuality(optionId)
        client.imageQuality = picaQuality
        MediaRequest.Image(
            url = url,
            headers = mapOf(
                "User-Agent" to PicaHeaders.USER_AGENT,
                "image-quality" to picaQuality.value,
            ),
        )
    }

    /**
     * 通用媒体档位到 PicACG 三档的映射。
     *
     * PicACG 只有 `original` / `normal` / `low`。MEDIUM 与 HIGH 都落在 `normal`：
     * 硬把 HIGH 映射成 original 会改变语义（原图通常大得多，用户未必想要）。
     */
    internal fun toPicaQuality(optionId: String?): PicaImageQuality = when (optionId) {
        null, MediaOptions.MEDIUM, MediaOptions.HIGH -> PicaImageQuality.NORMAL
        MediaOptions.LOW -> PicaImageQuality.LOW
        MediaOptions.ORIGINAL -> PicaImageQuality.ORIGINAL
        else -> throw SourceError.Parse("未知媒体档位：$optionId")
    }

    override suspend fun favorites(page: Int): Result<Paged<Content>> = src {
        val root = client.favourites(page)
        val pageObj = PicaJson.pageOf(root, "comics")
            ?: throw SourceError.Parse("收藏响应缺少 data.comics")
        toPaged(pageObj, page)
    }

    override suspend fun history(page: Int): Result<Paged<Content>> =
        Result.failure(SourceError.Unsupported("PicACG 的历史端点未确认，见 PicaSource 注释"))

    private fun toPaged(pageObj: kotlinx.serialization.json.JsonObject, page: Int): Paged<Content> {
        val docs = pageObj["docs"] ?: kotlinx.serialization.json.JsonArray(emptyList())
        val comics = PicaJson.json.decodeFromJsonElement(
            kotlinx.serialization.builtins.ListSerializer(PicaComic.serializer()),
            docs,
        )
        val pages = (pageObj["pages"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() ?: 0
        return Paged(items = comics.map { it.toContent() }, page = page, hasMore = page < pages)
    }

    private fun parseChapterId(chapterId: String): Pair<String, Int> {
        val parts = chapterId.split('|')
        if (parts.size != 2) throw SourceError.Parse("章节 id 形状应为 <comicId>|<order>：$chapterId")
        val order = parts[1].toIntOrNull() ?: throw SourceError.Parse("章节顺序不是整数：$chapterId")
        return parts[0] to order
    }

    private suspend inline fun <T> src(crossinline block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: Throwable) {
        Result.failure(if (e is SourceError) e else SourceError.Unknown(e.message ?: e::class.simpleName ?: "未知错误"))
    }

    private fun PicaComic.toContent(): Content = Content(
        sourceId = "pica",
        id = id,
        kind = ContentKind.COMIC,
        title = title,
        creators = listOfNotNull(author?.takeIf { it.isNotBlank() }),
        coverUrl = thumb?.url(),
        description = description,
        tags = tags,
    )
}
