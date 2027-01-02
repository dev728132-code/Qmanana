package com.example.youtube

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.YouTubeChannelInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class PickedVideoMetadata(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String
)

sealed interface YouTubeChannelQuery {
    data class ByChannelId(val channelId: String) : YouTubeChannelQuery
    data class ByHandle(val handle: String) : YouTubeChannelQuery
    data class ByUsername(val username: String) : YouTubeChannelQuery
    data class BySearch(val term: String) : YouTubeChannelQuery
}

fun parseYouTubeChannelQuery(raw: String): YouTubeChannelQuery? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return null

    // Strip protocol/query/fragment if the user pasted a full YouTube URL
    val withoutQuery = trimmed.substringBefore('?').substringBefore('#').trimEnd('/')
    val lower = withoutQuery.lowercase()
    if ("youtube.com/" in lower || "youtu.be/" in lower) {
        val path = withoutQuery.substringAfter("youtube.com/", missingDelimiterValue = "")
            .ifBlank { withoutQuery.substringAfter("youtu.be/", missingDelimiterValue = "") }
            .trimStart('/')
        val segments = path.split('/').filter { it.isNotBlank() }
        if (segments.isNotEmpty()) {
            val first = segments[0]
            val second = segments.getOrNull(1)
            when {
                first.startsWith("@") -> return YouTubeChannelQuery.ByHandle(first)
                first.equals("channel", ignoreCase = true) && !second.isNullOrBlank() ->
                    return YouTubeChannelQuery.ByChannelId(second)
                first.equals("user", ignoreCase = true) && !second.isNullOrBlank() ->
                    return YouTubeChannelQuery.ByUsername(second)
                first.equals("c", ignoreCase = true) && !second.isNullOrBlank() ->
                    return YouTubeChannelQuery.BySearch(second)
                first.startsWith("UC") && first.length >= 20 ->
                    return YouTubeChannelQuery.ByChannelId(first)
                else -> return YouTubeChannelQuery.ByHandle("@${first.removePrefix("@")}")
            }
        }
    }

    if (withoutQuery.startsWith("UC") && withoutQuery.length >= 20 && !withoutQuery.contains(' ')) {
        return YouTubeChannelQuery.ByChannelId(withoutQuery)
    }
    if (withoutQuery.startsWith("@")) {
        val handle = withoutQuery.substringBefore('/').replace(" ", "")
        return if (handle.length > 1) YouTubeChannelQuery.ByHandle(handle) else null
    }
    if (withoutQuery.contains(' ')) {
        return YouTubeChannelQuery.BySearch(withoutQuery)
    }
    return YouTubeChannelQuery.ByHandle("@$withoutQuery")
}

