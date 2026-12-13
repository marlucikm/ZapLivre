package com.example.data

import android.net.Uri
import com.example.data.model.MusicTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class MusicSearchRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun searchSongs(query: String): Result<List<MusicTrack>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext Result.success(emptyList())

        return@withContext try {
            val encoded = Uri.encode(trimmed)
            val url = "https://itunes.apple.com/search?term=$encoded&entity=song&limit=25"
            val request = Request.Builder().url(url).get().build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Erro ao buscar músicas (${response.code})"))
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val results = json.optJSONArray("results") ?: return@withContext Result.success(emptyList())
                val list = mutableListOf<MusicTrack>()
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val trackId = item.optLong("trackId").toString()
                    val title = item.optString("trackName").takeIf { it.isNotBlank() } ?: continue
                    val artist = item.optString("artistName").ifBlank { "Artista desconhecido" }
                    val album = item.optString("collectionName")
                    val artwork = item.optString("artworkUrl100").takeIf { it.startsWith("https://") }
                    val preview = item.optString("previewUrl").takeIf { it.startsWith("https://") }
                    val durationMs = item.optLong("trackTimeMillis", 30_000L)
                    list.add(
                        MusicTrack(
                            trackId = trackId,
                            title = title,
                            artist = artist,
                            album = album,
                            artworkUrl = artwork,
                            previewUrl = preview,
                            durationMs = durationMs
                        )
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
