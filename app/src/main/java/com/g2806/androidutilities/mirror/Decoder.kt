package com.g2806.androidutilities.mirror

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.os.Build
import android.util.Log
import android.view.Surface
import com.g2806.androidutilities.core.VideoEvent
import kotlin.concurrent.thread

/**
 * Decodes the H.264 stream straight onto a surface. Fed from one thread; the surface comes and goes from the main
 * thread. A new decoder is made for each codec configuration, so a rotation or a fold needs nothing special.
 */
class Decoder {
    private class Running(val codec: MediaCodec) {
        @Volatile var on = true
        lateinit var output: Thread
    }

    private val lock = Any()
    private var surface: Surface? = null
    private var running: Running? = null

    /** Null when the surface is about to be destroyed: nothing draws on it after this returns. */
    fun setSurface(s: Surface?): Unit = synchronized(lock) {
        release()
        surface = s
    }

    fun configure(config: VideoEvent.Config, size: VideoEvent.Size): Unit = synchronized(lock) {
        release()
        val target = surface?.takeIf { it.isValid } ?: return
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, size.width, size.height).apply {
            setInteger(MediaFormat.KEY_PRIORITY, 0)
        }
        val codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                codec.codecInfo.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_LowLatency)
            ) format.setInteger(MediaFormat.KEY_LOW_LATENCY, 1)
            codec.configure(format, target, null, 0)
            codec.start()
        } catch (e: Exception) {
            codec.release()
            // The surface went away in between: the next one asks for a new configuration.
            if (!target.isValid) return
            throw e
        }
        val r = Running(codec)
        running = r
        r.output = thread(name = "mirror-output") { show(r) }
        queue(r, config.data, 0, MediaCodec.BUFFER_FLAG_CODEC_CONFIG)
    }

    fun decode(frame: VideoEvent.Frame): Unit = synchronized(lock) {
        running?.let { queue(it, frame.data, frame.ptsMicros, if (frame.key) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0) }
        Unit
    }

    private fun queue(r: Running, data: ByteArray, pts: Long, flags: Int) {
        // Room comes back as the output is shown; a decoder that gives none for a second is stuck.
        val i = r.codec.dequeueInputBuffer(1_000_000)
        if (i < 0) throw IllegalStateException("The video decoder is stuck.")
        val b = r.codec.getInputBuffer(i)!!
        if (data.size > b.capacity()) throw IllegalStateException("Video frame of ${data.size} bytes.")
        b.clear()
        b.put(data)
        r.codec.queueInputBuffer(i, 0, data.size, pts, flags)
    }

    private fun show(r: Running) {
        val info = MediaCodec.BufferInfo()
        try {
            while (r.on) {
                val i = r.codec.dequeueOutputBuffer(info, 20_000)
                if (i >= 0) r.codec.releaseOutputBuffer(i, true)
            }
        } catch (e: IllegalStateException) {
            if (r.on) Log.w("Decoder", "Output stopped", e)
        }
    }

    private fun release() {
        val r = running ?: return
        running = null
        r.on = false
        r.output.join(500)
        runCatching { r.codec.stop() }
        r.codec.release()
    }
}
