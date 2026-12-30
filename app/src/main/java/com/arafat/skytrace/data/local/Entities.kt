package com.arafat.skytrace.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.arafat.skytrace.data.model.AircraftState
import com.arafat.skytrace.data.model.Airport
import com.arafat.skytrace.data.model.Runway

@Entity(tableName = "cached_aircraft")
data class CachedAircraftEntity(
    @PrimaryKey val icao24: String,
    val callsign: String?,
    val originCountry: String,
    val timePosition: Long?,
    val lastContact: Long,
    val longitude: Double?,
    val latitude: Double?,
    val baroAltitudeM: Double?,
    val onGround: Boolean,
    val velocityMs: Double?,
    val trueTrackDeg: Double?,
    val verticalRateMs: Double?,
    val geoAltitudeM: Double?,
    val squawk: String?,
    val spi: Boolean,
    val positionSource: Int?,
    val category: Int?,
    val cachedAtMs: Long
) {
    fun toDomain(): AircraftState = AircraftState(
        icao24 = icao24,
        callsign = callsign,
        originCountry = originCountry,
        timePosition = timePosition,
        lastContact = lastContact,
        longitude = longitude,
        latitude = latitude,
        baroAltitudeM = baroAltitudeM,
        onGround = onGround,
        velocityMs = velocityMs,
        trueTrackDeg = trueTrackDeg,
        verticalRateMs = verticalRateMs,
        geoAltitudeM = geoAltitudeM,
        squawk = squawk,
        spi = spi,
        positionSource = positionSource,
        category = category
    )

    companion object {
        fun fromDomain(state: AircraftState, cachedAtMs: Long): CachedAircraftEntity = CachedAircraftEntity(
            icao24 = state.icao24.lowercase(),
            callsign = state.callsign,
            originCountry = state.originCountry,
            timePosition = state.timePosition,
            lastContact = state.lastContact,
            longitude = state.longitude,
            latitude = state.latitude,
            baroAltitudeM = state.baroAltitudeM,
            onGround = state.onGround,
            velocityMs = state.velocityMs,
            trueTrackDeg = state.trueTrackDeg,
            verticalRateMs = state.verticalRateMs,
            geoAltitudeM = state.geoAltitudeM,
            squawk = state.squawk,
            spi = state.spi,
            positionSource = state.positionSource,
            category = state.category,
            cachedAtMs = cachedAtMs
        )
    }
}

@Entity(tableName = "favourite_aircraft")
data class FavouriteAircraftEntity(
    @PrimaryKey val icao24: String,
    val lastCallsign: String?,
    val originCountry: String,
    val lastOnGround: Boolean?,
    val notifyOnUpdate: Boolean = true,
    val addedAtMs: Long
)

@Entity(tableName = "favourite_airports")
data class FavouriteAirportEntity(
    @PrimaryKey val icao: String,
    val iata: String,
    val name: String,
    val city: String,
    val countryName: String,
    val addedAtMs: Long
)

@Entity(
    tableName = "search_history",
    indices = [Index(value = ["query", "searchType"], unique = true)]
)
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val searchType: String, // "AIRCRAFT", "AIRPORT", "MAP"
    val searchedAtMs: Long
)

@Entity(
    tableName = "airports",
    indices = [Index(value = ["iata"]), Index(value = ["countryName"]), Index(value = ["city"])]
)
data class AirportEntity(
    @PrimaryKey val icao: String,
    val iata: String,
    val name: String,
    val type: String,
    val city: String,
    val countryCode: String,
    val countryName: String,
    val continent: String,
    val latitude: Double,
    val longitude: Double,
    val elevationFt: Int?,
    val scheduledService: Boolean,
    val wikiTitle: String,
    val homeLink: String,
    val cachedImageUrl: String? = null,
    val cachedSummary: String? = null
) {
    fun toDomain(): Airport = Airport(
        icao = icao,
        iata = iata,
        name = name,
        type = type,
        city = city,
        countryCode = countryCode,
        countryName = countryName,
        continent = continent,
        latitude = latitude,
        longitude = longitude,
        elevationFt = elevationFt,
        scheduledService = scheduledService,
        wikiTitle = wikiTitle,
        homeLink = homeLink,
        cachedImageUrl = cachedImageUrl,
        cachedSummary = cachedSummary
    )
}

@Entity(
    tableName = "runways",
    foreignKeys = [
        ForeignKey(
            entity = AirportEntity::class,
            parentColumns = ["icao"],
            childColumns = ["airportIcao"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["airportIcao"])]
)
data class RunwayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val airportIcao: String,
    val leIdent: String,
    val heIdent: String,
    val lengthFt: Int?,
    val widthFt: Int?,
    val surface: String,
    val lighted: Boolean,
    val closed: Boolean,
    val leHeadingDeg: Double?,
    val heHeadingDeg: Double?
) {
    fun toDomain(): Runway = Runway(
        id = id,
        airportIcao = airportIcao,
        leIdent = leIdent,
        heIdent = heIdent,
        lengthFt = lengthFt,
        widthFt = widthFt,
        surface = surface,
        lighted = lighted,
        closed = closed,
        leHeadingDeg = leHeadingDeg,
        heHeadingDeg = heHeadingDeg
    )
}

@Entity(tableName = "aircraft_metadata")
data class AircraftMetadataEntity(
    @PrimaryKey val icao24: String,
    val registration: String?,
    val manufacturer: String?,
    val model: String?,
    val icaoTypeCode: String?,
    val operatorName: String?,
    val operatorCode: String?,
    val categoryName: String,
    val photoUrl: String?,
    val photoThumbUrl: String?,
    val photoCredit: String?,
    val photoPageUrl: String?,
    val fetchedAtMs: Long,
    val source: String?
) {
    fun toDomain(): com.arafat.skytrace.data.model.AircraftMetadata =
        com.arafat.skytrace.data.model.AircraftMetadata(
            icao24 = icao24,
            registration = registration,
            manufacturer = manufacturer,
            model = model,
            icaoTypeCode = icaoTypeCode,
            operatorName = operatorName,
            operatorCode = operatorCode,
            category = runCatching {
                com.arafat.skytrace.data.model.AircraftCategory.valueOf(categoryName)
            }.getOrDefault(com.arafat.skytrace.data.model.AircraftCategory.OTHER),
            photoUrl = photoUrl,
            photoThumbUrl = photoThumbUrl,
            photoCredit = photoCredit,
            photoPageUrl = photoPageUrl,
            fetchedAtMs = fetchedAtMs,
            source = source
        )

    companion object {
        fun fromDomain(m: com.arafat.skytrace.data.model.AircraftMetadata): AircraftMetadataEntity =
            AircraftMetadataEntity(
                icao24 = m.icao24.lowercase(),
                registration = m.registration,
                manufacturer = m.manufacturer,
                model = m.model,
                icaoTypeCode = m.icaoTypeCode,
                operatorName = m.operatorName,
                operatorCode = m.operatorCode,
                categoryName = m.category.name,
                photoUrl = m.photoUrl,
                photoThumbUrl = m.photoThumbUrl,
                photoCredit = m.photoCredit,
                photoPageUrl = m.photoPageUrl,
                fetchedAtMs = m.fetchedAtMs,
                source = m.source
            )
    }
}
