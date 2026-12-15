package kbtu.library.backend

import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.transactions.transaction

const val DB_URL = "jdbc:sqlite:library.db"

object Users : Table("users") {
    val id = long("id").autoIncrement()
    val email = varchar("email", 255).uniqueIndex()
    val passwordHash = varchar("password_hash", 100)
    val name = varchar("name", 100)
    val createdAt = long("created_at")
    override val primaryKey = PrimaryKey(id)
}

object Books : Table("books") {
    val id = varchar("id", 64)
    val title = varchar("title", 200)
    val author = varchar("author", 200)
    val genre = varchar("genre", 50)
    val pages = integer("pages")
    val isDigital = bool("is_digital").default(false)
    val coverUrl = varchar("cover_url", 500).nullable()
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(id)
}

object Loans : Table("loans") {
    val id = long("id").autoIncrement()
    val bookId = varchar("book_id", 64).references(Books.id, onDelete = ReferenceOption.CASCADE)
    val userId = long("user_id").references(Users.id, onDelete = ReferenceOption.CASCADE)
    val borrowedAt = long("borrowed_at")
    val dueAt = long("due_at")
    val returnedAt = long("returned_at").nullable()
    val renewCount = integer("renew_count").default(0)
    override val primaryKey = PrimaryKey(id)
}

fun initDatabase(url: String) {
    Database.connect(url, driver = "org.sqlite.JDBC")
    transaction {
        SchemaUtils.create(Users, Books, Loans)
    }
}
