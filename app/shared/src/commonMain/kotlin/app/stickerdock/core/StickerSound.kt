package app.stickerdock.core

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The two kinds of sound file WhatsApp takes with a sticker. Opus is the one that works the same on both phones. */
enum class SoundFormat(val extension: String, val mime: String) { OPUS("opus", "audio/ogg"), M4A("m4a", "audio/mp4") }

data class SoundInfo(val format: SoundFormat, val durationMs: Int)

/**
 * WhatsApp's rules for the sound of a sticker (github.com/WhatsApp/stickers, "Sticker sounds", open to all sticker apps since
 * 10 Dec 2026). One bad sound makes WhatsApp refuse the whole pack, so nothing is stored that fails here.
 */
object SoundRules {
    const val MAX_BYTES = 256 * 1024
    const val MAX_MS = 10_000
    /** Longest sound the app makes: a little under the limit, because the encoder adds a few milliseconds. */
    const val MAKE_MS = 9_900
    const val RATE = 48_000
    /** The first WhatsApp versions that play sounds of other apps' stickers. Older ones add the pack without them. */
    const val ANDROID_SINCE = "2.26.48.10"
    const val IOS_SINCE = "2.26.48.23"

    /** What [bytes] are, or null when WhatsApp could not read them as a sound. */
    fun inspect(bytes: ByteArray): SoundInfo? = when {
        OggOpus.isOggOpus(bytes) -> OggOpus.durationMs(bytes)?.let { SoundInfo(SoundFormat.OPUS, it) }
        Mp4Sound.isMp4(bytes) -> Mp4Sound.durationMs(bytes)?.let { SoundInfo(SoundFormat.M4A, it) }
        else -> null
    }

    /** A sentence for the person, or null when WhatsApp takes the sound. */
    fun problem(bytes: ByteArray): String? {
        if (bytes.size > MAX_BYTES) return "The sound is too large: ${bytes.size / 1024} KB (limit ${MAX_BYTES / 1024} KB)"
        val info = inspect(bytes) ?: return "This isn't a sound WhatsApp can play"
        return if (info.durationMs > MAX_MS) "The sound must be 10 seconds or shorter" else null
    }

    /** Whether WhatsApp [version] ("2.26.48.10") plays sticker sounds; null when the version can't be read. */
    fun plays(version: String?, since: String = ANDROID_SINCE): Boolean? {
        val have = version?.split('.')?.map { it.toIntOrNull() ?: return null }?.takeIf { it.size >= 3 } ?: return null
        val need = since.split('.').map { it.toInt() }
        for (i in need.indices) {
            val difference = have.getOrElse(i) { 0 } - need[i]
            if (difference != 0) return difference > 0
        }
        return true
    }
}

/** Ogg Opus files: written from an encoder's packets, and checked as strictly as WhatsApp for iPhone does. */
object OggOpus {
    private const val PACKETS_PER_PAGE = 50
    private const val MAX_SEGMENTS = 255
    private val crcTable = IntArray(256) { i ->
        var r = i shl 24
        repeat(8) { r = if (r < 0) (r shl 1) xor 0x04c11db7 else r shl 1 }
        r
    }

    fun isOggOpus(bytes: ByteArray) = bytes.size >= 47 && bytes.has("OggS", 0) && bytes.has("OpusHead", 28)

    /** Samples (at 48 kHz) one Opus packet holds, from its first bytes (RFC 6716, 3.1); 0 when it is not a packet. */
    fun samples(packet: ByteArray): Int {
        if (packet.isEmpty()) return 0
        val toc = packet[0].toInt() and 255
        val config = toc shr 3
        val frame = when {
            config < 12 -> intArrayOf(480, 960, 1920, 2880)[config and 3]
            config < 16 -> intArrayOf(480, 960)[config and 1]
            else -> intArrayOf(120, 240, 480, 960)[config and 3]
        }
        return when (toc and 3) { 0 -> frame; 1, 2 -> 2 * frame; else -> if (packet.size < 2) 0 else frame * (packet[1].toInt() and 63) }
    }

