package com.jarvis.os

import com.jarvis.os.modules.media.AmbientTrack
import com.jarvis.os.modules.media.MediaCueController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaCueControllerTest {
    @Test
    fun mediaCueController_managesTrackPlaybackVolumeBoundsAndMute() {
        val media = MediaCueController()

        val started = media.playTrack(AmbientTrack.BROWN_NOISE)
        assertTrue(started.playing)
        assertEquals(AmbientTrack.BROWN_NOISE, started.activeTrack)

        val clamped = media.setVolume(140)
        assertEquals(100, clamped.volumePercent)

        val muted = media.toggleMute()
        assertTrue(muted.muted)

        val stopped = media.playTrack(AmbientTrack.NONE)
        assertFalse(stopped.playing)
    }
}
