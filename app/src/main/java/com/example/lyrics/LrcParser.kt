package com.example.lyrics

import android.content.Context
import android.net.Uri
import com.example.model.LyricLine
import com.example.model.ParsedLyrics
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

object LrcParser {

    private val TIME_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_TAG_REGEX = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val META_TAG_REGEX = Regex("""^\[(ti|ar|al|by|re|ve|length|id):.*]$""", RegexOption.IGNORE_CASE)

    fun parse(rawInput: String, manualOffsetMs: Long = 0L): ParsedLyrics {
        val cleaned = rawInput.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) {
            return ParsedLyrics(emptyList(), manualOffsetMs, false, "")
        }

        var fileOffsetMs = 0L
        val rawEntries = mutableListOf<Pair<Long, String>>()
        val plainLines = mutableListOf<String>()

        cleaned.lines().forEach { lineRaw ->
            val line = lineRaw.trim()
            if (line.isEmpty()) return@forEach

            val offsetMatch = OFFSET_TAG_REGEX.find(line)
            if (offsetMatch != null) {
                fileOffsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }

            if (META_TAG_REGEX.matches(line)) return@forEach

            val matches = TIME_TAG_REGEX.findAll(line).toList()
            if (matches.isNotEmpty()) {
                val lyricText = line.replace(TIME_TAG_REGEX, "").trim()
                if (lyricText.isNotEmpty()) {
                    matches.forEach { match ->
                        val min = match.groupValues[1].toLongOrNull() ?: 0L
                        val sec = match.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = match.groupValues[3]
                        val millis = when (fracStr.length) {
                            0 -> 0L
                            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            else -> fracStr.take(3).toLongOrNull() ?: 0L
                        }
                        val totalMs = min * 60_000L + sec * 1_000L + millis
                        rawEntries.add(totalMs to lyricText)
                    }
                }
            } else {
                plainLines.add(line)
            }
        }

        if (rawEntries.isEmpty()) {
            val fallback = plainLines.mapIndexed { idx, txt ->
                LyricLine(timeMs = idx * 1000L, text = txt)
            }
            return ParsedLyrics(
                lines = fallback,
                offsetMs = manualOffsetMs,
                isSynced = false,
                rawText = cleaned
            )
        }

        val sorted = rawEntries.sortedBy { it.first }
        // Merge duplicate / near-identical timestamps (within 60ms) as original + translation
        val merged = mutableListOf<LyricLine>()
        for ((timeMs, text) in sorted) {
            val prev = merged.lastOrNull()
            if (prev != null && kotlin.math.abs(prev.timeMs - timeMs) <= 60L && prev.translation == null && prev.text != text) {
                merged[merged.lastIndex] = prev.copy(translation = text)
            } else {
                merged.add(LyricLine(timeMs = timeMs, text = text))
            }
        }

