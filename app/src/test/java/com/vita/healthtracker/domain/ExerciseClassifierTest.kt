package com.vita.healthtracker.domain

import androidx.health.connect.client.records.ExerciseSessionRecord
import com.vita.healthtracker.data.local.entity.ExerciseSession
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseClassifierTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun `high HR brisk walk stays walking instead of intense fitness`() {
        val walk = session(
            type = ExerciseSessionRecord.EXERCISE_TYPE_WALKING.toString(),
            name = "Brisk Walk",
            durationMinutes = 45,
            activeCalories = 320.0,
            avgHeartRate = 138,
            elevationGainMeters = 45.0,
        )

        val category = ExerciseClassifier.displayCategory(walk)
        assertEquals("步行", ExerciseClassifier.displayName(category))
        assertNotEquals("强度健身", ExerciseClassifier.displayName(category))
    }

    @Test
    fun `treadmill and hiking preserve canonical categories`() {
        val hcTreadmill = session(type = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL.toString())
        val garminTreadmill = session(type = "treadmill_running", name = "Treadmill Running")
        val hcHiking = session(type = ExerciseSessionRecord.EXERCISE_TYPE_HIKING.toString(), avgHeartRate = 145, elevationGainMeters = 300.0)
        val garminHiking = session(type = "hiking", name = "Mountain Hike", avgHeartRate = 140)

        assertEquals("跑步", ExerciseClassifier.displayName(ExerciseClassifier.displayCategory(hcTreadmill)))
        assertEquals("跑步机", ExerciseClassifier.displayTitle(hcTreadmill))
        assertEquals("跑步", ExerciseClassifier.displayName(ExerciseClassifier.displayCategory(garminTreadmill)))
        assertEquals("徒步", ExerciseClassifier.displayName(ExerciseClassifier.displayCategory(hcHiking)))
        assertEquals("徒步", ExerciseClassifier.displayName(ExerciseClassifier.displayCategory(garminHiking)))
    }

    @Test
    fun `maps official HC running walking yoga strength swimming constants`() {
        assertEquals("跑步", ExerciseClassifier.displayName(ExerciseClassifier.displayCategory(session(type = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING.toString()))))
        assertEquals("步行", ExerciseClassifier.displayName(ExerciseClassifier.displayCategory(session(type = ExerciseSessionRecord.EXERCISE_TYPE_WALKING.toString()))))
        assertEquals("瑜伽/拉伸", ExerciseClassifier.displayName(ExerciseClassifier.displayCategory(session(type = ExerciseSessionRecord.EXERCISE_TYPE_YOGA.toString()))))
        assertEquals("力量训练", ExerciseClassifier.displayName(ExerciseClassifier.displayCategory(session(type = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING.toString()))))
        assertEquals("游泳", ExerciseClassifier.displayName(ExerciseClassifier.displayCategory(session(type = ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL.toString()))))
    }

    @Test
    fun `night short walks are shown by default and only hidden when opted in`() {
        val startMs = LocalDate.of(2026, 6, 10)
            .atTime(2, 30)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val nightWalk = session(
            type = "walking",
            startEpochMs = startMs,
            durationMinutes = 8,
            activeCalories = 18.0,
            avgHeartRate = 85,
        )

        // 默认不静默隐藏夜班/凌晨运动
        assertTrue(ExerciseClassifier.shouldShowInStats(nightWalk, zone))
        assertTrue(ExerciseClassifier.shouldShowInStats(nightWalk, zone, hideShortNightWalks = false))
        // 显式开启过滤后隐藏凌晨极短低强度步行
        assertFalse(ExerciseClassifier.shouldShowInStats(nightWalk, zone, hideShortNightWalks = true))

        // 凌晨高强度/长时长步行即使开启过滤也保留
        val realNightWalk = nightWalk.copy(durationMinutes = 30, activeCalories = 140.0, avgHeartRate = 115)
        assertTrue(ExerciseClassifier.shouldShowInStats(realNightWalk, zone, hideShortNightWalks = true))
    }

    private fun session(
        type: String,
        name: String? = null,
        startEpochMs: Long = LocalDate.of(2026, 6, 10).atTime(18, 0).atZone(zone).toInstant().toEpochMilli(),
        durationMinutes: Long = 30,
        activeCalories: Double? = 200.0,
        avgHeartRate: Int? = 130,
        elevationGainMeters: Double? = null,
    ): ExerciseSession = ExerciseSession(
        id = "ex-$type-$startEpochMs",
        type = type,
        name = name,
        startEpochMs = startEpochMs,
        endEpochMs = startEpochMs + durationMinutes * 60_000L,
        durationMinutes = durationMinutes,
        distanceMeters = 3000.0,
        activeCalories = activeCalories,
        avgHeartRate = avgHeartRate,
        maxHeartRate = avgHeartRate?.plus(20),
        elevationGainMeters = elevationGainMeters,
        source = "test",
    )
}
