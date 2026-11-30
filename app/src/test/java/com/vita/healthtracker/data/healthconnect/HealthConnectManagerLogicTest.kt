package com.vita.healthtracker.data.healthconnect

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.MenstruationFlowRecord
import androidx.health.connect.client.records.MenstruationPeriodRecord
import androidx.health.connect.client.records.StepsRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthConnectManagerLogicTest {

    @Test
    fun `requiredReadPermissions and allPermissions toggle menstruation permissions cleanly`() {
        val readWith = HealthConnectManager.requiredReadPermissions(includeMenstruation = true)
        val readWithout = HealthConnectManager.requiredReadPermissions(includeMenstruation = false)
        val allWith = HealthConnectManager.allPermissions(includeMenstruation = true)
        val allWithout = HealthConnectManager.allPermissions(includeMenstruation = false)

        val flowRead = HealthPermission.getReadPermission(MenstruationFlowRecord::class)
        val periodRead = HealthPermission.getReadPermission(MenstruationPeriodRecord::class)
        val flowWrite = HealthPermission.getWritePermission(MenstruationFlowRecord::class)

        assertTrue(flowRead in readWith && periodRead in readWith)
        assertFalse(flowRead in readWithout)
        assertFalse(periodRead in readWithout)

        assertTrue(flowWrite in allWith)
        assertFalse(flowWrite in allWithout)
        assertEquals(HealthConnectManager.ALL_PERMISSIONS, allWith)
        assertEquals(HealthConnectManager.READ_PERMISSIONS, readWith)
    }

    @Test
    fun `allowedAggregateMetrics intersects strictly with granted permissions`() {
        val partialGranted = setOf(
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(DistanceRecord::class),
        )

        val metrics = HealthConnectManager.allowedAggregateMetrics(partialGranted)

        assertEquals(setOf(StepsRecord.COUNT_TOTAL, DistanceRecord.DISTANCE_TOTAL), metrics)
        assertTrue(HealthConnectManager.allowedAggregateMetrics(emptySet()).isEmpty())
    }
}
