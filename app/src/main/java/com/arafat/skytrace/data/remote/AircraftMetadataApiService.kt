package com.arafat.skytrace.data.remote

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

interface AdsbDbApiService {
    @GET("v0/aircraft/{icao24}")
    suspend fun getAircraft(
        @Path("icao24") icao24: String
    ): Response<AdsbDbEnvelope>

    @GET("v0/callsign/{callsign}")
    suspend fun getCallsignRoute(
        @Path("callsign") callsign: String
    ): Response<AdsbDbEnvelope>
}

data class AdsbDbEnvelope(
    // Can be a JSON object on success or a string like "unknown aircraft" on 404
    @SerializedName("response") val response: JsonElement?
)

interface HexDbApiService {
    @GET("api/v1/aircraft/{icao24}")
    suspend fun getAircraft(
        @Path("icao24") icao24: String
    ): Response<HexDbAircraftResponse>
}

data class HexDbAircraftResponse(
    @SerializedName("ModeS") val modeS: String?,
    @SerializedName("Registration") val registration: String?,
    @SerializedName("Manufacturer") val manufacturer: String?,
    @SerializedName("ICAOTypeCode") val icaoTypeCode: String?,
    @SerializedName("Type") val type: String?,
    @SerializedName("RegisteredOwners") val registeredOwners: String?,
    @SerializedName("OperatorFlagCode") val operatorFlagCode: String?
)

interface PlanespottersApiService {
    @GET("pub/photos/hex/{icao24}")
    suspend fun getPhotosByHex(
        @Path("icao24") icao24: String
    ): Response<PlanespottersResponse>

    @GET("pub/photos/reg/{registration}")
    suspend fun getPhotosByReg(
        @Path("registration") registration: String
    ): Response<PlanespottersResponse>
}

data class PlanespottersResponse(
    @SerializedName("photos") val photos: List<PlanespottersPhoto>?
)

data class PlanespottersPhoto(
    @SerializedName("id") val id: String?,
    @SerializedName("thumbnail") val thumbnail: PlanespottersImage?,
    @SerializedName("thumbnail_large") val thumbnailLarge: PlanespottersImage?,
    @SerializedName("link") val link: String?,
    @SerializedName("photographer") val photographer: String?
)

data class PlanespottersImage(
    @SerializedName("src") val src: String?,
    @SerializedName("size") val size: PlanespottersSize?
)

data class PlanespottersSize(
    @SerializedName("width") val width: Int?,
    @SerializedName("height") val height: Int?
)
