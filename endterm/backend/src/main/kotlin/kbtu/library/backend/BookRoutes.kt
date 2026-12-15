package kbtu.library.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.like
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.innerJoin
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.isNull
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction

private const val DAY_MS = 24L * 60 * 60 * 1000
private const val LOAN_PERIOD_MS = 14 * DAY_MS
private const val MAX_RENEWALS = 2

fun Route.bookRoutes() {
    // Public: guests can browse the catalog.
    route("/books") {
        get {
            val q = call.request.queryParameters["q"]?.trim().orEmpty()

            val books = newSuspendedTransaction {
                val borrowedIds = Loans.selectAll().where { Loans.returnedAt.isNull() }
                    .map { it[Loans.bookId] }
                    .toSet()
                val rows = if (q.isEmpty()) {
                    Books.selectAll().toList()
                } else {
                    Books.selectAll()
                        .where { (Books.title like "%$q%") or (Books.author like "%$q%") }
                        .toList()
                }
                rows.map { row -> row.toBookDto(borrowed = row[Books.id] in borrowedIds) }
            }
            call.respond(books)
        }

        get("/{id}") {
            val id = call.parameters["id"]!!
            val dto = newSuspendedTransaction {
                findBook(id).toBookDto(borrowed = activeLoanOf(id) != null)
            }
            call.respond(dto)
        }

        // Authenticated: create, edit, delete and loan actions.
        authenticate(AUTH_JWT) {
            post {
                val req = call.receive<BookRequest>()
                req.validate()

                val dto = newSuspendedTransaction {
                    if (Books.selectAll().where { Books.id eq req.id }.any()) {
                        throw ApiException(HttpStatusCode.Conflict, "A book with this id already exists")
                    }
                    Books.insert {
                        it[Books.id] = req.id
                        it[Books.title] = req.title.trim()
                        it[Books.author] = req.author.trim()
                        it[Books.genre] = req.genre.trim()
                        it[Books.pages] = req.pages
                        it[Books.isDigital] = req.isDigital
                        it[Books.coverUrl] = req.coverUrl?.trim()?.takeIf { url -> url.isNotEmpty() }
                        it[Books.updatedAt] = System.currentTimeMillis()
                    }
                    findBook(req.id).toBookDto(borrowed = false)
                }
                call.respond(HttpStatusCode.Created, dto)
            }

            put("/{id}") {
                val id = call.parameters["id"]!!
                val req = call.receive<BookRequest>().copy(id = id)
                req.validate()

                val dto = newSuspendedTransaction {
                    findBook(id)
                    Books.update({ Books.id eq id }) {
                        it[Books.title] = req.title.trim()
                        it[Books.author] = req.author.trim()
                        it[Books.genre] = req.genre.trim()
                        it[Books.pages] = req.pages
                        it[Books.isDigital] = req.isDigital
                        it[Books.coverUrl] = req.coverUrl?.trim()?.takeIf { url -> url.isNotEmpty() }
                        it[Books.updatedAt] = System.currentTimeMillis()
                    }
                    findBook(id).toBookDto(borrowed = activeLoanOf(id) != null)
                }
                call.respond(dto)
            }

            delete("/{id}") {
                val id = call.parameters["id"]!!
                newSuspendedTransaction {
                    findBook(id)
                    if (activeLoanOf(id) != null) {
                        throw ApiException(HttpStatusCode.Conflict, "Cannot delete a book that is currently borrowed")
                    }
                    Loans.deleteWhere { Loans.bookId eq id }
                    Books.deleteWhere { Books.id eq id }
                }
                call.respond(HttpStatusCode.NoContent)
            }

            post("/{id}/borrow") {
                val uid = call.currentUserId()
                val id = call.parameters["id"]!!
                val dto = newSuspendedTransaction {
                    findBook(id)
                    if (activeLoanOf(id) != null) {
                        throw ApiException(HttpStatusCode.Conflict, "This book is already borrowed")
                    }
                    val now = System.currentTimeMillis()
                    val loanId = Loans.insert {
                        it[Loans.bookId] = id
                        it[Loans.userId] = uid
                        it[Loans.borrowedAt] = now
                        it[Loans.dueAt] = now + LOAN_PERIOD_MS
                        it[Loans.renewCount] = 0
                    } get Loans.id
                    loanDtoOf(loanId)
                }
                call.respond(HttpStatusCode.Created, dto)
            }

            post("/{id}/return") {
                val uid = call.currentUserId()
                val id = call.parameters["id"]!!
                val dto = newSuspendedTransaction {
                    val loan = borrowerLoanOf(id, uid)
                    Loans.update({ Loans.id eq loan[Loans.id] }) {
                        it[Loans.returnedAt] = System.currentTimeMillis()
                    }
                    loanDtoOf(loan[Loans.id])
                }
                call.respond(dto)
            }

            post("/{id}/extend") {
                val uid = call.currentUserId()
                val id = call.parameters["id"]!!
                val dto = newSuspendedTransaction {
                    val loan = borrowerLoanOf(id, uid)
                    val renewals = loan[Loans.renewCount]
                    if (renewals >= MAX_RENEWALS) {
                        throw ApiException(HttpStatusCode.Conflict, "Renewal limit reached ($MAX_RENEWALS)")
                    }
                    val base = maxOf(loan[Loans.dueAt], System.currentTimeMillis())
                    Loans.update({ Loans.id eq loan[Loans.id] }) {
                        it[Loans.dueAt] = base + LOAN_PERIOD_MS
                        it[Loans.renewCount] = renewals + 1
                    }
                    loanDtoOf(loan[Loans.id])
                }
                call.respond(dto)
            }
        }
    }

    authenticate(AUTH_JWT) {
        get("/loans/me") {
            val uid = call.currentUserId()
            val loans = newSuspendedTransaction {
                Loans.selectAll()
                    .where { Loans.userId eq uid }
                    .orderBy(Loans.borrowedAt, SortOrder.DESC)
                    .toList()
                    .map { loanDtoOf(it[Loans.id]) }
            }
            call.respond(loans)
        }
    }
}

