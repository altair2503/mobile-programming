package kbtu.library.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction

fun Route.authRoutes() {
    route("/auth") {
        post("/register") {
            val req = call.receive<RegisterRequest>()
            val email = req.email.trim().lowercase()
            val name = req.name.trim()
            validateEmail(email)
            validatePassword(req.password)
            if (name.isEmpty() || name.length > 100) {
                throw ApiException(HttpStatusCode.UnprocessableEntity, "Name must be 1-100 characters")
            }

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
                    ?: throw ApiException(HttpStatusCode.Unauthorized, "Invalid email or password")
                if (!verifyPassword(req.password, row[Users.passwordHash])) {
                    throw ApiException(HttpStatusCode.Unauthorized, "Invalid email or password")
                }
                AuthResponse(createToken(row[Users.id]), row.toUserDto())
            }
            call.respond(response)
        }
    }

    authenticate(AUTH_JWT) {
        route("/users") {
            get("/me") {
                val uid = call.currentUserId()

                val profile = newSuspendedTransaction {
                    val user = Users.selectAll().where { Users.id eq uid }.singleOrNull()
                        ?: throw ApiException(HttpStatusCode.Unauthorized, "User not found")
                    val now = System.currentTimeMillis()
                    val mine = Loans.selectAll().where { Loans.userId eq uid }.toList()
                    val active = mine.filter { it[Loans.returnedAt] == null }
                    ProfileDto(
                        user = user.toUserDto(),
                        activeLoans = active.size,
                        overdueLoans = active.count { it[Loans.dueAt] < now },
                        totalLoans = mine.size,
                    )
                }
                call.respond(profile)
            }
        }
    }
}

private fun ResultRow.toUserDto() = UserDto(
    id = this[Users.id],
    email = this[Users.email],
    name = this[Users.name],
)

private fun validateEmail(email: String) {
    val valid = email.length <= 255 && Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(email)
    if (!valid) throw ApiException(HttpStatusCode.UnprocessableEntity, "Invalid email")
}

private fun validatePassword(password: String) {
    // bcrypt only uses the first 72 bytes, so longer passwords are rejected.
    if (password.length !in 6..72) {
        throw ApiException(HttpStatusCode.UnprocessableEntity, "Password must be 6-72 characters")
    }
}
