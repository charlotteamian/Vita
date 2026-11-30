package com.vita.healthtracker.data.apple

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleHealthImporterTest {

    @Test
    fun `source priority ranks Apple Watch above iPhone above third party`() {
        val watch = appleSourcePriority("My Apple Watch", null)
        val iphone = appleSourcePriority("My iPhone", null)
        val thirdParty = appleSourcePriority("Garmin Connect", null)

        assertTrue(watch > iphone)
        assertTrue(iphone > thirdParty)
    }

    @Test
    fun `interval deduplicator prefers Apple Watch over overlapping iPhone and keeps uncovered iPhone intervals`() {
        val list = IntervalList()
        val t0 = 1_780_000_000_000L
        val min = 60_000L

        // Apple Watch (priority 3, sourceId 1): [0, 20m] -> 900 steps
        list.add(t0, t0 + 10 * min, 500.0, priority = 3, sourceId = 1)
        list.add(t0 + 10 * min, t0 + 20 * min, 400.0, priority = 3, sourceId = 1)

        // iPhone (priority 2, sourceId 2):
        // - [0, 15m] fully overlapped by Watch -> 0 added
        // - [10m, 30m] half overlapped (10m uncovered of 20m) -> 50% of 600 = 300 added
        // - [60m, 70m] uncovered -> 200 added
        list.add(t0, t0 + 15 * min, 700.0, priority = 2, sourceId = 2)
        list.add(t0 + 10 * min, t0 + 30 * min, 600.0, priority = 2, sourceId = 2)
        list.add(t0 + 60 * min, t0 + 70 * min, 200.0, priority = 2, sourceId = 2)

        // Third-party (priority 1, sourceId 3):
        // - [0, 30m] fully covered by Watch + iPhone -> 0 added
        // - [120m, 130m] uncovered -> 100 added
        list.add(t0, t0 + 30 * min, 800.0, priority = 1, sourceId = 3)
        list.add(t0 + 120 * min, t0 + 130 * min, 100.0, priority = 1, sourceId = 3)

        assertEquals(1500.0, list.deduplicatedSum(), 0.01)
    }

    @Test
    fun `sleep clustering splits nighttime sleep and afternoon nap across 90-minute gap`() {
        fun ms(day: Int, hour: Int, minute: Int = 0): Long =
            LocalDateTime.of(2026, 6, day, hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

        val segments = listOf(
            // Night sleep: 23:00 -> 07:00 (with brief 20-min awake gap inside -> stays ONE session)
            AppleSleepSegment(ms(9, 23, 0), ms(10, 2, 0), AppleSleepStage.DEEP, "apple watch", 3),
            AppleSleepSegment(ms(10, 2, 20), ms(10, 7, 0), AppleSleepStage.LIGHT, "apple watch", 3),
            // Afternoon nap: 14:00 -> 14:45 (7-hour gap > 90 min -> MUST split into separate session)
            AppleSleepSegment(ms(10, 14, 0), ms(10, 14, 45), AppleSleepStage.LIGHT, "apple watch", 3),
            // Overlapping iPhone InBed for the same night -> lower priority, must not duplicate or inflate
            AppleSleepSegment(ms(9, 22, 45), ms(10, 7, 15), AppleSleepStage.IN_BED, "iphone", 2),
        )

        val sessions = clusterAppleSleepSegments(segments)

        assertEquals(2, sessions.size)
        val night = sessions[0]
        val nap = sessions[1]
        assertEquals(ms(9, 23, 0), night.startEpochMs)
        assertEquals(ms(10, 7, 0), night.endEpochMs)
        assertEquals(460L, night.totalMinutes) // 180 deep + 280 light
        assertEquals(ms(10, 14, 0), nap.startEpochMs)
        assertEquals(ms(10, 14, 45), nap.endEpochMs)
        assertEquals(45L, nap.totalMinutes)
    }

    @Test
    fun `openXmlStreamFromRaw enforces decompressed byte cap against zip bombs and rejects missing export xml`() {
        // Zip with export.xml exceeding custom tiny cap (64 bytes)
        val bombZip = ByteArrayOutputStream().apply {
            ZipOutputStream(this).use { zos ->
                zos.putNextEntry(ZipEntry("apple_health_export/export.xml"))
                zos.write("A".repeat(256).toByteArray())
                zos.closeEntry()
            }
        }.toByteArray()

        assertThrows(IllegalStateException::class.java) {
            openXmlStreamFromRaw(ByteArrayInputStream(bombZip), maxDecompressedBytes = 64L).use { stream ->
                stream.readBytes()
            }
        }

        // Zip without export.xml
        val missingZip = ByteArrayOutputStream().apply {
            ZipOutputStream(this).use { zos ->
                zos.putNextEntry(ZipEntry("other.txt"))
                zos.write("hello".toByteArray())
                zos.closeEntry()
            }
        }.toByteArray()

        assertThrows(IllegalStateException::class.java) {
            openXmlStreamFromRaw(ByteArrayInputStream(missingZip), maxDecompressedBytes = 1024L).use { stream ->
                stream.readBytes()
            }
        }
    }
}
