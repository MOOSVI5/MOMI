package com.example.util

data class VideoChapter(
    val startMs: Long,
    val timestampLabel: String,
    val title: String
)

object VideoChapterCodec {
    // Matches lines/tokens like "00:00 Intro", "1:25 - Warmup", "01:12:30 Finale"
    private val CHAPTER_LINE_REGEX = Regex(
        """(?:^|[\n\r]|•|\|)\s*(?:(\d{1,2}):)?(\d{1,2}):(\d{2})\s*[-–—:]?\s*([^\n\r•|]{1,48})"""
    )

    fun parseChapters(caption: String?, maxDurationMs: Long = Long.MAX_VALUE): List<VideoChapter> {
        val raw = caption?.trim().orEmpty()
        if (raw.isBlank()) return emptyList()
        val seenMs = mutableSetOf<Long>()
        val result = mutableListOf<VideoChapter>()
        CHAPTER_LINE_REGEX.findAll(raw).forEach { match ->
            val hours = match.groupValues[1].toLongOrNull() ?: 0L
            val mins = match.groupValues[2].toLongOrNull() ?: return@forEach
            val secs = match.groupValues[3].toLongOrNull() ?: return@forEach
            if (secs >= 60L || (hours > 0L && mins >= 60L)) return@forEach
            val totalSeconds = hours * 3600L + mins * 60L + secs
            val startMs = totalSeconds * 1000L
            if (maxDurationMs in 1L..startMs) return@forEach
            val title = match.groupValues[4].trim().trimEnd('.', ',', ';')
            if (title.isBlank()) return@forEach
            if (seenMs.add(startMs)) {
                val label = if (hours > 0L) {
                    "%d:%02d:%02d".format(hours, mins, secs)
                } else {
                    "%d:%02d".format(mins, secs)
                }
                result.add(
                    VideoChapter(
                        startMs = startMs,
                        timestampLabel = label,
                        title = title
                    )
                )
            }
        }
        return result.sortedBy { it.startMs }
    }
}
