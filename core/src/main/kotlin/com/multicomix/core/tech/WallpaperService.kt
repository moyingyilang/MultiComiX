package com.multicomix.core.tech

/** 壁纸来源类型。 */
enum class WallpaperKind {
    OFF,
    BING,
    ANIME,
    ALL,
    CUSTOM,
    SYSTEM,
    SOLID,
    PICSUM,
}

/** 壁纸状态快照（与平台 UI 类型解耦）。 */
data class WallpaperSnapshot(
    val kind: WallpaperKind,
    val url: String? = null,
    val credit: String? = null,
    val intervalSeconds: Int = 0,
    val blur: Int = 0,
    val dim: Float = 0f,
    val customUrl: String = "",
    val solidColor: Int = 0,
    val loading: Boolean = false,
    val error: String? = null,
)

interface WallpaperService {
    fun currentState(): WallpaperSnapshot

    suspend fun next(force: Boolean = false): Result<WallpaperSnapshot>

    fun setKind(kind: WallpaperKind)

    fun setCustomUrl(url: String)

    fun setIntervalSeconds(seconds: Int)

    fun setDim(dim: Float)

    fun setBlur(blur: Int)
}
