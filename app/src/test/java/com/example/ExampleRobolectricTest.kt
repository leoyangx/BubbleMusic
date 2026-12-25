package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.core.lyrics.FloatingLyricsState
import com.example.core.lyrics.LiveLyricsBus
import com.example.data.local.TrackEntity
import com.example.feature.player.FlowChannel
import com.example.feature.player.ListeningMode
import com.example.feature.player.SodaLeftModeDrawer
import com.example.feature.player.StageDisplayMode
import com.example.ui.theme.QipaoMusicTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `read string from context and verify foreground gating in LiveLyricsBus`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())

        LiveLyricsBus.setAppInForeground(true)
        LiveLyricsBus.updateSettings(FloatingLyricsState(enabled = true, locked = false, yOffsetPx = 200))
        assertTrue(LiveLyricsBus.appInForeground.value)
        assertTrue(LiveLyricsBus.settings.value.enabled)

        // Publish track with LRC and verify favorite updates propagate immediately
        val sampleTrack = TrackEntity(
            id = "online_12345",
            title = "翻滚吧热浪",
            artist = "测试歌手",
            album = "测试专辑",
            durationMs = 210_000L,
            uriString = "",
            moodTag = "流行",
            artworkPath = null,
            bundledArtworkRes = null,
            formatBadge = "FLAC",
            primaryColor = 0xFF10203B.toInt(),
            secondaryColor = 0xFF1D4E68.toInt(),
            accentColor = 0xFF47F2D9.toInt(),
            isFavorite = false,
            lrcContent = "[00:01.00]第一句歌词\n[00:05.00]第二句歌词"
        )
        LiveLyricsBus.publishTrack(sampleTrack)
        assertEquals(2, LiveLyricsBus.snapshotFor("online_12345")?.lines?.size)
        assertFalse(LiveLyricsBus.snapshotFor("online_12345")?.isFavorite ?: true)

        LiveLyricsBus.publishTrack(sampleTrack.copy(isFavorite = true))
        assertTrue(LiveLyricsBus.snapshotFor("online_12345")?.isFavorite == true)

        LiveLyricsBus.setAppInForeground(false)
        assertFalse(LiveLyricsBus.appInForeground.value)
        LiveLyricsBus.setAppInForeground(true)
    }

    @Test
    fun `listening mode drawer composes cleanly with mode pills and scene grid`() {
        composeRule.setContent {
            QipaoMusicTheme {
                SodaLeftModeDrawer(
                    track = null,
                    listeningMode = ListeningMode.DEFAULT,
                    activeChannel = FlowChannel.FOR_YOU,
                    activeSceneLabel = null,
                    stageMode = StageDisplayMode.COVER,
                    onSelectListeningMode = {},
                    onSelectScene = {},
                    onToggleVinyl = {}
                )
            }
        }
        composeRule.onNodeWithTag("soda_mode_drawer").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_mode_DEFAULT").assertIsDisplayed()
    }
}
