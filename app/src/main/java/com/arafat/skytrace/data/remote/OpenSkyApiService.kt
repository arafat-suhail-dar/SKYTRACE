package com.arafat.skytrace.data.remote

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface OpenSkyApiService {
    @GET("api/states/all")
    suspend fun getAllStates(
        @Header("Authorization") authHeader: String? = null,
        @Query("lamin") laMin: Double? = null,
        @Query("lomin") loMin: Double? = null,
        @Query("lamax") laMax: Double? = null,
        @Query("lomax") loMax: Double? = null,
        @Query("icao24") icao24: List<String>? = null,
        @Query("extended") extended: Int? = 1
    ): Response<OpenSkyStatesResponse>

    @GET("api/tracks/all")
    suspend fun getTrack(
        @Header("Authorization") authHeader: String? = null,
        @Query("icao24") icao24: String,
        @Query("time") time: Long = 0L
    ): Response<OpenSkyTrackResponse>
}

interface OpenSkyAuthService {
    @FormUrlEncoded
    @POST("auth/realms/opensky-network/protocol/openid-connect/token")
    suspend fun fetchToken(
        @Field("grant_type") grantType: String = "client_credentials",
        @Field("client_id") clientId: String,
        @Field("client_secret") clientSecret: String
    ): Response<OpenSkyTokenResponse>
}

data class OpenSkyStatesResponse(
    @SerializedName("time") val time: Long?,
    @SerializedName("states") val states: List<List<JsonElement?>>?
)

data class OpenSkyTrackResponse(
    @SerializedName("icao24") val icao24: String?,
    @SerializedName("startTime") val startTime: Long?,
    @SerializedName("endTime") val endTime: Long?,
    @SerializedName("callsign") val callsign: String?,
    @SerializedName("path") val path: List<List<JsonElement?>>?
)

data class OpenSkyTokenResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("expires_in") val expiresIn: Long = 1800L,
    @SerializedName("token_type") val tokenType: String = "Bearer"
)
