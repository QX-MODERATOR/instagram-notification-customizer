package com.qx.dmsounds.notifications

/**
 * Instagram re-posts the same notification (same key) when it updates it: new message in the thread,
 * read state, avatar loaded… We only play a sound when the content actually changed, and never
 * twice for the same conversation within [cooldownMs].
 */
class Deduplicator(private val cooldownMs: Long = 2_000) {
    private val lastFingerprint = HashMap<String, Int>()
    private val lastFire = HashMap<String, Long>()

    @Synchronized
    fun shouldFire(ruleId: String, sbnKey: String, fingerprint: Int, now: Long): Boolean {
        if (lastFingerprint.size > 500) lastFingerprint.clear()
        if (lastFingerprint[sbnKey] == fingerprint) return false
        lastFingerprint[sbnKey] = fingerprint

        val last = lastFire[ruleId]
        if (last != null && now - last in 0 until cooldownMs) return false
        lastFire[ruleId] = now
        return true
    }

    /** Called when a notification is dismissed, so an identical next message still plays. */
    @Synchronized
    fun forget(sbnKey: String) {
        lastFingerprint.remove(sbnKey)
    }
}
