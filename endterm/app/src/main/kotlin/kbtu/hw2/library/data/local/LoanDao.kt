package kbtu.hw2.library.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LoanDao {

    @Query(
        """
        SELECT loans.*, books.title AS bookTitle, books.coverUrl AS bookCoverUrl
        FROM loans INNER JOIN books ON books.id = loans.bookId
        ORDER BY loans.borrowedAt DESC
        """,
    )
    fun observeAll(): Flow<List<LoanWithBook>>

    @Query(
        """
        SELECT loans.*, books.title AS bookTitle, books.coverUrl AS bookCoverUrl
        FROM loans INNER JOIN books ON books.id = loans.bookId
        WHERE loans.bookId = :bookId
        ORDER BY loans.borrowedAt DESC
        """,
    )
    fun observeByBook(bookId: String): Flow<List<LoanWithBook>>

    @Query(
        """
        SELECT loans.*, books.title AS bookTitle, books.coverUrl AS bookCoverUrl
        FROM loans INNER JOIN books ON books.id = loans.bookId
        WHERE loans.returnedAt IS NULL
        """,
    )
    suspend fun openLoans(): List<LoanWithBook>

    @Query("SELECT MAX(syncedAt) FROM loans")
    suspend fun lastSyncedAt(): Long?

    @Upsert
    suspend fun upsert(loan: LoanEntity)

    @Upsert
    suspend fun upsertAll(loans: List<LoanEntity>)

    @Query("DELETE FROM loans")
    suspend fun deleteAll()
}
