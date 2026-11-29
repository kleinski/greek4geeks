package de.kleinski.greek4geeks.data.dto

import de.kleinski.greek4geeks.data.local.assets.AssetContentDataSource
import de.kleinski.greek4geeks.domain.model.Exercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContentDeserializationTest {

    private val json = AssetContentDataSource.defaultContentJson()

    private fun contentDir(): File {
        val candidates = listOf(
            File("src/main/assets/content"),
            File("app/src/main/assets/content")
        )
        return candidates.first { it.isDirectory }
    }

    @Test
    fun allBundledAssets_deserializeCleanlyAndMatchReferences() {
        val root = contentDir()
        val manifest = json.decodeFromString<ManifestDto>(File(root, "manifest.json").readText()).toDomain()
        assertEquals("0.1.0", manifest.schemaVersion)
        assertEquals(4, manifest.modules.size)
        assertEquals(5, manifest.tables.size)

        val glossary = json.decodeFromString<GlossaryFileDto>(File(root, "glossary.json").readText()).toDomain()
        assertTrue("Expected >= 10 glossary entries", glossary.size >= 10)

        val tables = manifest.tables.associate { summary ->
            val dto = json.decodeFromString<GrammarTableDto>(File(root, summary.path).readText())
            summary.id to dto.toDomain()
        }

        val modules = manifest.modules.map { summary ->
            json.decodeFromString<GrammarModuleDto>(File(root, summary.path).readText()).toDomain()
        }

        val allExercises = modules.flatMap { it.exercises }
        assertTrue(allExercises.any { it is Exercise.ClozeMc })
        assertTrue(allExercises.any { it is Exercise.SentenceOrder })
        assertTrue(allExercises.any { it is Exercise.TableDrill })
        assertTrue(allExercises.any { it is Exercise.ContrastChoice })

        // Verify all table drills reference valid tables and cell coordinates
        allExercises.filterIsInstance<Exercise.TableDrill>().forEach { drill ->
            val table = tables[drill.tableRef]
            assertTrue("Missing table ${drill.tableRef}", table != null)
            drill.blankCells.forEach { coord ->
                val row = table!!.rows.firstOrNull { it.id == coord.rowId }
                assertTrue("Missing row ${coord.rowId} in ${drill.tableRef}", row != null)
                assertTrue(
                    "Missing col ${coord.colId} in ${drill.tableRef}:${coord.rowId}",
                    row!!.cells.containsKey(coord.colId)
                )
            }
        }
    }
}
