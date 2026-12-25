package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.dsp.DspConfig
import com.example.core.dsp.DspPreset
import com.example.core.dsp.OutputDeviceProfile
import com.example.core.dsp.SoundQualityMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.qipaoPrefs: DataStore<Preferences> by preferencesDataStore(name = "qipao_studio_prefs")

data class FloatingLyricsPrefs(
    val enabled: Boolean = false,
    val locked: Boolean = false,
    val yOffsetPx: Int = -1
)

enum class OnlineAudioQuality(val level: String, val label: String, val shortBadge: String) {
    STANDARD("standard", "标准音质 · 128k", "标准"),
    EXHIGH("exhigh", "极高音质 · 320k", "极高"),
    LOSSLESS("lossless", "无损音质 · FLAC", "SQ"),
    HIRES("hires", "Hi-Res 母带", "HR");

    companion object {
        fun fromLevel(level: String?): OnlineAudioQuality =
            entries.firstOrNull { it.level.equals(level, ignoreCase = true) } ?: LOSSLESS
    }
}

data class NeteaseAccountSession(
    val userCookie: String = "",
    val guestCookie: String = "",
    val userId: Long = 0L,
    val nickname: String = "",
    val avatarUrl: String = "",
    val vipType: Int = 0
) {
    val isLoggedIn: Boolean get() = userCookie.isNotBlank() && userId > 0L
    val activeCookie: String get() = userCookie.ifBlank { guestCookie }
    val isVip: Boolean get() = isLoggedIn && vipType > 0
}

class DspPreferencesStore(private val context: Context) {

    private object Keys {
        val ENABLED = booleanPreferencesKey("dsp_enabled")
        val QUALITY_ID = stringPreferencesKey("dsp_quality_mode_id")
        val PRESET_ID = stringPreferencesKey("dsp_preset_id")
        val DEVICE_ID = stringPreferencesKey("dsp_output_device_id")
        val BASS = floatPreferencesKey("dsp_bass")
        val VOCAL = floatPreferencesKey("dsp_vocal")
        val SPATIAL = floatPreferencesKey("dsp_spatial")
        val AIR = floatPreferencesKey("dsp_air")
        val LOUDNESS = floatPreferencesKey("dsp_loudness")
        val WARMTH = floatPreferencesKey("dsp_warmth")
        val STAGE_MODE = stringPreferencesKey("default_stage_mode")
        val AUTHORIZED_FOLDERS = stringSetPreferencesKey("authorized_music_folders")
        val FLOATING_LYRICS_ENABLED = booleanPreferencesKey("floating_lyrics_enabled")
        val FLOATING_LYRICS_LOCKED = booleanPreferencesKey("floating_lyrics_locked")
        val FLOATING_LYRICS_Y_PX = intPreferencesKey("floating_lyrics_y_px")
        val ONLINE_QUALITY_LEVEL = stringPreferencesKey("online_quality_level")
        val NETEASE_USER_COOKIE = stringPreferencesKey("netease_user_cookie")
        val NETEASE_GUEST_COOKIE = stringPreferencesKey("netease_guest_cookie")
        val NETEASE_USER_ID = longPreferencesKey("netease_user_id")
        val NETEASE_NICKNAME = stringPreferencesKey("netease_nickname")
        val NETEASE_AVATAR_URL = stringPreferencesKey("netease_avatar_url")
        val NETEASE_VIP_TYPE = intPreferencesKey("netease_vip_type")
    }

    val dspConfigFlow: Flow<DspConfig> = context.qipaoPrefs.data.map { prefs ->
        val quality = SoundQualityMode.fromId(prefs[Keys.QUALITY_ID])
        val preset = DspPreset.fromId(prefs[Keys.PRESET_ID])
        val device = OutputDeviceProfile.fromId(prefs[Keys.DEVICE_ID])
        DspConfig(
            enabled = prefs[Keys.ENABLED] ?: true,
            temporaryBypass = false,
            qualityMode = quality,
            preset = preset,
            outputDevice = device,
            bassBoost = prefs[Keys.BASS] ?: preset.bassBoost,
            vocalClarity = prefs[Keys.VOCAL] ?: preset.vocalClarity,
            spatialWidth = prefs[Keys.SPATIAL] ?: preset.spatialWidth,
            airDetail = prefs[Keys.AIR] ?: preset.airDetail,
            loudnessLevel = prefs[Keys.LOUDNESS] ?: preset.roomAmbience,
            warmthFactor = prefs[Keys.WARMTH] ?: preset.warmthFactor
        )
    }

    val stageModeNameFlow: Flow<String> = context.qipaoPrefs.data.map { prefs ->
        prefs[Keys.STAGE_MODE] ?: "COVER"
    }

