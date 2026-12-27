package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.example.model.EqualizerConfig
import kotlin.math.roundToInt

/**
 * Native hardware-accelerated Android AudioFX Equalizer + BassBoost + Virtualizer controller.
 * Zero extra APK dependencies; binds cleanly to ExoPlayer's audioSessionId and releases safely.
 */
class AudioEffectsController {

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var lastConfig: EqualizerConfig = EqualizerConfig()

    @Synchronized
    fun attachToAudioSession(audioSessionId: Int, config: EqualizerConfig = lastConfig) {
        lastConfig = config
        if (audioSessionId <= 0) return
        if (audioSessionId == currentSessionId && equalizer != null) {
            applyConfig(config)
            return
        }
        releaseEffectsOnly()
        currentSessionId = audioSessionId
        equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
        virtualizer = runCatching { Virtualizer(0, audioSessionId) }.getOrNull()
        applyConfig(config)
    }

    @Synchronized
    fun applyConfig(config: EqualizerConfig) {
        lastConfig = config
        val enabled = config.enabled

        equalizer?.let { eq ->
            runCatching {
                eq.enabled = enabled
                if (enabled) {
                    val numBands = eq.numberOfBands.toInt().coerceAtLeast(1)
                    val range = eq.bandLevelRange
                    val minMb = range.getOrNull(0)?.toInt() ?: -1200
                    val maxMb = range.getOrNull(1)?.toInt() ?: 1200
                    val levels = config.bandLevelsDb
                    for (band in 0 until numBands) {
                        val db = if (levels.size == numBands) {
                            levels[band]
                        } else {
                            // Map 5-band UI sliders proportionally to device band count
                            val mappedIdx = ((band.toFloat() / (numBands - 1).coerceAtLeast(1)) * (levels.size - 1))
                                .roundToInt()
                                .coerceIn(0, (levels.size - 1).coerceAtLeast(0))
                            levels.getOrElse(mappedIdx) { 0f }
                        }
                        val targetMb = (db * 100f).roundToInt().coerceIn(minMb, maxMb).toShort()
                        eq.setBandLevel(band.toShort(), targetMb)
                    }
                }
            }
        }

        bassBoost?.let { bb ->
            runCatching {
                val active = enabled && config.bassBoostStrength > 0
                bb.enabled = active
                if (active && bb.strengthSupported) {
                    val strength = (config.bassBoostStrength.coerceIn(0, 100) * 10).toShort()
                    bb.setStrength(strength)
                }
            }
        }

        virtualizer?.let { virt ->
            runCatching {
                val active = enabled && config.virtualizerStrength > 0
                virt.enabled = active
                if (active && virt.strengthSupported) {
                    val strength = (config.virtualizerStrength.coerceIn(0, 100) * 10).toShort()
                    virt.setStrength(strength)
                }
            }
        }
    }

    @Synchronized
    fun release() {
        releaseEffectsOnly()
        currentSessionId = 0
    }

    private fun releaseEffectsOnly() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
    }
}
