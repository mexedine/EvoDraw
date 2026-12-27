package com.evodraw.app.io

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** A GitHub release of EvoDraw, as reported by the releases API. */
data class AppRelease(
    val tag: String,
    val name: String,
    val htmlUrl: String
)

/**
 * Checks GitHub for a newer EvoDraw release. The JSON parsing and version comparison
 * are pure functions so they are unit-testable on the JVM; only [fetchLatestRelease]
 * touches the network (run it off the main thread).
 */
object EvoUpdateChecker {

    const val LATEST_RELEASE_URL = "https://api.github.com/repos/mexedine/EvoDraw/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/mexedine/EvoDraw/releases"

    /** Parses the `/releases/latest` JSON body. Returns null for malformed/empty input. */
    fun parseRelease(json: String): AppRelease? = runCatching {
        val root = JSONObject(json)
        val tag = root.optString("tag_name").trim()
        if (tag.isEmpty()) {
            null
        } else {
            AppRelease(
                tag = tag,
                name = root.optString("name").ifEmpty { tag },
                htmlUrl = root.optString("html_url").ifEmpty { RELEASES_PAGE_URL }
            )
        }
    }.getOrNull()

    /**
     * Numeric, segment-wise version comparison ("v1.10.2" > "1.9.9").
     * Leading "v" is ignored and non-numeric suffixes ("-beta") are dropped.
     * Returns true when [candidate] is strictly newer than [current].
     */
    fun isNewerVersion(current: String, candidate: String): Boolean {
        val a = versionParts(current)
        val b = versionParts(candidate)
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return y > x
        }
        return false
    }

    private fun versionParts(v: String): List<Int> =
        v.trim().removePrefix("v").removePrefix("V")
            .split('.')
            .mapNotNull { part -> part.takeWhile { it.isDigit() }.toIntOrNull() }

    /**
     * GETs the latest release from the GitHub API. Returns null on any network/parse
     * failure — update checks must never crash or block the app.
     */
    fun fetchLatestRelease(
        url: String = LATEST_RELEASE_URL,
        timeoutMs: Int = 8000
    ): AppRelease? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "EvoDraw-Android")
        }
        conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
            parseRelease(reader.readText())
        }
    }.getOrNull()
}
