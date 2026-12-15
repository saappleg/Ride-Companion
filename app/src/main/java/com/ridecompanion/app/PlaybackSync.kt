package com.ridecompanion.app

internal fun mediaIdsMatch(currentMediaId: String?, artworkMediaId: String?): Boolean =
    !currentMediaId.isNullOrBlank() && currentMediaId == artworkMediaId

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
    fun currentRevision() = revision
    fun accept(id: Long, next: Long): Boolean {
        if (id < 0 || next <= revision || id < track) return false
        track = id
        revision = next
        return true
    }
}

/**
 * Tracks one passenger music selection until a newer playback snapshot confirms
 * the exact media item. Display titles are intentionally not used as identity.
 */
internal class PendingPlaybackSelection {
    data class Request(
        val requestId: String,
        val expectedMediaId: String,
        val baselineRevision: Long,
    )

    private var pending: Request? = null

    val currentRequestId: String?
        get() = pending?.requestId

    fun begin(requestId: String, expectedMediaId: String, baselineRevision: Long): Boolean {
        if (requestId.isBlank() || expectedMediaId.isBlank() || baselineRevision < -1L) return false
        pending = Request(requestId, expectedMediaId, baselineRevision)
        return true
    }

    /** Returns true only for the requested media ID at a revision newer than the request baseline. */
    fun confirms(requestId: String, mediaId: String, revision: Long): Boolean {
        val request = pending ?: return false
        return requestId == request.requestId && mediaId == request.expectedMediaId &&
            mediaId.isNotBlank() && revision > request.baselineRevision
    }

    /** Clears this selection only when the caller still owns the matching request ID. */
    fun clear(requestId: String): Boolean {
        if (pending?.requestId != requestId) return false
        pending = null
        return true
    }
}
