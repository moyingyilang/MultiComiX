package com.multicomix.core.content

import com.multicomix.core.model.Paged

/**
 * 可选互动扩展：支持评论读取的源实现这个接口。
 *
 * 不塞进 [ContentSource] 主接口：漫画、音乐、视频都能有评论，但并非每个源都提供；
 * 上层按 `source is CommentSource` 或能力位显隐。
 */
interface CommentSource {
    suspend fun comments(contentId: String, page: Int = 1): Result<Paged<Comment>>
}
