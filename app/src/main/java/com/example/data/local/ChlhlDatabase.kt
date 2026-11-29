package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DivisionEntity::class,
        TeamEntity::class,
        StandingEntity::class,
        MatchEntity::class,
        PlayerEntity::class,
        FavoriteTeamEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ChlhlDatabase : RoomDatabase() {
    abstract fun chlhlDao(): ChlhlDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `favorites` (
                        `teamId` TEXT NOT NULL,
                        `teamName` TEXT NOT NULL,
                        `teamLogoUrl` TEXT,
                        `divisionId` TEXT NOT NULL,
                        `divisionName` TEXT NOT NULL,
                        `addedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`teamId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun build(context: Context): ChlhlDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                ChlhlDatabase::class.java,
                "chlhl_cache.db"
            ).addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}
