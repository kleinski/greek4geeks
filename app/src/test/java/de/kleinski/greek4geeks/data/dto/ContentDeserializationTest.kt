package de.kleinski.greek4geeks.data.dto

import de.kleinski.greek4geeks.data.local.assets.AssetContentDataSource
import de.kleinski.greek4geeks.data.remote.SemVerComparator
import de.kleinski.greek4geeks.domain.model.Exercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun allBundledAssets_deserializeCleanlyAndPassIntegrityChecks() {
        val root = contentDir()
        val manifest = json.decodeFromString<ManifestDto>(File(root, "manifest.json").readText()).toDomain()
        assertTrue(SemVerComparator.isCompatibleSchema(manifest.schemaVersion))
        assertTrue("Expected >= 7 modules", manifest.modules.size >= 7)
        assertTrue("Expected >= 8 tables", manifest.tables.size >= 8)
        assertTrue("Expected >= 4 vocab sets", manifest.vocabSets.size >= 4)

        val glossary = json.decodeFromString<GlossaryFileDto>(File(root, "glossary.json").readText()).toDomain()
        assertTrue("Expected >= 10 glossary entries", glossary.size >= 10)

        val vocabSets = manifest.vocabSets.map { summary ->
            val dto = json.decodeFromString<VocabSetDto>(File(root, summary.path).readText())
            assertEquals(summary.id, dto.id)
            dto.toDomain()
        }
        val allVocabEntries = vocabSets.flatMap { it.entries }
        assertTrue("Expected >= 100 vocab entries, got ${allVocabEntries.size}", allVocabEntries.size >= 100)
        assertEquals("Duplicate vocab IDs detected", allVocabEntries.size, allVocabEntries.map { it.id }.toSet().size)
        allVocabEntries.forEach { entry ->
            assertTrue("Empty Greek term in ${entry.id}", entry.el.isNotBlank())
            assertTrue("Empty German meaning in ${entry.id}", entry.de.isNotBlank())
        }

        val tables = manifest.tables.associate { summary ->
            val dto = json.decodeFromString<GrammarTableDto>(File(root, summary.path).readText())
            assertEquals(summary.id, dto.id)
            summary.id to dto.toDomain()
        }

        val modules = manifest.modules.map { summary ->
            val dto = json.decodeFromString<GrammarModuleDto>(File(root, summary.path).readText())
            assertEquals(summary.id, dto.id)
            dto.toDomain()
        }

        val allExercises = modules.flatMap { it.exercises }
        assertTrue("Expected >= 45 exercises, got ${allExercises.size}", allExercises.size >= 45)
        assertEquals("Duplicate exercise IDs detected", allExercises.size, allExercises.map { it.id }.toSet().size)

        assertTrue(allExercises.any { it is Exercise.ClozeMc })
        assertTrue(allExercises.any { it is Exercise.SentenceOrder })
        assertTrue(allExercises.any { it is Exercise.TableDrill })
        assertTrue(allExercises.any { it is Exercise.ContrastChoice })

        // Verify all concept references and table drill coordinates
        modules.forEach { mod ->
            val conceptIds = mod.concepts.map { it.id }.toSet()
            mod.theorySections.forEach { sec ->
                sec.conceptIds.forEach { cid ->
                    assertTrue("Unknown concept $cid in ${mod.id}", cid in conceptIds)
                }
                sec.tableRefs.forEach { tref ->
                    assertTrue("Unknown tableRef $tref in ${mod.id}", tref in tables)
                }
            }
            mod.exercises.forEach { ex ->
                assertTrue("Unknown concept ${ex.conceptId} in ${ex.id}", ex.conceptId in conceptIds)
                when (ex) {
                    is Exercise.ClozeMc -> {
                        assertTrue("Invalid correctOptionIndex in ${ex.id}", ex.correctOptionIndex in ex.options.indices)
                        assertTrue("Missing ___ placeholder in ${ex.id}", "___" in ex.sentenceTemplateEl)
                    }
                    is Exercise.ContrastChoice -> {
                        assertTrue("No correct choice in ${ex.id}", ex.choices.any { it.isCorrect })
                    }
                    is Exercise.TableDrill -> {
                        val table = tables[ex.tableRef]
                        assertTrue("Missing table ${ex.tableRef}", table != null)
                        ex.blankCells.forEach { coord ->
                            val row = table!!.rows.firstOrNull { it.id == coord.rowId }
                            assertTrue("Missing row ${coord.rowId} in ${ex.tableRef}", row != null)
                            assertTrue(
                                "Missing col ${coord.colId} in ${ex.tableRef}:${coord.rowId}",
                                row!!.cells.containsKey(coord.colId)
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    @Test
    fun semVerComparator_ordersVersionsAndChecksSchemaCompatibility() {
        assertTrue(SemVerComparator.compare("0.1.1", "0.1.0") > 0)
        assertTrue(SemVerComparator.compare("0.1.10", "0.1.2") > 0)
        assertEquals(0, SemVerComparator.compare("0.1.1", "0.1.1"))
        assertTrue(SemVerComparator.compare("0.1.0", "0.2.0") < 0)

        assertTrue(SemVerComparator.isCompatibleSchema("0.1.0"))
        assertTrue(SemVerComparator.isCompatibleSchema("0.1.9"))
        assertFalse(SemVerComparator.isCompatibleSchema("0.2.0"))
    }
}
