package com.vita.healthtracker.domain

import com.vita.healthtracker.data.local.entity.DailyHealthSnapshot
import com.vita.healthtracker.data.local.entity.SleepSession
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyBriefAnalyzerTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun `afternoon nap does not replace primary night sleep in trajectory evaluation`() {
        val today = LocalDate.of(2026, 6, 15)
        val yesterday = today.minusDays(1)

        val baselineDaily = (2..20).map { offset ->
            daily(today.minusDays(offset.toLong()), rhr = 55, stress = 22, bbHigh = 88)
        }
        val baselineSleep = (2..20).map { offset ->
            nightSleep(today.minusDays(offset.toLong()), minutes = 480)
        }

        val yesterdayDaily = daily(yesterday, rhr = 55, stress = 22, bbHigh = 88)
        val yesterdayNight = nightSleep(yesterday, minutes = 480)
        val yesterdayNap = napSleep(yesterday, minutes = 35)
        val todayDaily = daily(today, rhr = 55, stress = 22, bbHigh = 88)
        val todayNight = nightSleep(today, minutes = 480)

        val todayScore = requireNotNull(
            ReadinessEngine.evaluate(
                date = today.toString(),
                today = todayDaily,
                lastSleep = todayNight,
                baselineDaily = baselineDaily + yesterdayDaily,
                baselineSleep = baselineSleep + yesterdayNight,
                zone = zone,
            )
        )

        val briefWithoutNap = DailyBriefAnalyzer.analyze(
            date = today,
            score = todayScore,
            today = todayDaily,
            lastSleep = todayNight,
            historyDaily = baselineDaily + yesterdayDaily,
            historySleep = baselineSleep + yesterdayNight,
            monthTrend = null,
            zone = zone,
        )
        val briefWithNap = DailyBriefAnalyzer.analyze(
            date = today,
            score = todayScore,
            today = todayDaily,
            lastSleep = todayNight,
            historyDaily = baselineDaily + yesterdayDaily,
            historySleep = baselineSleep + yesterdayNight + yesterdayNap,
            monthTrend = null,
            zone = zone,
        )

        val yesterdayScoreWithoutNap = briefWithoutNap.trajectory.first { it.date == yesterday }.score
        val yesterdayScoreWithNap = briefWithNap.trajectory.first { it.date == yesterday }.score

        assertNotNull(yesterdayScoreWithoutNap)
        assertEquals(
            "Afternoon nap ending later must not overwrite 8h primary night sleep",
            yesterdayScoreWithoutNap,
            yesterdayScoreWithNap,
        )
    }

    @Test
    fun `comparison label uses actual day offset when yesterday has no score`() {
        val today = LocalDate.of(2026, 6, 15)
        val threeDaysAgo = today.minusDays(3)

        val historyDaily = listOf(
            daily(threeDaysAgo, rhr = 64, stress = 48, bbHigh = 55),
        )
        val historySleep = listOf(
            nightSleep(threeDaysAgo, minutes = 320),
        )
        val todayDaily = daily(today, rhr = 52, stress = 18, bbHigh = 94)
        val todaySleep = nightSleep(today, minutes = 490)

        val todayScore = requireNotNull(
            ReadinessEngine.evaluate(
                date = today.toString(),
                today = todayDaily,
                lastSleep = todaySleep,
                baselineDaily = historyDaily,
                baselineSleep = historySleep,
                zone = zone,
            )
        )

        val brief = DailyBriefAnalyzer.analyze(
            date = today,
            score = todayScore,
            today = todayDaily,
            lastSleep = todaySleep,
            historyDaily = historyDaily,
            historySleep = historySleep,
            monthTrend = null,
            zone = zone,
        )

        val changeText = requireNotNull(brief.changeText)
        assertTrue("Expected multi-day label '3天前', got: $changeText", changeText.contains("3天前"))
        assertFalse("Must not misleadingly say '昨日' when yesterday is missing: $changeText", changeText.contains("昨日"))
    }

    @Test
    fun `comparison label says yesterday when previous day has score`() {
        val today = LocalDate.of(2026, 6, 15)
        val yesterday = today.minusDays(1)

        val historyDaily = listOf(daily(yesterday, rhr = 56, stress = 25, bbHigh = 80))
        val historySleep = listOf(nightSleep(yesterday, minutes = 450))
        val todayDaily = daily(today, rhr = 54, stress = 20, bbHigh = 90)
        val todaySleep = nightSleep(today, minutes = 480)

        val todayScore = requireNotNull(
            ReadinessEngine.evaluate(
                date = today.toString(),
                today = todayDaily,
                lastSleep = todaySleep,
                baselineDaily = historyDaily,
                baselineSleep = historySleep,
                zone = zone,
            )
        )

        val brief = DailyBriefAnalyzer.analyze(
            date = today,
            score = todayScore,
            today = todayDaily,
            lastSleep = todaySleep,
            historyDaily = historyDaily,
            historySleep = historySleep,
            monthTrend = null,
            zone = zone,
        )

        val changeText = requireNotNull(brief.changeText)
        assertTrue("Expected '昨日' when yesterday is present, got: $changeText", changeText.contains("昨日"))
    }

    private fun daily(date: LocalDate, rhr: Int, stress: Int, bbHigh: Int): DailyHealthSnapshot =
        DailyHealthSnapshot(
            date = date.toString(),
            restingHeartRate = rhr,
            avgStress = stress,
            bodyBatteryHigh = bbHigh,
            avgSpo2 = 98,
        )

    private fun nightSleep(wakeDate: LocalDate, minutes: Long): SleepSession {
        val end = wakeDate.atTime(7, 0).atZone(zone).toInstant().toEpochMilli()
        return SleepSession(
            id = "night-$wakeDate",
            startEpochMs = end - minutes * 60_000L,
            endEpochMs = end,
            totalMinutes = minutes,
            deepMinutes = minutes / 5,
            lightMinutes = minutes / 2,
            remMinutes = minutes / 5,
            awakeMinutes = 10,
            source = "test",
        )
    }

    private fun napSleep(date: LocalDate, minutes: Long): SleepSession {
        val end = date.atTime(14, 35).atZone(zone).toInstant().toEpochMilli()
        return SleepSession(
            id = "nap-$date",
            startEpochMs = end - minutes * 60_000L,
            endEpochMs = end,
            totalMinutes = minutes,
            deepMinutes = 0,
            lightMinutes = minutes,
            remMinutes = 0,
            awakeMinutes = 0,
            source = "test",
        )
    }
}
