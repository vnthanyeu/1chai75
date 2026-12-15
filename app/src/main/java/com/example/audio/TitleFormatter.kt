package com.example.audio

import kotlin.math.max

object TitleFormatter {
    private val urlRegex = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
    private val hashtagRegex = Regex("#\\S+")
    private val remixTagRegex = Regex("\\[\\s*.*?remix.*?\\s*]", RegexOption.IGNORE_CASE)
    private val fullHdRegex = Regex("\\(\\s*full\\s*hd\\s*\\)", RegexOption.IGNORE_CASE)
    private val whitespaceRegex = Regex("\\s+")

    fun cleanSongTitle(rawTitle: String?): String {
        if (rawTitle.isNullOrBlank()) return ""
        val cleaned = rawTitle
            .replace(urlRegex, "")
            .replace(hashtagRegex, "")
            .substringBefore("//")
            .substringBefore("|")
            .replace(remixTagRegex, "")
            .replace(fullHdRegex, "")
            .replace(whitespaceRegex, " ")
            .trim()
        return (cleaned.ifEmpty { rawTitle }).uppercase()
    }

    fun formatMs(ms: Long): String {
        if (ms <= 0L) return "--:--"
        val totalSec = ms / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "%02d:%02d".format(mins, secs)
    }

    fun formatPlaybackMs(ms: Long): String {
        val safe = max(0L, ms)
        val totalSec = safe / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "%02d:%02d".format(mins, secs)
    }

    fun formatSeconds(seconds: Float): String {
        val safe = max(0, seconds.toInt())
        val mins = safe / 60
        val secs = safe % 60
        return "%d:%02d".format(mins, secs)
    }
}
