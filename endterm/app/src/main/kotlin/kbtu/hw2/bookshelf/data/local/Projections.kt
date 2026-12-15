package kbtu.hw2.bookshelf.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded

/** Shelf entry plus the title and cover of its book (joined in SQL). */
data class ShelfWithBook(
    @Embedded val entry: ShelfEntryEntity,
    @ColumnInfo(name = "bookTitle") val bookTitle: String,
    @ColumnInfo(name = "bookAuthor") val bookAuthor: String,
    @ColumnInfo(name = "bookCoverUrl") val bookCoverUrl: String?,
    @ColumnInfo(name = "bookPages") val bookPages: Int,
)
