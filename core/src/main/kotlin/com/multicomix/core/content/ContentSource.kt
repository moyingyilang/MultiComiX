package com.multicomix.core.content

import com.multicomix.core.model.Paged
import com.multicomix.core.source.Capability
import com.multicomix.core.source.CredentialField
import com.multicomix.core.source.Session
import com.multicomix.core.source.SourceCredential
import com.multicomix.core.source.SourceError

/**
 * 初步标准化内容源接口（Kotlin 原生强类型）。
 *
 * 约定：
 * - 界面/中间层不依赖具体源；这个接口只吐通用内容与媒体；
 * - 全部 suspend + Result，失败用 [SourceError] 的语义但不要求界面认识具体子类；
 * - 媒体选项（画质/清晰度/版本）由 [mediaOptions] 给出，[mediaRequest] 选定档位后
 *   必须把 URL、请求头、MIME、像素变换全部装进 [MediaRequest]，上层不再补源私有信息；
 * - 本机状态（播放进度、搜索历史、播放列表、下载记录）不属于源；
 * - 漫画源可由 JMNeXt 时代遗留的 LegacyComicSource 经 [LegacyComicSourceAdapter] 适配，
 *   新源直接实现本接口并可选实现 [com.multicomix.core.comic.ComicSource] 的扩展接口。
 */
interface ContentSource {
    val id: String
    val displayName: String
    val capabilities: Set<Capability>
    val credentialFields: List<CredentialField> get() = emptyList()

    suspend fun login(credential: SourceCredential): Result<Session>
    suspend fun logout()

    suspend fun home(): Result<List<ContentSection>>
    suspend fun search(query: String, page: Int): Result<Paged<Content>>
    suspend fun detail(contentId: String): Result<ContentDetail>

    /** 作品的单元列表（章节/曲目/单集）。不支持的源返回空或错误由实现决定。 */
    suspend fun units(contentId: String): Result<List<ContentUnit>>

    /** 单元内的媒体项（漫画为一页页图片，音乐为一首流，视频为一条流…）。 */
    suspend fun media(unitId: String): Result<List<MediaRef>>

    /** 该媒体可选的档位；图片源默认给出低/中/高/原图。 */
    suspend fun mediaOptions(ref: MediaRef): Result<List<MediaOption>>

    /** 按选定档位解析最终媒体。optionId 为 null 时取源默认档位。 */
    suspend fun mediaRequest(ref: MediaRef, optionId: String? = null): Result<MediaRequest>

    suspend fun favorites(page: Int): Result<Paged<Content>>
    suspend fun history(page: Int): Result<Paged<Content>>

    suspend fun toggleFavorite(contentId: String): Result<Unit> =
        Result.failure(SourceError.Unsupported("该源不支持修改收藏"))

    /** 音频/图书等可选；没有的源保持默认的明确“不支持”。 */
    suspend fun lyrics(unitId: String): Result<Lyrics> =
        Result.failure(SourceError.Unsupported("该源不支持歌词"))
}
