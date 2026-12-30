package com.g2806.androidutilities.core

import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream

/** What comes on the video socket. */
sealed interface VideoEvent {
    /** The capture size: first, and again when the device rotates or folds. Touches are relative to it. */
    data class Size(val width: Int, val height: Int) : VideoEvent

    /** The codec configuration (SPS and PPS, Annex B): a decoder starts here. */
    class Config(val data: ByteArray) : VideoEvent

    class Frame(val data: ByteArray, val ptsMicros: Long, val key: Boolean) : VideoEvent
}

/**
 * Reads the scrcpy 5.2 video socket after the dummy byte: a 64-byte device name, the codec id, then 12-byte
 * headers. A header with the first bit set is a session packet (flags, width, height); otherwise it is a media packet
 * (u64 PTS with the config and key-frame flags in bits 62 and 61, u32 size) and that many bytes.
 */
class VideoStream(input: InputStream) {
    private val data = DataInputStream(input)

    fun readDeviceName(): String {
        val b = ByteArray(64).also(data::readFully)
        val end = b.indexOf(0).let { if (it < 0) b.size else it }
        return String(b, 0, end, Charsets.UTF_8)
    }

    /** Throws when the device could not start its encoder, or sends anything but H.264. */
    fun readCodec() {
        val id = data.readInt()
        if (id == 0 || id == 1) throw IOException("The device could not start the video encoder.")
        if (id != CODEC_H264) throw IOException("Unexpected codec 0x%08x.".format(id))
    }

    /** The next event. Throws [java.io.EOFException] at the end. */
    fun read(): VideoEvent {
        val head = data.readLong()
        val last = data.readInt()
        if (head and FLAG_SESSION != 0L) return VideoEvent.Size((head and 0xFFFFFFFFL).toInt(), last)
        if (last !in 0..MAX_PACKET) throw IOException("Bad video packet size $last.")
        val bytes = ByteArray(last).also(data::readFully)
        if (head and FLAG_CONFIG != 0L) return VideoEvent.Config(bytes)
        return VideoEvent.Frame(bytes, head and (FLAG_KEY - 1), head and FLAG_KEY != 0L)
    }

    companion object {
        const val CODEC_H264 = 0x68_32_36_34
        private const val FLAG_SESSION = 1L shl 63
        private const val FLAG_CONFIG = 1L shl 62
        private const val FLAG_KEY = 1L shl 61
        private const val MAX_PACKET = 64 shl 20
    }
}

/** Reads what the server says on the control socket. */
object DeviceMessages {
    /** The next text copied on the device; other messages are skipped. Throws [java.io.EOFException] at the end. */
    fun nextClipboard(input: DataInputStream): String {
        while (true) {
            when (val type = input.readUnsignedByte()) {
                0 -> {
                    val size = input.readInt()
                    if (size !in 0..(1 shl 18)) throw IOException("Bad clipboard length $size.")
                    return String(ByteArray(size).also(input::readFully), Charsets.UTF_8)
                }
                // The clipboard was set; a light of a keyboard changed.
                1 -> input.readLong()
                2 -> { input.readUnsignedShort(); input.readFully(ByteArray(input.readUnsignedShort())) }
                else -> throw IOException("Unknown device message $type.")
            }
        }
    }
}
