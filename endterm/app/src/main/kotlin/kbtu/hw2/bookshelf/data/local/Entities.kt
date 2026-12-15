package kbtu.hw2.bookshelf.data.local

import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Entity

/** Cached copy of a book, including its aggregate rating. */
@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    /** Comma-separated genres. */
    val genres: String,
    val pages: Int,
    val coverUrl: String?,
    val averageRating: Double,
    val ratingsCount: Int,
    /** When this row was last pulled from the backend (epoch millis). */
    val syncedAt: Long,
)

/** The signed-in user's shelf entry. Only one user's shelf is cached at a time. */
@Entity(
    tableName = "shelf_entries",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("bookId")],
)
data class ShelfEntryEntity(
    @PrimaryKey val bookId: String,
    /** Enum name of [kbtu.hw2.bookshelf.domain.ShelfStatus]. */
    val status: String,
    val currentPage: Int,
    val startedAt: Long?,
    val finishedAt: Long?,
    val updatedAt: Long,
    val syncedAt: Long,
)

/** Cached review of a book by any user. */
@Entity(
    tableName = "reviews",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("bookId")],
)
data class ReviewEntity(
    @PrimaryKey val id: Long,
    val bookId: String,
    val userId: Long,
    val userName: String,
    val rating: Int,
    val text: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncedAt: Long,
)
