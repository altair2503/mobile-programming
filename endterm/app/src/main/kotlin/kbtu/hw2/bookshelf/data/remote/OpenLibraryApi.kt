package kbtu.hw2.bookshelf.data.remote

import kbtu.hw2.bookshelf.data.remote.dto.SearchResponseDto
import retrofit2.http.GET
import retrofit2.http.Query

interface OpenLibraryApi {
    @GET("search.json")
    suspend fun searchBooks(
        @Query("q") query: String,
        @Query("limit") limit: Int = SEARCH_LIMIT,
        @Query("fields") fields: String = FIELDS,
    ): SearchResponseDto

    companion object {
        private const val BASE_URL = "https://openlibrary.org/"
        private const val SEARCH_LIMIT = 30
        private const val USER_AGENT = "KbtuBookShelf/1.0 (student project)"
        private const val FIELDS =
            "key,title,author_name,cover_i,first_publish_year,number_of_pages_median,subject"

        fun create(): OpenLibraryApi {
            val client = httpClientBuilder()
                .addInterceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("User-Agent", USER_AGENT)
                            .build(),
                    )
                }
                .build()
            return retrofitFor(BASE_URL, client).create(OpenLibraryApi::class.java)
        }
    }
}
