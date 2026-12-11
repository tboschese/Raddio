package app.raddio.core.util

import java.util.Locale

data class TrackCredit(val artist: String?, val title: String) {
    val line: String get() = if (artist.isNullOrBlank()) title else "$artist — $title"
}

private val blockedCredit = setOf(
    "unknown", "null", "n/a", "na", "none", "stream", "streaming", "icy",
    "untitled", "test", "advertisement", "commercial", "ad", "ads",
    "offline", "silence", "unavailable", "no title", "not available",
)

fun trackCredit(artist: String?, title: String?, stationName: String): TrackCredit? {
    val rawTitle = squashCredit(title) ?: return null
    if (sameCredit(rawTitle, stationName)) return null
    val split = rawTitle.split(Regex("\\s+[-–—]\\s+"), limit = 2)
    if (split.size == 2) {
        val left = split[0]
        val right = split[1]
        if (!credibleCredit(left) || !credibleCredit(right)) return null
        if (sameCredit(left, stationName) || sameCredit(right, stationName)) return null
        return TrackCredit(left, right)
    }
    val rawArtist = squashCredit(artist)?.takeIf { credibleCredit(it) && !sameCredit(it, stationName) && !sameCredit(it, rawTitle) }
    if (rawArtist != null && credibleCredit(rawTitle)) return TrackCredit(rawArtist, rawTitle)
    if (rawTitle.length >= 8 && credibleCredit(rawTitle)) return TrackCredit(null, rawTitle)
    return null
}

private fun squashCredit(value: String?): String? {
    if (value == null) return null
    if (value.any { it.code < 32 }) return null
    val cleaned = value.replace(Regex("\\s+"), " ").trim()
    return cleaned.ifEmpty { null }
}

private fun credibleCredit(value: String): Boolean {
    if (value.length !in 2..120) return false
    if (value.count { it.isLetter() } < 2) return false
    if (value.count { it.isLetter() } * 2 < value.length) return false
    val key = value.lowercase(Locale.ROOT)
    if (key in blockedCredit) return false
    if ("://" in value || key.startsWith("www.")) return false
    return true
}

private fun sameCredit(value: String, other: String): Boolean = normalize(value) == normalize(other)
