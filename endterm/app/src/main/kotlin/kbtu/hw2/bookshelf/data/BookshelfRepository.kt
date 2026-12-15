package kbtu.hw2.bookshelf.data

import androidx.room.withTransaction
import kbtu.hw2.bookshelf.data.local.BookshelfDatabase
import kbtu.hw2.bookshelf.data.local.BookEntity
import kbtu.hw2.bookshelf.data.local.ShelfWithBook
import kbtu.hw2.bookshelf.data.local.toDomain
import kbtu.hw2.bookshelf.data.remote.OpenLibraryApi
import kbtu.hw2.bookshelf.data.remote.toDomain
import kbtu.hw2.bookshelf.data.remote.backend.BackendApi
import kbtu.hw2.bookshelf.data.remote.backend.BookDto
import kbtu.hw2.bookshelf.data.remote.backend.ReviewRequestDto
import kbtu.hw2.bookshelf.data.remote.backend.ShelfRequestDto
import kbtu.hw2.bookshelf.data.remote.backend.backendCall
import kbtu.hw2.bookshelf.data.remote.backend.toEntity
import kbtu.hw2.bookshelf.data.remote.backend.toRequest
import kbtu.hw2.bookshelf.data.session.SessionStore
import kbtu.hw2.bookshelf.domain.Book
import kbtu.hw2.bookshelf.domain.RemoteException
import kbtu.hw2.bookshelf.domain.Review
import kbtu.hw2.bookshelf.domain.SessionState
import kbtu.hw2.bookshelf.domain.ShelfEntry
import kbtu.hw2.bookshelf.domain.ShelfStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import java.io.IOException

/**
 * Single access point to books, shelves and reviews.
 *
 * Reads come from the Room cache, so the catalog, the shelf and the reviews work offline.
 * Writes go to the backend first, and the response is cached, so the cache never holds a
 * change the server rejected. Discover search uses Open Library directly.
 */
