package com.arafat.skytrace.data.remote

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {
    // Contact URL required by Planespotters API and OpenStreetMap usage policies
    const val USER_AGENT = "SKYTRACE-Android/1.1 (+https://github.com/arafat-suhail-dar/SKYTRACE)"

    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json, text/csv;q=0.9, */*;q=0.8")
                    .build()
                chain.proceed(req)
            }
            .addInterceptor(logging)
            .build()
    }

    val openSkyApi: OpenSkyApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://opensky-network.org/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenSkyApiService::class.java)
    }

    val openSkyAuth: OpenSkyAuthService by lazy {
        Retrofit.Builder()
            .baseUrl("https://auth.opensky-network.org/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenSkyAuthService::class.java)
    }

    val adsbDbApi: AdsbDbApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.adsbdb.com/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AdsbDbApiService::class.java)
    }

    val hexDbApi: HexDbApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://hexdb.io/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(HexDbApiService::class.java)
    }

    val planespottersApi: PlanespottersApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.planespotters.net/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PlanespottersApiService::class.java)
    }

    val wikipediaApi: WikipediaApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://en.wikipedia.org/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WikipediaApiService::class.java)
    }

    val nominatimApi: NominatimApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://nominatim.openstreetmap.org/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(NominatimApiService::class.java)
    }
}
