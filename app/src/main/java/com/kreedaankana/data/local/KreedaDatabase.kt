package com.kreedaankana.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.kreedaankana.data.local.dao.*
import com.kreedaankana.data.local.entities.*

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE teams ADD COLUMN draws INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE match_results ADD COLUMN isDraw INTEGER NOT NULL DEFAULT 0")
    }
}

@Database(
    entities = [TeamEntity::class, SlotEntity::class, ChallengeEntity::class, MatchResultEntity::class],
    version = 2,
    exportSchema = false
)
abstract class KreedaDatabase : RoomDatabase() {
    abstract fun teamDao(): TeamDao
    abstract fun slotDao(): SlotDao
    abstract fun challengeDao(): ChallengeDao
    abstract fun matchResultDao(): MatchResultDao
}
