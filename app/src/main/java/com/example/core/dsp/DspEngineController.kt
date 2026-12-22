package com.example.core.dsp

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@OptIn(UnstableApi::class)
object DspEngineController {
    val pcmProcessor: SodaMasteringAudioProcessor = SodaMasteringAudioProcessor()
    private val dynamicsBridge: NativeDynamicsBridge = NativeDynamicsBridge()

    private val _config = MutableStateFlow(DspConfig())
    val config: StateFlow<DspConfig> = _config.asStateFlow()

    fun applyConfig(newConfig: DspConfig) {
        _config.value = newConfig
        pcmProcessor.updateConfig(newConfig)
        dynamicsBridge.applyConfig(newConfig)
    }

    fun attachAudioSession(sessionId: Int) {
        dynamicsBridge.attachToSession(sessionId, _config.value)
    }

    fun releaseSession() {
        dynamicsBridge.release()
    }
}
