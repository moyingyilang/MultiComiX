package com.multicomix.android.ui.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.multicomix.uicore.model.UiMedia
import com.multicomix.uicore.model.UiMediaKind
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
    private val client = OkHttpClient()
    private val cache = mutableMapOf<String, ImageBitmap>()

    suspend fun load(media: UiMedia, cacheKey: String = media.url): ImageBitmap? {
        if (media.kind != UiMediaKind.IMAGE) return null
        cache[cacheKey]?.let { return it }
        val raw = withContext(Dispatchers.IO) {
            runCatching {
                val builder = Request.Builder().url(media.url)
                media.headers.forEach { (name, value) -> builder.header(name, value) }
                client.newCall(builder.build()).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val bytes = response.body?.bytes() ?: return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }.getOrNull()
        } ?: return null

        val out = media.transform?.let { transform ->
            runCatching {
                val width = raw.width
                val height = raw.height
                val pixels = IntArray(width * height)
                raw.getPixels(pixels, 0, width, 0, 0, width, height)
                val transformed = transform.apply(pixels, width, height)
                Bitmap.createBitmap(transformed, width, height, Bitmap.Config.ARGB_8888)
            }.getOrDefault(raw)
        } ?: raw

        val image = out.asImageBitmap()
        cache[cacheKey] = image
        return image
    }

    fun clear() {
        cache.clear()
    }

    /** 该缓存键当前是否已在内存缓存里（供自学习采样判断命中）。 */
    fun isCached(cacheKey: String): Boolean = cache.containsKey(cacheKey)
}