    val floatingLyricsPrefsFlow: Flow<FloatingLyricsPrefs> = context.qipaoPrefs.data.map { prefs ->
        FloatingLyricsPrefs(
            enabled = prefs[Keys.FLOATING_LYRICS_ENABLED] ?: false,
            locked = prefs[Keys.FLOATING_LYRICS_LOCKED] ?: false,
            yOffsetPx = prefs[Keys.FLOATING_LYRICS_Y_PX] ?: -1
        )
    }

    val onlineQualityFlow: Flow<OnlineAudioQuality> = context.qipaoPrefs.data.map { prefs ->
        OnlineAudioQuality.fromLevel(prefs[Keys.ONLINE_QUALITY_LEVEL])
    }

    val accountSessionFlow: Flow<NeteaseAccountSession> = context.qipaoPrefs.data.map { prefs ->
        NeteaseAccountSession(
            userCookie = prefs[Keys.NETEASE_USER_COOKIE].orEmpty(),
            guestCookie = prefs[Keys.NETEASE_GUEST_COOKIE].orEmpty(),
            userId = prefs[Keys.NETEASE_USER_ID] ?: 0L,
            nickname = prefs[Keys.NETEASE_NICKNAME].orEmpty(),
            avatarUrl = prefs[Keys.NETEASE_AVATAR_URL].orEmpty(),
            vipType = prefs[Keys.NETEASE_VIP_TYPE] ?: 0
        )
    }

    suspend fun saveConfig(config: DspConfig) {
        context.qipaoPrefs.edit { prefs ->
            prefs[Keys.ENABLED] = config.enabled
            prefs[Keys.QUALITY_ID] = config.qualityMode.id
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

    val authorizedFoldersFlow: Flow<Set<String>> = context.qipaoPrefs.data.map { prefs ->
        prefs[Keys.AUTHORIZED_FOLDERS] ?: emptySet()
    }

    suspend fun saveStageMode(modeName: String) {
        context.qipaoPrefs.edit { prefs ->
            prefs[Keys.STAGE_MODE] = modeName
        }
    }

    suspend fun saveOnlineQuality(quality: OnlineAudioQuality) {
        context.qipaoPrefs.edit { prefs ->
            prefs[Keys.ONLINE_QUALITY_LEVEL] = quality.level
        }
    }

    suspend fun saveGuestCookie(cookie: String) {
        context.qipaoPrefs.edit { prefs ->
            prefs[Keys.NETEASE_GUEST_COOKIE] = cookie
        }
    }

    suspend fun saveUserAccount(
        cookie: String,
        userId: Long,
        nickname: String,
        avatarUrl: String,
        vipType: Int
    ) {
        context.qipaoPrefs.edit { prefs ->
            prefs[Keys.NETEASE_USER_COOKIE] = cookie
            prefs[Keys.NETEASE_USER_ID] = userId
            prefs[Keys.NETEASE_NICKNAME] = nickname
            prefs[Keys.NETEASE_AVATAR_URL] = avatarUrl
            prefs[Keys.NETEASE_VIP_TYPE] = vipType
        }
    }

    suspend fun clearUserAccount() {
        context.qipaoPrefs.edit { prefs ->
            prefs.remove(Keys.NETEASE_USER_COOKIE)
            prefs.remove(Keys.NETEASE_USER_ID)
            prefs.remove(Keys.NETEASE_NICKNAME)
            prefs.remove(Keys.NETEASE_AVATAR_URL)
            prefs.remove(Keys.NETEASE_VIP_TYPE)
        }
    }

    suspend fun saveFloatingLyricsEnabled(enabled: Boolean) {
        context.qipaoPrefs.edit { prefs ->
            prefs[Keys.FLOATING_LYRICS_ENABLED] = enabled
            if (!enabled) {
                prefs[Keys.FLOATING_LYRICS_LOCKED] = false
            }
        }
    }

    suspend fun saveFloatingLyricsLocked(locked: Boolean) {
        context.qipaoPrefs.edit { prefs ->
            prefs[Keys.FLOATING_LYRICS_LOCKED] = locked
        }
    }

    suspend fun saveFloatingLyricsY(yOffsetPx: Int) {
        context.qipaoPrefs.edit { prefs ->
            prefs[Keys.FLOATING_LYRICS_Y_PX] = yOffsetPx
        }
    }

    suspend fun addAuthorizedFolder(treeUriString: String) {
        context.qipaoPrefs.edit { prefs ->
            val current = prefs[Keys.AUTHORIZED_FOLDERS] ?: emptySet()
            prefs[Keys.AUTHORIZED_FOLDERS] = current + treeUriString
        }
    }

    suspend fun removeAuthorizedFolder(treeUriString: String) {
        context.qipaoPrefs.edit { prefs ->
            val current = prefs[Keys.AUTHORIZED_FOLDERS] ?: emptySet()
            prefs[Keys.AUTHORIZED_FOLDERS] = current - treeUriString
        }
    }
}
