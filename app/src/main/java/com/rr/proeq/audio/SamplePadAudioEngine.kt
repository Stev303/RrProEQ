package com.rr.proeq.audio

import android.content.Context
import android.net.Uri
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.MediaPlayer
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Random
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SamplePadVoice(
    val title: String,
    val detail: String,
    val durationMs: Int,
    val startHz: Double,
    val endHz: Double,
    val decay: Double,
    val character: Character
) {
    KICK("Kick", "Low drum", 360, 190.0, 48.0, 8.0, Character.KICK),
    SNARE("Snare", "Drum", 240, 210.0, 170.0, 11.0, Character.SNARE),
    CLOSED_HAT("Closed Hat", "Short", 110, 0.0, 0.0, 32.0, Character.HAT),
    OPEN_HAT("Open Hat", "Airy", 420, 0.0, 0.0, 8.0, Character.HAT),
    CLAP("Clap", "Hand", 300, 0.0, 0.0, 12.0, Character.CLAP),
    LOW_TOM("Low Tom", "Drum", 340, 145.0, 86.0, 8.5, Character.TOM),
    HIGH_TOM("High Tom", "Drum", 260, 250.0, 145.0, 10.0, Character.TOM),
    RIM("Rim", "Click", 130, 720.0, 520.0, 22.0, Character.RIM),
    CONGA("Conga", "Drum", 260, 310.0, 190.0, 11.0, Character.TOM),
    COWBELL("Cowbell", "Metal", 260, 540.0, 540.0, 12.0, Character.COWBELL),
    SHAKER("Shaker", "Noise", 190, 0.0, 0.0, 18.0, Character.SHAKER),
    CRASH("Crash", "Cymbal", 780, 0.0, 0.0, 4.8, Character.CYMBAL);

    enum class Character { KICK, SNARE, HAT, CLAP, TOM, RIM, COWBELL, SHAKER, CYMBAL }
}

object SamplePadAudioEngine {
    private const val SAMPLE_RATE = 44_100
    private const val MAX_ACTIVE_TRACKS = 8
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeTracks = AtomicInteger(0)

    fun trigger(context: Context, voice: SamplePadVoice, importedAudio: Uri? = null, volume: Float = 1f) {
        val outputVolume = volume.coerceIn(0f, 1f)
        if (importedAudio != null) {
            playImported(context.applicationContext, importedAudio, outputVolume)
            return
        }

        if (activeTracks.incrementAndGet() > MAX_ACTIVE_TRACKS) {
            activeTracks.decrementAndGet()
            return
        }

        scope.launch {
            var track: AudioTrack? = null
            try {
                val pcm = synthesize(voice, outputVolume)
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * Short.SIZE_BYTES)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                if (track.write(pcm, 0, pcm.size) > 0) {
                    track.play()
                    delay(voice.durationMs.toLong() + 90L)
                }
            } catch (_: Exception) {
                // A device may refuse a short-lived audio track; keep the pad responsive.
            } finally {
                track?.let { audioTrack ->
                    runCatching { if (audioTrack.playState == AudioTrack.PLAYSTATE_PLAYING) audioTrack.stop() }
                    audioTrack.release()
                }
                activeTracks.decrementAndGet()
            }
        }
    }

    private fun playImported(context: Context, uri: Uri, volume: Float) {
        if (activeTracks.incrementAndGet() > MAX_ACTIVE_TRACKS) {
            activeTracks.decrementAndGet()
            return
        }

        val player = MediaPlayer()
        val released = AtomicBoolean(false)
        fun releasePlayer() {
            if (released.compareAndSet(false, true)) {
                runCatching { player.release() }
                activeTracks.decrementAndGet()
            }
        }

        try {
            player.setVolume(volume, volume)
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            player.setOnPreparedListener { prepared ->
                runCatching { prepared.start() }.onFailure { releasePlayer() }
            }
            player.setOnCompletionListener { releasePlayer() }
            player.setOnErrorListener { _, _, _ ->
                releasePlayer()
                true
            }
            player.setDataSource(context, uri)
            player.prepareAsync()
        } catch (_: Exception) {
            releasePlayer()
        }
    }

    private fun synthesize(voice: SamplePadVoice, volume: Float): ShortArray {
        val frameCount = SAMPLE_RATE * voice.durationMs / 1_000
        val random = Random(System.nanoTime() xor voice.ordinal.toLong())
        var previousNoise = 0.0

        return ShortArray(frameCount) { index ->
            val time = index.toDouble() / SAMPLE_RATE
            val noise = random.nextDouble() * 2.0 - 1.0
            val highNoise = noise - previousNoise * 0.78
            previousNoise = noise
            val envelope = exp(-time * voice.decay)
            val pitchPhase = 2.0 * PI * (
                voice.endHz * time +
                    (voice.startHz - voice.endHz) * (1.0 - exp(-time * 22.0)) / 22.0
                )
            val tone = sin(pitchPhase)

            val sample = when (voice.character) {
                SamplePadVoice.Character.KICK -> tone * envelope * 0.92 + noise * exp(-time * 120.0) * 0.16
                SamplePadVoice.Character.SNARE -> tone * envelope * 0.34 + highNoise * envelope * 0.72
                SamplePadVoice.Character.HAT -> highNoise * envelope * 0.72
                SamplePadVoice.Character.CLAP -> {
                    val bursts = listOf(0.0, 0.012, 0.025, 0.042).sumOf { onset ->
                        if (time < onset) 0.0 else exp(-(time - onset) * 42.0)
                    }
                    highNoise * bursts * 0.27
                }
                SamplePadVoice.Character.TOM -> tone * envelope * 0.86
                SamplePadVoice.Character.RIM -> tone * envelope * 0.68 + noise * exp(-time * 75.0) * 0.18
                SamplePadVoice.Character.COWBELL -> {
                    (sin(2.0 * PI * 540.0 * time) + sin(2.0 * PI * 800.0 * time) * 0.72) * envelope * 0.43
                }
                SamplePadVoice.Character.SHAKER -> {
                    val pulse = if ((time * 13.0) % 1.0 < 0.36) 1.0 else 0.42
                    highNoise * envelope * pulse * 0.72
                }
                SamplePadVoice.Character.CYMBAL -> highNoise * envelope * 0.82
            }
            (sample.coerceIn(-1.0, 1.0) * volume * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
