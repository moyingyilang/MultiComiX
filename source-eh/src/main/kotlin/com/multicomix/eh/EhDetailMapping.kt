package com.multicomix.eh

import com.multicomix.core.content.Content
import com.multicomix.core.content.ContentDetail
import com.multicomix.core.content.ContentKind
import com.multicomix.core.content.ContentUnit
import com.multicomix.core.content.MediaKind
import com.multicomix.core.source.SourceError

/**
 * 详情页到统一模型的映射，以及 id 编码约定（`"<gid>|<token>"`）。
 *
 * 单独成文件的原因：EH 有一处**语义差异**必须在唯一的地方说清楚 ——
 * 它没有"章节"，一个作品就是一段连续的图片序列。统一模型是按章节组织的，
 * 所以这里把它表示为**单个合成的章节**（id 就是作品 id，标题就是作品标题）。
 * 这样界面层不必为 EH 破例，而将来阅读器改成"页序列"模型时，这里也只需要改一处。
 */
internal object EhDetailMapping {

    fun parseComicId(comicId: String): Pair<Long, String> {
        val parts = comicId.split('|')
        if (parts.size != 2) throw SourceError.Parse("EH 作品 id 形状应为 <gid>|<token>：$comicId")
        val gid = parts[0].toLongOrNull() ?: throw SourceError.Parse("gid 不是数字：$comicId")
        if (parts[1].isBlank()) throw SourceError.Parse("token 为空：$comicId")
        return gid to parts[1]
    }

    fun toContentDetail(comicId: String, detail: EhGalleryDetail, fallbackTitle: String?): ContentDetail {
        val title = detail.title ?: fallbackTitle.orEmpty()
        return ContentDetail(
            content = Content(
                sourceId = "eh",
                id = comicId,
                kind = ContentKind.COMIC,
                title = title,
                creators = listOfNotNull(detail.uploader),
                uploader = detail.uploader,
                coverUrl = detail.coverUrl,
                tags = detail.tags,
                description = detail.description,
                category = detail.category,
                addDate = detail.posted,
                rating = detail.rating,
                pageCount = detail.pages,
                unitCount = 1,
            ),
            creators = listOfNotNull(detail.uploader),
            tags = detail.tags,
            description = detail.description,
            units = listOf(
                ContentUnit(
                    id = comicId,
                    title = title.ifEmpty { "全部" },
                    order = 0,
                    mediaKind = MediaKind.IMAGE,
                )
            ),
        )
    }
}

/**
 * 详情页"看起来解析成功了吗"的判定。
 *
 * 站点改版时解析器会安静地返回一堆 null —— 那必须变成**明确的解析失败**，
 * 而不是一个标题为空的作品（那种数据比报错更糟：它会被当成正常内容展示）。
 */
internal fun EhGalleryDetail.looksParsed(): Boolean =
    title != null || coverUrl != null || uploader != null || pageTokens.isNotEmpty() || (pages ?: 0) > 0
