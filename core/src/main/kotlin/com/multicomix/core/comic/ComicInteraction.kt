package com.multicomix.core.comic

import com.multicomix.core.content.Content
import com.multicomix.core.model.Paged
import com.multicomix.core.source.Session

/**
 * 漫画互动能力的可选项。
 *
 * 读取评论用通用的 `CommentSource`；这里放写入/回复/点赞以及评分、点赞、追更。
 * 来源差异：JM 有收藏夹/收藏标签/追更/点赞；Pica 有评论回复/点赞/打卡；
 * EH 有评分/评论投票/收藏槽；没有的能力就不实现接口。
 */
interface ComicCommentWriteSource {
    suspend fun sendComment(
        contentId: String,
        text: String,
        replyToCommentId: String? = null,
    ): Result<Unit>

    suspend fun deleteComment(commentId: String): Result<Unit>

    suspend fun likeComment(commentId: String): Result<Unit>
}

interface ComicInteractionSource {
    /** 评分，具体分值范围由源声明（EH 为 1..5）；界面按能力显示。 */
    suspend fun rate(contentId: String, score: Float): Result<Unit>

    suspend fun toggleLike(contentId: String): Result<Unit>

    suspend fun isFollowing(contentId: String): Result<Boolean>
    suspend fun toggleFollow(contentId: String): Result<Unit>
    suspend fun followed(page: Int = 1): Result<Paged<Content>>
}

data class FavoriteFolder(
    val id: String,
    val name: String,
)

interface ComicFavoriteOrganizeSource {
    suspend fun favoriteFolders(): Result<List<FavoriteFolder>>

    /** 收藏标签（JM 的收藏标签体系；其它源可不实现）。 */
    suspend fun favoriteTags(): Result<List<String>>

    suspend fun moveFavorite(contentId: String, folderId: String?): Result<Unit>
    suspend fun setFavoriteTags(contentId: String, tags: List<String>): Result<Unit>
}

/** 删除服务端历史；没有该能力的源不实现（如 EH 的历史只在本机）。 */
interface ComicHistoryEditSource {
    suspend fun deleteHistory(contentId: String): Result<Unit>
}

data class UserProfile(
    val id: String,
    val name: String,
    val avatarUrl: String? = null,
    val email: String? = null,
    val level: Int? = null,
    val exp: Int? = null,
    val slogan: String? = null,
    val extra: Map<String, String> = emptyMap(),
)

data class UserNotification(
    val id: String,
    val title: String,
    val text: String? = null,
    val time: String? = null,
    val read: Boolean = false,
    val extra: Map<String, String> = emptyMap(),
)

interface ComicUserSource {
    suspend fun profile(): Result<UserProfile>
    suspend fun notifications(page: Int = 1): Result<Paged<UserNotification>>
    suspend fun markNotificationRead(id: String, read: Boolean): Result<Unit>
}

/** 注册/找回/改资料/改密码等账号写操作；只读登录在通用 ContentSource 里。 */
interface ComicAccountWriteSource {
    suspend fun register(fields: Map<String, String>): Result<Session>
    suspend fun forgotPassword(account: String): Result<Unit>
    suspend fun updateProfile(fields: Map<String, String>): Result<Unit>
    suspend fun changePassword(oldPassword: String, newPassword: String): Result<Unit>
}

data class CreatorAuthor(
    val id: String,
    val name: String,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
)

data class CreatorWork(
    val id: String,
    val title: String,
    val coverUrl: String? = null,
)

/** 创作者/画师入口（JM 具备；其它源可按需实现）。 */
interface ComicCreatorSource {
    suspend fun creators(page: Int = 1, query: String = ""): Result<Paged<CreatorAuthor>>
    suspend fun creatorWorks(authorId: String, page: Int = 1): Result<Paged<CreatorWork>>
}

/** 签到/打卡。 */
interface ComicCheckInSource {
    suspend fun checkIn(): Result<Unit>
}

data class DownloadPackage(
    val id: String,
    val label: String,
    val size: String? = null,
    val format: String? = null,
)

data class DownloadResource(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val filename: String? = null,
    val mime: String? = null,
)

/**
 * 整部作品的离线包/压缩包下载（EH 的 archive/torrent、JM 的 albumDownload 等）。
 * 逐页图片下载不属于这里：由 [com.multicomix.core.content.ContentSource.mediaRequest] 的结果决定。
 */
interface ComicDownloadSource {
    suspend fun downloadPackages(contentId: String): Result<List<DownloadPackage>>
    suspend fun downloadResource(contentId: String, packageId: String? = null): Result<DownloadResource>
}
