package com.ridecompanion.app

/** Every track transition gets a new number, even when returning to the same track. */
internal class PlaybackSync {
    private var identity: List<String>? = null
    var track = 0L
        private set
    var revision = 0L
        private set
    private var lastState = ""
    private var lastCover = ""

    data class Change(val track: Long, val revision: Long, val sendState: Boolean, val sendCover: Boolean)

    fun update(key: List<String>, state: String, cover: String, force: Boolean): Change {
        val changed = identity != key
        val sendState = changed || force || state != lastState
        val sendCover = cover.isNotEmpty() && (changed || force || cover != lastCover)
        if (changed) {
            identity = key
            track++
            lastCover = ""
        }
        if (sendState) revision++
        lastState = state
        if (sendCover) lastCover = cover
        return Change(track, revision, sendState, sendCover)
    }
}

internal class PlaybackCursor {
    private var revision = -1L
    private var track = -1L
    fun reset() { revision = -1L; track = -1L }
    fun acceptsCover(id: Long) = id >= 0 && track == id
    fun currentTrackId() = track
    fun accept(id: Long, next: Long): Boolean {
        if (id < 0 || next <= revision || id < track) return false
        track = id
        revision = next
        return true
    }
}