// ---- Helpers (must run inside a transaction) ----

private fun ResultRow.toBookDto(borrowed: Boolean) = BookDto(
    id = this[Books.id],
    title = this[Books.title],
    author = this[Books.author],
    genre = this[Books.genre],
    pages = this[Books.pages],
    coverUrl = this[Books.coverUrl],
    isDigital = this[Books.isDigital],
    borrowed = borrowed,
    updatedAt = this[Books.updatedAt],
)

private fun findBook(id: String): ResultRow =
    Books.selectAll().where { Books.id eq id }.singleOrNull()
        ?: throw ApiException(HttpStatusCode.NotFound, "Book not found")

private fun activeLoanOf(bookId: String): ResultRow? =
    Loans.selectAll()
        .where { (Loans.bookId eq bookId) and Loans.returnedAt.isNull() }
        .singleOrNull()

private fun borrowerLoanOf(bookId: String, uid: Long): ResultRow {
    val loan = activeLoanOf(bookId)
        ?: throw ApiException(HttpStatusCode.Conflict, "This book is not currently borrowed")
    if (loan[Loans.userId] != uid) {
        throw ApiException(HttpStatusCode.Forbidden, "Only the borrower can do this")
    }
    return loan
}

private fun loanDtoOf(loanId: Long): LoanDto {
    val row = (Loans innerJoin Books).selectAll().where { Loans.id eq loanId }.single()
    val now = System.currentTimeMillis()
    val dueAt = row[Loans.dueAt]
    val returnedAt = row[Loans.returnedAt]
    val lateMs = (returnedAt ?: now) - dueAt
    val lateDays = if (lateMs > 0) ((lateMs + DAY_MS - 1) / DAY_MS).toInt() else 0
    val borrowerName = Users.selectAll().where { Users.id eq row[Loans.userId] }.single()[Users.name]
    return LoanDto(
        id = row[Loans.id],
        borrowerName = borrowerName,
        bookId = row[Loans.bookId],
        bookTitle = row[Books.title],
        borrowedAt = row[Loans.borrowedAt],
        dueAt = dueAt,
        returnedAt = returnedAt,
        renewCount = row[Loans.renewCount],
        lateDays = lateDays,
        overdue = returnedAt == null && now > dueAt,
    )
}

private fun BookRequest.validate() {
    fun fail(message: String): Nothing = throw ApiException(HttpStatusCode.UnprocessableEntity, message)

    if (!Regex("^[A-Za-z0-9_-]{3,64}$").matches(id)) {
        fail("Book id must be 3-64 characters: letters, digits, _ or -")
    }
    if (title.isBlank() || title.length > 200) fail("Title must be 1-200 characters")
    if (author.isBlank() || author.length > 200) fail("Author must be 1-200 characters")
    if (genre.isBlank() || genre.length > 200) fail("Genre must be 1-200 characters")
    if (!isDigital && pages !in 1..10_000) fail("Pages must be between 1 and 10000")
    if (coverUrl != null && coverUrl.length > 500) fail("Cover URL is too long")
}
