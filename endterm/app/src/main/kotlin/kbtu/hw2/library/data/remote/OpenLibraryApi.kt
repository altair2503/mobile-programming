package kbtu.hw2.library.data.remote

import kbtu.hw2.library.data.remote.dto.SearchResponseDto
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface OpenLibraryApi {
    @GET("search.json")
    suspend fun searchBooks(
        @Query("q") query: String,
        @Query("limit") limit: Int = 30,
        @Query("fields") fields: String = FIELDS,
    ): SearchResponseDto

    companion object {
        private const val BASE_URL = "https://openlibrary.org/"
        private const val FIELDS =
            "key,title,author_name,cover_i,first_publish_year,number_of_pages_median,subject"

        fun create(): OpenLibraryApi {
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("User-Agent", "KbtuLibraryCatalog/1.0 (student project)")
                            .build(),
                    )
                }
                .build()
            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(OpenLibraryApi::class.java)
        }
    }
}
