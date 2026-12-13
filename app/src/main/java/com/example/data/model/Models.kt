package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject

data class CountryInfo(
    val name: String,
    val dialCode: String,
    val flag: String,
    val exampleAreaCode: String,
    val timeZoneId: String
)

val SUPPORTED_COUNTRIES = listOf(
    CountryInfo("Brasil", "+55", "BR", "47", "America/Sao_Paulo"),
    CountryInfo("Estados Unidos", "+1", "US", "305", "America/New_York"),
    CountryInfo("Portugal", "+351", "PT", "21", "Europe/Lisbon"),
    CountryInfo("Argentina", "+54", "AR", "11", "America/Argentina/Buenos_Aires"),
    CountryInfo("México", "+52", "MX", "55", "America/Mexico_City"),
    CountryInfo("Espanha", "+34", "ES", "91", "Europe/Madrid"),
    CountryInfo("Reino Unido", "+44", "GB", "20", "Europe/London"),
    CountryInfo("Japão", "+81", "JP", "3", "Asia/Tokyo")
)

fun timeZoneForCountry(dialCode: String?, areaCode: String? = null): String {
    if (dialCode == "+55") {
        return when (areaCode?.trim()) {
            "68", "92", "97", "95", "69" -> "America/Manaus"
            "65", "66", "67" -> "America/Cuiaba"
            else -> "America/Sao_Paulo"
        }
    }
    return SUPPORTED_COUNTRIES.firstOrNull { it.dialCode == dialCode }?.timeZoneId
        ?: java.util.TimeZone.getDefault().id
}

enum class MessageType {
    TEXT,
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT,
    STICKER,
    LOCATION_FIXED,
    LOCATION_LIVE,
    POLL,
    LINK,
    SYSTEM
}

enum class MessageStatus {
    CLOCK,
    SENT_ONE_TICK,
    DELIVERED_TWO_GRAY,
    READ_TWO_BLUE
}

enum class StoryAudienceMode {
    ALL_CONTACTS,
    SELECTED_ONLY,
    EXCLUDE
}

data class PollOption(
    val id: String,
    val text: String,
    val voters: List<String> = emptyList()
)

data class MusicTrack(
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String?,
    val previewUrl: String?,
    val durationMs: Long
)

object JsonListCodec {
    fun decodeStrings(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeStrings(items: List<String>): String {
        val arr = JSONArray()
        items.distinct().forEach { arr.put(it) }
        return arr.toString()
    }

    fun encodeOrderedStrings(items: List<String>): String {
        val seen = linkedSetOf<String>()
        items.filter { it.isNotBlank() }.forEach { seen.add(it) }
        val arr = JSONArray()
        seen.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodePollOptions(json: String?): List<PollOption> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                val votersArr = obj.optJSONArray("voters") ?: JSONArray()
                val voters = List(votersArr.length()) { vIdx -> votersArr.optString(vIdx) }
                PollOption(
                    id = obj.optString("id"),
                    text = obj.optString("text"),
                    voters = voters
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodePollOptions(options: List<PollOption>): String {
        val arr = JSONArray()
        options.forEach { option ->
            val obj = JSONObject()
            obj.put("id", option.id)
            obj.put("text", option.text)
            val votersArr = JSONArray()
            option.voters.distinct().forEach { votersArr.put(it) }
            obj.put("voters", votersArr)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeReactions(json: String?): Map<String, List<String>> {
        if (json.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(json)
            val result = linkedMapOf<String, List<String>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val emoji = keys.next()
                val arr = obj.optJSONArray(emoji) ?: continue
                val users = List(arr.length()) { i -> arr.optString(i) }.filter { it.isNotBlank() }
                if (users.isNotEmpty()) result[emoji] = users
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun encodeReactions(map: Map<String, List<String>>): String {
        val obj = JSONObject()
        map.forEach { (emoji, users) ->
            if (users.isNotEmpty()) {
                val arr = JSONArray()
                users.distinct().forEach { arr.put(it) }
                obj.put(emoji, arr)
            }
        }
        return obj.toString()
    }
}
