package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class PrayerCity(
    val id: String,
    val lokasi: String
)

data class PrayerSchedule(
    val cityId: String,
    val cityName: String,
    val dateLabel: String,
    val imsak: String,
    val subuh: String,
    val terbit: String,
    val dhuha: String,
    val dzuhur: String,
    val ashar: String,
    val maghrib: String,
    val isya: String
)

class PrayerRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val baseUrl = "https://api.myquran.com/v2/sholat"

    suspend fun searchCities(query: String): Result<List<PrayerCity>> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val req = Request.Builder().url("$baseUrl/kota/cari/$encoded").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val arr = json.optJSONArray("data") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        add(PrayerCity(obj.getString("id"), obj.getString("lokasi")))
                    }
                }
            }
        }
    }

    suspend fun fetchSchedule(cityId: String, cityFallbackName: String, date: Date = Date()): Result<PrayerSchedule> =
        withContext(Dispatchers.IO) {
            runCatching {
                val pathDate = SimpleDateFormat("yyyy/MM/dd", Locale.US).format(date)
                val displayDate = SimpleDateFormat("dd MMMM yyyy", Locale.forLanguageTag("id-ID")).format(date)
                val req = Request.Builder().url("$baseUrl/jadwal/$cityId/$pathDate").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val data = json.optJSONObject("data") ?: throw IllegalStateException("Data jadwal kosong")
                    val jadwal = data.getJSONObject("jadwal")
                    PrayerSchedule(
                        cityId = cityId,
                        cityName = toTitleCase(data.optString("lokasi", cityFallbackName)),
                        dateLabel = displayDate,
                        imsak = jadwal.optString("imsak", "--:--"),
                        subuh = jadwal.optString("subuh", "--:--"),
                        terbit = jadwal.optString("terbit", "--:--"),
                        dhuha = jadwal.optString("dhuha", "--:--"),
                        dzuhur = jadwal.optString("dzuhur", "--:--"),
                        ashar = jadwal.optString("ashar", "--:--"),
                        maghrib = jadwal.optString("maghrib", "--:--"),
                        isya = jadwal.optString("isya", "--:--")
                    )
                }
            }
        }

    fun toTitleCase(raw: String): String =
        raw.lowercase(Locale.ROOT).split(" ").joinToString(" ") { part ->
            part.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
        }
}
