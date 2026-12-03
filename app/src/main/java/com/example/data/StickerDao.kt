package com.example.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class PackWithStickers(
    @Embedded val pack: StickerPackEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "packId"
    )
    val stickers: List<StickerEntity>
)

@Dao
interface StickerDao {
    @Transaction
    @Query("SELECT * FROM sticker_packs ORDER BY createdAt ASC")
    fun observePacksWithStickers(): Flow<List<PackWithStickers>>

    @Transaction
    @Query("SELECT * FROM sticker_packs ORDER BY createdAt ASC")
    fun getPacksWithStickersSync(): List<PackWithStickers>

    @Transaction
    @Query("SELECT * FROM sticker_packs WHERE id = :packId LIMIT 1")
    fun getPackWithStickersSync(packId: String): PackWithStickers?

    @Query("SELECT * FROM sticker_packs WHERE id = :packId LIMIT 1")
    suspend fun getPackById(packId: String): StickerPackEntity?

    @Query("SELECT COUNT(*) FROM sticker_packs")
    suspend fun getPackCount(): Int

    @Query("SELECT COUNT(*) FROM stickers WHERE packId = :packId")
    suspend fun getStickerCountForPack(packId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPack(pack: StickerPackEntity)

    @Update
    suspend fun updatePack(pack: StickerPackEntity)

    @Query("DELETE FROM sticker_packs WHERE id = :packId")
    suspend fun deletePackById(packId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSticker(sticker: StickerEntity)

    @Query("DELETE FROM stickers WHERE id = :stickerId")
    suspend fun deleteStickerById(stickerId: String)

    @Query("UPDATE sticker_packs SET imageDataVersion = imageDataVersion + 1 WHERE id = :packId")
    suspend fun bumpPackVersion(packId: String)

    @Query("SELECT * FROM developer_messages ORDER BY timestamp ASC, id ASC")
    fun observeDeveloperMessages(): Flow<List<DeveloperMessageEntity>>

    @Query("SELECT COUNT(*) FROM developer_messages")
    suspend fun getDeveloperMessageCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeveloperMessage(message: DeveloperMessageEntity): Long
}
