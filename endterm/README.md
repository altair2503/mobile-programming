# Reading Tracker

A Goodreads-style book app for Android. Users browse a shared catalog of books, rate and review
them, keep a shelf (Want to read, Currently reading, Read), track reading progress in pages, and set
a yearly reading goal. Guests can browse and read reviews. Signed-in users can shelve books, write
reviews and add books.

The project continues the course's library catalog (HW1 console app, HW2/HW4 Android apps, end-term
Android project). It keeps the same architecture and technologies and turns the loan system into a
reading-tracking system.

## Purpose and problem

Readers want to know what others think of a book, to keep track of what they read and what they
plan to read, and to see whether they are on track for their yearly goal. The app covers these needs
with a shared server (so every device sees the same ratings and shelves) and a local cache (so the
catalog, the shelf and the reviews stay readable offline).

## Features

### Guest (no account)

- Browse the catalog with live search by title or author and a genre filter.
- Open a book: average rating, page count, genres, and all reviews.
- Search books online (Open Library) in the Discover screen (read-only without sign-in).
- Read the cached catalog offline.

### Signed-in user

Everything a guest can do, plus:

- **Accounts:** sign up, sign in and sign out. The session survives an app restart.
- **Shelf:** put a book on Want to read, Currently reading or Read. Filter the shelf by status.
- **Progress:** while reading, record the current page. The app shows a progress bar and the page count.
- **Ratings and reviews:** rate a book from 1 to 5 stars with an optional review (up to 2000 characters).
  One review per book; edit or delete it at any time. The book's average rating updates immediately.
- **Profile:** name, email, yearly reading goal, books read this year against the goal, pages read this
  year, books being read, books to read, and number of reviews.
- **Catalog management:** add and edit books; delete a book that is not on anyone's shelf.
- **Discover:** add books found online to the catalog (books need a known page count).
- **Reminders:** a notification when a book in "Currently reading" has had no progress for a week, and
  when the yearly goal is behind the expected pace.

### Restricted actions for guests

Shelving, progress, rating, reviewing, adding, editing and deleting books require sign-in. Tapping such
an action opens the sign-in screen, and the user returns to the same place after signing in. The
backend also rejects these requests without a valid token (HTTP 401).

## Screenshots

The screenshots are stored in `docs/screenshots/`.

### Main catalog

Browse the shared catalog with live search, genre chips and average ratings. Books on your shelf show a status badge, and the header has buttons for the account, Discover and My shelf (the progress ring shows the share of books read).

<img src="docs/screenshots/image-main.png" alt="Main catalog" width="300">

### Discover

Search Open Library online and add found books to the catalog with **Add**. Books already in the catalog show **In catalog**, and only books with a page count are listed.

<img src="docs/screenshots/image-discover.png" alt="Discover" width="300">

### My shelf

Filter the shelf by status with counts, and see the bar chart of how the books are split between statuses. Below it, the books are grouped by status, and a currently read book shows its progress bar.

<img src="docs/screenshots/image-shelf.png" alt="My shelf" width="300">

### Book details

Shows the cover, rating, shelf status chips and reading progress (page X of Y with **Update progress**). The **Set goal to read** section sets a reading time goal, and the reviews list is at the bottom, with **Rate & review**.

<img src="docs/screenshots/image-book-detail.png" alt="Book details" width="300">

### Book form

Add a new book or edit an existing one. Fields are validated with hints under each input, the cover preview updates from the image URL, and the Id cannot be changed when editing.

<img src="docs/screenshots/image-book-form.png" alt="Book form" width="300">

### Sign in / sign up

Sign in with email and password, or switch to **Create account** to add a name. Validation errors appear under the fields.

<img src="docs/screenshots/image-auth.png" alt="Sign in and sign up" width="300">

### Profile

Shows your name and email, the yearly reading goal with a progress bar and an editable goal field, and counts of books being read, books to read, pages read this year and reviews. **Sign out** is at the bottom.

<img src="docs/screenshots/image-profile.png" alt="Profile" width="300">

## Offline behaviour and synchronization

- **Reads are always local.** The catalog, the shelf and the reviews are read from a Room database.
- **Refresh on visit.** Opening the catalog or the shelf syncs with the backend. If the cache is younger
  than two minutes, the sync is skipped. Opening a book always refreshes its reviews.
- **Loading and errors.** On the first sync the screen shows a spinner. If the sync fails and there is no
  cached data, the screen shows the reason and a **Retry** button. If cached data exists, the screen
  shows it together with a message that it is the saved copy.
- **Writes need the network.** Shelving, progress, reviews and book edits are sent to the backend first.
  The cache is updated only from the server's response, so it never holds a change the server rejected.
  Without a connection the user sees "No internet connection".
- **Guests** have no shelf. Their cached shelf is cleared on each sync.
- **Database migration.** Room version 4 replaces the loan tables with the shelf and review tables and
  adds the rating fields to books (`MIGRATION_3_4`). The cache is rebuilt on the first sync, so old rows
  are dropped instead of converted.

