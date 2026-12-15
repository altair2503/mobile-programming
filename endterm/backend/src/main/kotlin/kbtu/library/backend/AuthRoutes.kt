package kbtu.library.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import java.time.Year
import java.time.ZoneOffset
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction

fun Route.authRoutes() {
    route("/auth") {
        post("/register") {
            val req = call.receive<RegisterRequest>()
            val email = req.email.trim().lowercase()
            val name = req.name.trim()
            validateEmail(email)
            validatePassword(req.password)
            validateName(name)

            val response = newSuspendedTransaction {
                if (Users.selectAll().where { Users.email eq email }.any()) {
                    throw ApiException(HttpStatusCode.Conflict, "Email is already registered")
                }
                val newId = Users.insert {
                    it[Users.email] = email
                    it[Users.passwordHash] = hashPassword(req.password)
                    it[Users.name] = name
                    it[Users.createdAt] = System.currentTimeMillis()
                } get Users.id
                AuthResponse(createToken(newId), UserDto(newId, email, name))
            }
            call.respond(HttpStatusCode.Created, response)
        }

        post("/login") {
            val req = call.receive<LoginRequest>()
            val email = req.email.trim().lowercase()

            val response = newSuspendedTransaction {
                val row = Users.selectAll().where { Users.email eq email }.singleOrNull()
                    ?: throw invalidCredentials()
                if (!verifyPassword(req.password, row[Users.passwordHash])) throw invalidCredentials()
                AuthResponse(createToken(row[Users.id]), row.toUserDto())
            }
            call.respond(response)
        }
    }

    authenticate(AUTH_JWT) {
        route("/users") {
            get("/me") {
                val uid = call.currentUserId()
                call.respond(newSuspendedTransaction { profileOf(uid) })
            }

            put("/me/goal") {
                val uid = call.currentUserId()
                val req = call.receive<GoalRequest>()
                validateGoal(req.goal)
                val profile = newSuspendedTransaction {
                    Users.update({ Users.id eq uid }) { it[Users.readingGoal] = req.goal }
                    profileOf(uid)
                }
                call.respond(profile)
            }
        }
    }
}

private fun invalidCredentials() = ApiException(HttpStatusCode.Unauthorized, "Invalid email or password")

/** Must run inside a transaction. Counts use UTC calendar years. */
private fun profileOf(uid: Long): ProfileDto {
    val user = Users.selectAll().where { Users.id eq uid }.singleOrNull()
        ?: throw ApiException(HttpStatusCode.Unauthorized, "User not found")
    val yearStart = Year.now(ZoneOffset.UTC).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val shelf = shelfOf(uid).toList()
    val readThisYear = shelf.filter { row ->
        row[ShelfEntries.status] == ShelfStatus.READ.name && (row[ShelfEntries.finishedAt] ?: 0L) >= yearStart
    }
    return ProfileDto(
        user = user.toUserDto(),
        readingGoal = user[Users.readingGoal],
        readThisYear = readThisYear.size,
        pagesReadThisYear = readThisYear.sumOf { it[Books.pages] },
        currentlyReading = shelf.count { it[ShelfEntries.status] == ShelfStatus.CURRENTLY_READING.name },
        wantToRead = shelf.count { it[ShelfEntries.status] == ShelfStatus.WANT_TO_READ.name },
        reviewsCount = Reviews.selectAll().where { Reviews.userId eq uid }.count().toInt(),
    )
}

private fun ResultRow.toUserDto() = UserDto(
    id = this[Users.id],
    email = this[Users.email],
    name = this[Users.name],
)
