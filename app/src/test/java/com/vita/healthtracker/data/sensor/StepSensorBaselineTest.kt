package com.vita.healthtracker.data.sensor

import org.junit.Assert.assertEquals
import org.junit.Test

class StepSensorBaselineTest {

    @Test
    fun `first sensor reading establishes baseline with zero delta`() {
        val initial = StepSensorBaselineState(date = null, accumulatedSteps = 0L, lastRaw = -1f)

        val baseline = StepSensorManager.computeNextStepState(initial, today = "2026-05-24", raw = 148_500f)
        assertEquals("2026-05-24", baseline.date)
        assertEquals(0L, baseline.accumulatedSteps)
        assertEquals(148_500f, baseline.lastRaw, 0.001f)

        val afterWalk = StepSensorManager.computeNextStepState(baseline, today = "2026-05-24", raw = 148_542f)
        assertEquals(42L, afterWalk.accumulatedSteps)
        assertEquals(148_542f, afterWalk.lastRaw, 0.001f)
    }

    @Test
    fun `same-day reboot preserves accumulated steps and adds post-reboot reading`() {
        val beforeReboot = StepSensorBaselineState(date = "2026-05-24", accumulatedSteps = 3200L, lastRaw = 50_000f)

        val afterReboot = StepSensorManager.computeNextStepState(beforeReboot, today = "2026-05-24", raw = 85f)
        assertEquals("2026-05-24", afterReboot.date)
        assertEquals(3285L, afterReboot.accumulatedSteps)
        assertEquals(85f, afterReboot.lastRaw, 0.001f)
    }

    @Test
    fun `date rollover resets daily total and establishes new day baseline`() {
        val yesterday = StepSensorBaselineState(date = "2026-05-24", accumulatedSteps = 7500L, lastRaw = 60_000f)

        val morning = StepSensorManager.computeNextStepState(yesterday, today = "2026-05-25", raw = 60_020f)
        assertEquals("2026-05-25", morning.date)
        assertEquals(0L, morning.accumulatedSteps)
        assertEquals(60_020f, morning.lastRaw, 0.001f)

        val later = StepSensorManager.computeNextStepState(morning, today = "2026-05-25", raw = 60_170f)
        assertEquals(150L, later.accumulatedSteps)
    }

    @Test
    fun `non-finite or negative sensor values are ignored`() {
        val current = StepSensorBaselineState(date = "2026-05-24", accumulatedSteps = 500L, lastRaw = 1000f)

        assertEquals(current, StepSensorManager.computeNextStepState(current, "2026-05-24", Float.NaN))
        assertEquals(current, StepSensorManager.computeNextStepState(current, "2026-05-24", -5f))
    }
}
