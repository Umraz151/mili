package com.mili.app.live

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import java.util.concurrent.LinkedBlockingQueue

/**
 * Microphone up at 16 kHz mono, Gemini's voice out at 24 kHz mono.
 * Both directions are raw 16 bit PCM, which is what the Live API expects.
 */
class AudioEngine {

    private var record: AudioRecord? = null
    private var track: AudioTrack? = null
    private val outQueue = LinkedBlockingQueue<ByteArray>()
    @Volatile private var running = false
    private var captureThread: Thread? = null
    private var playThread: Thread? = null

    var onMic: ((ByteArray) -> Unit)? = null

    fun start(): Boolean {
        if (running) return true
        running = true
        val okOut = startPlayback()
        val okIn = startCapture()
        return okIn && okOut
    }

    private fun startCapture(): Boolean {
        return try {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_IN,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val rec = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_IN,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf * 2, CHUNK_BYTES * 2)
            )
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release()
                return false
            }
            record = rec
            rec.startRecording()
            captureThread = Thread {
                val buf = ByteArray(CHUNK_BYTES)
                while (running) {
                    val read = try {
                        rec.read(buf, 0, buf.size)
                    } catch (t: Throwable) {
                        -1
                    }
                    if (read > 0) {
                        onMic?.invoke(buf.copyOf(read))
                    }
                }
            }.also { it.name = "mili-mic"; it.start() }
            true
        } catch (t: Throwable) {
            false
        }
    }

    private fun startPlayback(): Boolean {
        return try {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_OUT,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val t = AudioTrack.Builder()
                .setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_OUT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf * 4, 16384))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            t.play()
            track = t
            playThread = Thread {
                while (running) {
                    val chunk = try {
                        outQueue.take()
                    } catch (t2: InterruptedException) {
                        break
                    }
                    try {
                        t.write(chunk, 0, chunk.size)
                    } catch (t2: Throwable) {
                        // track released
                    }
                }
            }.also { it.name = "mili-speaker"; it.start() }
            true
        } catch (t: Throwable) {
            false
        }
    }

    fun play(pcm: ByteArray) {
        if (running) outQueue.offer(pcm)
    }

    /** Cut the voice off immediately, for barge-in or the stop button. */
    fun interrupt() {
        outQueue.clear()
        try {
            track?.pause()
            track?.flush()
            track?.play()
        } catch (t: Throwable) {
            // ignore
        }
    }

    fun stop() {
        running = false
        try {
            record?.stop()
        } catch (t: Throwable) {
        }
        record?.release()
        record = null
        try {
            track?.stop()
        } catch (t: Throwable) {
        }
        track?.release()
        track = null
        captureThread?.interrupt()
        playThread?.interrupt()
        captureThread = null
        playThread = null
        outQueue.clear()
    }

    companion object {
        const val SAMPLE_IN = 16000
        const val SAMPLE_OUT = 24000
        private const val CHUNK_BYTES = 3200
    }
}
