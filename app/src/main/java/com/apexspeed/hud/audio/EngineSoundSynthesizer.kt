package com.apexspeed.hud.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.apexspeed.hud.model.EngineSoundProfile
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Low-latency offline engine sound synthesizer built on native AudioTrack.
 * Generates 3 automotive profiles:
 * - 4cc Turbo (sporty harmonic buzz + turbo whistle + blow-off valve chirp on upshift)
 * - V8 Muscle (deep cross-plane rumble + low-pass exhaust growl)
 * - F1 V10 (high-pitched screaming harmonic bank)
 */
class EngineSoundSynthesizer {

    private val sampleRate = 22050
    private val minBufferBytes = AudioTrack.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT
    ).coerceAtLeast(2048)

    @Volatile private var running = false
    @Volatile private var targetRpm = 900f
    @Volatile private var targetThrottle = 0f
    @Volatile private var targetBoost = 0f
    @Volatile private var profile = EngineSoundProfile.TURBO_4CC
    @Volatile private var blowOffTimer = 0f
    @Volatile private var alertBeepFramesRemaining = 0

    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    fun setEngineParams(rpm: Float, throttle: Float, boostBar: Float, soundProfile: EngineSoundProfile) {
        targetRpm = rpm.coerceIn(700f, 16000f)
        targetThrottle = throttle.coerceIn(0f, 1f)
        targetBoost = boostBar.coerceIn(0f, 2f)
        profile = soundProfile
    }

    fun triggerBlowOffValve() {
        if (profile == EngineSoundProfile.TURBO_4CC && running) {
            blowOffTimer = 0.28f
        }
    }

    fun triggerSpeedLimitBeep() {
        if (running) {
            alertBeepFramesRemaining = (sampleRate * 0.14).toInt()
        }
    }

    fun start() {
        if (running) return
        running = true
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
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
            .setBufferSizeInBytes(minBufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        track.play()

        audioThread = thread(start = true, isDaemon = true, name = "EngineSynth") {
            val chunkSize = 512
            val buffer = ShortArray(chunkSize)
            var phase1 = 0.0
            var phase2 = 0.0
            var phase3 = 0.0
            var phaseTurbo = 0.0
            var phaseBeep = 0.0
            var smoothedRpm = targetRpm
            var smoothedThrottle = targetThrottle
            var noiseLp = 0f

            val twoPi = 2.0 * PI
            val dt = 1.0f / sampleRate

            while (running) {
                val p = profile
                for (i in 0 until chunkSize) {
                    smoothedRpm += (targetRpm - smoothedRpm) * 0.004f
                    smoothedThrottle += (targetThrottle - smoothedThrottle) * 0.003f

                    val sample: Double = when (p) {
                        EngineSoundProfile.TURBO_4CC -> {
                            // 4-cylinder fires 2x per rev
                            val baseFreq = (smoothedRpm / 60.0) * 2.0
                            phase1 = (phase1 + baseFreq / sampleRate) % 1.0
                            phase2 = (phase2 + (baseFreq * 1.5) / sampleRate) % 1.0
                            phase3 = (phase3 + (baseFreq * 2.0) / sampleRate) % 1.0

                            val rawEngine =
                                sin(twoPi * phase1) * 0.50 +
                                sin(twoPi * phase2) * 0.24 +
                                sin(twoPi * phase3) * 0.20 +
                                ((if (phase1 < 0.5) 1.0 else -1.0) * 0.08)

                            // Turbo spool whistle
                            val boost = targetBoost.coerceAtLeast(0f)
                            val turboFreq = 1800.0 + boost * 2200.0
                            phaseTurbo = (phaseTurbo + turboFreq / sampleRate) % 1.0
                            val turboWhistle = sin(twoPi * phaseTurbo) * (boost * 0.06)

                            // Blow-off valve flutter/psssht on upshift
                            var bov = 0.0
                            if (blowOffTimer > 0f) {
                                val env = (blowOffTimer / 0.28f).coerceIn(0f, 1f)
                                val flutter = 0.65f + 0.35f * sin(twoPi * blowOffTimer * 26.0).toFloat()
                                val white = Random.nextFloat() * 2f - 1f
                                noiseLp += (white - noiseLp) * 0.38f
                                val hp = white - noiseLp * 0.5f
                                bov = hp * env * flutter * 0.42
                                blowOffTimer = (blowOffTimer - dt).coerceAtLeast(0f)
                            }

                            val gain = 0.22 + smoothedThrottle * 0.32
                            tanh(rawEngine * (1.2 + smoothedThrottle * 0.8)) * gain + turboWhistle + bov
                        }

                        EngineSoundProfile.MUSCLE_V8 -> {
                            // Deep cross-plane V8 lope
                            val baseFreq = (smoothedRpm / 60.0) * 2.0 * 0.62
                            phase1 = (phase1 + baseFreq / sampleRate) % 1.0
                            phase2 = (phase2 + (baseFreq * 0.5) / sampleRate) % 1.0
                            phase3 = (phase3 + (baseFreq * 1.25) / sampleRate) % 1.0

                            // Cross-plane uneven pulse modulation
                            val lope = 0.78 + 0.22 * sin(twoPi * phase2)
                            val raw = (
                                sin(twoPi * phase1) * 0.55 +
                                sin(twoPi * phase2) * 0.38 +
                                sin(twoPi * phase3) * 0.25 +
                                ((phase1 * 2.0 - 1.0) * 0.22)
                            ) * lope

                            val gain = 0.30 + smoothedThrottle * 0.38
                            tanh(raw * (1.55 + smoothedThrottle * 1.1)) * gain
                        }

                        EngineSoundProfile.F1_V10 -> {
                            // Screaming V10 mapped higher (5x rev harmonic)
                            val f1Rpm = 3500f + ((smoothedRpm - 800f) / 7200f).coerceIn(0f, 1.1f) * 14500f
                            val baseFreq = (f1Rpm / 60.0) * 2.8
                            phase1 = (phase1 + baseFreq / sampleRate) % 1.0
                            phase2 = (phase2 + (baseFreq * 1.5) / sampleRate) % 1.0
                            phase3 = (phase3 + (baseFreq * 2.0) / sampleRate) % 1.0

                            val scream =
                                sin(twoPi * phase1) * 0.42 +
                                sin(twoPi * phase2) * 0.26 +
                                sin(twoPi * phase3) * 0.28 +
                                ((phase1 * 2.0 - 1.0) * 0.14)

                            val gain = 0.16 + smoothedThrottle * 0.24
                            tanh(scream * (1.4 + smoothedThrottle * 0.9)) * gain
                        }
                    }

                    var mixed = sample
                    if (alertBeepFramesRemaining > 0) {
                        phaseBeep = (phaseBeep + 1180.0 / sampleRate) % 1.0
                        mixed += sin(twoPi * phaseBeep) * 0.22
                        alertBeepFramesRemaining--
                    }

                    val pcm = (mixed.coerceIn(-0.98, 0.98) * Short.MAX_VALUE).toInt().toShort()
                    buffer[i] = pcm
                }
                if (running) {
                    track.write(buffer, 0, chunkSize)
                }
            }
        }
    }

    fun stop() {
        running = false
        try {
            audioThread?.join(250)
        } catch (_: InterruptedException) {
        }
        audioThread = null
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null
    }
}
