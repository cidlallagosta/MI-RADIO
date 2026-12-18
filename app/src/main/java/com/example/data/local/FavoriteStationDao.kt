package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteStationDao {

    @Query("SELECT * FROM favorite_stations ORDER BY presetSlot ASC")
    fun observeAll(): Flow<List<FavoriteStationEntity>>

    @Query("SELECT COUNT(*) FROM favorite_stations")
    suspend fun getCount(): Int

    @Query("SELECT presetSlot FROM favorite_stations ORDER BY presetSlot ASC")
    suspend fun getUsedSlots(): List<Int>

    @Query("SELECT * FROM favorite_stations WHERE uuid = :uuid LIMIT 1")
    suspend fun getByUuid(uuid: String): FavoriteStationEntity?

    @Query("SELECT * FROM favorite_stations WHERE presetSlot = :slot LIMIT 1")
    suspend fun getBySlot(slot: Int): FavoriteStationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteStationEntity)

    @Query("DELETE FROM favorite_stations WHERE uuid = :uuid")
    suspend fun deleteByUuid(uuid: String)

    @Query("UPDATE favorite_stations SET presetSlot = :newSlot WHERE uuid = :uuid")
    suspend fun updateSlot(uuid: String, newSlot: Int)

    @Query("DELETE FROM favorite_stations")
    suspend fun deleteAll()
}
