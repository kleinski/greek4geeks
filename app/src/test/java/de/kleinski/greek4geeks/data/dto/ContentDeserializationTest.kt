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

        val vocabSetDtos = manifest.vocabSets.map { summary ->
            val dto = json.decodeFromString<VocabSetDto>(File(root, summary.path).readText())
            assertEquals(summary.id, dto.id)
            dto
        }
        val canonicalVocabEntries = vocabSetDtos.flatMap { it.entries }
        val canonicalIds = canonicalVocabEntries.map { it.id }.toSet()
        assertTrue("Expected >= 100 vocab entries, got ${canonicalVocabEntries.size}", canonicalVocabEntries.size >= 100)
        assertEquals("Duplicate vocab IDs detected", canonicalVocabEntries.size, canonicalIds.size)
        canonicalVocabEntries.forEach { entry ->
            assertTrue("Empty Greek term in ${entry.id}", entry.el.isNotBlank())
            assertTrue("Empty German meaning in ${entry.id}", entry.de.isNotBlank())
            val art = entry.article?.trim()
            if (!art.isNullOrEmpty()) {
                assertFalse(
                    "Duplicate article prefix in ${entry.id}: article='$art', el='${entry.el}'",
                    entry.el.trim().lowercase().startsWith("${art.lowercase()} ")
                )
            }
        }
        vocabSetDtos.forEach { dto ->
            assertEquals(
                "Duplicate sharedEntryIds in ${dto.id}",
                dto.sharedEntryIds.size,
                dto.sharedEntryIds.toSet().size
            )
            val ownIds = dto.entries.map { it.id }.toSet()
            dto.sharedEntryIds.forEach { sharedId ->
                assertTrue("Unknown sharedEntryId $sharedId in ${dto.id}", sharedId in canonicalIds)
                assertFalse("Redundant self-sharedEntryId $sharedId in ${dto.id}", sharedId in ownIds)
            }
        }
        assertEquals(vocabSetDtos.size, vocabSetDtos.toResolvedDomainSets().size)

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

    @Test
    fun sharedEntryIds_resolveAcrossSetsAndDeduplicateInGlobalPool() {
        val dtoA = VocabSetDto(
            schemaVersion = "0.1.0",
            id = "vocset_a",
            title = "Set A",
            entries = listOf(
                VocabEntryDto(
                    id = "voc_a_001",
                    el = "λογαριασμός",
                    article = "ο",
                    de = "Rechnung",
                    partOfSpeech = "Nomen"
                )
            )
        )
        val dtoB = VocabSetDto(
            schemaVersion = "0.1.0",
            id = "vocset_b",
            title = "Set B",
            entries = listOf(
                VocabEntryDto(
                    id = "voc_b_001",
                    el = "καφές",
                    article = "ο",
                    de = "Kaffee",
                    partOfSpeech = "Nomen"
                )
            ),
            sharedEntryIds = listOf("voc_a_001", "voc_b_001", "voc_a_001", "voc_missing_999")
        )

        val resolved = listOf(dtoA, dtoB).toResolvedDomainSets()
        assertEquals(listOf("voc_a_001"), resolved[0].entries.map { it.id })
        assertEquals(listOf("voc_b_001", "voc_a_001"), resolved[1].entries.map { it.id })

        val globalDistinct = resolved.flatMap { it.entries }.distinctBy { it.id }
        assertEquals(listOf("voc_b_001", "voc_a_001").sorted(), globalDistinct.map { it.id }.sorted())
    }
}
