package kbtu.library.backend

import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.transactions.transaction

const val DB_URL = "jdbc:sqlite:bookshelf.db"

object Users : Table("users") {
    val id = long("id").autoIncrement()
    val email = varchar("email", 255).uniqueIndex()
    val passwordHash = varchar("password_hash", 100)
    val name = varchar("name", 100)
    /** Books the user wants to finish this calendar year. */
    val readingGoal = integer("reading_goal").default(12)
    val createdAt = long("created_at")
    override val primaryKey = PrimaryKey(id)
}

object Books : Table("books") {
    val id = varchar("id", 64)
    val title = varchar("title", 200)
    val author = varchar("author", 200)
    val genre = varchar("genre", 200)
    val pages = integer("pages")
    val coverUrl = varchar("cover_url", 500).nullable()
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(id)
}

/** One row per (user, book): where the book sits on the user's shelf and how far they got. */
object ShelfEntries : Table("shelf_entries") {
    val id = long("id").autoIncrement()
    val bookId = varchar("book_id", 64).references(Books.id, onDelete = ReferenceOption.CASCADE)
    val userId = long("user_id").references(Users.id, onDelete = ReferenceOption.CASCADE)
    val status = varchar("status", 20)
    val currentPage = integer("current_page").default(0)
    val startedAt = long("started_at").nullable()
    val finishedAt = long("finished_at").nullable()
    /** Last time the shelf entry changed, including progress updates. */
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(id)
}

/** A rating (1-5) and an optional text. One review per user and book. */
object Reviews : Table("reviews") {
    val id = long("id").autoIncrement()
    val bookId = varchar("book_id", 64).references(Books.id, onDelete = ReferenceOption.CASCADE)
    val userId = long("user_id").references(Users.id, onDelete = ReferenceOption.CASCADE)
    val rating = integer("rating")
    val text = varchar("text", 2000).default("")
    val createdAt = long("created_at")
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(id)
}

fun initDatabase(url: String) {
    Database.connect(url, driver = "org.sqlite.JDBC")
    transaction {
        SchemaUtils.create(Users, Books, ShelfEntries, Reviews)
    }
}
