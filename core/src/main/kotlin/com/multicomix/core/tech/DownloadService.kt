package com.multicomix.core.tech

import com.multicomix.core.content.MediaRequest

/**
 * 一次下载任务。请求直接使用内容源的媒体请求，因此来源无关；
 * 下载器负责以 [MediaRequest] 携带的 headers / transform 取到最终文件，不按源名分支。
 */
data class DownloadSpec(
    val id: String,
    val groupId: String,
    val title: String,
    val files: List<MediaRequest>,
    /** 目标目录名或保存位置提示；为空由实现决定。 */
    val destination: String? = null,
)

enum class DownloadPhase {
    QUEUED,
    RUNNING,
    DONE,
    FAILED,
    CANCELED,
    CONVERTING,
}

/** 下载任务的可观察状态。 */
data class DownloadState(
    val spec: DownloadSpec,
    val phase: DownloadPhase,
    val completedFiles: Int,
    val completedBytes: Long,
    val error: String? = null,
    val filePath: String? = null,
)

interface DownloadService {
    fun enqueue(spec: DownloadSpec)

    fun cancel(id: String)

    fun retry(id: String)

    /** 当前全部任务的一次同步快照。 */
    fun snapshot(): List<DownloadState>

    /**
     * 订阅状态变化：注册时立即回调一次当前快照，之后每次变化再回调。
     * 返回值用于取消订阅。
     */
    fun subscribe(listener: (List<DownloadState>) -> Unit): AutoCloseable
}
