package com.nxplayer.app.domain.util

import com.nxplayer.app.domain.model.ExternalSubtitleCue
import java.nio.charset.Charset

/**
 * Parses SRT, WebVTT, and basic ASS/SSA subtitle files into timed cues
 * with selectable character encoding (e.g. UTF-8, UTF-16, Windows-1252, ISO-8859-1).
 * Preserves Bengali, Hindi, and other Indic Unicode text intact.
 */
object SubtitleParser {

    val supportedCharsets: List<Pair<String, String>> = listOf(
        "UTF-8" to "UTF-8 (Recommended — Bengali, Hindi, Unicode)",
        "UTF-16" to "UTF-16",
        "UTF-16LE" to "UTF-16 LE",
        "UTF-16BE" to "UTF-16 BE",
        "windows-1252" to "Windows-1252 (Western)",
        "ISO-8859-1" to "ISO-8859-1 (Latin-1)",
        "windows-1256" to "Windows-1256 (Arabic)"
    )

    fun decodeBytes(bytes: ByteArray, charsetName: String): String {
        val cleanBytes = stripBom(bytes)
        val effectiveCharset = detectBomCharset(bytes)
            ?: runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
        return String(cleanBytes, effectiveCharset)
    }

    private fun detectBomCharset(bytes: ByteArray): Charset? = when {
        bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte() -> Charsets.UTF_8
        bytes.size >= 2 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xFE.toByte() -> Charsets.UTF_16LE
        bytes.size >= 2 &&
            bytes[0] == 0xFE.toByte() &&
            bytes[1] == 0xFF.toByte() -> Charsets.UTF_16BE
        else -> null
    }

    private fun stripBom(bytes: ByteArray): ByteArray = when {
        bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte() -> bytes.copyOfRange(3, bytes.size)
        bytes.size >= 2 &&
            ((bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) ||
                (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte())) -> bytes.copyOfRange(2, bytes.size)
        else -> bytes
    }

    fun parse(content: String, extensionHint: String? = null): List<ExternalSubtitleCue> {
        val normalized = content.replace("\r\n", "\n").replace("\r", "\n")
        val ext = extensionHint?.lowercase()?.trimStart('.')
        return when {
            ext == "ass" || ext == "ssa" || normalized.contains("[Events]", ignoreCase = true) ->
                parseAss(normalized)
            ext == "vtt" || normalized.trimStart().startsWith("WEBVTT", ignoreCase = true) ->
                parseSrtOrVtt(normalized)
            else ->
                parseSrtOrVtt(normalized)
        }.sortedBy { it.startMs }
    }

    private val timeRangeRegex = Regex(
        """(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})"""
    )

    private fun parseSrtOrVtt(text: String): List<ExternalSubtitleCue> {
        val cues = mutableListOf<ExternalSubtitleCue>()
        val blocks = text.split(Regex("""\n{2,}"""))
        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val timeLineIdx = lines.indexOfFirst { timeRangeRegex.containsMatchIn(it) }
            if (timeLineIdx == -1) continue
            val match = timeRangeRegex.find(lines[timeLineIdx]) ?: continue

            val startMs = toMillis(
                hoursStr = match.groupValues[1],
                minutesStr = match.groupValues[2],
                secondsStr = match.groupValues[3],
                millisStr = match.groupValues[4]
            )
            val endMs = toMillis(
                hoursStr = match.groupValues[5],
                minutesStr = match.groupValues[6],
                secondsStr = match.groupValues[7],
                millisStr = match.groupValues[8]
            )
            val rawText = lines.drop(timeLineIdx + 1).joinToString("\n")
            val cleanedText = cleanInlineTags(rawText)
            if (cleanedText.isNotBlank() && endMs > startMs) {
                cues.add(ExternalSubtitleCue(startMs, endMs, cleanedText))
            }
        }
        return cues
    }

    private fun parseAss(text: String): List<ExternalSubtitleCue> {
        val cues = mutableListOf<ExternalSubtitleCue>()
        var inEvents = false
        var startIdx = 1
        var endIdx = 2
        var textIdx = 9

        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.equals("[Events]", ignoreCase = true)) {
                inEvents = true
                continue
            }
            if (line.startsWith("[") && line.endsWith("]")) {
                inEvents = false
                continue
            }
            if (!inEvents) continue
            if (line.startsWith("Format:", ignoreCase = true)) {
                val cols = line.substringAfter(":").split(",").map { it.trim().lowercase() }
                startIdx = cols.indexOf("start").takeIf { it >= 0 } ?: 1
                endIdx = cols.indexOf("end").takeIf { it >= 0 } ?: 2
                textIdx = cols.indexOf("text").takeIf { it >= 0 } ?: (cols.size - 1)
                continue
            }
            if (line.startsWith("Dialogue:", ignoreCase = true)) {
                val payload = line.substringAfter(":")
                val parts = payload.split(",", limit = textIdx + 1)
                if (parts.size <= textIdx) continue
                val startMs = parseAssTimestamp(parts[startIdx].trim()) ?: continue
                val endMs = parseAssTimestamp(parts[endIdx].trim()) ?: continue
                val rawText = parts[textIdx]
                    .replace("\\N", "\n")
                    .replace("\\n", "\n")
                    .replace("\\h", " ")
                val cleaned = cleanInlineTags(rawText)
                if (cleaned.isNotBlank() && endMs > startMs) {
                    cues.add(ExternalSubtitleCue(startMs, endMs, cleaned))
                }
            }
        }
        return cues
    }

    private fun parseAssTimestamp(ts: String): Long? {
        val parts = ts.split(":")
        if (parts.size != 3) return null
        val h = parts[0].toLongOrNull() ?: return null
        val m = parts[1].toLongOrNull() ?: return null
        val secParts = parts[2].split(".")
        val s = secParts[0].toLongOrNull() ?: return null
        val centi = secParts.getOrNull(1)?.padEnd(2, '0')?.take(2)?.toLongOrNull() ?: 0L
        return h * 3_600_000L + m * 60_000L + s * 1_000L + centi * 10L
    }

    private fun toMillis(
        hoursStr: String,
        minutesStr: String,
        secondsStr: String,
        millisStr: String
    ): Long {
        val h = hoursStr.trimEnd(':').toLongOrNull() ?: 0L
        val m = minutesStr.toLongOrNull() ?: 0L
        val s = secondsStr.toLongOrNull() ?: 0L
        val ms = millisStr.toLongOrNull() ?: 0L
        return h * 3_600_000L + m * 60_000L + s * 1_000L + ms
    }

    private fun cleanInlineTags(input: String): String {
        return input
            .replace(Regex("""\{[^}]*\}"""), "") // ASS override tags
            .replace(Regex("""<[^>]*>"""), "")   // HTML/VTT tags
            .trim()
    }

    fun findActiveCue(
        cues: List<ExternalSubtitleCue>,
        positionMs: Long,
        delayMs: Long
    ): ExternalSubtitleCue? {
        if (cues.isEmpty()) return null
        val adjusted = positionMs - delayMs
        return cues.firstOrNull { adjusted in it.startMs..it.endMs }
    }
}
