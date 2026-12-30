package com.arafat.skytrace.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AircraftDao {
    @Query("SELECT * FROM cached_aircraft")
    fun observeAll(): Flow<List<CachedAircraftEntity>>

    @Query("SELECT * FROM cached_aircraft")
    suspend fun getAll(): List<CachedAircraftEntity>

    @Query("SELECT * FROM cached_aircraft WHERE LOWER(icao24) = LOWER(:icao24) LIMIT 1")
    suspend fun getByIcao24(icao24: String): CachedAircraftEntity?

    @Query(
        """
        SELECT * FROM cached_aircraft
        WHERE LOWER(icao24) LIKE '%' || LOWER(:query) || '%'
           OR LOWER(COALESCE(callsign, '')) LIKE '%' || LOWER(:query) || '%'
           OR LOWER(originCountry) LIKE '%' || LOWER(:query) || '%'
        ORDER BY CASE WHEN onGround THEN 1 ELSE 0 END, callsign ASC
        LIMIT 200
        """
    )
    suspend fun search(query: String): List<CachedAircraftEntity>

    @Query("DELETE FROM cached_aircraft")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CachedAircraftEntity>)

    @Transaction
    suspend fun replaceSnapshot(items: List<CachedAircraftEntity>) {
        clearAll()
        if (items.isNotEmpty()) {
            insertAll(items)
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedAircraftEntity>)

    @Query("SELECT COUNT(*) FROM cached_aircraft")
    suspend fun count(): Int
}

@Dao
interface AirportDao {
    @Query("SELECT COUNT(*) FROM airports")
    suspend fun count(): Int

    @Query("SELECT * FROM airports ORDER BY iata ASC")
    fun observeAll(): Flow<List<AirportEntity>>

    @Query("SELECT * FROM airports WHERE icao = :icao LIMIT 1")
    suspend fun getByIcao(icao: String): AirportEntity?

    @Query("SELECT * FROM airports WHERE iata = :iata LIMIT 1")
    suspend fun getByIata(iata: String): AirportEntity?

    @Query("SELECT * FROM runways WHERE airportIcao = :icao ORDER BY lengthFt DESC")
    suspend fun getRunwaysForAirport(icao: String): List<RunwayEntity>

    @Query("SELECT airportIcao, COUNT(*) as runwayCount FROM runways GROUP BY airportIcao")
    suspend fun getRunwayCounts(): List<RunwayCountRow>

    @Query("SELECT DISTINCT continent FROM airports WHERE continent != '' ORDER BY continent ASC")
    suspend fun getContinents(): List<String>

    @Query(
        """
        SELECT * FROM airports
        WHERE (:continent IS NULL OR continent = :continent)
          AND (
              :query = ''
              OR LOWER(name) LIKE '%' || LOWER(:query) || '%'
              OR LOWER(city) LIKE '%' || LOWER(:query) || '%'
              OR LOWER(countryName) LIKE '%' || LOWER(:query) || '%'
              OR LOWER(iata) LIKE '%' || LOWER(:query) || '%'
              OR LOWER(icao) LIKE '%' || LOWER(:query) || '%'
          )
        ORDER BY
            CASE WHEN LOWER(iata) = LOWER(:query) THEN 0
                 WHEN LOWER(icao) = LOWER(:query) THEN 1
                 WHEN type = 'large_airport' THEN 2
                 ELSE 3 END,
            name ASC
        LIMIT 250
        """
    )
    suspend fun search(query: String, continent: String?): List<AirportEntity>

    @Query("SELECT * FROM airports WHERE iata IN (:iataCodes)")
    suspend fun getByIataList(iataCodes: List<String>): List<AirportEntity>

    @Query(
        """
        SELECT * FROM airports
        WHERE latitude BETWEEN :minLat AND :maxLat
          AND longitude BETWEEN :minLon AND :maxLon
        ORDER BY CASE WHEN type = 'large_airport' THEN 0 ELSE 1 END
        LIMIT 120
        """
    )
    suspend fun getInBounds(
        minLat: Double,
        minLon: Double,
        maxLat: Double,
        maxLon: Double
    ): List<AirportEntity>

    @Query("UPDATE airports SET cachedImageUrl = :imageUrl, cachedSummary = :summary WHERE icao = :icao")
    suspend fun updateWikiCache(icao: String, imageUrl: String?, summary: String?)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAirports(airports: List<AirportEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRunways(runways: List<RunwayEntity>)

    @Query("DELETE FROM runways")
    suspend fun clearRunways()

    @Transaction
    suspend fun replaceAirportsAndRunways(airports: List<AirportEntity>, runways: List<RunwayEntity>) {
        // Preserve cached Wikipedia image URLs/summaries where already fetched
        insertAirports(airports)
        clearRunways()
        if (runways.isNotEmpty()) {
            insertRunways(runways)
        }
    }
}

data class RunwayCountRow(
    val airportIcao: String,
    val runwayCount: Int
)

@Dao
interface FavouritesDao {
    @Query("SELECT * FROM favourite_aircraft ORDER BY addedAtMs DESC")
    fun observeFavouriteAircraft(): Flow<List<FavouriteAircraftEntity>>

    @Query("SELECT * FROM favourite_aircraft ORDER BY addedAtMs DESC")
    suspend fun getFavouriteAircraft(): List<FavouriteAircraftEntity>

    @Query("SELECT * FROM favourite_aircraft WHERE LOWER(icao24) = LOWER(:icao24) LIMIT 1")
    suspend fun getFavouriteAircraftById(icao24: String): FavouriteAircraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavouriteAircraft(item: FavouriteAircraftEntity)

    @Query("DELETE FROM favourite_aircraft WHERE LOWER(icao24) = LOWER(:icao24)")
    suspend fun deleteFavouriteAircraft(icao24: String)

    @Query("UPDATE favourite_aircraft SET notifyOnUpdate = :enabled WHERE LOWER(icao24) = LOWER(:icao24)")
    suspend fun setAircraftNotify(icao24: String, enabled: Boolean)

    @Query("UPDATE favourite_aircraft SET lastOnGround = :onGround, lastCallsign = :callsign WHERE LOWER(icao24) = LOWER(:icao24)")
    suspend fun updateAircraftLastState(icao24: String, onGround: Boolean, callsign: String?)

    @Query("SELECT * FROM favourite_airports ORDER BY addedAtMs DESC")
    fun observeFavouriteAirports(): Flow<List<FavouriteAirportEntity>>

    @Query("SELECT * FROM favourite_airports WHERE icao = :icao LIMIT 1")
    suspend fun getFavouriteAirportById(icao: String): FavouriteAirportEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavouriteAirport(item: FavouriteAirportEntity)

    @Query("DELETE FROM favourite_airports WHERE icao = :icao")
    suspend fun deleteFavouriteAirport(icao: String)
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history WHERE searchType = :type ORDER BY searchedAtMs DESC LIMIT 12")
    fun observeRecent(type: String): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE searchType = :type")
    suspend fun clearByType(type: String)

    @Query("DELETE FROM search_history WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AircraftMetadataDao {
    @Query("SELECT * FROM aircraft_metadata")
    fun observeAll(): Flow<List<AircraftMetadataEntity>>

    @Query("SELECT * FROM aircraft_metadata")
    suspend fun getAll(): List<AircraftMetadataEntity>

    @Query("SELECT * FROM aircraft_metadata WHERE LOWER(icao24) = LOWER(:icao24) LIMIT 1")
    suspend fun getByIcao24(icao24: String): AircraftMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: AircraftMetadataEntity)
}
