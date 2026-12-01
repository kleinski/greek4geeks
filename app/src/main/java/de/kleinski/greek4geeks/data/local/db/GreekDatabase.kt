package de.kleinski.greek4geeks.data.local.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import de.kleinski.greek4geeks.domain.model.ReviewLog
import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsItemType
import de.kleinski.greek4geeks.domain.model.SrsRating
import de.kleinski.greek4geeks.domain.model.SrsState
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "srs_cards")
data class SrsCardEntity(
    @PrimaryKey val cardKey: String,
    val itemType: String,
    val itemId: String,
    val moduleId: String?,
    val state: String,
    val stability: Double,
    val difficulty: Double,
    val elapsedDays: Double,
    val scheduledDays: Double,
    val reps: Int,
    val lapses: Int,
    val lastReviewAt: Long?,
    val dueAt: Long
)

@Entity(tableName = "review_logs")
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val cardKey: String,
    val rating: String,
    val wasAutoRated: Boolean,
    val markedUnsure: Boolean,
    val responseTimeMs: Long,
    val reviewedAt: Long
)

@Entity(tableName = "module_progress")
data class ModuleProgressEntity(
    @PrimaryKey val moduleId: String,
    val theoryReadAt: Long?,
    val lastOpenedAt: Long
)

@Dao
interface SrsDao {
    @Query("SELECT * FROM srs_cards ORDER BY dueAt ASC")
    fun observeAll(): Flow<List<SrsCardEntity>>

    @Query("SELECT * FROM srs_cards WHERE dueAt <= :nowMillis ORDER BY dueAt ASC")
    fun observeDue(nowMillis: Long): Flow<List<SrsCardEntity>>

    @Query("SELECT * FROM srs_cards WHERE dueAt <= :nowMillis ORDER BY dueAt ASC")
    suspend fun getDue(nowMillis: Long): List<SrsCardEntity>

    @Query("SELECT * FROM srs_cards WHERE cardKey = :cardKey LIMIT 1")
    suspend fun getByKey(cardKey: String): SrsCardEntity?

    @Query("SELECT * FROM srs_cards ORDER BY cardKey ASC")
    suspend fun getAll(): List<SrsCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SrsCardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SrsCardEntity>)

    @Insert
    suspend fun insertLog(log: ReviewLogEntity)

    @Insert
    suspend fun insertAllLogs(logs: List<ReviewLogEntity>)

    @Query("SELECT * FROM review_logs ORDER BY reviewedAt DESC")
    fun observeAllLogs(): Flow<List<ReviewLogEntity>>

    @Query("SELECT * FROM review_logs ORDER BY reviewedAt ASC")
    suspend fun getAllLogs(): List<ReviewLogEntity>

    @Query("DELETE FROM srs_cards")
    suspend fun deleteAllCards()

    @Query("DELETE FROM review_logs")
    suspend fun deleteAllLogs()
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM module_progress")
    fun observeAll(): Flow<List<ModuleProgressEntity>>

    @Query("SELECT * FROM module_progress ORDER BY moduleId ASC")
    suspend fun getAll(): List<ModuleProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ModuleProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ModuleProgressEntity>)

    @Query("DELETE FROM module_progress")
    suspend fun deleteAll()
}

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 0,
    val themeSource: String,
    val darkMode: String,
    val deepDiveByDefault: Boolean,
    val ttsSpeechRate: Float,
    val sfxEnabled: Boolean,
    val hasCompletedOnboarding: Boolean
)

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 0")
    fun observe(): Flow<AppSettingsEntity>

    @Query("SELECT * FROM app_settings WHERE id = 0")
    suspend fun get(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun initialize(settings: AppSettingsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(settings: AppSettingsEntity)
}

@Database(
    entities = [
        SrsCardEntity::class,
        ReviewLogEntity::class,
        ModuleProgressEntity::class,
        AppSettingsEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class GreekDatabase : RoomDatabase() {
    abstract fun srsDao(): SrsDao
    abstract fun progressDao(): ProgressDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `app_settings` (
                        `id` INTEGER NOT NULL,
                        `themeSource` TEXT NOT NULL,
                        `darkMode` TEXT NOT NULL,
                        `deepDiveByDefault` INTEGER NOT NULL,
                        `ttsSpeechRate` REAL NOT NULL,
                        `sfxEnabled` INTEGER NOT NULL,
                        `hasCompletedOnboarding` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )""".trimIndent()
                )
            }
        }

        fun create(context: Context): GreekDatabase = Room.databaseBuilder(
            context.applicationContext,
            GreekDatabase::class.java,
            "greek4geeks.db"
        ).addMigrations(MIGRATION_1_2).build()
    }
}

fun SrsCardEntity.toDomain() = SrsCard(
    cardKey = cardKey,
    itemType = SrsItemType.valueOf(itemType),
    itemId = itemId,
    moduleId = moduleId,
    state = SrsState.valueOf(state),
    stability = stability,
    difficulty = difficulty,
    elapsedDays = elapsedDays,
    scheduledDays = scheduledDays,
    reps = reps,
    lapses = lapses,
    lastReviewAt = lastReviewAt,
    dueAt = dueAt
)

fun SrsCard.toEntity() = SrsCardEntity(
    cardKey = cardKey,
    itemType = itemType.name,
    itemId = itemId,
    moduleId = moduleId,
    state = state.name,
    stability = stability,
    difficulty = difficulty,
    elapsedDays = elapsedDays,
    scheduledDays = scheduledDays,
    reps = reps,
    lapses = lapses,
    lastReviewAt = lastReviewAt,
    dueAt = dueAt
)

fun ReviewLogEntity.toDomain() = ReviewLog(
    id = id,
    cardKey = cardKey,
    rating = runCatching { SrsRating.valueOf(rating) }.getOrDefault(SrsRating.GOOD),
    wasAutoRated = wasAutoRated,
    markedUnsure = markedUnsure,
    responseTimeMs = responseTimeMs,
    reviewedAt = reviewedAt
)
