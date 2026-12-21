package com.memento.presentation.common

import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** Formats a duration in milliseconds as mm:ss (or h:mm:ss for long recordings). */
fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1_000L)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/** Short timestamp for list rows: "12月17日 12:04". */
fun formatShortDateTime(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val dateTime = Instant.ofEpochMilli(epochMs).atZone(zone)
    return String.format(Locale.CHINA, "%d月%d日 %02d:%02d", dateTime.monthValue, dateTime.dayOfMonth, dateTime.hour, dateTime.minute)
}

/** Full timestamp for the note detail screen: "2026年12月17日 12:04". */
fun formatFullDateTime(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val dateTime = Instant.ofEpochMilli(epochMs).atZone(zone)
    return String.format(Locale.CHINA, "%d年%d月%d日 %02d:%02d", dateTime.year, dateTime.monthValue, dateTime.dayOfMonth, dateTime.hour, dateTime.minute)
}

/** One/two-line list preview: whitespace collapsed, truncated to [maxCharacters]. */
fun notePreview(content: String, maxCharacters: Int = 90): String {
    val normalized = content.trim().replace(Regex("\\s+"), " ")
    if (normalized.length <= maxCharacters) return normalized
    val end = normalized.offsetByCodePoints(0, maxCharacters.coerceAtMost(normalized.codePointCount(0, normalized.length)))
    return normalized.substring(0, end).trimEnd() + "…"
}

/** Keep a match near the front of the two-line preview, including in long recordings. */
internal fun searchPreview(content: String, query: String?): String {
    val needle = query?.trim().orEmpty()
    if (needle.isEmpty()) return notePreview(content)
    val index = content.indexOf(needle, ignoreCase = true)
    if (index <= 0 || content.codePointCount(0, index) <= 18) return notePreview(content)
    val start = content.offsetByCodePoints(index, -8)
    return "…" + notePreview(content.substring(start))
}
