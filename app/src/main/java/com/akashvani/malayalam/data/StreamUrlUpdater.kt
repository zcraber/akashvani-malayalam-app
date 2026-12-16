package com.akashvani.malayalam.data

import org.jsoup.Jsoup
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class ScrapedStation(
    val name: String,
    val streamUrl: String,
    val state: String,
    val language: String,
    val epgUrl: String,
    val epgId: String
)

data class StreamChange(
    val stationId: String,
    val stationName: String,
    val oldUrl: String,
    val newUrl: String
)

data class StreamUpdateResult(
    val stations: List<Station>,
    val scrapedTotal: Int,
    val streamUrlsFound: Int,
    val matchedCount: Int,
    val changes: List<StreamChange>
)

/**
 * Scrapes https://akashvani.gov.in/radio/live.php using the `var channels`
 * JavaScript map and `<li data-channel>` HTML metadata to refresh stream URLs.
 */
object StreamUrlUpdater {
    const val SOURCE_URL = "https://akashvani.gov.in/radio/live.php"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private val CHANNELS_BLOCK_REGEX = Regex(
        """var\s+channels\s*=\s*(\{[\s\S]*?\});"""
    )
    private val CHANNEL_ENTRY_REGEX = Regex(
        """['"](\d+)['"]\s*:\s*\{[^}]*?['"]?live_url['"]?\s*:\s*['"]([^'"]+)['"]"""
    )
    private val NON_ALNUM_REGEX = Regex("""[^a-z0-9]+""")
    private val VARIANT_MARKERS = listOf("real fm", "rainbow", "vividh bharati", "vb")

    @Throws(IOException::class)
    fun fetchHtml(url: String = SOURCE_URL, timeoutMs: Int = 30_000): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", USER_AGENT)
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("HTTP $code while fetching $url")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    fun extractChannelsFromScript(html: String): Map<String, String> {
        val blockMatch = CHANNELS_BLOCK_REGEX.find(html) ?: return emptyMap()
        val block = blockMatch.groupValues[1]
        val result = LinkedHashMap<String, String>()
        for (match in CHANNEL_ENTRY_REGEX.findAll(block)) {
            val id = match.groupValues[1].trim()
            val liveUrl = match.groupValues[2].trim()
            if (id.isNotEmpty() && liveUrl.isNotEmpty()) {
                result[id] = liveUrl
            }
        }
        return result
    }

    fun extractStationsFromHtml(
        html: String,
        streamUrls: Map<String, String>
    ): List<ScrapedStation> {
        val doc = Jsoup.parse(html)
        val stations = mutableListOf<ScrapedStation>()
        for (li in doc.select("li[data-channel]")) {
            val epgId = li.attr("data-channel").trim()
            val name = (li.selectFirst(".station-search .channel-name")
                ?: li.selectFirst(".channel-name"))?.text()?.trim().orEmpty()
            if (name.isEmpty()) continue

            val state = (li.selectFirst(".station-search .channel-state")
                ?: li.selectFirst(".channel-state"))?.text()?.trim().orEmpty()
            val language = (li.selectFirst(".station-search .channel-language")
                ?: li.selectFirst(".channel-language"))?.text()?.trim().orEmpty()

            val rawEpgUrl = li.selectFirst(".epg-button")?.attr("href")?.trim().orEmpty()
            val epgUrl = if (
                rawEpgUrl.startsWith("http://") ||
                rawEpgUrl.startsWith("https://") ||
                rawEpgUrl.startsWith("/")
            ) {
                rawEpgUrl.substringBefore(' ')
            } else {
                ""
            }

            stations += ScrapedStation(
                name = name,
                streamUrl = streamUrls[epgId].orEmpty(),
                state = state,
                language = language,
                epgUrl = epgUrl,
                epgId = epgId
            )
        }
        return stations
    }

    internal fun normalizeName(value: String): String {
        return NON_ALNUM_REGEX.replace(value.lowercase(), " ").trim()
    }

    private fun isAmbiguousVariant(aliasNorm: String, candidateNorm: String): Boolean {
        return VARIANT_MARKERS.any { marker ->
            (marker in candidateNorm) != (marker in aliasNorm)
        }
    }

    fun matchTargetStation(
        target: Station,
        scrapedStations: List<ScrapedStation>
    ): ScrapedStation? {
        val aliases = (listOf(target.name) + target.scrapeAliases)
            .map(::normalizeName)
            .filter { it.isNotEmpty() }

        val candidates = scrapedStations
            .filter {
                it.streamUrl.startsWith("http://") || it.streamUrl.startsWith("https://")
            }
            .map { it to normalizeName(it.name) }

        // Pass 1: exact normalized name/alias match
        for (alias in aliases) {
            val exact = candidates.firstOrNull { (_, candNorm) -> candNorm == alias }
            if (exact != null) return exact.first
        }

        // Pass 2: specific substring fallback guarded against variant cross-matches
        var bestMatch: ScrapedStation? = null
        var bestScore = 0
        for (alias in aliases) {
            for ((station, candNorm) in candidates) {
                if (isAmbiguousVariant(alias, candNorm)) continue
                if (alias in candNorm || candNorm in alias) {
                    if (alias.length > bestScore) {
                        bestScore = alias.length
                        bestMatch = station
                    }
                }
            }
        }
        return bestMatch
    }

    fun applyUpdates(targets: List<Station>, html: String): StreamUpdateResult {
        val streamUrls = extractChannelsFromScript(html)
        val scrapedStations = extractStationsFromHtml(html, streamUrls)
        if (scrapedStations.isEmpty()) {
            throw IllegalStateException(
                "No stations found in source HTML; page structure may have changed."
            )
        }

        var matchedCount = 0
        val changes = mutableListOf<StreamChange>()
        val updatedStations = targets.map { target ->
            val matched = matchTargetStation(target, scrapedStations)
            if (matched == null) {
                target
            } else {
                matchedCount += 1
                val newUrl = matched.streamUrl.trim()
                val oldUrl = target.streamUrl.trim()
                if (newUrl.isNotEmpty() && newUrl != oldUrl) {
                    changes += StreamChange(
                        stationId = target.id,
                        stationName = target.name,
                        oldUrl = oldUrl,
                        newUrl = newUrl
                    )
                }
                target.copy(
                    streamUrl = newUrl.ifEmpty { oldUrl },
                    epgId = matched.epgId.ifEmpty { target.epgId },
                    epgUrl = matched.epgUrl.ifEmpty { target.epgUrl }
                )
            }
        }

        return StreamUpdateResult(
            stations = updatedStations,
            scrapedTotal = scrapedStations.size,
            streamUrlsFound = streamUrls.size,
            matchedCount = matchedCount,
            changes = changes
        )
    }

    @Throws(IOException::class)
    fun fetchAndApply(
        targets: List<Station>,
        sourceUrl: String = SOURCE_URL
    ): StreamUpdateResult {
        val html = fetchHtml(sourceUrl)
        return applyUpdates(targets, html)
    }
}
