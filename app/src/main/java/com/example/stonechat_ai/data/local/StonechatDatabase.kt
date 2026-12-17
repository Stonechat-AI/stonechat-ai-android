package com.example.stonechat_ai.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationEntity::class,
        ConfiguredProviderEntity::class,
        CustomModelEntity::class,
        MessageEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class StonechatDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
}
