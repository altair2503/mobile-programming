package kbtu.hw2.bookshelf.data.remote.backend

import kbtu.hw2.bookshelf.data.local.BookEntity
import kbtu.hw2.bookshelf.data.local.ReviewEntity
import kbtu.hw2.bookshelf.data.local.ShelfEntryEntity
import kbtu.hw2.bookshelf.domain.Book
import kbtu.hw2.bookshelf.domain.Profile
import kbtu.hw2.bookshelf.domain.CurrentUser

internal fun BookDto.toEntity(syncedAt: Long) = BookEntity(
    id = id,
    title = title,
    author = author,
    genres = genre,
    pages = pages,
    coverUrl = coverUrl,
    averageRating = averageRating,
    ratingsCount = ratingsCount,
    syncedAt = syncedAt,
)

internal fun ShelfEntryDto.toEntity(syncedAt: Long) = ShelfEntryEntity(
    bookId = bookId,
    status = status,
    currentPage = currentPage,
    startedAt = startedAt,
    finishedAt = finishedAt,
    updatedAt = updatedAt,
    syncedAt = syncedAt,
)

internal fun ReviewDto.toEntity(syncedAt: Long) = ReviewEntity(
    id = id,
    bookId = bookId,
    userId = userId,
    userName = userName,
    rating = rating,
    text = text,
    createdAt = createdAt,
    updatedAt = updatedAt,
    syncedAt = syncedAt,
)

internal fun ProfileDto.toDomain() = Profile(
    user = CurrentUser(user.id, user.email, user.name),
    readingGoal = readingGoal,
    readThisYear = readThisYear,
    pagesReadThisYear = pagesReadThisYear,
    currentlyReading = currentlyReading,
    wantToRead = wantToRead,
    reviewsCount = reviewsCount,
)

internal fun Book.toRequest() = BookRequestDto(
    id = id,
    title = title,
    author = author,
    genre = genres.sorted().joinToString(","),
    pages = pages,
    coverUrl = coverUrl,
)
