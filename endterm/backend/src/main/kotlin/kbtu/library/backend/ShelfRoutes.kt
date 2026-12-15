package kbtu.library.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import org.jetbrains.exposed.sql.Query
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.innerJoin
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction

/** The signed-in user's shelf. Every route here is private to its owner. */
fun Route.shelfRoutes() {
    authenticate(AUTH_JWT) {
        route("/shelf") {
            get {
                val uid = call.currentUserId()
                val entries = newSuspendedTransaction {
                    shelfOf(uid)
                        .orderBy(ShelfEntries.updatedAt, SortOrder.DESC)
                        .toList()
                        .map { it.toShelfEntryDto() }
                }
                call.respond(entries)
            }

            // Puts a book on a shelf or moves it to another one; also updates reading progress.
            put("/{bookId}") {
                val uid = call.currentUserId()
                val bookId = call.pathParam("bookId")
                val req = call.receive<ShelfRequest>()
                val status = ShelfStatus.entries.firstOrNull { it.name == req.status }
                    ?: throw ApiException(HttpStatusCode.UnprocessableEntity, "Status must be WANT_TO_READ, CURRENTLY_READING or READ")

                val dto = newSuspendedTransaction {
                    val pages = findBook(bookId)[Books.pages]
                    val existing = ShelfEntries.selectAll()
                        .where { (ShelfEntries.userId eq uid) and (ShelfEntries.bookId eq bookId) }
                        .singleOrNull()
                    val now = System.currentTimeMillis()

                    val page = when (status) {
                        ShelfStatus.WANT_TO_READ -> 0
                        ShelfStatus.READ -> pages
                        ShelfStatus.CURRENTLY_READING -> req.currentPage ?: existing?.get(ShelfEntries.currentPage) ?: 0
                    }
                    if (page !in 0..pages) {
                        throw ApiException(HttpStatusCode.UnprocessableEntity, "Current page must be between 0 and $pages")
                    }
                    val startedAt = if (status == ShelfStatus.WANT_TO_READ) {
                        null
                    } else {
                        existing?.get(ShelfEntries.startedAt) ?: now
                    }
                    val finishedAt = if (status == ShelfStatus.READ) {
                        existing?.get(ShelfEntries.finishedAt) ?: now
                    } else {
                        null
                    }

                    if (existing == null) {
                        ShelfEntries.insert {
                            it[ShelfEntries.bookId] = bookId
                            it[ShelfEntries.userId] = uid
                            it[ShelfEntries.status] = status.name
                            it[ShelfEntries.currentPage] = page
                            it[ShelfEntries.startedAt] = startedAt
                            it[ShelfEntries.finishedAt] = finishedAt
                            it[ShelfEntries.updatedAt] = now
                        }
                    } else {
                        ShelfEntries.update({ ShelfEntries.id eq existing[ShelfEntries.id] }) {
                            it[ShelfEntries.status] = status.name
                            it[ShelfEntries.currentPage] = page
                            it[ShelfEntries.startedAt] = startedAt
                            it[ShelfEntries.finishedAt] = finishedAt
                            it[ShelfEntries.updatedAt] = now
                        }
                    }
                    shelfEntryOf(uid, bookId)
                }
                call.respond(dto)
            }

            delete("/{bookId}") {
                val uid = call.currentUserId()
                val bookId = call.pathParam("bookId")
                newSuspendedTransaction {
                    ShelfEntries.deleteWhere { (ShelfEntries.userId eq uid) and (ShelfEntries.bookId eq bookId) }
                }
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}

/** The user's shelf entries joined with their books. Must run inside a transaction. */
internal fun shelfOf(uid: Long): Query =
    (ShelfEntries innerJoin Books).selectAll().where { ShelfEntries.userId eq uid }

/** Must run inside a transaction. */
private fun shelfEntryOf(uid: Long, bookId: String): ShelfEntryDto =
    (ShelfEntries innerJoin Books).selectAll()
        .where { (ShelfEntries.userId eq uid) and (ShelfEntries.bookId eq bookId) }
        .single()
        .toShelfEntryDto()

private fun ResultRow.toShelfEntryDto() = ShelfEntryDto(
    bookId = this[ShelfEntries.bookId],
    bookTitle = this[Books.title],
    bookAuthor = this[Books.author],
    bookCoverUrl = this[Books.coverUrl],
    bookPages = this[Books.pages],
    status = this[ShelfEntries.status],
    currentPage = this[ShelfEntries.currentPage],
    startedAt = this[ShelfEntries.startedAt],
    finishedAt = this[ShelfEntries.finishedAt],
    updatedAt = this[ShelfEntries.updatedAt],
)
