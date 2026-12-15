package com.multicomix.core.tech

/** 更新通道。稳定版与滚动预览版是两条独立的发布线。 */
enum class UpdateChannel {
    STABLE,
    NIGHTLY,
}

/** 发布附件。名称与地址是查找下载入口的必要信息。 */
data class UpdateAsset(
    val name: String,
    val url: String,
    val sizeBytes: Long? = null,
)

/** 一次更新检查的结果。 */
data class UpdateRelease(
    val channel: UpdateChannel,
    val tag: String,
    val notes: String,
    val assets: List<UpdateAsset> = emptyList(),
)

/**
 * 更新检查。这是技术能力，不属于某个内容源；实现可以换网络通道或发布源，
 * 但调用方只依赖这个契约。
 */
interface UpdateService {
    /** 查询某通道的最新发布；`Result.success(null)` 表示发布源没有给出结果。 */
    suspend fun latest(channel: UpdateChannel): Result<UpdateRelease?>
}
