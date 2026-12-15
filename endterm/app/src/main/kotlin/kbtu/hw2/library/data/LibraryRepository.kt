package kbtu.hw2.library.data

import androidx.room.withTransaction
import kbtu.hw2.library.data.local.LibraryDatabase
import kbtu.hw2.library.data.local.toDomain
import kbtu.hw2.library.data.remote.OpenLibraryApi
import kbtu.hw2.library.data.remote.toDomain
import kbtu.hw2.library.data.remote.backend.BackendApi
import kbtu.hw2.library.data.remote.backend.LoanDto
import kbtu.hw2.library.data.remote.backend.backendCall
import kbtu.hw2.library.data.remote.backend.toEntity
import kbtu.hw2.library.data.remote.backend.toRequest
import kbtu.hw2.library.data.session.SessionStore
import kbtu.hw2.library.domain.Book
import kbtu.hw2.library.domain.Loan
import kbtu.hw2.library.domain.LoanStatus
import kbtu.hw2.library.domain.RemoteException
import kbtu.hw2.library.domain.SessionState
import kbtu.hw2.library.domain.lateDays
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import java.io.IOException

/**
 * Single access point to book and loan data.
 *
 * Reads come from the Room cache, so the catalog and loan history work offline.
 * Writes go to the backend first and the response is cached, so the cache never
 * holds a change the server rejected. Discover search uses Open Library directly.
 */
class LibraryRepository(
    private val database: LibraryDatabase,
    private val openLibrary: OpenLibraryApi,
    private val backend: BackendApi,
    private val sessionStore: SessionStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val bookDao = database.bookDao()
    private val loanDao = database.loanDao()

    // ---- Observe (Room Flows: the UI updates whenever the cache changes) ----

    fun observeBooks(): Flow<List<Book>> =
        bookDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    fun observeBook(id: String): Flow<Book?> =
        bookDao.observeById(id).map { row -> row?.toDomain() }

    fun observeAllLoans(): Flow<List<Loan>> =
        loanDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    fun observeLoansOf(bookId: String): Flow<List<Loan>> =
        loanDao.observeByBook(bookId).map { rows -> rows.map { it.toDomain() } }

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

    /**
     * Pulls the signed-in user's loans. Guests have no loans, so their cached loans are cleared.
     * Loans reference books, so the catalog is refreshed first (a no-op while it is fresh).
     */
    suspend fun refreshLoans(force: Boolean = false) {
        if (signedInToken() == null) {
            loanDao.deleteAll()
            return
        }
        if (!force && isFresh(loanDao.lastSyncedAt())) return
        refreshCatalog()
        val now = clock()
        val entities = backendCall { backend.myLoans() }.map { it.toEntity(now) }
        database.withTransaction {
            loanDao.deleteAll()
            loanDao.upsertAll(entities)
        }
    }

    // ---- Writes (backend first, then cache the response) ----

    suspend fun createBook(book: Book) {
        val dto = backendCall { backend.createBook(book.toRequest()) }
        bookDao.upsertAll(listOf(dto.toEntity(clock())))
    }

    suspend fun updateBook(book: Book) {
        val dto = backendCall { backend.updateBook(book.id, book.toRequest()) }
        bookDao.upsertAll(listOf(dto.toEntity(clock())))
    }

    suspend fun deleteBook(id: String) {
        backendCall { backend.deleteBook(id) }
        bookDao.deleteById(id) // cached loans of this book are removed by ON DELETE CASCADE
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

    suspend fun borrowBook(bookId: String) {
        cacheLoan(backendCall { backend.borrow(bookId) })
        bookDao.setBorrowed(bookId, true)
    }

    /** Returns the number of days the book was returned late (0 if on time). */
    suspend fun returnBook(bookId: String): Int {
        val loan = backendCall { backend.returnBook(bookId) }
        cacheLoan(loan)
        bookDao.setBorrowed(bookId, false)
        return lateDays(dueAt = loan.dueAt, returnedAt = loan.returnedAt ?: clock())
    }

    suspend fun extendLoan(bookId: String) {
        cacheLoan(backendCall { backend.extend(bookId) })
    }

    // ---- Background worker ----

    /** Loans that are overdue or due within [windowMs]; used to decide which reminders to show. */
    suspend fun loansNeedingReminder(now: Long, windowMs: Long): List<Loan> =
        loanDao.openLoans()
            .map { it.toDomain() }
            .filter { it.statusAt(now) == LoanStatus.OVERDUE || it.dueAt - now <= windowMs }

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

    private suspend fun signedInToken(): String? =
        (sessionStore.state.first { it != SessionState.Loading } as? SessionState.SignedIn)?.session?.token

    private suspend fun cacheLoan(dto: LoanDto) {
        ensureBookCached(dto.bookId)
        loanDao.upsert(dto.toEntity(clock()))
    }

    /** Loans reference books, so a missing book is fetched before the loan is stored. */
    private suspend fun ensureBookCached(bookId: String) {
        if (bookDao.getById(bookId) == null) refreshCatalog(force = true)
    }

    private fun isFresh(lastSyncedAt: Long?): Boolean =
        lastSyncedAt != null && clock() - lastSyncedAt < CACHE_TTL_MS

    private companion object {
        const val CACHE_TTL_MS = 2 * 60 * 1000L
    }
}
