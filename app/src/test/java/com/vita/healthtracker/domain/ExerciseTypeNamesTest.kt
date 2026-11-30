package com.vita.healthtracker.domain

import androidx.health.connect.client.records.ExerciseSessionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ExerciseTypeNamesTest {

    @Test
    fun `maps every official Health Connect EXERCISE_TYPE constant accurately`() {
        val expectedMappings = mapOf(
            ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT to "其他运动",
            ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON to "羽毛球",
            ExerciseSessionRecord.EXERCISE_TYPE_BASEBALL to "棒球",
            ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL to "篮球",
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING to "骑行",
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY to "动感单车",
            ExerciseSessionRecord.EXERCISE_TYPE_BOOT_CAMP to "训练营",
            ExerciseSessionRecord.EXERCISE_TYPE_BOXING to "拳击",
            ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS to "徒手健身",
            ExerciseSessionRecord.EXERCISE_TYPE_CRICKET to "板球",
            ExerciseSessionRecord.EXERCISE_TYPE_DANCING to "跳舞",
            ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL to "椭圆机",
            ExerciseSessionRecord.EXERCISE_TYPE_EXERCISE_CLASS to "团课训练",
            ExerciseSessionRecord.EXERCISE_TYPE_FENCING to "击剑",
            ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AMERICAN to "美式足球",
            ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AUSTRALIAN to "澳式足球",
            ExerciseSessionRecord.EXERCISE_TYPE_FRISBEE_DISC to "飞盘",
            ExerciseSessionRecord.EXERCISE_TYPE_GOLF to "高尔夫",
            ExerciseSessionRecord.EXERCISE_TYPE_GUIDED_BREATHING to "引导呼吸",
            ExerciseSessionRecord.EXERCISE_TYPE_GYMNASTICS to "体操",
            ExerciseSessionRecord.EXERCISE_TYPE_HANDBALL to "手球",
            ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING to "高强度间歇",
            ExerciseSessionRecord.EXERCISE_TYPE_HIKING to "徒步",
            ExerciseSessionRecord.EXERCISE_TYPE_ICE_HOCKEY to "冰球",
            ExerciseSessionRecord.EXERCISE_TYPE_ICE_SKATING to "滑冰",
            ExerciseSessionRecord.EXERCISE_TYPE_MARTIAL_ARTS to "武术",
            ExerciseSessionRecord.EXERCISE_TYPE_PADDLING to "划桨",
            ExerciseSessionRecord.EXERCISE_TYPE_PARAGLIDING to "滑翔伞",
            ExerciseSessionRecord.EXERCISE_TYPE_PILATES to "普拉提",
            ExerciseSessionRecord.EXERCISE_TYPE_RACQUETBALL to "壁球",
            ExerciseSessionRecord.EXERCISE_TYPE_ROCK_CLIMBING to "攀岩",
            ExerciseSessionRecord.EXERCISE_TYPE_ROLLER_HOCKEY to "轮滑曲棍球",
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING to "划船",
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE to "划船机",
            ExerciseSessionRecord.EXERCISE_TYPE_RUGBY to "橄榄球",
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING to "跑步",
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL to "跑步机",
            ExerciseSessionRecord.EXERCISE_TYPE_SAILING to "帆船",
            ExerciseSessionRecord.EXERCISE_TYPE_SCUBA_DIVING to "水肺潜水",
            ExerciseSessionRecord.EXERCISE_TYPE_SKATING to "滑冰/轮滑",
            ExerciseSessionRecord.EXERCISE_TYPE_SKIING to "滑雪",
            ExerciseSessionRecord.EXERCISE_TYPE_SNOWBOARDING to "单板滑雪",
            ExerciseSessionRecord.EXERCISE_TYPE_SNOWSHOEING to "雪鞋徒步",
            ExerciseSessionRecord.EXERCISE_TYPE_SOCCER to "足球",
            ExerciseSessionRecord.EXERCISE_TYPE_SOFTBALL to "垒球",
            ExerciseSessionRecord.EXERCISE_TYPE_SQUASH to "壁球",
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING to "爬楼梯",
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE to "楼梯机",
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING to "力量训练",
            ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING to "拉伸",
            ExerciseSessionRecord.EXERCISE_TYPE_SURFING to "冲浪",
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER to "开放水域游泳",
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL to "泳池游泳",
            ExerciseSessionRecord.EXERCISE_TYPE_TABLE_TENNIS to "乒乓球",
            ExerciseSessionRecord.EXERCISE_TYPE_TENNIS to "网球",
            ExerciseSessionRecord.EXERCISE_TYPE_VOLLEYBALL to "排球",
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING to "步行",
            ExerciseSessionRecord.EXERCISE_TYPE_WATER_POLO to "水球",
            ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING to "举重",
            ExerciseSessionRecord.EXERCISE_TYPE_WHEELCHAIR to "轮椅运动",
            ExerciseSessionRecord.EXERCISE_TYPE_YOGA to "瑜伽",
        )

        expectedMappings.forEach { (typeInt, expectedName) ->
            assertEquals("Failed for int type $typeInt", expectedName, ExerciseTypeNames.nameOf(typeInt))
            assertEquals("Failed for string type $typeInt", expectedName, ExerciseTypeNames.nameOf(typeInt.toString()))
        }
    }

    @Test
    fun `regression checks for previously broken hardcoded integers`() {
        // 之前错误映射: 56->瑜伽 (实为跑步), 79->未知 (实为步行), 37->跑步 (实为徒步), 83->未知 (实为瑜伽)
        assertEquals("跑步", ExerciseTypeNames.nameOf(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING))
        assertNotEquals("瑜伽", ExerciseTypeNames.nameOf(56))
        assertEquals("步行", ExerciseTypeNames.nameOf(ExerciseSessionRecord.EXERCISE_TYPE_WALKING))
        assertEquals("徒步", ExerciseTypeNames.nameOf(ExerciseSessionRecord.EXERCISE_TYPE_HIKING))
        assertEquals("瑜伽", ExerciseTypeNames.nameOf(ExerciseSessionRecord.EXERCISE_TYPE_YOGA))
        assertEquals("力量训练", ExerciseTypeNames.nameOf(ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING))
        assertEquals("泳池游泳", ExerciseTypeNames.nameOf(ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL))
    }

    @Test
    fun `maps Garmin string keys and unknown fallback cleanly`() {
        assertEquals("跑步机", ExerciseTypeNames.nameOf("treadmill_running"))
        assertEquals("步行", ExerciseTypeNames.nameOf("walking"))
        assertEquals("徒步", ExerciseTypeNames.nameOf("hiking"))
        assertEquals("Custom Sport", ExerciseTypeNames.nameOf("custom_sport"))
        assertEquals("运动", ExerciseTypeNames.nameOf("   "))
    }
}
