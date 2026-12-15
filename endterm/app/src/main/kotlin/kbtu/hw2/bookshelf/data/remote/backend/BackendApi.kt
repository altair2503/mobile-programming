package kbtu.hw2.bookshelf.data.remote.backend

import kbtu.hw2.bookshelf.data.remote.httpClientBuilder
import kbtu.hw2.bookshelf.data.remote.retrofitFor
import kbtu.hw2.bookshelf.data.session.SessionStore
import okhttp3.Interceptor
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface BackendApi {

    // ---- Auth and profile ----

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequestDto): AuthResponseDto

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequestDto): AuthResponseDto

    @GET("users/me")
    suspend fun profile(): ProfileDto

    @PUT("users/me/goal")
    suspend fun setReadingGoal(@Body body: GoalRequestDto): ProfileDto

    // ---- Books and reviews (guests can read) ----

    @GET("books")
    suspend fun books(): List<BookDto>

    @GET("books/{id}")
    suspend fun book(@Path("id") id: String): BookDto

    @POST("books")
    suspend fun createBook(@Body body: BookRequestDto): BookDto

    @PUT("books/{id}")
    suspend fun updateBook(@Path("id") id: String, @Body body: BookRequestDto): BookDto

    @DELETE("books/{id}")
    suspend fun deleteBook(@Path("id") id: String)

    @GET("books/{id}/reviews")
    suspend fun reviews(@Path("id") id: String): List<ReviewDto>

    @PUT("books/{id}/review")
    suspend fun saveReview(@Path("id") id: String, @Body body: ReviewRequestDto): ReviewDto

    @DELETE("books/{id}/review")
    suspend fun deleteReview(@Path("id") id: String)

    // ---- Shelf (signed-in users only) ----

    @GET("shelf")
    suspend fun myShelf(): List<ShelfEntryDto>

    @PUT("shelf/{bookId}")
    suspend fun setShelf(@Path("bookId") bookId: String, @Body body: ShelfRequestDto): ShelfEntryDto

    @DELETE("shelf/{bookId}")
    suspend fun removeFromShelf(@Path("bookId") bookId: String)

    companion object {
        fun create(baseUrl: String, sessionStore: SessionStore): BackendApi {
            val client = httpClientBuilder()
                .addInterceptor(authInterceptor(sessionStore))
                .build()
            return retrofitFor(baseUrl, client).create(BackendApi::class.java)
        }

        private fun authInterceptor(sessionStore: SessionStore) = Interceptor { chain ->
            val token = sessionStore.currentToken
            val request = if (token != null) {
                chain.request().newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            } else {
                chain.request()
            }
            val response = chain.proceed(request)
            // 401 on a request that carried a token means the session expired or was revoked.
            if (response.code == 401 && token != null) {
                sessionStore.onSessionExpired()
            }
            response
        }
    }
}
