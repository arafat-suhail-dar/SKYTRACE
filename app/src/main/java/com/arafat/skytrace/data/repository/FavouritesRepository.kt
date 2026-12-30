package com.arafat.skytrace.data.repository

import com.arafat.skytrace.data.local.FavouriteAircraftEntity
import com.arafat.skytrace.data.local.FavouriteAirportEntity
import com.arafat.skytrace.data.local.FavouritesDao
import com.arafat.skytrace.data.local.SearchHistoryDao
import com.arafat.skytrace.data.local.SearchHistoryEntity
import com.arafat.skytrace.data.model.AircraftState
import com.arafat.skytrace.data.model.Airport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class FavouritesRepository(
    private val favouritesDao: FavouritesDao,
    private val searchHistoryDao: SearchHistoryDao
) {
    val favouriteAircraft: Flow<List<FavouriteAircraftEntity>> =
        favouritesDao.observeFavouriteAircraft()

    val favouriteAirports: Flow<List<FavouriteAirportEntity>> =
        favouritesDao.observeFavouriteAirports()

    fun observeSearchHistory(type: String): Flow<List<SearchHistoryEntity>> =
        searchHistoryDao.observeRecent(type)

    suspend fun toggleFavouriteAircraft(aircraft: AircraftState): Boolean = withContext(Dispatchers.IO) {
        val existing = favouritesDao.getFavouriteAircraftById(aircraft.icao24)
        if (existing != null) {
            favouritesDao.deleteFavouriteAircraft(aircraft.icao24)
            false
        } else {
            favouritesDao.upsertFavouriteAircraft(
                FavouriteAircraftEntity(
                    icao24 = aircraft.icao24.lowercase(),
                    lastCallsign = aircraft.callsign,
                    originCountry = aircraft.originCountry,
                    lastOnGround = aircraft.onGround,
                    notifyOnUpdate = true,
                    addedAtMs = System.currentTimeMillis()
                )
            )
            true
        }
    }

    suspend fun removeFavouriteAircraft(icao24: String) = withContext(Dispatchers.IO) {
        favouritesDao.deleteFavouriteAircraft(icao24)
    }

    suspend fun setAircraftNotify(icao24: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        favouritesDao.setAircraftNotify(icao24, enabled)
    }

    suspend fun toggleFavouriteAirport(airport: Airport): Boolean = withContext(Dispatchers.IO) {
        val existing = favouritesDao.getFavouriteAirportById(airport.icao)
        if (existing != null) {
            favouritesDao.deleteFavouriteAirport(airport.icao)
            false
        } else {
            favouritesDao.upsertFavouriteAirport(
                FavouriteAirportEntity(
                    icao = airport.icao,
                    iata = airport.iata,
                    name = airport.name,
                    city = airport.city,
                    countryName = airport.countryName,
                    addedAtMs = System.currentTimeMillis()
                )
            )
            true
        }
    }

    suspend fun removeFavouriteAirport(icao: String) = withContext(Dispatchers.IO) {
        favouritesDao.deleteFavouriteAirport(icao)
    }

    suspend fun addSearchHistory(query: String, type: String) = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext
        searchHistoryDao.upsert(
            SearchHistoryEntity(
                query = clean,
                searchType = type,
                searchedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearSearchHistory(type: String) = withContext(Dispatchers.IO) {
        searchHistoryDao.clearByType(type)
    }

    suspend fun deleteSearchHistoryItem(id: Long) = withContext(Dispatchers.IO) {
        searchHistoryDao.deleteById(id)
    }
}