class YouTubeApiService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .build()
) {

    suspend fun inspectPickedVideo(context: Context, uri: Uri): PickedVideoMetadata =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri)?.takeIf { it.startsWith("video/") } ?: "video/mp4"
            var displayName = "video.mp4"
            var sizeBytes = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }
            if (sizeBytes <= 0L) {
                sizeBytes = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length.coerceAtLeast(0L) } ?: 0L
            }
            PickedVideoMetadata(
                uri = uri,
                displayName = displayName.take(200),
                sizeBytes = sizeBytes,
                mimeType = mimeType
            )
        }

    suspend fun fetchMyChannel(accessToken: String, connectionMode: String = "Google OAuth"): Result<YouTubeChannelInfo> =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&mine=true")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()

                executeChannelRequest(request, canUpload = true, connectionMode = connectionMode)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchChannelByApiKey(apiKey: String, channelQuery: String): Result<YouTubeChannelInfo> =
        withContext(Dispatchers.IO) {
            try {
                val cleanKey = apiKey.trim()
                val parsed = parseYouTubeChannelQuery(channelQuery)
                if (cleanKey.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Enter your YouTube Data API v3 key first."))
                }
                if (parsed == null) {
                    return@withContext Result.failure(
                        IllegalStateException("Enter your channel URL, @handle, Channel ID (UC...), or channel name.")
                    )
                }
                val encodedKey = java.net.URLEncoder.encode(cleanKey, "UTF-8")

                fun byId(id: String): Result<YouTubeChannelInfo> {
                    val enc = java.net.URLEncoder.encode(id, "UTF-8")
                    val url = "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&id=$enc&key=$encodedKey"
                    return executeChannelRequest(Request.Builder().url(url).get().build(), canUpload = false, connectionMode = "API Key (Read-Only)")
                }

                fun byHandle(handle: String): Result<YouTubeChannelInfo> {
                    val normalized = if (handle.startsWith("@")) handle else "@$handle"
                    val enc = java.net.URLEncoder.encode(normalized, "UTF-8")
                    val url = "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&forHandle=$enc&key=$encodedKey"
                    return executeChannelRequest(Request.Builder().url(url).get().build(), canUpload = false, connectionMode = "API Key (Read-Only)")
                }

                fun byUsername(username: String): Result<YouTubeChannelInfo> {
                    val enc = java.net.URLEncoder.encode(username, "UTF-8")
                    val url = "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&forUsername=$enc&key=$encodedKey"
                    return executeChannelRequest(Request.Builder().url(url).get().build(), canUpload = false, connectionMode = "API Key (Read-Only)")
                }

                fun bySearch(term: String): Result<YouTubeChannelInfo> {
                    val enc = java.net.URLEncoder.encode(term, "UTF-8")
                    val searchUrl = "https://www.googleapis.com/youtube/v3/search?part=snippet&type=channel&maxResults=1&q=$enc&key=$encodedKey"
                    client.newCall(Request.Builder().url(searchUrl).get().build()).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            return Result.failure(IllegalStateException(extractYouTubeError(resp.code, body)))
                        }
                        val items = JSONObject(body).optJSONArray("items")
                        val first = items?.optJSONObject(0)
                        val channelId = first?.optJSONObject("id")?.optString("channelId")
                            ?: first?.optJSONObject("snippet")?.optString("channelId")
                        if (channelId.isNullOrBlank()) {
                            return Result.failure(
                                IllegalStateException("No matching YouTube channel was found. Try pasting your exact @handle or full channel URL.")
                            )
                        }
                        return byId(channelId)
                    }
                }

                fun isNotFoundError(err: Throwable?): Boolean =
                    err?.message?.contains("No matching YouTube channel", ignoreCase = true) == true

                when (parsed) {
                    is YouTubeChannelQuery.ByChannelId -> byId(parsed.channelId)
                    is YouTubeChannelQuery.ByUsername -> {
                        val u = byUsername(parsed.username)
                        if (u.isSuccess || !isNotFoundError(u.exceptionOrNull())) u else bySearch(parsed.username)
                    }
                    is YouTubeChannelQuery.ByHandle -> {
                        val h = byHandle(parsed.handle)
                        if (h.isSuccess || !isNotFoundError(h.exceptionOrNull())) return@withContext h
                        val bare = parsed.handle.removePrefix("@")
                        val u = byUsername(bare)
                        if (u.isSuccess || !isNotFoundError(u.exceptionOrNull())) return@withContext u
                        bySearch(bare)
                    }
                    is YouTubeChannelQuery.BySearch -> bySearch(parsed.term)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun executeChannelRequest(
        request: Request,
        canUpload: Boolean,
        connectionMode: String
    ): Result<YouTubeChannelInfo> {
        client.newCall(request).execute().use { response ->
            val bodyText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return Result.failure(
                    IllegalStateException(extractYouTubeError(response.code, bodyText))
                )
            }
            val root = JSONObject(bodyText)
            val items = root.optJSONArray("items")
            if (items == null || items.length() == 0) {
                return Result.failure(
                    IllegalStateException("No matching YouTube channel was found. Check your @handle or Channel ID.")
                )
            }
            val ch = items.getJSONObject(0)
            val snippet = ch.optJSONObject("snippet")
            val stats = ch.optJSONObject("statistics")
            val thumbs = snippet?.optJSONObject("thumbnails")
            val thumbUrl = thumbs?.optJSONObject("high")?.optString("url")
                ?.takeIf { it.isNotBlank() }
                ?: thumbs?.optJSONObject("default")?.optString("url").orEmpty()
            val hiddenSubs = stats?.optBoolean("hiddenSubscriberCount", true) ?: true
            val subs = if (!hiddenSubs) stats?.optString("subscriberCount")?.takeIf { it.isNotBlank() } else null
            val videos = stats?.optString("videoCount")?.takeIf { it.isNotBlank() }

            return Result.success(
                YouTubeChannelInfo(
                    channelId = ch.optString("id"),
                    title = snippet?.optString("title")?.ifBlank { "YouTube Channel" } ?: "YouTube Channel",
                    handle = snippet?.optString("customUrl").orEmpty(),
                    thumbnailUrl = thumbUrl,
                    subscriberCount = subs,
                    videoCount = videos,
                    canUpload = canUpload,
                    connectionMode = connectionMode
                )
            )
        }
    }

    suspend fun uploadVideoResumable(
        context: Context,
        accessToken: String,
        videoMeta: PickedVideoMetadata,
        title: String,
        description: String,
        tagsCsv: String,
        privacyStatus: String,
        madeForKids: Boolean,
        onProgress: (bytesSent: Long, totalBytes: Long) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val tagList = tagsCsv
                .split(',', '#', '\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(15)

            val metadataJson = JSONObject().apply {
                put("snippet", JSONObject().apply {
                    put("title", title.trim().take(100))
                    put("description", description.trim().take(5000))
                    if (tagList.isNotEmpty()) {
                        put("tags", JSONArray(tagList))
                    }
                    put("categoryId", "22")
                })
                put("status", JSONObject().apply {
                    put("privacyStatus", privacyStatus)
                    put("selfDeclaredMadeForKids", madeForKids)
                })
            }.toString()

            val initReqBuilder = Request.Builder()
                .url("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status")
                .header("Authorization", "Bearer $accessToken")
                .header("X-Upload-Content-Type", videoMeta.mimeType)
                .post(metadataJson.toRequestBody("application/json; charset=UTF-8".toMediaType()))

            if (videoMeta.sizeBytes > 0L) {
                initReqBuilder.header("X-Upload-Content-Length", videoMeta.sizeBytes.toString())
            }

            val uploadUrl: String = client.newCall(initReqBuilder.build()).execute().use { initResp ->
                val initBody = initResp.body?.string().orEmpty()
                if (!initResp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(extractYouTubeError(initResp.code, initBody))
                    )
                }
                initResp.header("Location")
                    ?: return@withContext Result.failure(
                        IllegalStateException("YouTube resumable session did not return an upload Location URL.")
                    )
            }

            val totalBytes = videoMeta.sizeBytes
            val streamingBody = object : RequestBody() {
                override fun contentType() = videoMeta.mimeType.toMediaType()
                override fun contentLength(): Long = if (totalBytes > 0L) totalBytes else -1L

                override fun writeTo(sink: BufferedSink) {
                    val stream = context.contentResolver.openInputStream(videoMeta.uri)
                        ?: throw IOException("Unable to open selected video file.")
                    stream.use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var sent = 0L
                        var lastReported = 0L
                        onProgress(0L, totalBytes)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            sink.write(buffer, 0, read)
                            sent += read
                            if (sent - lastReported >= 128 * 1024 || (totalBytes > 0 && sent >= totalBytes)) {
                                lastReported = sent
                                onProgress(sent, totalBytes)
                            }
                        }
                        onProgress(sent, if (totalBytes > 0) totalBytes else sent)
                    }
                }
            }

            val putReq = Request.Builder()
                .url(uploadUrl)
                .put(streamingBody)
                .build()

            client.newCall(putReq).execute().use { putResp ->
                val respBody = putResp.body?.string().orEmpty()
                if (!putResp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(extractYouTubeError(putResp.code, respBody))
                    )
                }
                val json = JSONObject(respBody)
                val videoId = json.optString("id")
                if (videoId.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Upload finished but YouTube response had no video ID.")
                    )
                }
                Result.success(videoId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractYouTubeError(code: Int, rawBody: String): String {
        val errorObj = runCatching { JSONObject(rawBody).optJSONObject("error") }.getOrNull()
        val parsed = errorObj?.optString("message")?.takeIf { it.isNotBlank() }
        val reason = errorObj?.optJSONArray("errors")?.optJSONObject(0)?.optString("reason").orEmpty()
        return when {
            reason.equals("keyInvalid", ignoreCase = true) ->
                "Invalid YouTube Data API v3 key. Verify you copied the full key from Google Cloud Console."
            reason.equals("accessNotConfigured", ignoreCase = true) ->
                "YouTube Data API v3 is not enabled for this API key's Google Cloud project. Enable it in Cloud Console → APIs & Services."
            reason.equals("quotaExceeded", ignoreCase = true) || code == 429 ->
                "YouTube Data API daily quota exceeded. Try again tomorrow or check quota in Cloud Console."
            code == 401 -> "YouTube authorization expired or was revoked. Reconnect your channel."
            code == 403 && parsed != null -> "YouTube API permission/quota error (403): $parsed"
            parsed != null -> "YouTube API error ($code): $parsed"
            else -> "YouTube request failed (HTTP $code)."
        }
    }
}
