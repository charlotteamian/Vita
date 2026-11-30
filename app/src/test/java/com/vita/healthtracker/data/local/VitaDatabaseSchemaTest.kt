package com.vita.healthtracker.data.local

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VitaDatabaseSchemaTest {

    @Test
    fun `exported Room schema files exist for versions 1 to 3 and 5 to 17`() {
        val schemaDir = schemaDirectory()
        assertTrue("Schema directory missing: ${schemaDir.path}", schemaDir.isDirectory)

        val expectedVersions = (1..3) + (5..17)
        expectedVersions.forEach { version ->
            val file = File(schemaDir, "$version.json")
            assertTrue("Missing Room schema file ${file.name}", file.isFile && file.length() > 0)
        }
    }

    @Test
    fun `schema v17 defines cycle_entry recordType with default period and matches migration list`() {
        val v17File = File(schemaDirectory(), "17.json")
        val root = Json.parseToJsonElement(v17File.readText()).jsonObject
        val database = root.getValue("database").jsonObject
        assertEquals(17, database.getValue("version").jsonPrimitive.int)

        val cycleEntity = database.getValue("entities").jsonArray
            .map { it.jsonObject }
            .firstOrNull { it.getValue("tableName").jsonPrimitive.content == "cycle_entry" }
        assertNotNull("cycle_entry entity missing in v17 schema", cycleEntity)

        val recordTypeField = cycleEntity!!.getValue("fields").jsonArray
            .map { it.jsonObject }
            .firstOrNull { it.getValue("columnName").jsonPrimitive.content == "recordType" }
        assertNotNull("cycle_entry.recordType column missing in v17 schema", recordTypeField)
        assertEquals("TEXT", recordTypeField!!.getValue("affinity").jsonPrimitive.content)
        assertTrue(recordTypeField.getValue("notNull").jsonPrimitive.boolean)
        assertEquals("'period'", recordTypeField.getValue("defaultValue").jsonPrimitive.content)

        assertTrue(
            "ALL_VITA_MIGRATIONS must include MIGRATION_16_17",
            ALL_VITA_MIGRATIONS.any { it.startVersion == 16 && it.endVersion == 17 },
        )
    }

    private fun schemaDirectory(): File {
        val relative = "schemas/com.vita.healthtracker.data.local.VitaDatabase"
        val direct = File(relative)
        return if (direct.exists()) direct else File("app/$relative")
    }
}
