package com.vita.healthtracker.domain

import com.vita.healthtracker.data.local.entity.SleepSession
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class TrendAnalyzerTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun `sleep trend dedupes naps by wake-date max duration and excludes outliers over 16h`() {
        val asOf = LocalDate.of(2026, 6, 30)
        val sleeps = mutableListOf<SleepSession>()

        // Baseline window: 10 nights of 7h (420 min)
        for (offset in 35L..44L) {
            val d = asOf.minusDays(offset)
            sleeps += sleepOn(d, hour = 7, minutes = 420, id = "base-$offset")
        }

        // Current window: 10 nights of 8h (480 min), plus a 30-min afternoon nap each day
        // and one corrupt 20h (1200 min) outlier that must be ignored!
        for (offset in 0L..9L) {
            val d = asOf.minusDays(offset)
            sleeps += sleepOn(d, hour = 7, minutes = 480, id = "cur-night-$offset")
            sleeps += sleepOn(d, hour = 14, minutes = 30, id = "cur-nap-$offset")
        }
        sleeps += sleepOn(asOf.minusDays(11), hour = 22, minutes = 1200, id = "corrupt-outlier")

        val report = TrendAnalyzer.analyze(
            window = TrendAnalyzer.TrendWindow.MONTH,
            asOf = asOf,
            daily = emptyList(),
            sleeps = sleeps,
            zone = zone,
        )

        assertNotNull(report)
        val sleepMetric = report!!.metrics.single { it.label == "睡眠时长" }
        assertEquals("8h0m", sleepMetric.currentText)
        assertEquals("7h0m", sleepMetric.baselineText)
        assertEquals(TrendDirection.IMPROVED, sleepMetric.direction)
    }

    private fun sleepOn(wakeDate: LocalDate, hour: Int, minutes: Long, id: String): SleepSession {
        val end = wakeDate.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        return SleepSession(
            id = id,
            startEpochMs = end - minutes * 60_000L,
            endEpochMs = end,
            totalMinutes = minutes,
            deepMinutes = 60,
            lightMinutes = (minutes - 60).coerceAtLeast(0),
            remMinutes = 0,
            awakeMinutes = 0,
            source = "test",
        )
    }
}
