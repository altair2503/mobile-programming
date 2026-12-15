package kbtu.library.backend

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.AuthenticationConfig
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import org.mindrot.jbcrypt.BCrypt
import java.util.Date

const val AUTH_JWT = "auth-jwt"

private const val ISSUER = "bookshelf-backend"
private const val AUDIENCE = "bookshelf-app"
private const val REALM = "bookshelf"
private const val TOKEN_TTL_MS = 7L * 24 * 60 * 60 * 1000

// Secret comes from the environment and is never stored in the repository.
private val jwtSecret: String =
    System.getenv("JWT_SECRET")?.takeIf { it.length >= 32 }
        ?: error("Set environment variable JWT_SECRET (at least 32 characters)")

fun AuthenticationConfig.configureJwt() {
    jwt(AUTH_JWT) {
        realm = REALM
        verifier(
            JWT.require(Algorithm.HMAC256(jwtSecret))
                .withIssuer(ISSUER)
                .withAudience(AUDIENCE)
                .build()
        )
        validate { credential ->
            if (credential.payload.audience.contains(AUDIENCE)) JWTPrincipal(credential.payload) else null
        }
    }
}

fun createToken(userId: Long): String =
    JWT.create()
        .withIssuer(ISSUER)
        .withAudience(AUDIENCE)
        .withSubject(userId.toString())
        .withExpiresAt(Date(System.currentTimeMillis() + TOKEN_TTL_MS))
        .sign(Algorithm.HMAC256(jwtSecret))

fun hashPassword(raw: String): String = BCrypt.hashpw(raw, BCrypt.gensalt())

fun verifyPassword(raw: String, hash: String): Boolean = BCrypt.checkpw(raw, hash)

fun ApplicationCall.currentUserId(): Long =
    principal<JWTPrincipal>()?.subject?.toLongOrNull()
        ?: throw ApiException(HttpStatusCode.Unauthorized, "Invalid token")
