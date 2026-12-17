package com.multicomix.core.tech

/**
 * 一次下载请求。下载器不关心内容源，只消费 URL 与请求头；
 * 需要取图变换（如切片还原）时由调用方先解析成最终资源再入队。
 */
data class DownloadRequest(
    /** 调用方指定的任务 id；空则实现自行生成。 */
    val id: String = "",
    /** 所属内容 id（分组用，不是源内部 id 的强制格式）。 */
    val groupId: String = "",
    val title: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    /** 文件名提示；为空由实现决定。 */
    val fileName: String? = null,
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
    val request: DownloadRequest,
    val phase: DownloadPhase,
    val progress: Float = 0f,
    val bytes: Long = 0L,
    val totalBytes: Long = 0L,
    val error: String? = null,
    val filePath: String? = null,
    /** 二次转换后的产物（例如标准 zip）。 */
    val convertedPath: String? = null,
)

interface DownloadService {
    fun enqueue(request: DownloadRequest)

    fun cancel(id: String)

    fun retry(id: String)

    fun clearFinished()

    /** 当前全部任务的一次同步快照。 */
    fun snapshot(): List<DownloadState>

    /**
     * 订阅状态变化：注册时立即回调一次当前快照，之后每次变化再回调。
     * 返回值用于取消订阅。
     */
    fun subscribe(listener: (List<DownloadState>) -> Unit): AutoCloseable
}
