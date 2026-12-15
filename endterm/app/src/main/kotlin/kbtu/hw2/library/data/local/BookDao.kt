package kbtu.hw2.library.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {

    @Query(
        """
        SELECT books.*,
               CASE WHEN books.borrowed = 1 THEN 1 ELSE 0 END AS activeLoans
        FROM books
        ORDER BY books.title COLLATE NOCASE
        """,
    )
    fun observeAll(): Flow<List<BookWithStatus>>

    @Query(
        """
        SELECT books.*,
               CASE WHEN books.borrowed = 1 THEN 1 ELSE 0 END AS activeLoans
        FROM books
        WHERE books.id = :id
        """,
    )
    fun observeById(id: String): Flow<BookWithStatus?>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getById(id: String): BookEntity?

    @Query("SELECT MAX(syncedAt) FROM books")
    suspend fun lastSyncedAt(): Long?

    /** Upsert updates existing rows in place; REPLACE would delete them and cascade to loans. */
    @Upsert
    suspend fun upsertAll(books: List<BookEntity>)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun deleteById(id: String)

    /** Removes cached books that the backend no longer has. */
    @Query("DELETE FROM books WHERE id NOT IN (:ids)")
    suspend fun deleteMissing(ids: List<String>)

    @Query("DELETE FROM books")
    suspend fun deleteAll()

    @Query("UPDATE books SET borrowed = :borrowed WHERE id = :id")
    suspend fun setBorrowed(id: String, borrowed: Boolean)
}
