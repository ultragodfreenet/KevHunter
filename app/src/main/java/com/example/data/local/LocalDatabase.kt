package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface HostHistoryDao {
    @Query("SELECT * FROM host_history ORDER BY testedAtEpochMs DESC LIMIT 100")
    fun observeHistory(): Flow<List<HostHistoryEntity>>

    @Insert
    suspend fun insert(entry: HostHistoryEntity)

    @Query("DELETE FROM host_history")
    suspend fun clearAll()
}

@Dao
interface FavouriteHostDao {
    @Query("SELECT * FROM favourite_hosts ORDER BY addedAtEpochMs DESC")
    fun observeFavourites(): Flow<List<FavouriteHostEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: FavouriteHostEntity)

    @Delete
    suspend fun delete(entry: FavouriteHostEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM favourite_hosts WHERE host = :host AND port = :port)")
    suspend fun exists(host: String, port: Int): Boolean

    @Query("DELETE FROM favourite_hosts WHERE host = :host AND port = :port")
    suspend fun deleteByHostAndPort(host: String, port: Int)
}

@Dao
interface VpnConfigDao {
    @Query("SELECT * FROM vpn_configs ORDER BY importedAtEpochMs DESC")
    fun observeConfigs(): Flow<List<VpnConfigEntity>>

    @Query("SELECT * FROM vpn_configs WHERE configId = :id LIMIT 1")
    suspend fun getById(id: String): VpnConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: VpnConfigEntity)

    @Delete
    suspend fun delete(entry: VpnConfigEntity)
}

@Dao
interface ActivityEventDao {
    @Query("SELECT * FROM activity_events ORDER BY timestampEpochMs DESC LIMIT 40")
    fun observeRecent(): Flow<List<ActivityEventEntity>>

    @Insert
    suspend fun insert(event: ActivityEventEntity)

    @Query("DELETE FROM activity_events")
    suspend fun clearAll()
}

@Database(
    entities = [
        HostHistoryEntity::class,
        FavouriteHostEntity::class,
        VpnConfigEntity::class,
        ActivityEventEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LocalDatabase : RoomDatabase() {
    abstract fun hostHistoryDao(): HostHistoryDao
    abstract fun favouriteHostDao(): FavouriteHostDao
    abstract fun vpnConfigDao(): VpnConfigDao
    abstract fun activityEventDao(): ActivityEventDao

    companion object {
        @Volatile
        private var INSTANCE: LocalDatabase? = null

        fun getInstance(context: Context): LocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalDatabase::class.java,
                    "kevhunter_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
