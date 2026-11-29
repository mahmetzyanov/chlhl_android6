package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DivisionEntity::class,
        TeamEntity::class,
        StandingEntity::class,
        MatchEntity::class,
        PlayerEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ChlhlDatabase : RoomDatabase() {
    abstract fun chlhlDao(): ChlhlDao

    companion object {
        fun build(context: Context): ChlhlDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                ChlhlDatabase::class.java,
                "chlhl_cache.db"
            ).fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}
