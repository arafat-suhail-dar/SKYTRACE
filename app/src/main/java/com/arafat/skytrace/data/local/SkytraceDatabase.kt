package com.arafat.skytrace.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedAircraftEntity::class,
        FavouriteAircraftEntity::class,
        FavouriteAirportEntity::class,
        SearchHistoryEntity::class,
        AirportEntity::class,
        RunwayEntity::class,
        AircraftMetadataEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class SkytraceDatabase : RoomDatabase() {
    abstract fun aircraftDao(): AircraftDao
    abstract fun airportDao(): AirportDao
    abstract fun favouritesDao(): FavouritesDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun aircraftMetadataDao(): AircraftMetadataDao

    companion object {
        @Volatile
        private var instance: SkytraceDatabase? = null

        fun getInstance(context: Context): SkytraceDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SkytraceDatabase::class.java,
                    "skytrace.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