    /**
     * One mono file from [packets]. Time runs on without gaps from the first packet to the last: iPhone's WhatsApp refuses
     * a pack with a gap in a sound.
     */
    fun write(packets: List<ByteArray>, preSkip: Int, serial: Int = 0x53446f63): ByteArray {
        require(packets.isNotEmpty() && packets.all { samples(it) > 0 }) { "No sound" }
        require(preSkip in 0..65_535)
        val out = ByteWriter(limit = 2 * SoundRules.MAX_BYTES)
        val head = ByteWriter().apply {
            write("OpusHead".encodeToByteArray()); write(1); write(1); uint(preSkip, 2); uint(SoundRules.RATE, 4); uint(0, 2); write(0)
        }
        val tags = ByteWriter().apply {
            val vendor = "StickerDock".encodeToByteArray()
            write("OpusTags".encodeToByteArray()); uint(vendor.size, 4); write(vendor); uint(0, 4)
        }
        var sequence = 0
        out.page(listOf(head.toByteArray()), 0, 2, serial, sequence++)
        out.page(listOf(tags.toByteArray()), 0, 0, serial, sequence++)
        var granule = 0L
        var next = 0
        while (next < packets.size) {
            val page = mutableListOf<ByteArray>()
            var segments = 0
            while (next < packets.size && page.size < PACKETS_PER_PAGE) {
                val needed = packets[next].size / 255 + 1
                require(needed <= MAX_SEGMENTS) { "Sound packet too large" }
                if (segments + needed > MAX_SEGMENTS) break
                segments += needed; granule += samples(packets[next]); page += packets[next++]
            }
            out.page(page, granule, if (next == packets.size) 4 else 0, serial, sequence++)
        }
        return out.toByteArray()
    }

    /** Length of the sound; null when the file is damaged, cut off or has a gap in its time line. */
    fun durationMs(bytes: ByteArray): Int? {
        if (!isOggOpus(bytes)) return null
        val preSkip = bytes.u8(38) or (bytes.u8(39) shl 8)
        var at = 0
        var pageNumber = 0
        var expected = 0L
        var granule = 0L
        var open = ByteArray(0)
        while (at < bytes.size) {
            if (at + 27 > bytes.size || !bytes.has("OggS", at)) return null
            val segments = bytes.u8(at + 26)
            var body = at + 27 + segments
            if (body > bytes.size) return null
            val last = bytes.u8(at + 5) and 4 != 0
            var pageGranule = 0L
            for (b in 7 downTo 0) pageGranule = (pageGranule shl 8) or bytes.u8(at + 6 + b).toLong()
            var ended = 0
            for (i in 0 until segments) {
                val size = bytes.u8(at + 27 + i)
                if (body + size > bytes.size) return null
                // Only the first bytes of a packet say how long it is; the rest is not needed.
                if (open.size < 2) open += bytes.copyOfRange(body, body + min(size, 2))
                body += size
                if (size < 255) {
                    if (pageNumber >= 2) { val held = samples(open); if (held == 0) return null; expected += held }
                    open = ByteArray(0); ended++
                }
            }
            if (crc(bytes, at, body) != bytes.le32(at + 22)) return null
            if (pageNumber >= 2 && ended > 0) {
                // The last page may stop early (that trims the end); every other one has to match its packets exactly.
                if (if (last) pageGranule > expected || pageGranule < granule else pageGranule != expected) return null
                granule = pageGranule
            }
            at = body; pageNumber++
        }
        return if (granule <= preSkip) null else ((granule - preSkip) * 1000 / SoundRules.RATE).toInt()
    }

    /** The packets of a mono file, so that part of it can be taken; null for any other or a damaged one. */
    fun packets(bytes: ByteArray): OpusPackets? {
        if (durationMs(bytes) == null || bytes.u8(37) != 1 || bytes.u8(46) != 0) return null
        val found = mutableListOf<ByteArray>()
        var open = ByteArray(0)
        var at = 0
        var pageNumber = 0
        while (at < bytes.size) {
            val segments = bytes.u8(at + 26)
            var body = at + 27 + segments
            for (i in 0 until segments) {
                val size = bytes.u8(at + 27 + i)
                if (pageNumber >= 2) open += bytes.copyOfRange(body, body + size)
                body += size
                if (size < 255 && pageNumber >= 2) { found += open; open = ByteArray(0) }
            }
            at = body; pageNumber++
        }
        return OpusPackets(found, bytes.u8(38) or (bytes.u8(39) shl 8))
    }

