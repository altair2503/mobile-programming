package kbtu.library.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import org.jetbrains.exposed.sql.CustomFunction
import org.jetbrains.exposed.sql.DoubleColumnType
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.like
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.count
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.innerJoin
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.statements.UpdateBuilder
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction

fun Route.bookRoutes() {
    // Public: guests can browse books and read reviews.
    route("/books") {
        get {
            val q = call.request.queryParameters["q"]?.trim().orEmpty()

            val books = newSuspendedTransaction {
                val stats = ratingStats()
                val query = if (q.isEmpty()) {
                    Books.selectAll()
                } else {
                    Books.selectAll().where { (Books.title like "%$q%") or (Books.author like "%$q%") }
                }
                query.map { row -> row.toBookDto(stats[row[Books.id]]) }
            }
            call.respond(books)
        }

        get("/{id}") {
            val id = call.pathParam("id")
            val dto = newSuspendedTransaction {
                findBook(id).toBookDto(ratingStats()[id])
            }
            call.respond(dto)
        }

        get("/{id}/reviews") {
            val id = call.pathParam("id")
            val reviews = newSuspendedTransaction {
                findBook(id)
                reviewsOf(id)
            }
            call.respond(reviews)
        }

        // Authenticated: add, edit, delete and review.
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
                        req.writeTo(it)
                    }
                    findBook(req.id).toBookDto(stats = null)
                }
                call.respond(HttpStatusCode.Created, dto)
            }

            put("/{id}") {
                val id = call.pathParam("id")
                val req = call.receive<BookRequest>().copy(id = id)
                req.validate()

                val dto = newSuspendedTransaction {
                    findBook(id)
                    Books.update({ Books.id eq id }) { req.writeTo(it) }
                    findBook(id).toBookDto(ratingStats()[id])
                }
                call.respond(dto)
            }

            delete("/{id}") {
                val id = call.pathParam("id")
                newSuspendedTransaction {
                    findBook(id)
                    if (ShelfEntries.selectAll().where { ShelfEntries.bookId eq id }.any()) {
                        throw ApiException(HttpStatusCode.Conflict, "Cannot delete a book that is on someone's shelf")
                    }
                    Reviews.deleteWhere { Reviews.bookId eq id }
                    Books.deleteWhere { Books.id eq id }
                }
                call.respond(HttpStatusCode.NoContent)
            }

            // Creates or replaces the signed-in user's review of the book.
            put("/{id}/review") {
                val uid = call.currentUserId()
                val bookId = call.pathParam("id")
                val req = call.receive<ReviewRequest>()
                validateReview(req.rating, req.text)

                val dto = newSuspendedTransaction {
                    findBook(bookId)
                    val now = System.currentTimeMillis()
                    val existing = Reviews.selectAll()
                        .where { (Reviews.bookId eq bookId) and (Reviews.userId eq uid) }
                        .singleOrNull()
                    val reviewId = if (existing == null) {
                        Reviews.insert {
                            it[Reviews.bookId] = bookId
                            it[Reviews.userId] = uid
                            it[Reviews.rating] = req.rating
                            it[Reviews.text] = req.text.trim()
                            it[Reviews.createdAt] = now
                            it[Reviews.updatedAt] = now
                        } get Reviews.id
                    } else {
                        Reviews.update({ Reviews.id eq existing[Reviews.id] }) {
                            it[Reviews.rating] = req.rating
                            it[Reviews.text] = req.text.trim()
                            it[Reviews.updatedAt] = now
                        }
                        existing[Reviews.id]
                    }
                    reviewDtoOf(reviewId)
                }
                call.respond(dto)
            }

            delete("/{id}/review") {
                val uid = call.currentUserId()
                val bookId = call.pathParam("id")
                newSuspendedTransaction {
                    val removed = Reviews.deleteWhere { (Reviews.bookId eq bookId) and (Reviews.userId eq uid) }
                    if (removed == 0) throw ApiException(HttpStatusCode.NotFound, "You have not reviewed this book")
                }
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}

// ---- Helpers (internal: shared with the shelf routes; must run inside a transaction) ----

private data class RatingStats(val average: Double, val count: Int)

/** Average rating and number of ratings per book, computed from all reviews. */
private fun ratingStats(): Map<String, RatingStats> {
    // Raw SQL AVG (not Exposed's avg(), which rounds to a fixed scale) to keep full double precision.
    val average = CustomFunction<Double>("AVG", DoubleColumnType(), Reviews.rating)
    val count = Reviews.id.count()
    return Reviews
        .select(Reviews.bookId, average, count)
        .groupBy(Reviews.bookId)
        .associate { row -> row[Reviews.bookId] to RatingStats(row[average], row[count].toInt()) }
}

private fun ResultRow.toBookDto(stats: RatingStats?) = BookDto(
    id = this[Books.id],
    title = this[Books.title],
    author = this[Books.author],
    genre = this[Books.genre],
    pages = this[Books.pages],
    coverUrl = this[Books.coverUrl],
    averageRating = stats?.average ?: 0.0,
    ratingsCount = stats?.count ?: 0,
    updatedAt = this[Books.updatedAt],
)

/** Writes the editable fields of a book, trimmed, and stamps [Books.updatedAt]. */
private fun BookRequest.writeTo(statement: UpdateBuilder<*>) {
    statement[Books.title] = title.trim()
    statement[Books.author] = author.trim()
    statement[Books.genre] = genre.trim()
    statement[Books.pages] = pages
    statement[Books.coverUrl] = coverUrl?.trim()?.takeIf { it.isNotEmpty() }
    statement[Books.updatedAt] = System.currentTimeMillis()
}

internal fun findBook(id: String): ResultRow =
    Books.selectAll().where { Books.id eq id }.singleOrNull()
        ?: throw ApiException(HttpStatusCode.NotFound, "Book not found")

private fun reviewsOf(bookId: String): List<ReviewDto> =
    (Reviews innerJoin Users).selectAll()
        .where { Reviews.bookId eq bookId }
        .orderBy(Reviews.updatedAt, SortOrder.DESC)
        .toList()
        .map { it.toReviewDto() }

internal fun reviewDtoOf(reviewId: Long): ReviewDto =
    (Reviews innerJoin Users).selectAll()
        .where { Reviews.id eq reviewId }
        .single()
        .toReviewDto()

private fun ResultRow.toReviewDto() = ReviewDto(
    id = this[Reviews.id],
    bookId = this[Reviews.bookId],
    userId = this[Reviews.userId],
    userName = this[Users.name],
    rating = this[Reviews.rating],
    text = this[Reviews.text],
    createdAt = this[Reviews.createdAt],
    updatedAt = this[Reviews.updatedAt],
)
