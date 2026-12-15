package com.multicomix.pica

import com.multicomix.core.model.Chapter
import com.multicomix.core.model.Comic
import com.multicomix.core.model.ComicDetail
import com.multicomix.core.model.ImageQuality
import com.multicomix.core.model.ImageRequest
import com.multicomix.core.model.PageRef
import com.multicomix.core.model.Paged
import com.multicomix.core.model.Section
import com.multicomix.core.source.Capability
import com.multicomix.core.source.LegacyComicSource
import com.multicomix.core.source.CredentialField
import com.multicomix.core.source.Session
import com.multicomix.core.source.SourceCredential
import com.multicomix.core.source.SourceError
import kotlinx.serialization.json.JsonElement

/**
 * 把 [PicaClient] 适配成遗留的 [LegacyComicSource]，再经核心层适配器接入通用接口。
 *
 * **未验证**：从未对真实服务发过请求；端点为静态阅读所得（见 [PicaApi]）。
 *
 * 刻意不实现的两项，是因为**没有确认的端点**，不凭空造：
 * - `home()`：参照实现里没有"首页/推荐"端点，标为未实现；
 * - `history()`：同上。
 */
class PicaSource(val client: PicaClient = PicaClient()) : LegacyComicSource {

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

    override suspend fun home(): Result<List<Section>> =
        Result.failure(SourceError.Unsupported("PicACG 的首页/推荐端点未确认，见 PicaSource 注释"))

    override suspend fun search(query: String, page: Int): Result<Paged<Comic>> = src {
        val root = client.search(query, page)
        val pageObj = PicaJson.pageOf(root, "comics")
            ?: throw SourceError.Parse("搜索响应缺少 data.comics")
        toPaged(pageObj, page)
    }

    override suspend fun detail(comicId: String): Result<ComicDetail> = src {
        val comic = PicaJson.detail(client.comic(comicId)).toComic()
        // 详情必须带上章节：统一模型里 ComicDetail 就是"作品 + 章节"，
        // 之前这里返回 emptyList()，导致任何从 detail().chapters 取章节的调用方都拿不到东西。
        ComicDetail(comic = comic, series = chapters(comicId).getOrThrow())
    }

    /**
     * 章节列表。PicACG 的图片列表端点吃的是**章节序号 order**（不是章节 id），
     * 而接口只给出 chapterId，所以这里把两者编码进 Chapter.id：`"<comicId>|<order>"`，
     * 由 [pages] 解回。这样接口形状不必为某个源破例。
     */
    override suspend fun chapters(comicId: String): Result<List<Chapter>> = src {
        val root = client.episodes(comicId)
        val pageObj = PicaJson.pageOf(root, "eps")
            ?: throw SourceError.Parse("章节响应缺少 data.eps")
        val page = PicaJson.json.decodeFromJsonElement(
            kotlinx.serialization.builtins.ListSerializer(PicaEpisode.serializer()),
            pageObj["docs"] ?: kotlinx.serialization.json.JsonArray(emptyList()),
        )
        page.map { Chapter(id = "$comicId|${it.order}", name = it.title, order = it.order) }
    }

    override suspend fun pages(chapterId: String): Result<List<PageRef>> = src {
        val (comicId, order) = parseChapterId(chapterId)
        val root = client.pages(comicId, order)
        val pageObj = PicaJson.pageOf(root, "pages")
            ?: throw SourceError.Parse("图片列表响应缺少 data.pages")
        val docs = PicaJson.json.decodeFromJsonElement(
            kotlinx.serialization.builtins.ListSerializer(PicaPageDoc.serializer()),
            pageObj["docs"] ?: kotlinx.serialization.json.JsonArray(emptyList()),
        )
        docs.mapIndexed { i, doc ->
            PageRef(
                chapterId = chapterId,
                index = i,
                extra = buildMap {
                    doc.media?.url()?.let { put("url", it) }
                },
            )
        }
    }

    override suspend fun imageRequest(page: PageRef, quality: ImageQuality): Result<ImageRequest> = src {
        val url = page.extra["url"] ?: throw SourceError.Parse("PageRef 缺少 url")
        // 档位在 PicACG 是 `image-quality` 请求头，属于请求层而不是 URL 层：
        // 所以这里把它落到客户端上，后续请求（含真正的图片下载）都会带上。
        val picaQuality = toPicaQuality(quality)
        client.imageQuality = picaQuality
        ImageRequest(
            url = url,
            headers = mapOf(
                "User-Agent" to PicaHeaders.USER_AGENT,
                "image-quality" to picaQuality.value,
            ),
        )
    }

    /**
     * core 的四档到 PicACG 三档的映射。
     *
     * PicACG 只有 `original` / `normal` / `low`。core 的 MEDIUM 与 HIGH 都落在 `normal`：
     * 硬把 HIGH 映射成 original 会改变语义（原图通常大得多，用户未必想要）。
     */
    internal fun toPicaQuality(quality: ImageQuality): PicaImageQuality = when (quality) {
        ImageQuality.LOW -> PicaImageQuality.LOW
        ImageQuality.MEDIUM, ImageQuality.HIGH -> PicaImageQuality.NORMAL
        ImageQuality.ORIGINAL -> PicaImageQuality.ORIGINAL
    }

    override suspend fun favorites(page: Int): Result<Paged<Comic>> = src {
        val root = client.favourites(page)
        val pageObj = PicaJson.pageOf(root, "comics")
            ?: throw SourceError.Parse("收藏响应缺少 data.comics")
        toPaged(pageObj, page)
    }

    override suspend fun history(page: Int): Result<Paged<Comic>> =
        Result.failure(SourceError.Unsupported("PicACG 的历史端点未确认，见 PicaSource 注释"))

    private fun toPaged(pageObj: kotlinx.serialization.json.JsonObject, page: Int): Paged<Comic> {
        val docs = pageObj["docs"] ?: kotlinx.serialization.json.JsonArray(emptyList())
        val comics = PicaJson.json.decodeFromJsonElement(
            kotlinx.serialization.builtins.ListSerializer(PicaComic.serializer()),
            docs,
        )
        val pages = (pageObj["pages"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() ?: 0
        return Paged(items = comics.map { it.toComic() }, page = page, hasMore = page < pages)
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

    private fun PicaComic.toComic(): Comic = Comic(
        sourceId = "pica",
        id = id,
        title = title,
        coverUrl = thumb?.url(),
        author = author,
        tags = tags,
        description = description,
    )

}