    private fun ByteWriter.page(packets: List<ByteArray>, granule: Long, flags: Int, serial: Int, sequence: Int) {
        val page = ByteWriter(limit = 70_000)
        val lacing = packets.flatMap { p -> List(p.size / 255) { 255 } + p.size % 255 }
        page.write("OggS".encodeToByteArray()); page.write(0); page.write(flags)
        page.uint((granule and 0xffffffffL).toInt(), 4); page.uint((granule ushr 32).toInt(), 4)
        page.uint(serial, 4); page.uint(sequence, 4); page.uint(0, 4); page.write(lacing.size)
        lacing.forEach(page::write)
        packets.forEach { page.write(it) }
        val made = page.toByteArray()
        val sum = crc(made, 0, made.size)
        repeat(4) { made[22 + it] = (sum ushr (8 * it)).toByte() }
        write(made)
    }

    /** Ogg's own checksum of the page in [from] until [to], its checksum field counted as zero. */
    private fun crc(bytes: ByteArray, from: Int, to: Int): Int {
        var sum = 0
        for (i in from until to) {
            val value = if (i - from in 22..25) 0 else bytes.u8(i)
            sum = (sum shl 8) xor crcTable[((sum ushr 24) xor value) and 255]
        }
        return sum
    }

    private fun ByteArray.le32(at: Int) = u8(at) or (u8(at + 1) shl 8) or (u8(at + 2) shl 16) or (u8(at + 3) shl 24)
}

/** The sound of a file as its packets. The first [preSkip] samples are not heard. */
class OpusPackets(private val packets: List<ByteArray>, private val preSkip: Int) {
    /**
     * A file with [lengthMs] of the sound from [fromMs] on; it may end up to a packet later. A little of what comes before goes
     * along unheard, because an Opus decoder needs that to find its feet. Null when there is nothing to hear in that part.
     */
    fun cut(fromMs: Int, lengthMs: Int): ByteArray? {
        val from = preSkip + fromMs.coerceAtLeast(0) * PER_MS
        val to = from + lengthMs * PER_MS
        var at = 0
        var first = 0
        var firstAt = 0
        val kept = mutableListOf<ByteArray>()
        packets.forEachIndexed { i, packet ->
            if (at <= from - RUN_IN) { first = i; firstAt = at; kept.clear() }
            if (i >= first && at < to) kept += packet
            at += OggOpus.samples(packet)
        }
        return if (at - from < SHORTEST_MS * PER_MS) null else OggOpus.write(kept, from - firstAt)
    }

    private companion object {
        const val PER_MS = SoundRules.RATE / 1000
        const val RUN_IN = 80 * PER_MS
        const val SHORTEST_MS = 50
    }
}

/** `.m4a` files: only checked, never made here. One with an edit list is refused, because WhatsApp refuses it. */
object Mp4Sound {
    fun isMp4(bytes: ByteArray) = bytes.size >= 12 && bytes.has("ftyp", 4)

