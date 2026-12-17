package com.multicomix.android.data

import com.multicomix.core.tech.UpdateAsset
import com.multicomix.core.tech.UpdateChannel
import com.multicomix.core.tech.UpdateRelease
import com.multicomix.core.tech.UpdateService
import com.multicomix.jm.data.UpdateCheck
import com.multicomix.jm.data.UpdateSources
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * GitHub Releases 的更新检查实现。
 *
 * 仓库、通道与镜像源都是构造参数；真正通用的能力（通道、发布、附件）在
 * [UpdateService] 契约里，这里不绑定某个内容源，也不依赖 JMNeXt 的发布命名。
 */
class GitHubUpdateService(
    private val client: OkHttpClient,
    private val repo: String,
    private val sourceId: () -> String = { UpdateSources.AUTO },
) : UpdateService {

    override suspend fun latest(channel: UpdateChannel): Result<UpdateRelease?> =
        withContext(Dispatchers.IO) {
            runCatching { fetch(channel) }
        }

    private fun fetch(channel: UpdateChannel): UpdateRelease? {
        val candidates = when (channel) {
            UpdateChannel.STABLE -> UpdateSources.apiCandidates(repo, sourceId())
            UpdateChannel.NIGHTLY ->
                UpdateSources.apiCandidatesForTag(repo, UpdateCheck.NIGHTLY_TAG, sourceId())
        }
        val http = client.newBuilder()
            .callTimeout(8, TimeUnit.SECONDS)
            .build()
        for (url in candidates) {
            val got = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val obj = Json.parseToJsonElement(resp.body.string()).jsonObject
                    parseRelease(obj, channel)
                }
            }.getOrNull()
            if (got != null) return got
        }
        return null
    }

    private fun parseRelease(obj: JsonObject, channel: UpdateChannel): UpdateRelease? {
        val rawTag = obj["tag_name"]?.jsonPrimitive?.contentOrNull ?: return null
        val notes = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val assets = (obj["assets"] as? JsonArray).orEmpty().mapNotNull { element ->
            val a = element as? JsonObject ?: return@mapNotNull null
            val name = a["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val url = a["browser_download_url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            UpdateAsset(
                name = name,
                url = url,
                sizeBytes = a["size"]?.jsonPrimitive?.longOrNull,
            )
        }
        val tag = when (channel) {
            UpdateChannel.STABLE -> rawTag
            UpdateChannel.NIGHTLY ->
                assets.asSequence().mapNotNull { UpdateCheck.extractNightly(it.name) }.firstOrNull()
                    ?: UpdateCheck.extractNightly(notes)
                    ?: rawTag
        }
        return UpdateRelease(
            channel = channel,
            tag = tag,
            notes = notes,
            assets = assets,
        )
    }
}
