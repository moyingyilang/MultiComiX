package com.multicomix.core.content

import com.multicomix.core.model.ImageTransform

/**
 * 通用内容域：漫画只是 [ContentKind.COMIC]，音乐、视频、小说分别占用另外的 kind。
 * 媒体层再按 [MediaKind] 区分真正的播放形态。
 */
enum class ContentKind { COMIC, NOVEL, MUSIC, VIDEO, OTHER }

enum class MediaKind { IMAGE, AUDIO, VIDEO, TEXT }

/**
 * 可选的播放/图片档位。
 *
 * [group] 用于视频这类二维选择：同一个组里是一条线（通常版/其他版），
 * 组内再按清晰度分档；音频/图片可留空。
 */
data class MediaOption(
    val id: String,
    val label: String,
    val group: String? = null,
    val extra: Map<String, String> = emptyMap(),
)

object MediaOptions {
    const val LOW = "low"
    const val MEDIUM = "medium"
    const val HIGH = "high"
    const val ORIGINAL = "original"

    /** 图片源默认档位；图像并非“清晰度”概念，但沿用四档语义。 */
    val image: List<MediaOption> = listOf(
        MediaOption(LOW, "低"),
        MediaOption(MEDIUM, "中"),
        MediaOption(HIGH, "高"),
        MediaOption(ORIGINAL, "原图"),
    )
}

/** 列表里的一条内容；字段是漫画/音乐/视频/小说都可表达的并集。 */
data class Content(
    val sourceId: String,
    val id: String,
    val kind: ContentKind,
    val title: String,
    /** 第二标题（原文标题/日文标题等；EH 的 titleJpn、Haka 无对应时留空）。 */
    val originalTitle: String? = null,
    /** 作者、歌手、画师、UP 主等；列表展示用 join 即可。 */
    val creators: List<String> = emptyList(),
    /** 上传者/搬运者；与创作者分开（EH 的 uploader 不等于作者）。 */
    val uploader: String? = null,
    val coverUrl: String? = null,
    val description: String? = null,
    val tags: List<String> = emptyList(),
    val category: String? = null,
    val categorySub: String? = null,
    /** 语言标记（EH 的 simpleLanguage 等）。 */
    val language: String? = null,
    val updateAt: String? = null,
    val addDate: String? = null,
    /** 曲目时长、视频时长等，已格式化的文本（如 03:55）。 */
    val durationText: String? = null,
    /** 是否完结；来源没有该字段时为 null。 */
    val finished: Boolean? = null,
    /** 页数/话数/曲目数等计数；不同来源口径不同，上层按 content.kind 解释。 */
    val pageCount: Int? = null,
    val unitCount: Int? = null,
    val rating: Float? = null,
    val ratingCount: Int = 0,
    val viewCount: Long? = null,
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val favoriteCount: Int = 0,
    val allowDownload: Boolean? = null,
    val allowComment: Boolean? = null,
    val isFavorite: Boolean = false,
    val liked: Boolean = false,
    val extra: Map<String, String> = emptyMap(),
)

/** 详情：作品自身 + 它的单元（章节/曲目/单集/版本）+ 关联内容。 */
data class ContentDetail(
    val content: Content,
    val creators: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val description: String? = null,
    val addTime: String? = null,
    val commentCount: Int = 0,
    val likeCount: Int = 0,
    val favoriteCount: Int = 0,
    val rating: Float? = null,
    val ratingCount: Int = 0,
    val liked: Boolean = false,
    val isFavorite: Boolean = false,
    val totalViews: String? = null,
    val totalPhotos: Int = 0,
    val units: List<ContentUnit> = emptyList(),
    val related: List<Content> = emptyList(),
    val extra: Map<String, String> = emptyMap(),
)

/**
 * 可独立进入播放/阅读的最小单元。
 * 漫画：话；音乐：曲目；视频：单集/版本；小说：章节。
 */
data class ContentUnit(
    val id: String,
    val title: String? = null,
    val order: Int = 0,
    val mediaKind: MediaKind,
    val durationText: String? = null,
    val updateAt: String? = null,
    val extra: Map<String, String> = emptyMap(),
)

/** 某个单元里一条待取媒体（漫画的一页、音乐的一条流、视频的一条流、小说的一段文本）。 */
data class MediaRef(
    val unitId: String,
    val index: Int,
    val kind: MediaKind,
    val extra: Map<String, String> = emptyMap(),
)

/** 最终媒体结果；播放器只认识这个类型，不认识任何源。 */
sealed interface MediaRequest {
    val kind: MediaKind

    data class Image(
        val url: String,
        val headers: Map<String, String> = emptyMap(),
        val transform: ImageTransform? = null,
    ) : MediaRequest {
        override val kind: MediaKind get() = MediaKind.IMAGE
    }

    data class Audio(
        val url: String,
        val headers: Map<String, String> = emptyMap(),
        val mime: String? = null,
    ) : MediaRequest {
        override val kind: MediaKind get() = MediaKind.AUDIO
    }

    data class Video(
        val url: String,
        val headers: Map<String, String> = emptyMap(),
        val mime: String? = null,
    ) : MediaRequest {
        override val kind: MediaKind get() = MediaKind.VIDEO
    }

    data class Text(
        val text: String,
        val format: String? = null,
    ) : MediaRequest {
        override val kind: MediaKind get() = MediaKind.TEXT
    }
}

/** 音频歌词；视频字幕以后可以复用同一结构（可选字段留空）。 */
data class Lyrics(
    val original: String,
    val translated: String? = null,
    val romanized: String? = null,
    val wordByWord: String? = null,
)

/** 评论；JM / Pica / EH 都具备的互动信息（读取接口见 [CommentSource]）。 */
data class Comment(
    val id: String,
    val author: String? = null,
    val text: String,
    val time: String? = null,
    val likeCount: Int = 0,
    val replies: List<Comment> = emptyList(),
    val extra: Map<String, String> = emptyMap(),
)

data class ContentSection(val title: String, val items: List<Content>)