    fun durationMs(bytes: ByteArray): Int? {
        val moov = boxes(bytes, 0, bytes.size)?.firstOrNull { it.type == "moov" } ?: return null
        val inside = boxes(bytes, moov.from, moov.to) ?: return null
        val tracks = inside.filter { it.type == "trak" }.map { boxes(bytes, it.from, it.to) ?: return null }
        if (tracks.isEmpty() || tracks.any { t -> t.any { it.type == "edts" } }) return null
        val sound = tracks.any { t ->
            val media = t.firstOrNull { it.type == "mdia" }?.let { boxes(bytes, it.from, it.to) }.orEmpty()
            media.any { it.type == "hdlr" && it.to - it.from >= 12 && bytes.has("soun", it.from + 8) }
        }
        if (!sound) return null
        val header = inside.firstOrNull { it.type == "mvhd" } ?: return null
        val long = header.to > header.from && bytes.u8(header.from) == 1
        if (header.to - header.from < if (long) 32 else 20) return null
        val scale = bytes.be32(header.from + if (long) 20 else 12)
        val length = if (long) (bytes.be32(header.from + 24) shl 32) or bytes.be32(header.from + 28) else bytes.be32(header.from + 16)
        if (scale <= 0 || length <= 0 || length > Long.MAX_VALUE / 1000) return null
        return (length * 1000 / scale).coerceAtMost(Int.MAX_VALUE.toLong()).toInt().takeIf { it > 0 }
    }

    private class Box(val type: String, val from: Int, val to: Int)

    private fun boxes(bytes: ByteArray, start: Int, end: Int): List<Box>? {
        val found = mutableListOf<Box>()
        var at = start
        while (at + 8 <= end) {
            var size = bytes.be32(at)
            var header = 8
            if (size == 1L) {
                if (at + 16 > end) return null
                size = (bytes.be32(at + 8) shl 32) or bytes.be32(at + 12); header = 16
            } else if (size == 0L) size = (end - at).toLong()
            if (size < header || size > end - at) return null
            found += Box(bytes.decodeToString(at + 4, at + 8), at + header, at + size.toInt())
            at += size.toInt()
        }
        return found
    }

    private fun ByteArray.be32(at: Int): Long =
        (u8(at).toLong() shl 24) or (u8(at + 1).toLong() shl 16) or (u8(at + 2).toLong() shl 8) or u8(at + 3).toLong()
}

/** Raw sound made ready for a sticker: one channel, 48 kHz, short, and about as loud as other stickers. */
object SoundPcm {
    private const val TARGET_LOUDNESS = 0.16 // of full scale, on average: about -16 dB
    private const val PEAK = 0.95
    private const val MAX_GAIN = 12.0
    private const val SILENCE = 0.001 // about -60 dB
    private const val FADE = SoundRules.RATE / 100 // 10 ms, so that a cut does not click

    /** Null when there is nothing to hear. [pcm] has its [channels] one after another, sample by sample. */
    fun prepare(pcm: ShortArray, channels: Int, rate: Int, maxMs: Int = SoundRules.MAKE_MS): ShortArray? {
        if (channels < 1 || rate < 1) return null
        val frames = min((pcm.size / channels).toLong(), maxMs.toLong() * rate / 1000).toInt()
        if (frames < rate / 20) return null // under 50 ms is a click, not a sound
        val mono = DoubleArray(frames) { i ->
            var sum = 0.0
            for (c in 0 until channels) sum += pcm[i * channels + c]
            sum / channels / 32768.0
        }
        val length = (frames.toLong() * SoundRules.RATE / rate).toInt()
        val step = rate.toDouble() / SoundRules.RATE
        val made = if (rate == SoundRules.RATE) mono else DoubleArray(length) { i ->
            val at = i * step
            val low = at.toInt().coerceAtMost(frames - 1)
            val high = (low + 1).coerceAtMost(frames - 1)
            mono[low] + (mono[high] - mono[low]) * (at - low)
        }
        val loudness = sqrt(made.sumOf { it * it } / made.size)
        val peak = made.maxOf { abs(it) }
        if (loudness < SILENCE) return null
        val gain = minOf(TARGET_LOUDNESS / loudness, PEAK / peak, MAX_GAIN)
        return ShortArray(made.size) { i ->
            val fade = minOf(1.0, (i + 1.0) / FADE, (made.size - i).toDouble() / FADE)
            (made[i] * gain * fade * 32767).roundToInt().coerceIn(-32768, 32767).toShort()
        }
    }
}

private fun ByteArray.u8(at: Int) = this[at].toInt() and 255
private fun ByteArray.has(text: String, at: Int) = at >= 0 && at + text.length <= size && text.indices.all { this[at + it] == text[it].code.toByte() }