class BookshelfRepository(
    private val database: BookshelfDatabase,
    private val openLibrary: OpenLibraryApi,
    private val backend: BackendApi,
    private val sessionStore: SessionStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val bookDao = database.bookDao()
    private val shelfDao = database.shelfDao()
    private val reviewDao = database.reviewDao()

    // ---- Observe (Room Flows: the UI updates whenever the cache changes) ----

    fun observeBooks(): Flow<List<Book>> =
        bookDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    fun observeBook(id: String): Flow<Book?> =
        bookDao.observeById(id).map { row -> row?.toDomain() }

    /** The cached shelf is private: guests see nothing, even if rows of an earlier account remain. */
    fun observeShelf(): Flow<List<ShelfEntry>> =
        whenSignedIn(emptyList<ShelfWithBook>()) { shelfDao.observeAll() }
            .map { rows -> rows.map { it.toDomain() } }

    fun observeShelfEntry(bookId: String): Flow<ShelfEntry?> =
        whenSignedIn<ShelfWithBook?>(null) { shelfDao.observeByBook(bookId) }
            .map { row -> row?.toDomain() }

    fun observeReviews(bookId: String): Flow<List<Review>> =
        reviewDao.observeByBook(bookId).map { rows -> rows.map { it.toDomain() } }

    // ---- Sync (GET from the backend, stored in Room) ----

    /** Pulls the catalog. Skipped if the cache was refreshed within [CACHE_TTL_MS], unless [force]. */
    suspend fun refreshCatalog(force: Boolean = false) {
        if (!force && isFresh(bookDao.lastSyncedAt())) return
        val now = clock()
        val entities = backendCall { backend.books() }.map { it.toEntity(now) }
        database.withTransaction {
            if (entities.isEmpty()) {
                bookDao.deleteAll()
            } else {
                bookDao.upsertAll(entities)
                bookDao.deleteMissing(entities.map { it.id })
            }
        }
    }

    /** Pulls the signed-in user's shelf. Guests have no shelf, so their cached shelf is cleared. */
    suspend fun refreshShelf(force: Boolean = false) {
        if (!isSignedIn()) {
            shelfDao.deleteAll()
            return
        }
        if (!force && isFresh(shelfDao.lastSyncedAt())) return
        val now = clock()
        val entries = backendCall { backend.myShelf() }
        // A shelf entry references a book; fetch the catalog if this device does not have that book yet.
        if (entries.any { bookDao.getById(it.bookId) == null }) refreshCatalog(force = true)
        database.withTransaction {
            shelfDao.deleteAll()
            entries.forEach { shelfDao.upsert(it.toEntity(now)) }
        }
    }

    /** Pulls all reviews of one book, including other users' reviews. */
    suspend fun refreshReviews(bookId: String) {
        ensureBookCached(bookId)
        val now = clock()
        val reviews = backendCall { backend.reviews(bookId) }.map { it.toEntity(now) }
        database.withTransaction {
            reviewDao.deleteByBook(bookId)
            reviewDao.upsertAll(reviews)
        }
    }

    /** Pulls one book, for example to refresh its aggregate rating after a review changed. */
    private suspend fun refreshBook(bookId: String) {
        cacheBook(backendCall { backend.book(bookId) })
    }

    // ---- Books (backend first, then cache the response) ----

    suspend fun createBook(book: Book) {
        cacheBook(backendCall { backend.createBook(book.toRequest()) })
    }

    suspend fun updateBook(book: Book) {
        cacheBook(backendCall { backend.updateBook(book.id, book.toRequest()) })
    }

    suspend fun deleteBook(id: String) {
        backendCall { backend.deleteBook(id) }
        bookDao.deleteById(id) // cached shelf entries and reviews of this book are removed by ON DELETE CASCADE
    }

    /** Creates the books that are not cached yet; returns how many were added. */
    suspend fun importBooks(books: List<Book>): Int {
        var added = 0
        for (book in books) {
            if (bookExists(book.id)) continue
            createBook(book)
            added++
        }
        return added
    }

    suspend fun bookExists(id: String): Boolean = bookDao.getById(id) != null

    // ---- Shelf ----

    /** Puts a book on a shelf or moves it. [currentPage] is only used for "Currently reading". */
    suspend fun setShelf(bookId: String, status: ShelfStatus, currentPage: Int? = null) {
        ensureBookCached(bookId)
        val dto = backendCall { backend.setShelf(bookId, ShelfRequestDto(status.name, currentPage)) }
        shelfDao.upsert(dto.toEntity(clock()))
    }

    /** Records reading progress; the book is put on "Currently reading". */
    suspend fun updateProgress(bookId: String, page: Int) =
        setShelf(bookId, ShelfStatus.CURRENTLY_READING, page)

    suspend fun removeFromShelf(bookId: String) {
        backendCall { backend.removeFromShelf(bookId) }
        shelfDao.deleteByBook(bookId)
    }

    /** The shelf as cached on this device (used by the background worker). */
    suspend fun currentShelf(): List<ShelfEntry> = observeShelf().first()

    /** Drops the cached shelf. Called when the account changes, so the next user never sees it. */
    suspend fun clearShelfCache() = shelfDao.deleteAll()

    // ---- Reviews ----

    /** Creates or replaces the signed-in user's review. The book's rating is refreshed too. */
    suspend fun saveReview(bookId: String, rating: Int, text: String) {
        ensureBookCached(bookId)
        backendCall { backend.saveReview(bookId, ReviewRequestDto(rating, text)) }
        refreshBook(bookId)
        refreshReviews(bookId)
    }

    suspend fun deleteReview(bookId: String) {
        backendCall { backend.deleteReview(bookId) }
        refreshBook(bookId)
        refreshReviews(bookId)
    }

    // ---- Session ----

    suspend fun isSignedIn(): Boolean =
        (sessionStore.state.first { it != SessionState.Loading } as? SessionState.SignedIn) != null

    // ---- Remote search (Open Library, no backend) ----

    suspend fun searchRemoteBooks(query: String): List<Book> = try {
        openLibrary.searchBooks(query.trim()).docs.mapNotNull { it.toDomain() }.distinctBy { it.id }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        throw RemoteException.NoConnection()
    } catch (e: HttpException) {
        throw RemoteException.Server(e.code())
    } catch (e: Exception) {
        throw RemoteException.Unknown(e)
    }

    // ---- Helpers ----

    /** Shelf entries and reviews reference books, so a missing book is fetched first. */
    private suspend fun ensureBookCached(bookId: String) {
        if (bookDao.getById(bookId) == null) refreshCatalog(force = true)
    }

    /** Emits [rows] while a user is signed in, and [empty] otherwise. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> whenSignedIn(empty: T, rows: () -> Flow<T>): Flow<T> =
        sessionStore.state.flatMapLatest { state -> if (state is SessionState.SignedIn) rows() else flowOf(empty) }

    private fun isFresh(lastSyncedAt: Long?): Boolean =
        lastSyncedAt != null && clock() - lastSyncedAt < CACHE_TTL_MS

    private suspend fun cacheBook(dto: BookDto) {
        bookDao.upsertAll(listOf(dto.toEntity(clock())))
    }

    private companion object {
        const val CACHE_TTL_MS = 2 * 60 * 1000L
    }
}
