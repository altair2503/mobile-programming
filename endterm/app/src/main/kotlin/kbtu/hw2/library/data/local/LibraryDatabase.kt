package kbtu.hw2.library.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BookEntity::class, LoanEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class LibraryDatabase : RoomDatabase() {

    abstract fun bookDao(): BookDao
    abstract fun loanDao(): LoanDao

    companion object {
        fun create(context: Context): LibraryDatabase =
            Room.databaseBuilder(context, LibraryDatabase::class.java, "library.db")
                .addMigrations(MIGRATION_2_3)
                .build()
    }
}

/**
 * v3: the catalog and loans come from the backend and are cached here.
 * v2 rows were local-only (seed books and books created offline), so they are dropped;
 * the first sync fills the cache with the server data.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DELETE FROM loans")
        db.execSQL("DELETE FROM books")
        db.execSQL("ALTER TABLE books ADD COLUMN borrowed INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE books ADD COLUMN syncedAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE loans ADD COLUMN syncedAt INTEGER NOT NULL DEFAULT 0")
    }
}
