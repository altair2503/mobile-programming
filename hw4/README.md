# Library Catalog (HW4)

Android app for a campus library, continuing HW1 (console) and HW2.
Architecture: **MVVM** (`ViewModel` + `StateFlow`), **Room** persistence, **Navigation Compose**,
a repository over Room `Flow`s, and **Coil** for book covers loaded from web URLs.

## Screenshots

### Updated catalog and book details

| Catalog | Book details |
|---------|--------------|
| <img src="screenshots/01-catalog.png" width="300" alt="Catalog list with borrowed and available books"/> | <img src="screenshots/02-book-details.png" width="300" alt="Book details with cover, status and loan history"/> |

### Additional feature: loan workflow

| Open loan | Returned loans | Borrow validation |
|-----------|----------------|-------------------|
| <img src="screenshots/03-loans-open.png" width="250" alt="Loans screen with an active loan and Return / Extend buttons"/> | <img src="screenshots/04-loans-returned.png" width="250" alt="Loans screen filtered by Returned"/> | <img src="screenshots/05-borrow-validation.png" width="250" alt="Borrow dialog showing a validation error"/> |

## Additional feature: loan workflow with history

A book can be borrowed by a named reader. The loan has a due date and a history.
Book availability is derived from loans in the database, not stored separately.

Status flow:

```
Available → borrow → Active → (due date passed) → Overdue
                       ↓                              ↓
                    return                         return
                       ↓                              ↓
                   Returned  (the book becomes Available again)
```

Business rules (enforced in `LibraryRepository` inside Room transactions):

- Loan period is 14 days.
- A loan can be extended by 14 days, at most 2 times.
- A book that is already borrowed cannot be borrowed again.
- A book with an open loan cannot be deleted.
- Returning late shows the number of late days in the feedback message.
- Every action shows a result message (snackbar), including errors.

The feature is visible on three screens:

- **Catalog:** Borrow/Return buttons and the Borrowed/Available badge on each card.
- **Book details:** Borrow button, current loan with Return/Extend, full loan history.
- **Loans:** counters (Open / Overdue / Returned), filters, and actions for each loan.

## Network layer (Open Library API)

`GET https://openlibrary.org/search.json?q=...` (no API key).

```
DiscoverScreen -> DiscoverViewModel -> LibraryRepository -> OpenLibraryApi (Retrofit) -> DTO -> Book
```

- Data classes: `SearchResponseDto`, `BookDocDto` (`data/remote/dto`), mapped to the domain `Book`.
- Coroutines: `suspend` Retrofit call inside `viewModelScope.launch`; a new query cancels the previous request (500 ms debounce).
- States: sealed `DiscoverResult` = `Loading` / `Success(books)` / `Error(message)`; the error state has a **Retry** button.
- Results are shown in a `LazyVerticalGrid`; **Add** saves a book to Room, and books already saved show "In catalog".
- The UI never touches Retrofit directly: only the repository knows about the API.

## Other features

- Catalog as a `LazyColumn` with stable keys; search by title or author; genre filter.
- Statistics row (books, print pages, genres) that can be hidden.
- Create and edit book forms with validation: required fields, id format and uniqueness,
  genre limits, page range, optional cover URL with a live preview.
- Delete with a confirmation dialog.
- **Discover (REST API):** search books online via the Open Library API and add them to the catalog.
- Book covers loaded from web URLs; a placeholder is shown while loading or on error.

## Architecture

```
data/local     Room entities, DAOs, database, mappers
data/          LibraryRepository (all reads/writes, transactions, business rules)
data/remote    OpenLibraryApi (Retrofit), dto/ (API data classes), mappers to domain
domain/        Book, Loan, LoanStatus, LoanPolicy, BusinessRuleException
ui/<screen>/   Stateless screen composable + ViewModel (StateFlow state, actions)
ui/common/     Base ViewModel with one-off events, app-wide snackbar, formatting
ui/components/ Reusable composables (BookCard, LoanCard, BookCover, StatusBadge, dialogs)
ui/form/       Form state, pure validator, ViewModel
ui/navigation/ Routes and NavHost
```

Navigation routes: `library`, `book/{bookId}`, `new-book`, `edit-book/{bookId}`, `loans`.

Persistence:

- Room database `library.db`, seeded with two books when it is created.
- Search query and filters are kept in `SavedStateHandle`, so they survive rotation.

## How to run

Requirements: Android Studio, JDK 17+, Android SDK 34, a device or emulator with API 26+ and internet access (for covers).

```bash
./gradlew :app:installDebug
```
