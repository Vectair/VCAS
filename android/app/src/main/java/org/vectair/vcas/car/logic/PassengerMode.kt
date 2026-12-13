package org.vectair.vcas.car.logic

/**
 * Port of src/passengerMode.js. Lets a non-driving occupant use the
 * speed-gated controls (RAW popup Suppress button here) above the 5mph
 * gate. Stays ON through driving speed; auto-disables after
 * [dwellMs] of CONTINUOUS at-or-below-threshold speed (same dwell idiom as
 * off-route detection: reset the instant the condition breaks). Not
 * persisted - every fresh instance starts off.
 *
 * Clock is injected ([nowMs]) so the dwell is testable without waiting.
 */
class PassengerMode(
    private val thresholdMph: Double = 5.0,
    private val dwellMs: Long = 5L * 60L * 1000L,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {
    var enabled: Boolean = false
        private set
    private var belowSinceMs: Long? = null

    /** Always allowed either direction; a fresh toggle restarts the dwell clock. */
    fun toggle(): Boolean {
        enabled = !enabled
        belowSinceMs = null
        return enabled
    }

    /** Feed every effective-speed change. */
    fun setSpeedMph(mph: Double) {
        if (!enabled) { belowSinceMs = null; return }
        if (mph <= thresholdMph) {
            val since = belowSinceMs
            if (since == null) {
                belowSinceMs = nowMs()
            } else if (nowMs() - since >= dwellMs) {
                enabled = false
                belowSinceMs = null
            }
        } else {
            belowSinceMs = null
        }
    }
}
