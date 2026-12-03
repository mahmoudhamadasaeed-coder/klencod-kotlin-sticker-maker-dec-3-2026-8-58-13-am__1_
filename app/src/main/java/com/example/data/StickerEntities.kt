package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class StickerType(val titleAr: String) {
    STATIC("استيكر ثابت"),
    ANIMATED("استيكر متحرك"),
    VIDEO_AUDIO("فيديو مع صوت")
}

@Entity(tableName = "sticker_packs")
data class StickerPackEntity(
    @PrimaryKey val id: String,
    val name: String,
    val publisher: String,
    val trayIconPath: String,
    val imageDataVersion: Int = 1,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stickers",
    foreignKeys = [
        ForeignKey(
            entity = StickerPackEntity::class,
            parentColumns = ["id"],
            childColumns = ["packId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("packId")]
)
data class StickerEntity(
    @PrimaryKey val id: String,
    val packId: String,
    val type: StickerType,
    val stickerFileName: String,
    val webpPath: String,
    val previewPath: String,
    val sourceVideoPath: String? = null,
    val hasAudio: Boolean = false,
    val durationMs: Long = 0L,
    val emojis: String = "😊,✨",
    val captionText: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "developer_messages")
data class DeveloperMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageText: String,
    val isFromUser: Boolean,
    val sentViaWhatsApp: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
