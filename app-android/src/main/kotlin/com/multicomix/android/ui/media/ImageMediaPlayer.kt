package com.multicomix.android.ui.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.multicomix.uicore.model.UiMedia
import com.multicomix.uicore.model.UiMediaKind
import com.multicomix.uicore.model.UiBandedPixelTransform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 底层被调用层的图片播放/加载器。
 *
 * 输入只有中转层定义好的 [UiMedia]（URL、请求头、像素变换）：
 * 这里负责下载、解码、应用变换与缓存，不认识任何图源，也不读 PageRef.extra。
 */
object ImageMediaPlayer {
    /** 一次加载的结果：位图、是否命中内存缓存、本次下载字节数（命中缓存为 0）。 */
    data class Result(val bitmap: ImageBitmap, val hitCache: Boolean, val bytes: Long)

    private data class CacheEntry(val bitmap: ImageBitmap, val bytes: Long)

    private val client = OkHttpClient()
    private val cache = mutableMapOf<String, CacheEntry>()

    suspend fun load(media: UiMedia, cacheKey: String = media.url): ImageBitmap? =
        loadDetailed(media, cacheKey)?.bitmap

    suspend fun loadDetailed(media: UiMedia, cacheKey: String = media.url): Result? {
        if (media.kind != UiMediaKind.IMAGE) return null
        cache[cacheKey]?.let { return Result(it.bitmap, hitCache = true, bytes = 0L) }
        val downloaded = withContext(Dispatchers.IO) {
            runCatching {
                val builder = Request.Builder().url(media.url)
                media.headers.forEach { (name, value) -> builder.header(name, value) }
                client.newCall(builder.build()).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val bytes = response.body?.bytes() ?: return@use null
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@use null
                    bitmap to bytes.size.toLong()
                }
            }.getOrNull()
        } ?: return null
        val raw = downloaded.first
        val downloadedBytes = downloaded.second

        val out = media.transform?.let { transform ->
            runCatching {
                val width = raw.width
                val height = raw.height
                val banded = transform as? UiBandedPixelTransform
                if (banded != null) {
                    val bands = banded.bands(width, height)
                    if (bands.isEmpty()) {
                        raw
                    } else {
                        // 条带流式：只保留源图 + 目标图 + 一条带的缓冲，避免整页三份 ARGB。
                        val dst = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val maxRows = bands.maxOf { it.height }
                        val rowBuf = IntArray(width * maxRows)
                        for (b in bands) {
                            raw.getPixels(rowBuf, 0, width, 0, b.srcY, width, b.height)
                            dst.setPixels(rowBuf, 0, width, 0, b.dstY, width, b.height)
                        }
                        raw.recycle()
                        dst
                    }
                } else {
                    val pixels = IntArray(width * height)
                    raw.getPixels(pixels, 0, width, 0, 0, width, height)
                    val transformed = transform.apply(pixels, width, height)
                    val dst = Bitmap.createBitmap(transformed, width, height, Bitmap.Config.ARGB_8888)
                    raw.recycle()
                    dst
                }
            }.getOrDefault(raw)
        } ?: raw

        val image = out.asImageBitmap()
        cache[cacheKey] = CacheEntry(image, downloadedBytes)
        return Result(image, hitCache = false, bytes = downloadedBytes)
    }

    fun clear() {
        cache.clear()
    }

    /** 该缓存键当前是否已在内存缓存里（供自学习采样判断命中）。 */
    fun isCached(cacheKey: String): Boolean = cache.containsKey(cacheKey)
}
