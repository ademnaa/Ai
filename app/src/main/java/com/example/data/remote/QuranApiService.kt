package com.example.data.remote

import com.example.data.model.QuranApiVersesResponse
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface QuranApiService {
    @GET("quran/verses/uthmani")
    suspend fun getUthmaniVerses(
        @Query("chapter_number") chapterNumber: Int,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 50
    ): QuranApiVersesResponse

    companion object {
        private const val BASE_URL = "https://api.quran.com/api/v4/"

        fun create(): QuranApiService {
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create())
                .build()
                .create(QuranApiService::class.java)
        }
    }
}
