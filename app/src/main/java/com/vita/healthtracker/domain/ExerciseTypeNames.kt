package com.vita.healthtracker.domain

import androidx.health.connect.client.records.ExerciseSessionRecord

/**
 * ExerciseSessionRecord.EXERCISE_TYPE_* 到中文名的映射。
 * 全部使用 androidx.health.connect.client.records.ExerciseSessionRecord 官方常量，避免硬编码编号漂移。
 */
object ExerciseTypeNames {

    private val names: Map<Int, String> = mapOf(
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

    private val garminNames = mapOf(
        "running" to "跑步",
        "street_running" to "跑步",
        "track_running" to "跑步",
        "trail_running" to "越野跑",
        "treadmill_running" to "跑步机",
        "walking" to "步行",
        "casual_walking" to "步行",
        "speed_walking" to "健走",
        "hiking" to "徒步",
        "cycling" to "骑行",
        "road_biking" to "公路骑行",
        "mountain_biking" to "山地骑行",
        "indoor_cycling" to "室内骑行",
        "strength_training" to "力量训练",
        "cardio_training" to "有氧训练",
        "hiit" to "高强度间歇",
        "fitness_equipment" to "器械训练",
        "elliptical" to "椭圆机",
        "indoor_rowing" to "划船机",
        "rowing" to "划船",
        "pool_swimming" to "泳池游泳",
        "open_water_swimming" to "开放水域游泳",
        "yoga" to "瑜伽",
        "pilates" to "普拉提",
        "breathwork" to "呼吸训练",
        "floor_climbing" to "楼梯机",
        "mountaineering" to "登山",
        "skiing" to "滑雪",
        "snowboarding" to "单板滑雪",
        "golf" to "高尔夫",
    )

    fun nameOf(type: Int): String = names[type] ?: "运动"

    fun nameOf(typeString: String): String {
        typeString.trim().toIntOrNull()?.let { return nameOf(it) }
        val key = typeString.trim().lowercase()
        garminNames[key]?.let { return it }
        return key
            .split('_', '-', ' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { it.replaceFirstChar(Char::titlecase) }
            .ifBlank { "运动" }
    }
}
