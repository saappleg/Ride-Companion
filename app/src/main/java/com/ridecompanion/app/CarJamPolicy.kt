package com.ridecompanion.app

/** An in-memory, per-ride request gate. Browser guests never get playback authority. */
internal class CarJamPolicy(private val clock: () -> Long) {
    data class Request(val id: String, val title: String, val subtitle: String, val guest: String = "tablet")
    private val submitted = linkedMapOf<String, Request>()
    private val confirmed = linkedMapOf<String, Request>()
    private var previousSearch: Long? = null
    private var previousQueue: Long? = null

    val avatars = listOf("🐱", "🐶", "🦊", "🐼", "🐸", "🐨", "🐯", "🐧")
    private val faces = linkedMapOf("tablet" to avatars.first())
    private val votes = mutableMapOf<String, MutableSet<String>>()
    private val choices = linkedMapOf<String, List<Request>>()

    fun profiles() = faces.toMap()
    fun face(guest: String) = faces[guest] ?: "🎵"
    fun voters(id: String): Set<String> = votes[id]?.toSet().orEmpty()

    fun join(guest: String): Boolean {
        if (guest in faces) return true
        if (faces.size >= 6 || !guest.matches(Regex("[a-zA-Z0-9-]{16,40}"))) return false
        faces[guest] = avatars.first { it !in faces.values }
        return true
    }

    fun react(guest: String, action: String, item: String): Boolean {
        if (!join(guest)) return false
        if (action == "avatar") {
            val icon = avatars.getOrNull(item.toIntOrNull() ?: -1) ?: return false
            if (icon in faces.values && faces[guest] != icon) return false
            faces[guest] = icon
            return true
        }
        if (item !in confirmed || action !in setOf("vote", "unvote")) return false
        val supporters = votes.getOrPut(item) { mutableSetOf() }
        if (action == "vote") supporters.add(guest) else supporters.remove(guest)
        return true
    }

    fun suggest(request: Request, results: List<Request>) {
        if (request.id !in confirmed || request.subtitle.isBlank()) return
        choices[request.id] = results.filter {
            it.id != request.id && it.subtitle.equals(request.subtitle, ignoreCase = true)
        }.take(6)
    }

    fun picks(): List<Request> {
        val groups = confirmed.values.sortedByDescending { voters(it.id).size }.groupBy { it.guest }
            .values.map { songs -> songs.flatMap { choices[it.id].orEmpty() }.filterNot { it.id in submitted } }
        val unique = linkedMapOf<String, Request>()
        for (index in 0 until (groups.maxOfOrNull { it.size } ?: 0)) {
            for (group in groups) {
                val song = group.getOrNull(index) ?: continue
                unique.putIfAbsent(song.id, song)
                if (unique.size == 5) return unique.values.toList()
            }
        }
        return unique.values.toList()
    }

    fun allows(action: String) = action in setOf("state", "search", "category", "more", "browseback", "browse", "queue", "vote", "unvote", "avatar")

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
        faces.clear()
        faces["tablet"] = avatars.first()
        votes.clear()
        choices.clear()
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
