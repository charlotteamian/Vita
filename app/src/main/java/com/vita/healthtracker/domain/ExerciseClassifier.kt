package com.vita.healthtracker.domain

import androidx.health.connect.client.records.ExerciseSessionRecord
import com.vita.healthtracker.data.local.entity.ExerciseSession
import java.time.Instant
import java.time.ZoneId

object ExerciseClassifier {
    private const val IntenseFitness = "intense_fitness"
    private const val GentleWalking = "gentle_walking"
    private const val Hiking = "hiking"
    private const val Running = "running"
    private const val Cycling = "cycling"
    private const val Strength = "strength"
    private const val Swimming = "swimming"
    private const val Yoga = "yoga"
    private const val Other = "other"

    data class CategoryOption(val key: String, val label: String)

    val editableCategories = listOf(
        CategoryOption(GentleWalking, "步行"),
        CategoryOption(Hiking, "徒步"),
        CategoryOption(IntenseFitness, "强度健身"),
        CategoryOption(Running, "跑步"),
        CategoryOption(Cycling, "骑行"),
        CategoryOption(Strength, "力量训练"),
        CategoryOption(Swimming, "游泳"),
        CategoryOption(Yoga, "瑜伽/拉伸"),
        CategoryOption(Other, "其他"),
    )

    /**
     * 尊重源运动类型的规范分类:
     *  - Walking 保持步行，不再因心率/坡度/热量高而被强行改判为「强度健身」
     *  - Treadmill 保持跑步，Hiking 保持徒步
     *  - 仅用户显式设置了 customCategory 时优先采用自定义分类
     */
    fun displayCategory(exercise: ExerciseSession): String {
        exercise.customCategory?.takeIf { it.isNotBlank() }?.let {
            return canonicalCategory(it, exercise.name.orEmpty())
        }
        return canonicalCategory(exercise.type, exercise.name.orEmpty())
    }

    fun displayName(category: String): String = when (category) {
        IntenseFitness -> "强度健身"
        GentleWalking -> "步行"
        Hiking -> "徒步"
        Running -> "跑步"
        Cycling -> "骑行"
        Strength -> "力量训练"
        Swimming -> "游泳"
        Yoga -> "瑜伽/拉伸"
        Other -> "其他"
        else -> ExerciseTypeNames.nameOf(category)
    }

    fun displayTitle(exercise: ExerciseSession): String =
        exercise.customTitle
            ?.takeIf { it.isNotBlank() }
            ?: exercise.name?.takeIf { it.isNotBlank() }
            ?: run {
                val rawTypeName = ExerciseTypeNames.nameOf(exercise.type)
                if (rawTypeName != "运动" && exercise.customCategory.isNullOrBlank()) {
                    rawTypeName
                } else {
                    displayName(displayCategory(exercise))
                }
            }

    /**
     * 默认展示所有运动记录 (hideShortNightWalks = false)，避免误隐藏夜班/早起用户的真实运动；
     * 仅当用户主动开启过滤选项时，才过滤凌晨低强度极短自动步行。
     */
    fun shouldShowInStats(
        exercise: ExerciseSession,
        zone: ZoneId = ZoneId.systemDefault(),
        hideShortNightWalks: Boolean = false,
    ): Boolean {
        if (!hideShortNightWalks) return true
        val category = displayCategory(exercise)
        val hour = Instant.ofEpochMilli(exercise.startEpochMs).atZone(zone).hour
        val calories = exercise.activeCalories ?: exercise.totalCalories ?: 0.0
        val avgHr = exercise.avgHeartRate ?: 0
        val suspiciousNightAutoWalk = category == GentleWalking &&
            hour in 0..5 &&
            exercise.durationMinutes <= 12L &&
            calories <= 25.0 &&
            avgHr < 100
        return !suspiciousNightAutoWalk
    }

    private fun canonicalCategory(key: String, name: String): String {
        val trimmed = key.trim()
        trimmed.toIntOrNull()?.let { hcType ->
            return canonicalHealthConnectCategory(hcType, trimmed)
        }
        val k = trimmed.lowercase()
        val n = name.lowercase()
        return when {
            k == Hiking || k.contains("hiking") || k.contains("mountaineering") -> Hiking
            k == Running || k.contains("running") || k.contains("treadmill") -> Running
            k == GentleWalking || k.contains("walking") -> GentleWalking
            k == Cycling || k.contains("cycling") || k.contains("biking") -> Cycling
            k == Strength || k.contains("strength") || k.contains("weight") -> Strength
            k == Swimming || k.contains("swimming") -> Swimming
            k == Yoga || k.contains("yoga") || k.contains("pilates") || k.contains("stretch") ||
                k.contains("breathwork") -> Yoga
            k == IntenseFitness || k.contains("cardio") || k.contains("fitness") ||
                k.contains("hiit") || k.contains("elliptical") || k.contains("floor_climbing") ||
                k.contains("stair") || k.contains("indoor_rowing") -> IntenseFitness
            k == Other -> Other
            // 仅当源类型本身未知时，才参考名称兜底
            n.contains("徒步") || n.contains("登山") || n.contains("hike") -> Hiking
            n.contains("跑步机") || n.contains("跑") || n.contains("treadmill") || n.contains("run") -> Running
            n.contains("步行") || n.contains("健走") || n.contains("walk") -> GentleWalking
            n.contains("骑") || n.contains("bike") || n.contains("cycl") -> Cycling
            n.contains("力量") || n.contains("举重") || n.contains("strength") -> Strength
            n.contains("游泳") || n.contains("swim") -> Swimming
            n.contains("瑜伽") || n.contains("拉伸") || n.contains("普拉提") || n.contains("yoga") -> Yoga
            n.contains("cardio") || n.contains("有氧") || n.contains("hiit") -> IntenseFitness
            else -> trimmed
        }
    }

    private fun canonicalHealthConnectCategory(hcType: Int, rawKey: String): String = when (hcType) {
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> GentleWalking
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_SNOWSHOEING -> Hiking
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> Running
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> Cycling
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
        ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> Strength
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> Swimming
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA,
        ExerciseSessionRecord.EXERCISE_TYPE_PILATES,
        ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING,
        ExerciseSessionRecord.EXERCISE_TYPE_GUIDED_BREATHING -> Yoga
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING,
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL,
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING,
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE,
        ExerciseSessionRecord.EXERCISE_TYPE_BOOT_CAMP,
        ExerciseSessionRecord.EXERCISE_TYPE_EXERCISE_CLASS,
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> IntenseFitness
        ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT -> Other
        else -> rawKey
    }
}
