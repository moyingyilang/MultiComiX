package com.multicomix.core.content

import com.multicomix.core.model.Chapter
import com.multicomix.core.model.Comic
import com.multicomix.core.model.ComicDetail
import com.multicomix.core.model.ImageQuality
import com.multicomix.core.model.ImageRequest
import com.multicomix.core.model.ImageTransform
import com.multicomix.core.model.PageRef
import com.multicomix.core.model.Paged
import com.multicomix.core.model.Section
import com.multicomix.core.source.Capability
import com.multicomix.core.source.LegacyComicSource
import com.multicomix.core.source.CredentialField
import com.multicomix.core.source.Session
import com.multicomix.core.source.SourceCredential
import com.multicomix.core.source.SourceError
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private class FakeComicSource : LegacyComicSource {
    override val id = "fake"
    override val displayName = "Fake"
    override val capabilities: Set<Capability> =
        setOf(Capability.LOGIN, Capability.SEARCH, Capability.HOME, Capability.FAVORITE_WRITE)
    override val credentialFields = listOf(
        CredentialField("username", "用户名"),
        CredentialField("password", "密码", secret = true),
    )

    override suspend fun login(credential: SourceCredential): Result<Session> =
        Result.success(Session(mapOf("username" to "u")))

    override suspend fun logout() = Unit

    override suspend fun home(): Result<List<Section>> = Result.success(
        listOf(
            Section(
                "最新",
                listOf(Comic(sourceId = id, id = "1", title = "标题", author = "作者", tags = listOf("t"))),
            ),
        ),
    )

    override suspend fun search(query: String, page: Int): Result<Paged<Comic>> =
        Result.success(Paged(listOf(Comic(sourceId = id, id = "1", title = "标题", author = "作者")), page, true))

    override suspend fun detail(comicId: String): Result<ComicDetail> = Result.success(
        ComicDetail(
            comic = Comic(sourceId = id, id = comicId, title = "标题", author = "作者"),
            authors = listOf("作者"),
            tags = listOf("t"),
            description = "简介",
            likes = 3,
            series = listOf(Chapter(id = "ch1", name = "第一话", order = 0)),
        ),
    )

    override suspend fun chapters(comicId: String): Result<List<Chapter>> =
        Result.success(listOf(Chapter(id = "ch1", name = "第一话", order = 0)))

    override suspend fun pages(chapterId: String): Result<List<PageRef>> =
        Result.success(listOf(PageRef(chapterId = chapterId, index = 0, extra = mapOf("k" to "v"))))

    override suspend fun imageRequest(page: PageRef, quality: ImageQuality): Result<ImageRequest> =
        Result.success(
            ImageRequest(
                url = "https://img/1.jpg",
                headers = mapOf("Referer" to "https://example/"),
                transform = ImageTransform { pixels, _, _ -> pixels },
            ),
        )

    override suspend fun favorites(page: Int): Result<Paged<Comic>> =
        Result.success(Paged(emptyList(), page, false))

    override suspend fun history(page: Int): Result<Paged<Comic>> =
        Result.failure(SourceError.Unsupported("无历史"))

    override suspend fun toggleFavorite(comicId: String): Result<Unit> = Result.success(Unit)
}

class LegacyComicSourceAdapterTest {

    private val source = LegacyComicSourceAdapter(FakeComicSource())

    @Test
    fun `旧漫画接口被映射成通用内容和媒体`() = runBlocking<Unit> {
        assertEquals("fake", source.id)
        assertEquals("Fake", source.displayName)
        assertEquals(2, source.credentialFields.size)

        val sections = source.home().getOrThrow()
        assertEquals("最新", sections.single().title)
        val content = sections.single().items.single()
        assertEquals(ContentKind.COMIC, content.kind)
        assertEquals(listOf("作者"), content.creators)

        val detail = source.detail("1").getOrThrow()
        assertEquals(ContentKind.COMIC, detail.content.kind)
        assertEquals(listOf("第一话"), detail.units.map { it.title })
        assertEquals(MediaKind.IMAGE, detail.units.single().mediaKind)
        assertEquals(3, detail.likeCount)
        assertEquals("简介", detail.description)

        val ref = source.media("ch1").getOrThrow().single()
        assertEquals(MediaRef("ch1", 0, MediaKind.IMAGE, mapOf("k" to "v")), ref)
        assertEquals(MediaOptions.image, source.mediaOptions(ref).getOrThrow())

        val request = source.mediaRequest(ref, MediaOptions.LOW).getOrThrow()
        val image = request as MediaRequest.Image
        assertEquals("https://img/1.jpg", image.url)
        assertEquals("https://example/", image.headers["Referer"])
        assertNotNull(image.transform)
    }

    @Test
    fun `未知媒体档位明确失败而不是静默给默认值`() = runBlocking<Unit> {
        val ref = MediaRef("ch1", 0, MediaKind.IMAGE)
        val result = source.mediaRequest(ref, "not-a-quality")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is SourceError.Parse)
    }

    @Test
    fun `没有历史能力的源返回明确不支持`() = runBlocking<Unit> {
        val result = source.history(1)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is SourceError.Unsupported)
    }
}
