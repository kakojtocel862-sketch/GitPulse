package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object FormatUtils {
    private val isoFormatUtc: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private val shortDateRu: SimpleDateFormat
        get() = SimpleDateFormat("d MMM", Locale("ru"))

    private val fullDateRu: SimpleDateFormat
        get() = SimpleDateFormat("d MMM yyyy, HH:mm", Locale("ru"))

    fun formatRelativeTimeRu(isoDate: String?): String {
        if (isoDate.isNullOrBlank()) return ""
        val parsed = runCatching { isoFormatUtc.parse(isoDate) }.getOrNull() ?: return isoDate
        val now = System.currentTimeMillis()
        val diffMs = abs(now - parsed.time)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L

        return when {
            minutes < 1 -> "только что"
            minutes < 60 -> "$minutes мин. назад"
            hours < 24 -> "$hours ч. назад"
            days == 1L -> "вчера"
            days < 7 -> "$days дн. назад"
            else -> shortDateRu.format(parsed)
        }
    }

    fun formatFullDateRu(isoDate: String?): String {
        if (isoDate.isNullOrBlank()) return ""
        val parsed = runCatching { isoFormatUtc.parse(isoDate) }.getOrNull() ?: return isoDate
        return fullDateRu.format(parsed)
    }

    fun shortSha(sha: String): String = sha.take(7)

    fun commitHeadline(message: String): String =
        message.lineSequence().firstOrNull()?.trim().orEmpty()

    fun commitBody(message: String): String =
        message.lineSequence().drop(1).joinToString("\n").trim()

    fun isSafeHttpsUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.startsWith("https://", ignoreCase = true)
    }

    fun normalizeRepoPath(path: String): String {
        val cleaned = path.trim()
            .replace('\\', '/')
            .trimStart('/')
            .replace(Regex("/+"), "/")
        return cleaned
    }

    fun isValidRelativeFilePath(path: String): Boolean {
        val normalized = normalizeRepoPath(path)
        if (normalized.isEmpty()) return false
        if (normalized.startsWith("..") || normalized.contains("/../") || normalized.endsWith("/..")) {
            return false
        }
        return !normalized.contains('\u0000')
    }

    fun isValidBranchName(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.contains("..") || trimmed.startsWith("/") || trimmed.endsWith("/")) return false
        if (trimmed.endsWith(".lock") || trimmed.endsWith(".")) return false
        return Regex("^[A-Za-z0-9._/-]+$").matches(trimmed)
    }

    fun formatTimestamp(millis: Long): String =
        shortDateRu.format(Date(millis))
}
