package com.autoclicker.pro.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ScriptDao {
    @Query("SELECT * FROM script_profiles ORDER BY updatedAt DESC")
    fun observeProfiles(): Flow<List<ScriptProfileEntity>>

    @Query("SELECT * FROM script_profiles ORDER BY updatedAt DESC")
    suspend fun getProfiles(): List<ScriptProfileEntity>

    @Query("SELECT * FROM script_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfile(id: Long): ScriptProfileEntity?

    @Query("SELECT * FROM gesture_actions WHERE profileId = :profileId ORDER BY stepOrder ASC")
    suspend fun getActions(profileId: Long): List<GestureActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: ScriptProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActions(actions: List<GestureActionEntity>)

    @Query("DELETE FROM gesture_actions WHERE profileId = :profileId")
    suspend fun deleteActions(profileId: Long)

    @Query("DELETE FROM script_profiles WHERE id = :id")
    suspend fun deleteProfile(id: Long)

    @Transaction
    suspend fun saveFullProfile(profile: ScriptProfileEntity, actions: List<GestureActionEntity>): Long {
        val profileId = if (profile.id == 0L) {
            upsertProfile(profile.copy(id = 0L))
        } else {
            val existing = getProfile(profile.id)
            if (existing == null) upsertProfile(profile.copy(id = 0L)) else {
                upsertProfile(profile)
                profile.id
            }
        }
        deleteActions(profileId)
        if (actions.isNotEmpty()) {
            val normalized = actions.mapIndexed { index, a ->
                a.copy(id = 0L, profileId = profileId, stepOrder = index + 1)
            }
            insertActions(normalized)
        }
        return profileId
    }

    @Transaction
    suspend fun loadFullProfile(id: Long): Pair<ScriptProfileEntity, List<GestureActionEntity>>? {
        val p = getProfile(id) ?: return null
        return p to getActions(id)
    }
}

@Database(entities = [ScriptProfileEntity::class, GestureActionEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scriptDao(): ScriptDao
}
