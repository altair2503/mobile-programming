# Reading Tracker Backend (Ktor)

REST API for the Reading Tracker Android app: authentication, profile and reading goal, books, reviews and
the reading shelf. Stack: Ktor 2.3 (Netty), Exposed ORM, SQLite, JWT (auth0 java-jwt), BCrypt.

## Requirements

- JDK 17
- IntelliJ IDEA (or any IDE with Gradle support)

## Setup and run

1. Open the `backend` folder in IntelliJ IDEA and let it import Gradle.
2. Set the environment variable `JWT_SECRET` (at least 32 random characters) in the run configuration:
   `JWT_SECRET=<your-long-random-string>`. The secret is not stored in the repository.
3. Run `main()` in `src/main/kotlin/kbtu/library/backend/Application.kt`.
4. The server listens on `http://localhost:8080`. The database `bookshelf.db` is created automatically.
   If you have an old `library.db`, it is not used any more.

Emulator: the Android app uses `http://10.0.2.2:8080/`.
Physical device: connect to the same Wi-Fi and use your computer's LAN IP, e.g. `http://192.168.x.x:8080/`.

## Endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/auth/register` | - | Create account, returns token |
| POST | `/auth/login` | - | Sign in, returns token |
| GET | `/users/me` | JWT | Profile: reading goal, books read this year, shelf counts, reviews |
| PUT | `/users/me/goal` | JWT | Set the yearly reading goal (1-365), returns the profile |
| GET | `/books?q=` | - | Catalog with average rating and rating count; optional search by title or author |
| GET | `/books/{id}` | - | Book details |
| GET | `/books/{id}/reviews` | - | All reviews of a book, newest first |
| POST | `/books` | JWT | Add book |
| PUT | `/books/{id}` | JWT | Edit book |
| DELETE | `/books/{id}` | JWT | Delete book (409 if it is on someone's shelf) |
| PUT | `/books/{id}/review` | JWT | Create or replace your review: `{"rating": 1-5, "text": "..."}` |
| DELETE | `/books/{id}/review` | JWT | Delete your review (404 if you have none) |
| GET | `/shelf` | JWT | Your shelf entries |
| PUT | `/shelf/{bookId}` | JWT | Put a book on a shelf or move it: `{"status": "WANT_TO_READ" \| "CURRENTLY_READING" \| "READ", "currentPage": 0-pages}` |
| DELETE | `/shelf/{bookId}` | JWT | Remove a book from your shelf |

Authenticated requests send the header `Authorization: Bearer <token>`.

Errors are returned as JSON: `{"error": "message"}`.
Status codes: 400 invalid body, 401 missing or expired token, 404 not found, 409 business rule violation,
422 validation error.

## Business rules

- A book can be on one shelf per user. Moving it to another shelf replaces the entry.
- Starting to read sets `startedAt`; finishing sets `finishedAt` and the current page to the last page.
  Moving to Want to read resets the page and the dates.
- `currentPage` must be between 0 and the book's page count.
- One review per user and book. The rating is 1-5, the text is at most 2000 characters.
- The average rating and rating count are computed from all reviews.
- A book that is on someone's shelf cannot be deleted. Its reviews are removed with it.
- "Read this year" counts books with status READ whose `finishedAt` falls in the current UTC year.

## Quick check with curl

```bash
curl -X POST http://localhost:8080/auth/register -H "Content-Type: application/json" \
  -d '{"email":"user@example.com","password":"secret123","name":"Test"}'

curl http://localhost:8080/books
```
