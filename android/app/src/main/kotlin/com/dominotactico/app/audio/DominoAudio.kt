package com.dominotactico.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.dominotactico.app.model.EndReason
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural bone-on-wood domino acoustics rendered natively via AudioTrack.
 * Zero external audio assets needed -> keeps the APK compact and 100% offline.
 */
class DominoAudio {
    @Volatile
    var enabled: Boolean = true

    private val executor = Executors.newSingleThreadExecutor()
    private val sampleRate = 22050

    fun playTileSelect() {
        dispatch {
            val samples = synthSweep(
                startHz = 520.0,
                endHz = 690.0,
                durationMs = 45,
                amplitude = 0.25,
                triangle = true
            )
            playPcm(samples)
        }
    }

    fun playTilePlace(isDouble: Boolean) {
        dispatch {
            val jitter = 0.96 + Random.nextDouble() * 0.08
            val baseFreq = (if (isDouble) 230.0 else 310.0) * jitter
            val clack = synthSweep(
                startHz = baseFreq,
                endHz = 82.0,
                durationMs = if (isDouble) 115 else 82,
                amplitude = if (isDouble) 0.52 else 0.38,
                triangle = false
            )
            val tap = synthSweep(
                startHz = if (isDouble) 980.0 else 840.0,
                endHz = 255.0,
                durationMs = 52,
                amplitude = 0.26,
                triangle = true
            )
            val mixed = ShortArray(clack.size)
            val tapOffset = (sampleRate * 0.012).toInt()
            for (i in clack.indices) {
                var v = clack[i].toInt()
                val ti = i - tapOffset
                if (ti in tap.indices) {
                    v += tap[ti].toInt()
                }
                mixed[i] = v.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            playPcm(mixed)
        }
    }

    fun playPassKnock() {
        dispatch {
            val knock = synthSweep(
                startHz = 165.0,
                endHz = 68.0,
                durationMs = 72,
                amplitude = 0.42,
                triangle = false
            )
            val gap = (sampleRate * 0.04).toInt()
            val out = ShortArray(knock.size * 2 + gap)
            knock.copyInto(out, 0)
            knock.copyInto(out, knock.size + gap)
            playPcm(out)
        }
    }

    fun playBonusFanfare() {
        dispatch {
            playSequence(
                notesHz = doubleArrayOf(523.25, 659.25, 783.99, 1046.5),
                noteMs = 175,
                stepMs = 68,
                amplitude = 0.28
            )
        }
    }

    fun playRoundEnd(reason: EndReason) {
        dispatch {
            val notes = if (reason == EndReason.DOMINO) {
                doubleArrayOf(392.0, 493.88, 587.33, 783.99)
            } else {
                doubleArrayOf(349.23, 311.13, 261.63)
            }
            playSequence(notesHz = notes, noteMs = 240, stepMs = 88, amplitude = 0.30)
        }
    }

    fun release() {
        executor.shutdownNow()
    }

    private fun dispatch(block: () -> Unit) {
        if (!enabled || executor.isShutdown) return
        try {
            executor.execute(block)
        } catch (e: RejectedExecutionException) {
            Log.w("DominoAudio", "Audio detenido, se omitió sonido: ${e.message}")
        }
    }

    private fun playSequence(
        notesHz: DoubleArray,
        noteMs: Int,
        stepMs: Int,
        amplitude: Double
    ) {
        val noteLen = (sampleRate * noteMs) / 1000
        val stepLen = (sampleRate * stepMs) / 1000
        val totalLen = stepLen * (notesHz.size - 1) + noteLen
        val acc = DoubleArray(totalLen)
        notesHz.forEachIndexed { idx, freq ->
            val offset = idx * stepLen
            for (i in 0 until noteLen) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 11.0)
                val wave = triangleWave(2.0 * PI * freq * t)
                acc[offset + i] += wave * env * amplitude
            }
        }
        val pcm = ShortArray(totalLen) { idx ->
            (acc[idx] * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        playPcm(pcm)
    }

    private fun synthSweep(
        startHz: Double,
        endHz: Double,
        durationMs: Int,
        amplitude: Double,
        triangle: Boolean
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val frac = i.toDouble() / count.coerceAtLeast(1)
            val freq = startHz + (endHz - startHz) * frac
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-frac * 4.8)
            val wave = if (triangle) triangleWave(phase) else sin(phase)
            out[i] = (wave * env * amplitude * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    private fun triangleWave(phase: Double): Double {
        val x = (phase / (2.0 * PI)) % 1.0
        val norm = if (x < 0) x + 1.0 else x
        return when {
            norm < 0.25 -> norm * 4.0
            norm < 0.75 -> 2.0 - norm * 4.0
            else -> norm * 4.0 - 4.0
        }
    }

    private fun playPcm(samples: ShortArray) {
        if (samples.isEmpty()) return
        val byteLen = samples.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            Log.w("DominoAudio", "AudioTrack getMinBufferSize inválido: $minBuf")
            return
        }
        val bufferSize = maxOf(byteLen, minBuf)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (e: Exception) {
            Log.w("DominoAudio", "No se pudo crear AudioTrack: ${e.message}")
            return
        }

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            Log.w("DominoAudio", "AudioTrack no se inicializó correctamente (state=${track.state})")
            track.release()
            return
        }

        try {
            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = (samples.size * 1000L / sampleRate) + 45L
            Thread.sleep(sleepMs)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (e: Exception) {
            Log.w("DominoAudio", "Error al reproducir sonido: ${e.message}")
        } finally {
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
            } catch (e: IllegalStateException) {
                Log.w("DominoAudio", "AudioTrack ya detenido: ${e.message}")
            }
            track.release()
        }
    }
}
