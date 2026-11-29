package com.sandi.news.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val AppJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
}

@Serializable
data class NewsData(
    val version: Int = 1,
    val generated: Long = 0,
    val method: String = "",
    val regions: Map<String, List<Cluster>> = emptyMap(),
    val life: Life? = null,
    val sources: List<SourceHealth> = emptyList(),
)

/** One event: all reports from different outlets about the same thing. */
@Serializable
data class Cluster(
    val id: String,
    val region: String,
    val level: String,          // ok / multi / single / factcheck
    val category: String = "社会",
    val title: String,
    val lang: String,
    @SerialName("title_zh") val titleZh: String? = null,
    val summary: String = "",
    val image: String? = null,
    val first: Long = 0,
    val latest: Long = 0,
    val owners: Int = 1,
    val score: Double = 0.0,
    val sources: List<SourceRef> = emptyList(),
)

@Serializable
data class SourceRef(
    val id: String,
    val name: String,
    val tier: String,
    val bloc: String,
    val lang: String,
    val title: String,
    val url: String,
    val ts: Long,
)

@Serializable
data class Life(
    @SerialName("rail_strike") val railStrike: RailStrike? = null,
    val rate: Rate? = null,
)

@Serializable
data class RailStrike(val cluster: String, val title: String, val level: String)

@Serializable
data class Rate(@SerialName("eur_cny") val eurCny: Double, val date: String, val source: String = "")

@Serializable
data class SourceHealth(
    val id: String,
    val name: String,
    val region: String,
    val tier: String,
    val count: Int,
    val error: String? = null,
)

@Serializable
data class WidgetItem(val region: String, val title: String, val level: String, val id: String)

@Serializable
data class WidgetData(val updated: Long, val items: List<WidgetItem>)

enum class Origin { None, Network, Cache, Snapshot }

object Labels {
    val regionName = mapOf("cn" to "中国", "gl" to "全球", "de" to "德国")
    val regionFull = mapOf("cn" to "中国内地", "gl" to "全球", "de" to "德国 · 欧洲")
    val level = mapOf("ok" to "已证实", "multi" to "多源报道", "single" to "单一来源", "factcheck" to "事实核查")
    val tier = mapOf(
        "wire" to "通讯社", "public" to "公共广播", "paper" to "报刊", "market" to "市场化媒体",
        "state" to "官方媒体", "intl" to "国际媒体", "factcheck" to "事实核查",
    )

    fun group(bloc: String) = when (bloc) {
        "cn_state", "cn_market" -> "中国媒体"
        "de_public", "de_private" -> "德国媒体"
        "factcheck" -> "事实核查"
        else -> "国际媒体"
    }
}
