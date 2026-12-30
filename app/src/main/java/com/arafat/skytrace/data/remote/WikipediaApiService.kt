package com.arafat.skytrace.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

interface WikipediaApiService {
    @GET("api/rest_v1/page/summary/{title}")
    suspend fun getPageSummary(
        @Path(value = "title", encoded = true) title: String
    ): Response<WikipediaSummaryResponse>
}

data class WikipediaSummaryResponse(
    @SerializedName("title") val title: String?,
    @SerializedName("extract") val extract: String?,
    @SerializedName("thumbnail") val thumbnail: WikipediaImage?,
    @SerializedName("originalimage") val originalImage: WikipediaImage?
)

data class WikipediaImage(
    @SerializedName("source") val source: String?,
    @SerializedName("width") val width: Int?,
    @SerializedName("height") val height: Int?
)
