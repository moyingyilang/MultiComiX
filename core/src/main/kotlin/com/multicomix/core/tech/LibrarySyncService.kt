package com.multicomix.core.tech

/** 一次本地库同步的结果摘要。 */
data class SyncSummary(
    val historyCount: Int,
    val favoriteCount: Int,
    val blockedCount: Int,
    val historyConflicts: Int,
    val favoriteConflicts: Int,
    val remoteExisted: Boolean,
    val deletedHistory: Int = 0,
    val deletedFavorites: Int = 0,
)

/** 本地收藏 / 历史 / 屏蔽的可同步能力。 */
interface LibrarySyncService {
    suspend fun sync(): Result<SyncSummary>
}
