package kbtu.hw2.bookshelf.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ReviewDao {

    @Query("SELECT * FROM reviews WHERE bookId = :bookId ORDER BY updatedAt DESC")
    fun observeByBook(bookId: String): Flow<List<ReviewEntity>>

    @Upsert
    suspend fun upsertAll(reviews: List<ReviewEntity>)

    @Query("DELETE FROM reviews WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: String)
}
