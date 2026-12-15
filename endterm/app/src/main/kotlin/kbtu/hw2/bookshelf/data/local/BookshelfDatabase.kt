package kbtu.hw2.bookshelf.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BookEntity::class, ShelfEntryEntity::class, ReviewEntity::class],
    version = 4,
    exportSchema = false,
)
abstract class BookshelfDatabase : RoomDatabase() {

    abstract fun bookDao(): BookDao
    abstract fun shelfDao(): ShelfDao
    abstract fun reviewDao(): ReviewDao

    companion object {
        fun create(context: Context): BookshelfDatabase =
            Room.databaseBuilder(context, BookshelfDatabase::class.java, "library.db")
                .addMigrations(MIGRATION_3_4)
                .build()
    }
}

/**
 * v4: the app became a book-shelf app. Loans are gone, and the cache gets shelves and reviews.
 * The cache is rebuilt from the server on the first sync, so old rows are dropped rather than converted.
 * The SQL below matches the schema Room generates from the entities (checked when the database opens).
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS loans")
        db.execSQL("DROP TABLE IF EXISTS books")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `books` (" +
                "`id` TEXT NOT NULL, `title` TEXT NOT NULL, `author` TEXT NOT NULL, `genres` TEXT NOT NULL, " +
                "`pages` INTEGER NOT NULL, `coverUrl` TEXT, `averageRating` REAL NOT NULL, " +
                "`ratingsCount` INTEGER NOT NULL, `syncedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `shelf_entries` (" +
                "`bookId` TEXT NOT NULL, `status` TEXT NOT NULL, `currentPage` INTEGER NOT NULL, " +
                "`startedAt` INTEGER, `finishedAt` INTEGER, `updatedAt` INTEGER NOT NULL, " +
                "`syncedAt` INTEGER NOT NULL, PRIMARY KEY(`bookId`), " +
                "FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_shelf_entries_bookId` ON `shelf_entries` (`bookId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `reviews` (" +
                "`id` INTEGER NOT NULL, `bookId` TEXT NOT NULL, `userId` INTEGER NOT NULL, " +
                "`userName` TEXT NOT NULL, `rating` INTEGER NOT NULL, `text` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reviews_bookId` ON `reviews` (`bookId`)")
    }
}
