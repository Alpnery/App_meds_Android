package pt.appmeds.medicacao.data

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.Update
import androidx.room.Upsert
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medications WHERE archived = 0 ORDER BY name COLLATE NOCASE")
    fun observeActive(): Flow<List<Medication>>

    @Query("SELECT * FROM medications WHERE archived = 0")
    suspend fun getActive(): List<Medication>

    @Query("SELECT * FROM medications WHERE id = :id")
    suspend fun get(id: Long): Medication?

    @Upsert
    suspend fun upsert(medication: Medication): Long

    @Update
    suspend fun update(medication: Medication)

    @Delete
    suspend fun delete(medication: Medication)
}

@Dao
interface DoseLogDao {
    @Query("SELECT * FROM dose_logs WHERE actionAt >= :since OR scheduledAt >= :since ORDER BY actionAt DESC")
    fun observeSince(since: Long): Flow<List<DoseLog>>

    @Query("SELECT * FROM dose_logs WHERE actionAt >= :since OR scheduledAt >= :since ORDER BY actionAt DESC")
    suspend fun getSince(since: Long): List<DoseLog>

    @Query("SELECT * FROM dose_logs WHERE medicationId = :medicationId AND scheduledAt = :scheduledAt")
    suspend fun findForScheduled(medicationId: Long, scheduledAt: Long): List<DoseLog>

    @Query("SELECT * FROM dose_logs WHERE medicationId = :medicationId AND status = 'TAKEN' AND actionAt >= :since ORDER BY actionAt DESC")
    suspend fun takenSince(medicationId: Long, since: Long): List<DoseLog>

    @Query("SELECT * FROM dose_logs WHERE id = :id")
    suspend fun get(id: Long): DoseLog?

    @Insert
    suspend fun insert(log: DoseLog): Long

    @Delete
    suspend fun delete(log: DoseLog)
}

@Database(entities = [Medication::class, DoseLog::class], version = 1, exportSchema = true)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun medicationDao(): MedicationDao
    abstract fun doseLogDao(): DoseLogDao
}

// O Room gera as implementações reais para cada plataforma.
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

const val DATABASE_NAME = "medicacao.db"

/** Termina a configuração da base de dados, igual em todas as plataformas. */
fun RoomDatabase.Builder<AppDatabase>.buildApp(): AppDatabase =
    setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
