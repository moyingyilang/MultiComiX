package com.multicomix.eh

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

/**
 * E-Hentai 漫画源，实现通用漫画标准接口 [ComicSource]。
 *
 * 已实现：首页/搜索（列表解析）、详情、单元（合成单章）、媒体项（逐页 imgkey）、
 * 取图（showpage 换地址，含 hath）；未实现 history（本地历史）返回 Unsupported。
 */
class EhSource(
    val client: EhClient = EhClient(),
    val host: EhHost = EhHost.E_HENTAI,
) : ComicSource {

    override val id: String = "eh"
    override val displayName: String = "E-Hentai"
    override val capabilities: Set<Capability> = setOf(
        Capability.LOGIN,
        Capability.SEARCH,
        Capability.HOME,
        Capability.FAVORITES,
    )

    override val credentialFields: List<CredentialField> = listOf(
        CredentialField(key = "username", label = "用户名"),
        CredentialField(key = "password", label = "密码", secret = true),
    )

    private val url = EhUrl(host)

    /** 表单登录：成功后 cookie 存进 [EhCookieJar]，该站登录态就是 cookie。 */
    override suspend fun login(credential: SourceCredential): Result<Session> = src {
        val user = credential.fields["username"] ?: credential.fields["email"]
            ?: throw SourceError.Auth("缺少 username")
        val pass = credential.fields["password"] ?: throw SourceError.Auth("缺少 password")
        val html = client.postForm(
            url = EhSignIn.URL,
            fields = EhSignIn.form(user, pass),
            referer = EhSignIn.REFERER,
        )
        val name = EhSignInParser.parse(html)
        Session(mapOf("username" to name))
    }

    override suspend fun logout() {
        client.cookieJar.clear()
    }

    override suspend fun home(): Result<List<ContentSection>> = src {
        val items = GalleryListParser.parse(client.get(url.home()), host.baseUrl)
        listOf(ContentSection(title = "首页", items = items.map { it.toContent() }))
    }

    override suspend fun search(query: String, page: Int): Result<Paged<Content>> = src {
        val items = GalleryListParser.parse(client.get(url.search(query, page)), host.baseUrl)
        Paged(items = items.map { it.toContent() }, page = page, hasMore = items.isNotEmpty())
    }

    override suspend fun detail(contentId: String): Result<ContentDetail> = src {
        val (gid, token) = EhDetailMapping.parseComicId(contentId)
        val detail = GalleryDetailParser.parse(client.get(url.gallery(gid, token)), url.gallery(gid, token))
        if (!detail.looksParsed()) {
            throw SourceError.Parse("详情页解析不出任何字段（站点结构可能已变）")
        }
        EhDetailMapping.toContentDetail(contentId, detail, fallbackTitle = null)
    }

    /** EH 没有章节：整个作品就是一个合成单元（见 [EhDetailMapping] 的说明）。 */
    override suspend fun units(contentId: String): Result<List<ContentUnit>> =
        detail(contentId).map { it.units }

    /**
     * 媒体项列表。EH 的图片地址逐页获取：先用详情页的 imgkey 列页，再由
     * [mediaRequest] 调 showpage 换真实地址；超出首批的页用 gtoken 补，失败时回退首批。
     */
    override suspend fun media(unitId: String): Result<List<MediaRef>> = src {
        val (gid, token) = EhDetailMapping.parseComicId(unitId)
        val detail = GalleryDetailParser.parse(client.get(url.gallery(gid, token)), url.gallery(gid, token))
        val tokens = detail.pageTokens
        val count = maxOf(tokens.size, detail.pages ?: 0)
        if (count == 0) throw SourceError.Parse("详情页既没有页链接也没有页数")
        val keys = runCatching {
            EhPageKeys.complete(
                client,
                host,
                gid,
                detail.token ?: throw SourceError.Parse("详情页未解析出 token"),
                count,
                tokens,
            )
        }.getOrElse { tokens }
        (0 until count).map { i ->
            MediaRef(
                unitId = unitId,
                index = i,
                kind = MediaKind.IMAGE,
                extra = buildMap {
                    put("gid", gid.toString())
                    put("token", token)
                    keys.getOrNull(i)?.let { put("imgkey", it) }
                },
            )
        }
    }

    override suspend fun mediaOptions(ref: MediaRef): Result<List<MediaOption>> =
        Result.success(MediaOptions.image)

    override suspend fun mediaRequest(ref: MediaRef, optionId: String?): Result<MediaRequest> = src {
        val gid = ref.extra["gid"]?.toLongOrNull()
            ?: throw SourceError.Parse("MediaRef 缺少 gid")
        val token = ref.extra["token"] ?: throw SourceError.Parse("MediaRef 缺少 token")
        val imgKey = ref.extra["imgkey"]
            ?: throw SourceError.Parse("MediaRef 缺少 imgkey（该页不在详情页首批链接里时需用 gtoken 补齐）")
        val image = GalleryPageParser.parse(client.get(url.page(gid, imgKey, ref.index + 1)))
        val chosen = if (optionId == MediaOptions.ORIGINAL) {
            image.originUrl ?: image.imageUrl
        } else {
            image.imageUrl
        }
        MediaRequest.Image(
            url = chosen,
            headers = mapOf(
                "User-Agent" to client.userAgent,
                "Referer" to "${host.baseUrl}/",
            ),
        )
    }

    override suspend fun favorites(page: Int): Result<Paged<Content>> = src {
        val html = client.get(url.favorites(page))
        if (!EhFavorites.isListView(html)) {
            throw SourceError.Auth("收藏页不是列表视图：很可能尚未登录（请先 login），也可能是页面结构变了")
        }
        val items = EhFavorites.parse(html, host.baseUrl)
        Paged(items = items.map { it.toContent() }, page = page, hasMore = items.isNotEmpty())
    }

    override suspend fun history(page: Int): Result<Paged<Content>> =
        Result.failure(SourceError.Unsupported("EH 历史尚未接入"))

    private suspend inline fun <T> src(crossinline block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: Throwable) {
        Result.failure(if (e is SourceError) e else SourceError.Unknown(e.message ?: e::class.simpleName ?: "未知错误"))
    }
}
