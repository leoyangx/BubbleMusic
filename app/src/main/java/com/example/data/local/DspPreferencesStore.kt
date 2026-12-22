package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.dsp.DspConfig
import com.example.core.dsp.DspPreset
import com.example.core.dsp.OutputDeviceProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.qipaoPrefs: DataStore<Preferences> by preferencesDataStore(name = "qipao_studio_prefs")

class DspPreferencesStore(private val context: Context) {

    private object Keys {
        val ENABLED = booleanPreferencesKey("dsp_enabled")
        val PRESET_ID = stringPreferencesKey("dsp_preset_id")
        val DEVICE_ID = stringPreferencesKey("dsp_output_device_id")
        val BASS = floatPreferencesKey("dsp_bass")
        val VOCAL = floatPreferencesKey("dsp_vocal")
        val SPATIAL = floatPreferencesKey("dsp_spatial")
        val AIR = floatPreferencesKey("dsp_air")
        val LOUDNESS = floatPreferencesKey("dsp_loudness")
        val WARMTH = floatPreferencesKey("dsp_warmth")
        val STAGE_MODE = stringPreferencesKey("default_stage_mode")
    }

    val dspConfigFlow: Flow<DspConfig> = context.qipaoPrefs.data.map { prefs ->
        val preset = DspPreset.fromId(prefs[Keys.PRESET_ID])
        val device = OutputDeviceProfile.fromId(prefs[Keys.DEVICE_ID])
        DspConfig(
            enabled = prefs[Keys.ENABLED] ?: true,
            temporaryBypass = false,
            preset = preset,
            outputDevice = device,
            bassBoost = prefs[Keys.BASS] ?: preset.bassBoost,
            vocalClarity = prefs[Keys.VOCAL] ?: preset.vocalClarity,
            spatialWidth = prefs[Keys.SPATIAL] ?: preset.spatialWidth,
            airDetail = prefs[Keys.AIR] ?: preset.airDetail,
            loudnessLevel = prefs[Keys.LOUDNESS] ?: preset.loudnessLevel,
            warmthFactor = prefs[Keys.WARMTH] ?: preset.warmthFactor
        )
    }

    val stageModeNameFlow: Flow<String> = context.qipaoPrefs.data.map { prefs ->
        prefs[Keys.STAGE_MODE] ?: "COVER"
    }

    suspend fun saveConfig(config: DspConfig) {
        context.qipaoPrefs.edit { prefs ->
            prefs[Keys.ENABLED] = config.enabled
            prefs[Keys.PRESET_ID] = config.preset.id
            prefs[Keys.DEVICE_ID] = config.outputDevice.id
            prefs[Keys.BASS] = config.bassBoost
            prefs[Keys.VOCAL] = config.vocalClarity
            prefs[Keys.SPATIAL] = config.spatialWidth
            prefs[Keys.AIR] = config.airDetail
            prefs[Keys.LOUDNESS] = config.loudnessLevel
            prefs[Keys.WARMTH] = config.warmthFactor
        }
    }

    suspend fun saveStageMode(modeName: String) {
        context.qipaoPrefs.edit { prefs ->
            prefs[Keys.STAGE_MODE] = modeName
        }
    }
}
