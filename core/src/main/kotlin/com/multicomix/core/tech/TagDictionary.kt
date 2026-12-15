package com.multicomix.core.tech

/** 标签词典元信息。 */
data class TagDictionaryInfo(
    val generatedAt: String,
    val tags: Int,
    val names: Int,
    val commit: String,
    val checkedAt: Long,
)

/**
 * 标签显示词典。只负责「原始标签 → 展示名」，不参与搜索、屏蔽或收藏的 canonical 值。
 * 词典可以按平台不同实现；调用方不关心其存储与更新方式。
 */
interface TagDictionary {
    /** 查不到时原样返回输入。 */
    fun displayName(raw: String): String

    fun infoSnapshot(): TagDictionaryInfo?

    fun isBusy(): Boolean

    /** 启动时的轻量同步；实现可自行决定是否发请求。 */
    suspend fun syncOnLaunch()

    /**
     * 主动刷新词典。
     * @param force true 时忽略节流/已完成状态。
     * @return 是否有更新（或是否成功完成刷新）。
     */
    suspend fun refreshNow(force: Boolean): Result<Boolean>
}
