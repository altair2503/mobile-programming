# Library Backend (Ktor)

REST API for the Library Catalog Android app: authentication, profiles, books and loans.
Stack: Ktor 2.3 (Netty), Exposed ORM, SQLite, JWT (auth0 java-jwt), BCrypt.

## Requirements

- JDK 17
- IntelliJ IDEA (or any IDE with Gradle support)

## Setup and run

1. Open the `backend` folder in IntelliJ IDEA and let it import Gradle.
2. Set the environment variable `JWT_SECRET` (at least 32 random characters) in the run configuration:
   `JWT_SECRET=<your-long-random-string>`
   The secret is not stored in the repository.
3. Run `main()` in `src/main/kotlin/kbtu/library/backend/Application.kt`.
4. The server listens on `http://localhost:8080`. The database `library.db` is created automatically.

Emulator: the Android app uses `http://10.0.2.2:8080/`.
Physical device: connect to the same Wi-Fi and use your computer's LAN IP, e.g. `http://192.168.x.x:8080/`.

## Endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/auth/register` | - | Create account, returns token |
| POST | `/auth/login` | - | Sign in, returns token |
| GET | `/users/me` | JWT | Profile with loan counters |
| GET | `/books?q=` | - | Catalog, optional search by title or author |
| GET | `/books/{id}` | - | Book details |
| POST | `/books` | JWT | Add book |
| PUT | `/books/{id}` | JWT | Edit book |
| DELETE | `/books/{id}` | JWT | Delete book (409 if borrowed) |
| POST | `/books/{id}/borrow` | JWT | Borrow book for 14 days |
| POST | `/books/{id}/return` | JWT | Return book (borrower only) |
| POST | `/books/{id}/extend` | JWT | Extend loan by 14 days, max 2 times (borrower only) |
| GET | `/loans/me` | JWT | Current user's loan history |

Authenticated requests send the header `Authorization: Bearer <token>`.

Errors are returned as JSON: `{"error": "message"}`.
Status codes: 400 invalid body, 401 missing or expired token, 403 not the borrower,
404 not found, 409 business rule violation or duplicate, 422 validation error.

## Business rules

- Loan period: 14 days.
- Extension: up to 2 times, each adds 14 days.
- A borrowed book cannot be borrowed again.
- A book with an active loan cannot be deleted.
- Only the borrower can return or extend a loan.

## Quick check with curl

```bash
curl -X POST http://localhost:8080/auth/register -H "Content-Type: application/json" \
  -d '{"email":"test@mail.com","password":"secret123","name":"Test"}'

curl http://localhost:8080/books
```
