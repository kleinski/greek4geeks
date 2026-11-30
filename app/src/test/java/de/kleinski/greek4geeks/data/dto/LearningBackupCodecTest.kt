package de.kleinski.greek4geeks.data.dto

import de.kleinski.greek4geeks.domain.model.AppSettings
import de.kleinski.greek4geeks.domain.model.DarkModePreference
import de.kleinski.greek4geeks.domain.model.ThemeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningBackupCodecTest {

    @Test
    fun `round-trip encode and decode preserves all sections`() {
        val original = LearningProgressBackupDto(
            exportedAt = "2026-11-30T11:25:00Z",
            srsCards = listOf(
                SrsCardBackupDto(
                    cardKey = "VOCAB:voc_ev_001",
                    itemType = "VOCAB",
                    itemId = "voc_ev_001",
                    moduleId = null,
                    state = "REVIEW",
                    stability = 12.5,
                    difficulty = 4.2,
                    elapsedDays = 3.0,
                    scheduledDays = 10.0,
                    reps = 4,
                    lapses = 1,
                    lastReviewAt = 1_700_000_000_000L,
                    dueAt = 1_700_864_000_000L
                )
            ),
            reviewLogs = listOf(
                ReviewLogBackupDto(
                    cardKey = "VOCAB:voc_ev_001",
                    rating = "GOOD",
                    wasAutoRated = false,
                    markedUnsure = false,
                    responseTimeMs = 1850L,
                    reviewedAt = 1_700_000_000_000L
                )
            ),
            moduleProgress = listOf(
                ModuleProgressBackupDto(
                    moduleId = "mod_aspect_01",
                    theoryReadAt = 1_699_999_000_000L,
                    lastOpenedAt = 1_700_000_000_000L
                )
            ),
            settings = AppSettings(
                themeSource = ThemeSource.DYNAMIC,
                darkMode = DarkModePreference.DARK,
                deepDiveByDefault = true,
                ttsSpeechRate = 0.75f,
                sfxEnabled = false,
                hasCompletedOnboarding = true
            ).toBackupDto()
        )

        val encoded = LearningBackupCodec.encode(original)
        val decoded = LearningBackupCodec.decodeAndValidate(encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun `minimal backup without settings and with unknown keys decodes cleanly`() {
        val raw = """
            {
              "formatVersion": 1,
              "app": "greek4geeks",
              "exportedAt": "2026-11-30T11:30:00Z",
              "unknownFutureField": "ignored",
              "srsCards": [],
              "reviewLogs": [],
              "moduleProgress": []
            }
        """.trimIndent()

        val decoded = LearningBackupCodec.decodeAndValidate(raw)

        assertEquals(1, decoded.formatVersion)
        assertNull(decoded.settings)
        assertTrue(decoded.srsCards.isEmpty())
    }

    @Test
    fun `duplicate cardKey and moduleId entries are deduplicated keeping last entry`() {
        val backup = LearningProgressBackupDto(
            exportedAt = "2026-11-30T11:30:00Z",
            srsCards = listOf(
                SrsCardBackupDto(
                    cardKey = "CONCEPT:c1",
                    itemType = "CONCEPT",
                    itemId = "c1",
                    moduleId = "m1",
                    state = "LEARNING",
                    stability = 1.0,
                    difficulty = 5.0,
                    elapsedDays = 0.0,
                    scheduledDays = 1.0,
                    reps = 1,
                    lapses = 0,
                    lastReviewAt = 100L,
                    dueAt = 200L
                ),
                SrsCardBackupDto(
                    cardKey = "CONCEPT:c1",
                    itemType = "CONCEPT",
                    itemId = "c1",
                    moduleId = "m1",
                    state = "REVIEW",
                    stability = 5.0,
                    difficulty = 4.0,
                    elapsedDays = 1.0,
                    scheduledDays = 5.0,
                    reps = 2,
                    lapses = 0,
                    lastReviewAt = 300L,
                    dueAt = 400L
                )
            ),
            moduleProgress = listOf(
                ModuleProgressBackupDto(moduleId = "mod_1", theoryReadAt = null, lastOpenedAt = 100L),
                ModuleProgressBackupDto(moduleId = "mod_1", theoryReadAt = 200L, lastOpenedAt = 250L)
            )
        )

        val decoded = LearningBackupCodec.decodeAndValidate(LearningBackupCodec.encode(backup))

        assertEquals(1, decoded.srsCards.size)
        assertEquals("REVIEW", decoded.srsCards.single().state)
        assertEquals(1, decoded.moduleProgress.size)
        assertEquals(200L, decoded.moduleProgress.single().theoryReadAt)
    }

    @Test
    fun `validation rejects invalid backups`() {
        assertThrows(IllegalArgumentException::class.java) {
            LearningBackupCodec.decodeAndValidate("   ")
        }
        assertThrows(IllegalArgumentException::class.java) {
            LearningBackupCodec.decodeAndValidate("{not valid json")
        }
        assertThrows(IllegalArgumentException::class.java) {
            LearningBackupCodec.decodeAndValidate(
                """{"formatVersion":1,"app":"other","exportedAt":"2026-11-30T11:30:00Z"}"""
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            LearningBackupCodec.decodeAndValidate(
                """{"formatVersion":99,"app":"greek4geeks","exportedAt":"2026-11-30T11:30:00Z"}"""
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            LearningBackupCodec.decodeAndValidate(
                LearningBackupCodec.encode(
                    LearningProgressBackupDto(
                        exportedAt = "2026-11-30T11:30:00Z",
                        srsCards = listOf(
                            SrsCardBackupDto(
                                cardKey = "VOCAB:x",
                                itemType = "UNKNOWN_TYPE",
                                itemId = "x",
                                state = "NEW",
                                stability = 0.0,
                                difficulty = 0.0,
                                elapsedDays = 0.0,
                                scheduledDays = 0.0,
                                reps = 0,
                                lapses = 0,
                                dueAt = 0L
                            )
                        )
                    )
                )
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            LearningBackupCodec.decodeAndValidate(
                LearningBackupCodec.encode(
                    LearningProgressBackupDto(
                        exportedAt = "2026-11-30T11:30:00Z",
                        srsCards = listOf(
                            SrsCardBackupDto(
                                cardKey = "VOCAB:x",
                                itemType = "VOCAB",
                                itemId = "x",
                                state = "BAD_STATE",
                                stability = 0.0,
                                difficulty = 0.0,
                                elapsedDays = 0.0,
                                scheduledDays = 0.0,
                                reps = 0,
                                lapses = 0,
                                dueAt = 0L
                            )
                        )
                    )
                )
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            LearningBackupCodec.decodeAndValidate(
                LearningBackupCodec.encode(
                    LearningProgressBackupDto(
                        exportedAt = "2026-11-30T11:30:00Z",
                        srsCards = listOf(
                            SrsCardBackupDto(
                                cardKey = "VOCAB:x",
                                itemType = "VOCAB",
                                itemId = "x",
                                state = "NEW",
                                stability = 0.0,
                                difficulty = 0.0,
                                elapsedDays = 0.0,
                                scheduledDays = 0.0,
                                reps = -1,
                                lapses = 0,
                                dueAt = 0L
                            )
                        )
                    )
                )
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            LearningBackupCodec.decodeAndValidate(
                LearningBackupCodec.encode(
                    LearningProgressBackupDto(
                        exportedAt = "2026-11-30T11:30:00Z",
                        reviewLogs = listOf(
                            ReviewLogBackupDto(
                                cardKey = "VOCAB:x",
                                rating = "INVALID_RATING",
                                wasAutoRated = false,
                                markedUnsure = false,
                                responseTimeMs = 100L,
                                reviewedAt = 100L
                            )
                        )
                    )
                )
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            LearningBackupCodec.decodeAndValidate(
                LearningBackupCodec.encode(
                    LearningProgressBackupDto(
                        exportedAt = "2026-11-30T11:30:00Z",
                        reviewLogs = listOf(
                            ReviewLogBackupDto(
                                cardKey = "VOCAB:x",
                                rating = "GOOD",
                                wasAutoRated = false,
                                markedUnsure = false,
                                responseTimeMs = -5L,
                                reviewedAt = 100L
                            )
                        )
                    )
                )
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            LearningBackupCodec.decodeAndValidate(
                LearningBackupCodec.encode(
                    LearningProgressBackupDto(
                        exportedAt = "2026-11-30T11:30:00Z",
                        settings = AppSettingsBackupDto(
                            themeSource = "AEGEAN",
                            darkMode = "SYSTEM",
                            deepDiveByDefault = false,
                            ttsSpeechRate = 9.9f,
                            sfxEnabled = true,
                            hasCompletedOnboarding = true
                        )
                    )
                )
            )
        }
    }

    @Test
    fun `settings mapping falls back gracefully on unknown enum values`() {
        val dto = AppSettingsBackupDto(
            themeSource = "FUTURE_THEME",
            darkMode = "FUTURE_DARK_MODE",
            deepDiveByDefault = true,
            ttsSpeechRate = 1.05f,
            sfxEnabled = false,
            hasCompletedOnboarding = true
        )

        val fallback = AppSettings(
            themeSource = ThemeSource.AEGEAN,
            darkMode = DarkModePreference.LIGHT
        )
        val restored = dto.toDomainOrDefault(fallback)

        assertEquals(ThemeSource.AEGEAN, restored.themeSource)
        assertEquals(DarkModePreference.LIGHT, restored.darkMode)
        assertTrue(restored.deepDiveByDefault)
        assertEquals(1.05f, restored.ttsSpeechRate)
        assertEquals(false, restored.sfxEnabled)
        assertTrue(restored.hasCompletedOnboarding)
    }
}
