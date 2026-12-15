package kbtu.hw2.bookshelf.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ShelfDao {

    @Query(
        """
        SELECT shelf_entries.*,
               books.title AS bookTitle,
               books.author AS bookAuthor,
               books.coverUrl AS bookCoverUrl,
               books.pages AS bookPages
        FROM shelf_entries INNER JOIN books ON books.id = shelf_entries.bookId
        ORDER BY shelf_entries.updatedAt DESC
        """,
    )
    fun observeAll(): Flow<List<ShelfWithBook>>

    @Query(
        """
        SELECT shelf_entries.*,
               books.title AS bookTitle,
               books.author AS bookAuthor,
               books.coverUrl AS bookCoverUrl,
               books.pages AS bookPages
        FROM shelf_entries INNER JOIN books ON books.id = shelf_entries.bookId
        WHERE shelf_entries.bookId = :bookId
        """,
    )
    fun observeByBook(bookId: String): Flow<ShelfWithBook?>

    @Query("SELECT MAX(syncedAt) FROM shelf_entries")
    suspend fun lastSyncedAt(): Long?

    @Upsert
    suspend fun upsert(entry: ShelfEntryEntity)

    @Query("DELETE FROM shelf_entries WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: String)

    @Query("DELETE FROM shelf_entries")
    suspend fun deleteAll()
}
