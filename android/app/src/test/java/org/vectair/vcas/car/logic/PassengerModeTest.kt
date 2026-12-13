package org.vectair.vcas.car.logic

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PassengerModeTest {
    private var t = 0L
    private fun pm() = PassengerMode(nowMs = { t })

    @Test fun startsOff() { assertFalse(pm().enabled) }

    @Test fun staysOnAtDrivingSpeed() {
        val p = pm(); p.toggle()
        p.setSpeedMph(40.0); t += 10 * 60_000L; p.setSpeedMph(40.0)
        assertTrue(p.enabled)
    }

    @Test fun autoOffAfterContinuousFiveMinutesStopped() {
        val p = pm(); p.toggle(); p.setSpeedMph(40.0)
        t = 0; p.setSpeedMph(2.0)
        t = 4 * 60_000L + 59_000L; p.setSpeedMph(2.0)
        assertTrue(p.enabled)
        t = 5 * 60_000L + 1_000L; p.setSpeedMph(2.0)
        assertFalse(p.enabled)
    }

    @Test fun blipsDoNotAccumulate() {
        val p = pm(); p.toggle()
        for (i in 0 until 4) {
            p.setSpeedMph(1.0); t += 3 * 60_000L; p.setSpeedMph(1.0)
            p.setSpeedMph(30.0); t += 1000L
        }
        assertTrue(p.enabled)
    }

    @Test fun exactlyAtThresholdCountsAsStopped() {
        val p = pm(); p.toggle()
        p.setSpeedMph(5.0); t += 5 * 60_000L; p.setSpeedMph(5.0)
        assertFalse(p.enabled)
    }
}
