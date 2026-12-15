package kbtu.hw2.library.data.remote.backend

import kbtu.hw2.library.data.session.SessionStore
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface BackendApi {

    // ---- Auth and profile ----

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequestDto): AuthResponseDto

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequestDto): AuthResponseDto

    @GET("users/me")
    suspend fun profile(): ProfileDto

    // ---- Catalog (guests can read) ----

    @GET("books")
    suspend fun books(): List<BookDto>

    @POST("books")
    suspend fun createBook(@Body body: BookRequestDto): BookDto

    @PUT("books/{id}")
    suspend fun updateBook(@Path("id") id: String, @Body body: BookRequestDto): BookDto

    @DELETE("books/{id}")
    suspend fun deleteBook(@Path("id") id: String)

    // ---- Loans (signed-in users only) ----

    @POST("books/{id}/borrow")
    suspend fun borrow(@Path("id") id: String): LoanDto

    @POST("books/{id}/return")
    suspend fun returnBook(@Path("id") id: String): LoanDto

    @POST("books/{id}/extend")
    suspend fun extend(@Path("id") id: String): LoanDto

    @GET("loans/me")
    suspend fun myLoans(): List<LoanDto>

    companion object {
        fun create(baseUrl: String, sessionStore: SessionStore): BackendApi {
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .addInterceptor(authInterceptor(sessionStore))
                .build()
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(BackendApi::class.java)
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
