package org.ppstazio.androidnotifhub.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [MessageEntity::class], version = 1, exportSchema = false)
abstract class HubDatabase : RoomDatabase() {

    abstract fun messageDao(): MessageDao

    companion object {
        const val NAME = "messages.db"
    }
}