## Network integration

- **Own backend (Ktor, REST, JSON):** authentication, profile and goal, books, reviews and shelf.
  Retrofit with coroutines. An OkHttp interceptor adds `Authorization: Bearer <token>` to every request
  and clears the session when the server returns 401 for a token that was sent.
- **Open Library API:** search in the Discover screen. Results are debounced and cancelled when the query
  changes. Errors are shown with a Retry button.
- **Error mapping:** network failures, HTTP errors and server messages are converted to readable messages
  in one place (`backendCall`).

## Notifications and background tasks

- **Notification channel** "Reading reminders" is created at app start (required on Android 8+).
- **Permission:** on Android 13 and newer the app asks for `POST_NOTIFICATIONS` at start. If the
  permission is denied or notifications are turned off, nothing is shown.
- **WorkManager periodic job** (`ReadingReminderWorker`), every 6 hours:
  - runs only when the device has a network connection (constraint);
  - refreshes the shelf and the profile from the backend (guests are skipped);
  - posts a reminder for each stale "Currently reading" book and, if the goal is behind pace, a goal
    reminder once per week;
  - remembers the reminders it has already posted, so it does not repeat them;
  - retries transient failures with exponential backoff, and gives up after three attempts.

## Architecture

MVVM with a repository layer, separating UI, application logic, local data and remote data.

```
ui/<screen>/        Composable screen + ViewModel (StateFlow, one-off events via Channel)
ui/common/          Base ViewModel, UiEvent, SignInPrompts, SyncStatus
ui/components/      Reusable composables (BookCard, ShelfCard, StarRating, dialogs, state views)
ui/navigation/      Routes, NavHost, role guard for restricted screens
domain/             Book, Review, ShelfEntry, Profile, ReadingPolicy (reminder and goal rules)
data/               BookshelfRepository (catalog, shelf, reviews), AuthRepository
data/local/         Room: entities, DAOs, projections, migrations
data/remote/        Open Library API (Retrofit)
data/remote/backend Backend API (Retrofit), DTOs, mappers, error mapping
data/session/       DataStore: token and user info
work/               WorkManager job
notifications/      Notification channel and reminders
```

Network DTOs, Room entities and domain models are separate types, with mappers between them.
Reminder and goal rules live in `domain/Shelf.kt` (`ReadingPolicy`) and do not depend on Android.

## Technologies

- **Android:** Kotlin, Jetpack Compose, Material 3, Navigation Compose, ViewModel, StateFlow,
  Lifecycle (`collectAsStateWithLifecycle`), Coroutines and Flow.
- **Persistence:** Room 2.6 with a migration, DataStore Preferences for the session.
- **Networking:** Retrofit 2 with Gson, OkHttp, Coil for cover images.
- **Background:** WorkManager (periodic job with constraints and backoff), NotificationCompat.
- **Backend:** Ktor 2.3 (Netty), kotlinx.serialization, Exposed ORM, SQLite, JWT (auth0 java-jwt),
  BCrypt password hashing.

## Installation and configuration

### Requirements

- Android Studio (Koala or newer), Android SDK 34, a device or emulator with API 26 or higher.
- JDK 17 for the backend and the Android build.
- IntelliJ IDEA for the backend (or any IDE with Gradle support).

### 1. Backend

1. Open the `backend` folder in IntelliJ IDEA and wait for Gradle to import the project.
2. In the run configuration of `Application.kt`, set the environment variable `JWT_SECRET` to a random
   string of at least 32 characters. The secret is not stored in the repository.
3. Run `main()` in `backend/src/main/kotlin/kbtu/library/backend/Application.kt`. The server listens on
   `http://localhost:8080`. The SQLite database `bookshelf.db` is created automatically.

Endpoints and error format are in `backend/README.md`.

### 2. Android app

1. Open the project root in Android Studio and sync Gradle.
2. The app reaches the backend at `BACKEND_URL`. The default `http://10.0.2.2:8080/` (in
   `app/build.gradle.kts`) works from the Android emulator. To override it, add a line to the root
   `local.properties` (not committed), for example `backend.url=http://192.168.1.20:8080/` for a physical
   device on the same network.
3. Run the `app` configuration on a device or emulator (API 26+).

Without the backend running, the app still opens, shows a sync error with Retry, and the Discover search
still works.

## Known limitations

- Changes made while offline are not queued. The user has to repeat them when the network is back.
- Reminders run about every six hours, so they can be up to six hours late.
- Discover only shows books with a known page count, because shelves track progress in pages.
- Reading-goal pace is a simple linear estimate over the calendar year (UTC on the backend).
- The backend uses SQLite and a single server instance, which suits a course project, not production.
- Passwords are checked only by length (6–72 characters); no email confirmation.
