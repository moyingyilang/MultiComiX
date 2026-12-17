package com.multicomix.uicore.model

/** UI 层自己的能力定义；由中转层从源的 Capability 映射而来。 */
enum class UiCapability(val labelKey: String) {
    LOGIN("mc_cap_login"),
    SEARCH("mc_cap_search"),
    FAVORITES("mc_cap_favorites"),
    HISTORY("mc_cap_history"),
    HOME("mc_cap_home"),
    DOWNLOAD("mc_cap_download"),
    FAVORITE_WRITE("mc_cap_favorite_write"),
    FOLLOW("mc_cap_follow"),
    LYRICS("mc_cap_lyrics"),
    COMMENTS("mc_cap_comments"),
}

enum class UiContentKind { COMIC, NOVEL, MUSIC, VIDEO, OTHER }

enum class UiMediaKind { IMAGE, AUDIO, VIDEO, TEXT }

data class UiCredentialField(
    val key: String,
    val label: String,
    val secret: Boolean = false,
)

data class UiSourceInfo(
    val id: String,
    val displayName: String,
    val capabilities: Set<UiCapability>,
    val credentialFields: List<UiCredentialField> = emptyList(),
)

/** 作品/曲目/视频/小说的统一列表显示模型。 */
data class UiContent(
    val id: String,
    val sourceId: String,
    val kind: UiContentKind = UiContentKind.COMIC,
    val title: String,
    val originalTitle: String? = null,
    /** 作者、歌手、画师等多值统一放这里。 */
    val creators: List<String> = emptyList(),
    val uploader: String? = null,
    val coverUrl: String? = null,
    val description: String? = null,
    val tags: List<String> = emptyList(),
    val language: String? = null,
    val durationText: String? = null,
    val finished: Boolean? = null,
    val pageCount: Int? = null,
    val unitCount: Int? = null,
    val rating: Float? = null,
    val ratingCount: Int = 0,
    val viewCount: Long? = null,
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val favoriteCount: Int = 0,
    val isFavorite: Boolean = false,
    val liked: Boolean = false,
)

data class UiSection(val title: String, val items: List<UiContent>)

data class UiPaged(val items: List<UiContent>, val page: Int, val hasMore: Boolean)

/** 章节/曲目/单集/版本统一为 UI 单元；标题已由中转层补好显示文案。 */
data class UiUnit(
    val id: String,
    val title: String,
    val order: Int,
    val mediaKind: UiMediaKind = UiMediaKind.IMAGE,
)

data class UiDetail(
    val content: UiContent,
    val creators: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val description: String? = null,
    val units: List<UiUnit> = emptyList(),
    val isFavorite: Boolean = false,
    val liked: Boolean = false,
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val favoriteCount: Int = 0,
    val rating: Float? = null,
    val ratingCount: Int = 0,
)

/** 播放器要应用的像素变换（例如反切片），由源封装后交给底层。 */
fun interface UiPixelTransform {
    fun apply(pixels: IntArray, width: Int, height: Int): IntArray
}

/** 可按条带流式执行的 UI 层变换；默认实现与整页变换等价。 */
interface UiBandedPixelTransform : UiPixelTransform {
    fun bands(width: Int, height: Int): List<com.multicomix.core.model.ImageBand>

    override fun apply(pixels: IntArray, width: Int, height: Int): IntArray {
        val bands = bands(width, height)
        if (bands.isEmpty()) return pixels
        val out = IntArray(pixels.size)
        for (b in bands) {
            System.arraycopy(pixels, b.srcY * width, out, b.dstY * width, b.height * width)
        }
        return out
    }
}

/**
 * 底层被调用层的最终输入：类型、URL/文本、请求头、变换。
 * 播放器/图片加载器不再认识任何图源。
 */
data class UiMedia(
    val kind: UiMediaKind,
    val url: String = "",
    val headers: Map<String, String> = emptyMap(),
    val transform: UiPixelTransform? = null,
    val mime: String? = null,
    val text: String? = null,
)

/** 媒体档位（画质/清晰度/版本）；交给底层或选择器使用。 */
data class UiMediaOption(
    val id: String,
    val label: String,
    val group: String? = null,
)

data class UiPage(val index: Int)

data class UiSession(val displayName: String? = null)
