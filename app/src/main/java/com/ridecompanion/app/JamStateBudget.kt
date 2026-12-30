package com.ridecompanion.app

/** Leave relay capacity for acknowledgments and heartbeats. Count encrypted bytes. */
internal class JamStateBudget(private val now: () -> Long) {
    private val sent = ArrayDeque<Pair<Long, Int>>()
    private var bytes = 0
    fun reserve(size: Int): Boolean {
        val time = now()
        while (sent.isNotEmpty() && time - sent.first().first >= 60_000L) {
            bytes -= sent.removeFirst().second
        }
        if (size < 0 || size > 2500 * 1024 - bytes || sent.size >= 200) return false
        sent.addLast(time to size)
        bytes += size
        return true
    }
}