        return ParsedLyrics(
            lines = merged,
            offsetMs = fileOffsetMs + manualOffsetMs,
            isSynced = true,
            rawText = cleaned
        )
    }

    fun findActiveIndex(lines: List<LyricLine>, positionMs: Long, offsetMs: Long = 0L): Int {
        if (lines.isEmpty()) return -1
        val effectivePos = positionMs + offsetMs
        if (effectivePos < lines.first().timeMs) return 0

        var low = 0
        var high = lines.lastIndex
        var result = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= effectivePos) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    fun decodeBytesSmart(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        // UTF-8 BOM
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        // UTF-16 BOM
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, Charsets.UTF_16BE)
        }
        // Try strict UTF-8 first
        return try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            // Fall back to GB18030 / GBK for Chinese LRC files
            val charset = runCatching { Charset.forName("GB18030") }
                .getOrElse { runCatching { Charset.forName("GBK") }.getOrDefault(Charsets.UTF_8) }
            String(bytes, charset)
        }
    }

    fun readLrcFromUri(context: Context, uriString: String): String? {
        return runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                if (bytes.size > 2 * 1024 * 1024) return null
                decodeBytesSmart(bytes)
            }
        }.getOrNull()
    }

    /**
     * Lightweight pure-Kotlin extraction of embedded lyrics from FLAC Vorbis comments or ID3v2 USLT frames.
     * Reads at most the first 512KB of headers so it is fast even for large lossless files.
     */
    fun extractEmbeddedLyrics(context: Context, mediaUriString: String): String? {
        return runCatching {
            val uri = Uri.parse(mediaUriString)
            val header = context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(512 * 1024)
                val read = stream.read(buffer)
                if (read <= 0) return null
                if (read < buffer.size) buffer.copyOf(read) else buffer
            } ?: return null

            // Check FLAC magic "fLaC"
            if (header.size > 4 && header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() &&
                header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte()
            ) {
                extractFlacVorbisLyrics(header)?.let { return it }
            }

            // Check ID3v2 header "ID3"
            if (header.size > 10 && header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() &&
                header[2] == '3'.code.toByte()
            ) {
                extractId3UsltLyrics(header)?.let { return it }
            }

            // Check MP4/M4A ©lyr atom (0xA9 'l' 'y' 'r')
            extractMp4LyricsAtom(header)?.let { return it }

            null
        }.getOrNull()
    }

    private fun extractMp4LyricsAtom(bytes: ByteArray): String? {
        val marker = byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte())
        for (i in 0 until bytes.size - 24) {
            if (bytes[i] == marker[0] && bytes[i + 1] == marker[1] &&
                bytes[i + 2] == marker[2] && bytes[i + 3] == marker[3]
            ) {
                // Next sub-atom should be 'data' at i+8..i+11, length at i+4..i+7
                val dataAtomSize = ((bytes[i + 4].toInt() and 0xFF) shl 24) or
                    ((bytes[i + 5].toInt() and 0xFF) shl 16) or
                    ((bytes[i + 6].toInt() and 0xFF) shl 8) or
                    (bytes[i + 7].toInt() and 0xFF)
                val isData = bytes[i + 8] == 'd'.code.toByte() &&
                    bytes[i + 9] == 'a'.code.toByte() &&
                    bytes[i + 10] == 't'.code.toByte() &&
                    bytes[i + 11] == 'a'.code.toByte()
                if (isData && dataAtomSize > 16) {
                    val textStart = i + 20
                    val textLen = (dataAtomSize - 16).coerceAtMost(bytes.size - textStart)
                    if (textLen > 0) {
                        val txt = String(bytes, textStart, textLen, Charsets.UTF_8).trim()
                        if (txt.isNotEmpty()) return txt
                    }
                }
            }
        }
        return null
    }

    private fun extractFlacVorbisLyrics(bytes: ByteArray): String? {
        var pos = 4
        while (pos + 4 <= bytes.size) {
            val headerByte = bytes[pos].toInt() and 0xFF
            val isLast = (headerByte and 0x80) != 0
            val blockType = headerByte and 0x7F
            val length = ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
                ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                (bytes[pos + 3].toInt() and 0xFF)
            pos += 4
            if (pos + length > bytes.size) break
            if (blockType == 4) { // VORBIS_COMMENT
                return parseVorbisCommentBlock(bytes, pos, length)
            }
            pos += length
            if (isLast) break
        }
        return null
    }

    private fun parseVorbisCommentBlock(bytes: ByteArray, start: Int, length: Int): String? {
        var offset = start
        val end = start + length
        if (offset + 4 > end) return null
        val vendorLen = readIntLE(bytes, offset)
        offset += 4 + vendorLen
        if (offset + 4 > end) return null
        val commentCount = readIntLE(bytes, offset)
        offset += 4
        for (i in 0 until commentCount) {
            if (offset + 4 > end) break
            val commentLen = readIntLE(bytes, offset)
            offset += 4
            if (commentLen < 0 || offset + commentLen > end) break
            val comment = String(bytes, offset, commentLen, Charsets.UTF_8)
            offset += commentLen
            val eqIdx = comment.indexOf('=')
            if (eqIdx > 0) {
                val key = comment.substring(0, eqIdx).uppercase()
                if (key == "LYRICS" || key == "UNSYNCEDLYRICS" || key == "SYNCEDLYRICS") {
                    val value = comment.substring(eqIdx + 1).trim()
                    if (value.isNotEmpty()) return value
                }
            }
        }
        return null
    }

    private fun extractId3UsltLyrics(bytes: ByteArray): String? {
        val versionMajor = bytes[3].toInt() and 0xFF
        val tagSize = ((bytes[6].toInt() and 0x7F) shl 21) or
            ((bytes[7].toInt() and 0x7F) shl 14) or
            ((bytes[8].toInt() and 0x7F) shl 7) or
            (bytes[9].toInt() and 0x7F)
        val end = minOf(bytes.size, 10 + tagSize)
        var pos = 10
        while (pos + 10 <= end) {
            val frameId = String(bytes, pos, 4, Charsets.ISO_8859_1)
            if (frameId.all { it == '\u0000' }) break
            val frameSize = if (versionMajor == 4) {
                ((bytes[pos + 4].toInt() and 0x7F) shl 21) or
                    ((bytes[pos + 5].toInt() and 0x7F) shl 14) or
                    ((bytes[pos + 6].toInt() and 0x7F) shl 7) or
                    (bytes[pos + 7].toInt() and 0x7F)
            } else {
                ((bytes[pos + 4].toInt() and 0xFF) shl 24) or
                    ((bytes[pos + 5].toInt() and 0xFF) shl 16) or
                    ((bytes[pos + 6].toInt() and 0xFF) shl 8) or
                    (bytes[pos + 7].toInt() and 0xFF)
            }
            pos += 10
            if (frameSize <= 0 || pos + frameSize > end) break
            if (frameId == "USLT" && frameSize > 5) {
                val encoding = bytes[pos].toInt() and 0xFF
                var cursor = pos + 4 // skip encoding(1) + language(3)
                val frameEnd = pos + frameSize
                // skip content descriptor null terminator
                if (encoding == 1 || encoding == 2) {
                    while (cursor + 1 < frameEnd && !(bytes[cursor] == 0.toByte() && bytes[cursor + 1] == 0.toByte())) {
                        cursor += 2
                    }
                    cursor += 2
                } else {
                    while (cursor < frameEnd && bytes[cursor] != 0.toByte()) {
                        cursor += 1
                    }
                    cursor += 1
                }
                if (cursor < frameEnd) {
                    val slice = bytes.copyOfRange(cursor, frameEnd)
                    val text = when (encoding) {
                        1 -> String(slice, Charsets.UTF_16)
                        2 -> String(slice, Charsets.UTF_16BE)
                        3 -> String(slice, Charsets.UTF_8)
                        else -> decodeBytesSmart(slice)
                    }.trim('\u0000', ' ', '\n', '\r')
                    if (text.isNotEmpty()) return text
                }
            }
            pos += frameSize
        }
        return null
    }

    private fun readIntLE(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }
}
