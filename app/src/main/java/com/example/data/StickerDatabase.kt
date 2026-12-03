package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class StickerConverters {
    @TypeConverter
    fun fromStickerType(type: StickerType): String = type.name

    @TypeConverter
    fun toStickerType(raw: String): StickerType =
        StickerType.entries.firstOrNull { it.name == raw } ?: StickerType.STATIC
}

@Database(
    entities = [
        StickerPackEntity::class,
        StickerEntity::class,
        DeveloperMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(StickerConverters::class)
abstract class StickerDatabase : RoomDatabase() {
    abstract fun stickerDao(): StickerDao

    companion object {
        @Volatile
        private var INSTANCE: StickerDatabase? = null

        fun getInstance(context: Context): StickerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StickerDatabase::class.java,
                    "sticker_maker.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
