package com.jarvis.os.modules.media

enum class AmbientTrack(val displayName: String) {
    NONE("Silence"),
    RAIN_SOFT("Soft Rain"),
    BROWN_NOISE("Deep Brown Noise"),
    SERVER_HUM("Low Server Hum")
}

data class MediaCueState(
    val activeTrack: AmbientTrack = AmbientTrack.NONE,
    val playing: Boolean = false,
    val volumePercent: Int = 50,
    val muted: Boolean = false
)

class MediaCueController {
    private var state = MediaCueState()

    fun currentState(): MediaCueState = state

    fun playTrack(track: AmbientTrack): MediaCueState {
        state = if (track == AmbientTrack.NONE) {
            state.copy(activeTrack = AmbientTrack.NONE, playing = false)
        } else {
            state.copy(activeTrack = track, playing = true)
        }
        return state
    }

    fun pause(): MediaCueState {
        state = state.copy(playing = false)
        return state
    }

    fun setVolume(percent: Int): MediaCueState {
        state = state.copy(volumePercent = percent.coerceIn(0, 100))
        return state
    }

    fun toggleMute(): MediaCueState {
        state = state.copy(muted = !state.muted)
        return state
    }
}
