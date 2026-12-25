package com.ridecompanion.app

/** An in-memory, per-ride request gate. Browser guests never get playback authority. */
internal class CarJamPolicy(private val clock: () -> Long) {
    data class Request(val id: String, val title: String, val subtitle: String)
    private val submitted = linkedMapOf<String, Request>()
    private val confirmed = linkedMapOf<String, Request>()
    private var previousSearch: Long? = null
    private var previousQueue: Long? = null

    fun allows(action: String) = action in setOf("state", "search", "category", "more", "browseback", "browse", "queue")

    fun allowSearch(): Boolean {
        val now = clock()
        if (previousSearch?.let { now - it < SEARCH_INTERVAL_MS } == true) return false
        previousSearch = now
        return true
    }

    fun beginRequest(request: Request): String? {
        if (request.id in submitted) return "This song was already requested during this ride."
        if (submitted.size >= MAX_REQUESTS) return "This ride's request limit has been reached."
        val now = clock()
        if (previousQueue?.let { now - it < QUEUE_INTERVAL_MS } == true) return "Please wait a moment before requesting another song."
        previousQueue = now
        submitted[request.id] = request
        return null
    }

    /** Unknown delivery stays reserved; never blindly retry a possibly successful request. */
    fun finishRequest(id: String, result: Boolean?) {
        val request = submitted[id] ?: return
        if (result == true) confirmed[id] = request
        if (result == false) submitted.remove(id)
    }

    fun requests(): List<Request> = confirmed.values.toList()

    fun reset() {
        submitted.clear()
        confirmed.clear()
        previousSearch = null
        previousQueue = null
    }

    companion object {
        const val MAX_REQUESTS = 25
        private const val SEARCH_INTERVAL_MS = 1_500L
        private const val QUEUE_INTERVAL_MS = 1_500L
    }
}
