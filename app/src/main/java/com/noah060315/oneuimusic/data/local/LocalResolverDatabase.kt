package com.noah060315.oneuimusic.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LocalTrackEntity::class,
        LocalMatchOverrideEntity::class,
        LocalPlayStatEntity::class,
        LocalPlayEventEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class LocalResolverDatabase : RoomDatabase() {
    abstract fun localResolverDao(): LocalResolverDao

    companion object {
        @Volatile
        private var instance: LocalResolverDatabase? = null

        fun getInstance(context: Context): LocalResolverDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalResolverDatabase::class.java,
                    "oneui_local_resolver.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
