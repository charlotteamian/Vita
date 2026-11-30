package com.vita.healthtracker.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_3 = object : Migration(1, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        addDailyInsightColumns(db)
        addColumnIfMissing(db, "sleep_session", "sleepScore", "INTEGER")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        addDailyInsightColumns(db)
        addColumnIfMissing(db, "sleep_session", "sleepScore", "INTEGER")
    }
}

val MIGRATION_3_5 = object : Migration(3, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        addExerciseDetailColumns(db)
        createBodyBatteryTable(db)
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        addExerciseDetailColumns(db)
        createBodyBatteryTable(db)
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        createGarminRawTable(db)
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        addExerciseUserColumns(db)
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        addExerciseUserColumns(db)
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        createHabitTables(db)
    }
}

val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        createMoodTable(db)
    }
}

val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        createWeatherTable(db)
    }
}

/**
 * 情绪从「每天一条 (PK=date)」改成「时刻制 (PK=id, 一天可多条)」。
 * 旧的每日记录各转成一条时刻: id=旧 date (唯一), recordedAtEpochMs=原 updatedAtEpochMs。
 */
val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `mood_entry_new` (
                `id` TEXT NOT NULL,
                `date` TEXT NOT NULL,
                `recordedAtEpochMs` INTEGER NOT NULL,
                `moodId` TEXT NOT NULL,
                `note` TEXT NOT NULL DEFAULT '',
                `updatedAtEpochMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `mood_entry_new` (`id`, `date`, `recordedAtEpochMs`, `moodId`, `note`, `updatedAtEpochMs`)
            SELECT `date`, `date`, `updatedAtEpochMs`, `moodId`, `note`, `updatedAtEpochMs` FROM `mood_entry`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `mood_entry`")
        db.execSQL("ALTER TABLE `mood_entry_new` RENAME TO `mood_entry`")
    }
}

/** 天气加自动获取相关列 (来源/气温/WMO code); 已有行默认 source='manual'。 */
val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        addColumnIfMissing(db, "weather_entry", "source", "TEXT NOT NULL DEFAULT 'manual'")
        addColumnIfMissing(db, "weather_entry", "tempMaxC", "REAL")
        addColumnIfMissing(db, "weather_entry", "tempMinC", "REAL")
        addColumnIfMissing(db, "weather_entry", "weatherCode", "INTEGER")
    }
}

/** 自定义情绪表。 */
val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `custom_mood` (
                `id` TEXT NOT NULL,
                `label` TEXT NOT NULL,
                `colorHex` INTEGER NOT NULL,
                `shape` TEXT NOT NULL,
                `valence` INTEGER NOT NULL,
                `isArchived` INTEGER NOT NULL DEFAULT 0,
                `createdAtEpochMs` INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
    }
}

/** 睡眠手动修正 (跨时区旅行手表按出发地时区记录等): 编辑/删除标记 + 原始时间窗, 用于挡外部同步覆盖。 */
val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        addColumnIfMissing(db, "sleep_session", "isEdited", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, "sleep_session", "isDeleted", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, "sleep_session", "originalStartEpochMs", "INTEGER")
        addColumnIfMissing(db, "sleep_session", "originalEndEpochMs", "INTEGER")
    }
}

/** 情绪时刻加「当时天气」列 (一天天气多变, 随情绪记); 可空。 */
val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        addColumnIfMissing(db, "mood_entry", "weatherId", "TEXT")
    }
}

/** 经期记录增加显式 recordType 字段 (period / spotting), 迁移历史「经间出血」备注。 */
val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        addColumnIfMissing(db, "cycle_entry", "recordType", "TEXT NOT NULL DEFAULT 'period'")
        db.execSQL("UPDATE `cycle_entry` SET `recordType` = 'spotting' WHERE `notes` LIKE '%经间出血%'")
    }
}

val ALL_VITA_MIGRATIONS: Array<Migration> = arrayOf(
    MIGRATION_1_3,
    MIGRATION_2_3,
    MIGRATION_3_5,
    MIGRATION_4_5,
    MIGRATION_5_6,
    MIGRATION_6_7,
    MIGRATION_7_8,
    MIGRATION_8_9,
    MIGRATION_9_10,
    MIGRATION_10_11,
    MIGRATION_11_12,
    MIGRATION_12_13,
    MIGRATION_13_14,
    MIGRATION_14_15,
    MIGRATION_15_16,
    MIGRATION_16_17,
)

private fun addDailyInsightColumns(db: SupportSQLiteDatabase) {
    addColumnIfMissing(db, "daily_health", "avgStress", "INTEGER")
    addColumnIfMissing(db, "daily_health", "maxStress", "INTEGER")
    addColumnIfMissing(db, "daily_health", "bodyBatteryHigh", "INTEGER")
    addColumnIfMissing(db, "daily_health", "bodyBatteryLow", "INTEGER")
    addColumnIfMissing(db, "daily_health", "avgSpo2", "INTEGER")
    addColumnIfMissing(db, "daily_health", "avgRespiration", "REAL")
    addColumnIfMissing(db, "daily_health", "hrv", "INTEGER")
    addColumnIfMissing(db, "daily_health", "weightKg", "REAL")
}

private fun addExerciseDetailColumns(db: SupportSQLiteDatabase) {
    addColumnIfMissing(db, "exercise_session", "name", "TEXT")
    addColumnIfMissing(db, "exercise_session", "elapsedMinutes", "INTEGER")
    addColumnIfMissing(db, "exercise_session", "movingMinutes", "INTEGER")
    addColumnIfMissing(db, "exercise_session", "bmrCalories", "REAL")
    addColumnIfMissing(db, "exercise_session", "totalCalories", "REAL")
    addColumnIfMissing(db, "exercise_session", "steps", "INTEGER")
    addColumnIfMissing(db, "exercise_session", "avgCadence", "REAL")
    addColumnIfMissing(db, "exercise_session", "maxCadence", "REAL")
    addColumnIfMissing(db, "exercise_session", "avgSpeed", "REAL")
    addColumnIfMissing(db, "exercise_session", "maxSpeed", "REAL")
    addColumnIfMissing(db, "exercise_session", "elevationGainMeters", "REAL")
    addColumnIfMissing(db, "exercise_session", "elevationLossMeters", "REAL")
    addColumnIfMissing(db, "exercise_session", "minElevationMeters", "REAL")
    addColumnIfMissing(db, "exercise_session", "maxElevationMeters", "REAL")
    addColumnIfMissing(db, "exercise_session", "trainingEffect", "REAL")
    addColumnIfMissing(db, "exercise_session", "anaerobicTrainingEffect", "REAL")
    addColumnIfMissing(db, "exercise_session", "avgStrideLengthMeters", "REAL")
    addColumnIfMissing(db, "exercise_session", "avgPowerWatts", "REAL")
    addColumnIfMissing(db, "exercise_session", "maxPowerWatts", "REAL")
    addColumnIfMissing(db, "exercise_session", "sweatLossMl", "REAL")
    addExerciseUserColumns(db)
}

private fun addExerciseUserColumns(db: SupportSQLiteDatabase) {
    addColumnIfMissing(db, "exercise_session", "customTitle", "TEXT")
    addColumnIfMissing(db, "exercise_session", "customCategory", "TEXT")
    addColumnIfMissing(db, "exercise_session", "note", "TEXT")
    addColumnIfMissing(db, "exercise_session", "isDeleted", "INTEGER NOT NULL DEFAULT 0")
}

private fun createBodyBatteryTable(db: SupportSQLiteDatabase) {
    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `body_battery_sample` (
            `timeEpochMs` INTEGER NOT NULL,
            `level` INTEGER NOT NULL,
            `source` TEXT NOT NULL,
            PRIMARY KEY(`timeEpochMs`)
        )
        """.trimIndent()
    )
}

private fun createGarminRawTable(db: SupportSQLiteDatabase) {
    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `garmin_raw_record` (
            `date` TEXT NOT NULL,
            `domain` TEXT NOT NULL,
            `categoryKey` TEXT NOT NULL,
            `categoryLabel` TEXT NOT NULL,
            `endpointPath` TEXT NOT NULL,
            `payloadJson` TEXT NOT NULL,
            `fetchedAtEpochMs` INTEGER NOT NULL,
            PRIMARY KEY(`date`, `domain`, `categoryKey`)
        )
        """.trimIndent()
    )
}

private fun createHabitTables(db: SupportSQLiteDatabase) {
    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `habit_definition` (
            `id` TEXT NOT NULL,
            `name` TEXT NOT NULL,
            `colorHex` INTEGER NOT NULL,
            `sortOrder` INTEGER NOT NULL DEFAULT 0,
            `createdAtEpochMs` INTEGER NOT NULL,
            `isArchived` INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY(`id`)
        )
        """.trimIndent()
    )
    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `habit_check_in` (
            `habitId` TEXT NOT NULL,
            `date` TEXT NOT NULL,
            `status` INTEGER NOT NULL,
            `updatedAtEpochMs` INTEGER NOT NULL,
            PRIMARY KEY(`habitId`, `date`)
        )
        """.trimIndent()
    )
}

private fun createMoodTable(db: SupportSQLiteDatabase) {
    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `mood_entry` (
            `date` TEXT NOT NULL,
            `moodId` TEXT NOT NULL,
            `note` TEXT NOT NULL DEFAULT '',
            `updatedAtEpochMs` INTEGER NOT NULL,
            PRIMARY KEY(`date`)
        )
        """.trimIndent()
    )
}

private fun createWeatherTable(db: SupportSQLiteDatabase) {
    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `weather_entry` (
            `date` TEXT NOT NULL,
            `weatherId` TEXT NOT NULL,
            `updatedAtEpochMs` INTEGER NOT NULL,
            PRIMARY KEY(`date`)
        )
        """.trimIndent()
    )
}

private fun addColumnIfMissing(
    db: SupportSQLiteDatabase,
    table: String,
    column: String,
    type: String,
) {
    db.query("PRAGMA table_info(`$table`)").use { cursor ->
        val nameIndex = cursor.getColumnIndex("name")
        while (cursor.moveToNext()) {
            if (cursor.getString(nameIndex) == column) return
        }
    }
    db.execSQL("ALTER TABLE `$table` ADD COLUMN `$column` $type")
}
