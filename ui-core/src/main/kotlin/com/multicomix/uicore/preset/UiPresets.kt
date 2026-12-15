package com.multicomix.uicore.preset

import com.multicomix.uicore.model.UiCapability

enum class UiImageQuality { LOW, MEDIUM, HIGH, ORIGINAL }

data class UiReaderPreset(
    val imageQuality: UiImageQuality = UiImageQuality.HIGH,
    val prefetchBefore: Int = 1,
    val prefetchAfter: Int = 3,
)

/** UI 层预设：决定最终显示时的默认档位、预取窗口等。 */
data class UiPresets(
    /** 传给最底层实现的主题参数；内置三加一，允许主题开发者扩展。 */
    val theme: UiTheme = UiTheme.Default,
    val reader: UiReaderPreset = UiReaderPreset(),
)

/** 导航定义（中间层）：按能力剪空，不按源名分支。 */
data class UiNavEntry(
    val label: String,
    val route: String,
    val requires: UiCapability? = null,
)

fun uiNavEntries(): List<UiNavEntry> = listOf(
    UiNavEntry("首页", "home", UiCapability.HOME),
    UiNavEntry("搜索", "search", UiCapability.SEARCH),
    UiNavEntry("收藏", "favorites", UiCapability.FAVORITES),
    UiNavEntry("历史", "history", UiCapability.HISTORY),
    UiNavEntry("追更", "follow", UiCapability.FOLLOW),
)

fun visibleNavEntries(caps: Set<UiCapability>): List<UiNavEntry> =
    uiNavEntries().filter { it.requires == null || caps.contains(it.requires) }

fun visibleTabs(caps: Set<UiCapability>): List<UiNavEntry> =
    visibleNavEntries(caps).filter { it.route in setOf("home", "search", "favorites") }

fun capabilityHint(caps: Set<UiCapability>): String {
    // 这里只提示导航/内容入口层面的能力；歌词、收藏写入等属于具体媒体/交互，
    // 不应让漫画详情页出现「该源不支持歌词」这种噪音。
    val hintable = listOf(
        UiCapability.HOME,
        UiCapability.SEARCH,
        UiCapability.FAVORITES,
        UiCapability.LOGIN,
        UiCapability.HISTORY,
        UiCapability.DOWNLOAD,
    )
    val missing = hintable.filterNot { caps.contains(it) }.map { it.label }
    return if (missing.isEmpty()) "" else "该源不支持：" + missing.joinToString("、")
}
