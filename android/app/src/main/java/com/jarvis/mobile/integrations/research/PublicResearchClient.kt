package com.jarvis.mobile.integrations.research

import com.jarvis.mobile.core.model.ChatSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class ResearchResult(
    val summary: String,
    val sources: List<ChatSource> = emptyList()
)

/**
 * Free public REST APIs requiring zero API keys:
 * Open-Meteo (weather), Wikipedia (EN/EL), arXiv (papers), GitHub Search (repositories).
 */
class PublicResearchClient(private val httpClient: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true }

    private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.toString())

    suspend fun getWeather(city: String): ResearchResult = withContext(Dispatchers.IO) {
        val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=${encode(city)}&count=1&format=json"
        val geoBody = executeGet(geoUrl)
        val first = json.parseToJsonElement(geoBody).jsonObject["results"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: return@withContext ResearchResult("No location found for \"$city\".")
        val lat = first["latitude"]?.jsonPrimitive?.content ?: return@withContext ResearchResult("Coordinates unavailable.")
        val lon = first["longitude"]?.jsonPrimitive?.content ?: return@withContext ResearchResult("Coordinates unavailable.")
        val resolvedName = first["name"]?.jsonPrimitive?.content ?: city

        val wxUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,wind_speed_10m&timezone=auto"
        val wxBody = executeGet(wxUrl)
        val current = json.parseToJsonElement(wxBody).jsonObject["current"]?.jsonObject
            ?: return@withContext ResearchResult("Weather data unavailable for $resolvedName.")
        val temp = current["temperature_2m"]?.jsonPrimitive?.content ?: "?"
        val humidity = current["relative_humidity_2m"]?.jsonPrimitive?.content ?: "?"
        val wind = current["wind_speed_10m"]?.jsonPrimitive?.content ?: "?"
        ResearchResult(
            summary = "Current weather in $resolvedName: ${temp}°C, humidity ${humidity}%, wind ${wind} km/h (source: Open-Meteo).",
            sources = listOf(ChatSource("https://open-meteo.com", "Open-Meteo Weather API"))
        )
    }

    suspend fun searchWikipedia(query: String, lang: String = "en"): ResearchResult = withContext(Dispatchers.IO) {
        val code = if (lang == "el") "el" else "en"
        val url = "https://$code.wikipedia.org/w/api.php?action=query&list=search&srsearch=${encode(query)}&utf8=&format=json&srlimit=3"
        val body = executeGet(url)
        val results = json.parseToJsonElement(body).jsonObject["query"]?.jsonObject?.get("search")?.jsonArray.orEmpty()
        if (results.isEmpty()) return@withContext ResearchResult("No Wikipedia articles found for \"$query\".")
        val sources = mutableListOf<ChatSource>()
        val lines = results.mapNotNull { elem ->
            val obj = elem.jsonObject
            val title = obj["title"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val snippet = obj["snippet"]?.jsonPrimitive?.content.orEmpty()
                .replace(Regex("<[^>]+>"), "")
                .replace("&quot;", "\"")
                .trim()
            val pageUrl = "https://$code.wikipedia.org/wiki/${encode(title.replace(' ', '_'))}"
            sources += ChatSource(pageUrl, "Wikipedia · $title")
            "• $title: $snippet"
        }
        ResearchResult(lines.joinToString("\n"), sources)
    }

    suspend fun searchGithub(query: String): ResearchResult = withContext(Dispatchers.IO) {
        val url = "https://api.github.com/search/repositories?q=${encode(query)}&per_page=3"
        val body = executeGet(url)
        val items = json.parseToJsonElement(body).jsonObject["items"]?.jsonArray.orEmpty()
        if (items.isEmpty()) return@withContext ResearchResult("No public GitHub repositories matched \"$query\".")
        val sources = mutableListOf<ChatSource>()
        val lines = items.mapNotNull { elem ->
            val obj = elem.jsonObject
            val fullName = obj["full_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val stars = obj["stargazers_count"]?.jsonPrimitive?.content ?: "0"
            val desc = obj["description"]?.jsonPrimitive?.content ?: "No description"
            val htmlUrl = obj["html_url"]?.jsonPrimitive?.content ?: "https://github.com/$fullName"
            sources += ChatSource(htmlUrl, fullName)
            "• $fullName (★ $stars): $desc"
        }
        ResearchResult(lines.joinToString("\n"), sources)
    }

    suspend fun searchArxiv(query: String): ResearchResult = withContext(Dispatchers.IO) {
        val url = "https://export.arxiv.org/api/query?search_query=all:${encode(query)}&start=0&max_results=3"
        val xml = executeGet(url)
        val entries = Regex("<entry>([\\s\\S]*?)</entry>").findAll(xml).toList()
        if (entries.isEmpty()) return@withContext ResearchResult("No arXiv papers found for \"$query\".")
        val sources = mutableListOf<ChatSource>()
        val lines = entries.mapNotNull { entry ->
            val block = entry.groupValues[1]
            val title = Regex("<title>([\\s\\S]*?)</title>").find(block)?.groupValues?.get(1)?.replace(Regex("\\s+"), " ")?.trim() ?: return@mapNotNull null
            val id = Regex("<id>([\\s\\S]*?)</id>").find(block)?.groupValues?.get(1)?.trim() ?: ""
            if (id.isNotBlank()) sources += ChatSource(id, title)
            "• $title"
        }
        ResearchResult(lines.joinToString("\n"), sources)
    }

    private fun executeGet(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "JarvisMobileAndroid/1.0")
            .build()
        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw IllegalStateException("HTTP ${res.code} from ${req.url.host}")
            return res.body?.string().orEmpty()
        }
    }
}
