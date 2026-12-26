package app.stickerdock.android.sound

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import app.stickerdock.android.AppGraph
import app.stickerdock.core.OggOpus
import app.stickerdock.core.SoundPcm
import app.stickerdock.core.SoundRules
import java.nio.ByteOrder

/** What came of making a sound. */
sealed interface SoundMade {
    class Ready(val bytes: ByteArray) : SoundMade
    /** The file has no sound, or nothing can be heard in this part of it. */
    data object Silent : SoundMade
    data object Failed : SoundMade
}

/** Turns part of a video, a sound file or a recording into the Opus file WhatsApp plays with a sticker. Blocking. */
object SoundMaker {
    private const val OPUS = MediaFormat.MIMETYPE_AUDIO_OPUS
    private const val BIT_RATE = 32_000
    private const val FRAME = 960 // 20 ms
    private const val WAIT_US = 10_000L
    private const val PATIENCE_MS = 20_000L
    /** What Android's Opus encoder looks ahead, when it doesn't say. */
    private const val USUAL_PRE_SKIP = 312

    /** Android 10 brought an Opus encoder; Android 9 has none. */
    val available: Boolean by lazy {
        Build.VERSION.SDK_INT >= 29 && runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).findEncoderForFormat(MediaFormat.createAudioFormat(OPUS, SoundRules.RATE, 1)) != null
        }.getOrDefault(false)
    }

    fun fromMedia(context: Context, uri: Uri, startMs: Long = 0, lengthMs: Long = SoundRules.MAKE_MS.toLong()): SoundMade = guarded(context) {
        val part = decode(context, uri, startMs * 1000, (startMs + minOf(lengthMs, SoundRules.MAKE_MS.toLong())) * 1000)
        if (part == null) SoundMade.Silent else encode(part.samples, part.channels, part.rate)
    }

    fun fromPcm(context: Context, pcm: ShortArray, channels: Int, rate: Int): SoundMade = guarded(context) { encode(pcm, channels, rate) }

    private fun guarded(context: Context, make: () -> SoundMade): SoundMade = try {
        if (available) make() else SoundMade.Failed
    } catch (e: Exception) {
        AppGraph.get(context).events.record("sound", "not made: ${e.javaClass.simpleName}: ${e.message}")
        SoundMade.Failed
    }

    private class Pcm(val samples: ShortArray, val channels: Int, val rate: Int)

    /** The sound between two moments of a file, or null when it has none there. */
    private fun decode(context: Context, uri: Uri, fromUs: Long, toUs: Long): Pcm? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            val format = extractor.getTrackFormat(track)
            extractor.selectTrack(track)
            extractor.seekTo(fromUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val decoder = MediaCodec.createDecoderByType(requireNotNull(format.getString(MediaFormat.KEY_MIME))).also { codec = it }
            decoder.configure(format, null, null, 0)
            decoder.start()
            val info = MediaCodec.BufferInfo()
            val giveUp = SystemClock.elapsedRealtime() + PATIENCE_MS
            var fed = false
            var out = ShortArray(0)
            var used = 0
            var channels = 0
            var rate = 0
            while (true) {
                check(SystemClock.elapsedRealtime() < giveUp) { "decoder too slow" }
                if (!fed) decoder.dequeueInputBuffer(WAIT_US).takeIf { it >= 0 }?.let { index ->
                    val size = extractor.readSampleData(requireNotNull(decoder.getInputBuffer(index)), 0)
                    if (size < 0 || extractor.sampleTime > toUs) {
                        decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true
                    } else {
                        decoder.queueInputBuffer(index, 0, size, extractor.sampleTime, 0); extractor.advance()
                    }
                }
                val index = decoder.dequeueOutputBuffer(info, WAIT_US)
                if (index < 0) continue
                if (info.size > 0) {
                    val shape = decoder.getOutputFormat(index)
                    if (channels == 0) {
                        channels = shape.getInteger(MediaFormat.KEY_CHANNEL_COUNT); rate = shape.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        out = ShortArray(((toUs - fromUs) * rate / 1_000_000).toInt() * channels)
                        // Sound that begins after the chosen moment stays that far behind the picture.
                        if (info.presentationTimeUs > fromUs) used = (((info.presentationTimeUs - fromUs) * rate / 1_000_000).toInt() * channels).coerceAtMost(out.size)
                    }
                    val floats = shape.containsKey(MediaFormat.KEY_PCM_ENCODING) && shape.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    val data = requireNotNull(decoder.getOutputBuffer(index)).order(ByteOrder.nativeOrder())
                    data.position(info.offset); data.limit(info.offset + info.size)
                    val held = info.size / if (floats) 4 else 2
                    val early = if (info.presentationTimeUs >= fromUs) 0 else ((fromUs - info.presentationTimeUs) * rate / 1_000_000).toInt() * channels
                    if (floats) data.asFloatBuffer().let { b -> for (i in early until held) if (used < out.size) out[used++] = (b[i] * 32767).toInt().coerceIn(-32768, 32767).toShort() }
                    else data.asShortBuffer().let { b -> for (i in early until held) if (used < out.size) out[used++] = b[i] }
                }
                decoder.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || (channels > 0 && used >= out.size)) break
            }
            return if (channels == 0 || used == 0) null else Pcm(out.copyOf(used), channels, rate)
        } finally {
            codec?.let { runCatching { it.stop() }; it.release() }
            extractor.release()
        }
    }

    private fun encode(pcm: ShortArray, channels: Int, rate: Int): SoundMade {
        val sound = SoundPcm.prepare(pcm, channels, rate) ?: return SoundMade.Silent
        // The encoder starts late by its look-ahead, so that much silence at the end keeps the last moment.
        val frames = (sound.size + USUAL_PRE_SKIP + FRAME - 1) / FRAME
        val padded = sound.copyOf(frames * FRAME)
        val packets = mutableListOf<ByteArray>()
        var preSkip = USUAL_PRE_SKIP
        val encoder = MediaCodec.createEncoderByType(OPUS)
        try {
            encoder.configure(MediaFormat.createAudioFormat(OPUS, SoundRules.RATE, 1).apply {
                setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, FRAME * 2)
            }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            val info = MediaCodec.BufferInfo()
            val giveUp = SystemClock.elapsedRealtime() + PATIENCE_MS
            var next = 0
            var fed = false
            while (true) {
                check(SystemClock.elapsedRealtime() < giveUp) { "encoder too slow" }
                if (!fed) encoder.dequeueInputBuffer(WAIT_US).takeIf { it >= 0 }?.let { index ->
                    val at = next * FRAME * 1_000_000L / SoundRules.RATE
                    if (next == frames) { encoder.queueInputBuffer(index, 0, 0, at, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true }
                    else {
                        val buffer = requireNotNull(encoder.getInputBuffer(index)).order(ByteOrder.nativeOrder())
                        buffer.clear(); buffer.asShortBuffer().put(padded, next * FRAME, FRAME)
                        encoder.queueInputBuffer(index, 0, FRAME * 2, at, 0); next++
                    }
                }
                val index = encoder.dequeueOutputBuffer(info, WAIT_US)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) encoder.outputFormat.getByteBuffer("csd-0")?.let { preSkip = preSkip(it) ?: preSkip }
                if (index < 0) continue
                val data = requireNotNull(encoder.getOutputBuffer(index))
                data.position(info.offset); data.limit(info.offset + info.size)
                if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) preSkip = preSkip(data) ?: preSkip
                else if (info.size > 0) packets += ByteArray(info.size).also { data.get(it) }
                encoder.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        } finally {
            runCatching { encoder.stop() }
            encoder.release()
        }
        val bytes = OggOpus.write(packets.take(frames), preSkip)
        check(SoundRules.problem(bytes) == null) { SoundRules.problem(bytes).orEmpty() }
        return SoundMade.Ready(bytes)
    }

    /** The look-ahead written in the encoder's own "OpusHead", wherever it stands in [data]. */
    private fun preSkip(data: java.nio.ByteBuffer): Int? {
        val bytes = ByteArray(data.remaining()).also { data.duplicate().get(it) }
        val head = String(bytes, Charsets.ISO_8859_1).indexOf("OpusHead")
        if (head < 0 || head + 12 > bytes.size) return null
        return (bytes[head + 10].toInt() and 255) or ((bytes[head + 11].toInt() and 255) shl 8)
    }
}
