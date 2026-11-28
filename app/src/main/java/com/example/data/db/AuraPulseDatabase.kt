package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        TrackStatsEntity::class,
        ImportedTrackEntity::class,
        EqPresetEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AuraPulseDatabase : RoomDatabase() {
    abstract fun dao(): AuraPulseDao

    companion object {
        @Volatile
        private var INSTANCE: AuraPulseDatabase? = null

        fun getInstance(context: Context): AuraPulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AuraPulseDatabase::class.java,
                    "aura_pulse.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
