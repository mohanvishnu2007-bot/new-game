package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.GameAudioEvents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class SeaShoreAudioEngine : GameAudioEvents {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var ambientJob: Job? = null

    @Volatile var musicEnabled: Boolean = true
    @Volatile var sfxEnabled: Boolean = true
    @Volatile var isUnderwater: Boolean = false
    @Volatile var isPlayingGame: Boolean = false
    @Volatile var isPaused: Boolean = false

    private val sampleRate = 22050

    fun startAmbientLoop() {
        if (ambientJob?.isActive == true) return
        ambientJob = scope.launch {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                return@launch
            }

            try {
                track.play()
                val chunkSize = 1024
                val buffer = ShortArray(chunkSize)
                var t = 0.0
                var lp = 0.0
                var lp2 = 0.0
                var nextBirdTime = 3.0
                var birdActive = false
                var birdStart = 0.0

                // Pentatonic marimba notes (C5, D5, E5, G5, A5, C6)
                val melody = doubleArrayOf(523.25, 659.25, 587.33, 783.99, 659.25, 880.0, 783.99, 523.25)

                while (isActive) {
                    if (isPaused) {
                        Thread.sleep(60)
                        continue
                    }

                    val wantMusic = musicEnabled
                    val wantSfx = sfxEnabled
                    val sub = isUnderwater

                    for (i in 0 until chunkSize) {
                        val white = Random.nextDouble(-1.0, 1.0)
                        lp = lp * 0.92 + white * 0.08
                        lp2 = lp2 * 0.97 + lp * 0.03

                        // Ocean wave swell modulation
                        val waveEnv = 0.35 + 0.65 * (0.5 + 0.5 * sin(t * 0.65))
                        var sample = if (wantSfx) {
                            if (sub) {
                                // Muffled underwater current + gentle bubbles
                                val bubble = if (((t * 3.5) % 1.0) < 0.08) sin(t * 1100.0) * 0.09 else 0.0
                                lp2 * 0.45 + bubble
                            } else {
                                lp * 0.22 * waveEnv
                            }
                        } else 0.0

                        // Tropical bird chirps above water
                        if (wantSfx && !sub && isPlayingGame) {
                            if (!birdActive && t > nextBirdTime) {
                                birdActive = true
                                birdStart = t
                                nextBirdTime = t + 4.5 + Random.nextDouble(0.0, 5.0)
                            }
                            if (birdActive) {
                                val bt = t - birdStart
                                if (bt > 0.36) {
                                    birdActive = false
                                } else {
                                    val freq = 2100.0 + 750.0 * sin(bt * 28.0)
                                    val env = sin((bt / 0.36) * PI) * 0.05
                                    sample += sin(2.0 * PI * freq * bt) * env
                                }
                            }
                        }

                        // Warm tropical marimba adventure melody
                        if (wantMusic) {
                            val stepDur = 0.42
                            val noteIdx = (t / stepDur).toInt() % melody.size
                            val noteLocal = t % stepDur
                            val freq = if (sub) melody[noteIdx] * 0.75 else melody[noteIdx]
                            val env = exp(-noteLocal * 6.5) * 0.085
                            sample += sin(2.0 * PI * freq * noteLocal) * env
                            // Soft bass root
                            val bassFreq = if (noteIdx < 4) 130.81 else 146.83
                            sample += sin(2.0 * PI * bassFreq * t) * 0.035
                        }

                        val pcm = (sample.coerceIn(-0.92, 0.92) * 32767.0).toInt().toShort()
                        buffer[i] = pcm
                        t += 1.0 / sampleRate
                    }
                    track.write(buffer, 0, chunkSize)
                }
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun playToneSequence(notesHz: DoubleArray, noteDurSec: Double, volume: Double = 0.28, slideDown: Boolean = false) {
        if (!sfxEnabled) return
        scope.launch {
            val totalSamples = (sampleRate * noteDurSec * notesHz.size).toInt().coerceAtLeast(512)
            val samples = ShortArray(totalSamples)
            val perNote = (sampleRate * noteDurSec).toInt().coerceAtLeast(1)

            for (nIdx in notesHz.indices) {
                val f0 = notesHz[nIdx]
                for (j in 0 until perNote) {
                    val idx = nIdx * perNote + j
                    if (idx >= totalSamples) break
                    val localT = j.toDouble() / sampleRate
                    val freq = if (slideDown) f0 * (1.0 - 0.35 * (j.toDouble() / perNote)) else f0
                    val env = exp(-localT * (4.5 / noteDurSec.coerceAtLeast(0.08)))
                    val valF = sin(2.0 * PI * freq * localT) * env * volume
                    samples[idx] = (valF.coerceIn(-0.95, 0.95) * 32767.0).toInt().toShort()
                }
            }

            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(totalSamples * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, totalSamples)
                track.play()
                Thread.sleep((noteDurSec * notesHz.size * 1000).toLong() + 120L)
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    override fun onJump() {
        playToneSequence(doubleArrayOf(340.0, 510.0), 0.07, volume = 0.22)
    }

    override fun onSplash() {
        playToneSequence(doubleArrayOf(260.0, 180.0), 0.09, volume = 0.25, slideDown = true)
    }

    override fun onCollectTreasure() {
        playToneSequence(doubleArrayOf(587.33, 783.99, 1046.50), 0.09, volume = 0.30)
    }

    override fun onMapFound() {
        playToneSequence(doubleArrayOf(440.0, 554.37, 659.25, 880.0), 0.10, volume = 0.28)
    }

    override fun onRescueExplorer() {
        playToneSequence(doubleArrayOf(523.25, 659.25, 783.99, 1046.50), 0.11, volume = 0.30)
    }

    override fun onMissionComplete() {
        playToneSequence(doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51), 0.15, volume = 0.34)
    }

    fun release() {
        ambientJob?.cancel()
        scope.cancel()
    }
}
