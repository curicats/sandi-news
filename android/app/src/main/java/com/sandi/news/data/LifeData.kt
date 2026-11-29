package com.sandi.news.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Weather (Open-Meteo) and official DWD warnings (via Bright Sky) for the chosen German city. Both are free, no key. */
data class Weather(val temp: Double?, val code: Int?, val alert: String?, val alertLevel: String?)

object LifeData {
    suspend fun load(city: City): Weather = withContext(Dispatchers.IO) {
        coroutineScope {
            val w = async {
                runCatching {
                    val j = AppJson.parseToJsonElement(
                        Net.get("https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}&current=temperature_2m,weather_code&timezone=Europe%2FBerlin")
                    ).jsonObject["current"]!!.jsonObject
                    w(j)
                }.getOrNull()
            }
            val a = async {
                runCatching {
                    val arr = AppJson.parseToJsonElement(
                        Net.get("https://api.brightsky.dev/alerts?lat=${city.lat}&lon=${city.lon}")
                    ).jsonObject["alerts"]!!.jsonArray
                    arr.firstOrNull()?.jsonObject?.let { o ->
                        val ev = o["event_de"]?.jsonPrimitive?.contentOrNull ?: o["headline_de"]?.jsonPrimitive?.contentOrNull
                        ev to (o["severity"]?.jsonPrimitive?.contentOrNull ?: "")
                    }
                }.getOrNull()
            }
            val (t, c) = w.await() ?: (null to null)
            val al = a.await()
            Weather(t, c, al?.first, al?.second)
        }
    }

    private fun w(j: JsonObject) = j["temperature_2m"]?.jsonPrimitive?.doubleOrNull to j["weather_code"]?.jsonPrimitive?.intOrNull

    fun describe(code: Int?): String = when (code) {
        null -> ""
        0 -> "晴"
        1, 2 -> "多云"
        3 -> "阴"
        45, 48 -> "雾"
        in 51..57 -> "毛毛雨"
        in 61..67 -> "雨"
        in 71..77 -> "雪"
        in 80..82 -> "阵雨"
        in 85..86 -> "阵雪"
        in 95..99 -> "雷雨"
        else -> ""
    }

    fun alertZh(event: String): String {
        val e = event.uppercase()
        return when {
            "GLÄTTE" in e || "GLATTEIS" in e -> "道路结冰"
            "FROST" in e -> "霜冻"
            "SCHNEE" in e -> "降雪"
            "GEWITTER" in e -> "雷暴"
            "STURM" in e || "ORKAN" in e || "WIND" in e -> "大风"
            "REGEN" in e -> "强降雨"
            "NEBEL" in e -> "大雾"
            "HITZE" in e -> "高温"
            "TAUWETTER" in e -> "融雪"
            else -> event.lowercase().replaceFirstChar { it.uppercase() }
        }
    }
}
