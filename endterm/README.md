# Library Catalog

An Android library catalog for a campus library, written in Kotlin with Jetpack Compose, backed by
a Ktor REST API. Guests browse the catalog. Signed-in users borrow, return and extend books, manage
the catalog, and receive reminders about due dates.

The project extends the HW1 console app and the HW2 and HW4 Android apps.

## Purpose and problem

Library visitors need to see what is available, borrow it, and not forget return dates. The app
replaces the paper catalog and the loan book at the desk. The catalog and the loans are stored on a
server, so every device sees the same state. A local cache keeps the catalog and the user's loan
history readable without a network connection.

## Features

### Guest (no account)

- Browse the catalog with live search by title or author and a genre filter.
- Open a book and see its details and whether it is currently borrowed.
- Search books online (Open Library) in the Discover screen.
- Read the cached catalog offline.

### Authenticated user

Everything a guest can do, plus:

- **Accounts:** sign up, sign in and sign out. The session survives an app restart.
- **Profile:** name, email, and counts of active, overdue and total loans, loaded from the server.
- **Borrowing:** borrow a book for 14 days, return it (late days are reported), extend it up to two times.
- **Loans screen:** filter by Open, Overdue or Returned.
- **Catalog management:** add, edit and delete books. A book that is borrowed cannot be deleted.
- **Discover:** add books found online to the catalog.
- **Reminders:** notifications for loans that are overdue or due within two days.

### Restricted actions for guests

Borrowing, returning, extending, adding, editing, deleting and adding from Discover require sign-in.
Tapping such an action opens the sign-in screen, and the user returns to the same place after
signing in. The backend also rejects these requests without a valid token (HTTP 401).

## Screenshots

| Sign in | Sign up | Catalog (guest) |
|---|---|---|
| ![Sign in](screenshots/01-sign-in.png) | ![Sign up](screenshots/02-sign-up.png) | ![Catalog](screenshots/03-catalog-guest.png) |

| Catalog loading | Catalog error with retry | Book details |
|---|---|---|
| ![Loading](screenshots/04-catalog-loading.png) | ![Error](screenshots/05-catalog-error.png) | ![Details](screenshots/06-book-details.png) |

| Guest tries to borrow | Loans (open) | Loans (returned) |
|---|---|---|
| ![Redirect](screenshots/07-guest-borrow-sign-in.png) | ![Open loans](screenshots/08-loans-open.png) | ![Returned](screenshots/09-loans-returned.png) |

| Profile | Discover | Add book |
|---|---|---|
| ![Profile](screenshots/10-profile.png) | ![Discover](screenshots/11-discover.png) | ![Add book](screenshots/12-add-book.png) |

| Offline catalog | Loan reminder notification |
|---|---|
| ![Offline](screenshots/13-offline-catalog.png) | ![Notification](screenshots/14-notification.png) |

## Offline behaviour and synchronization

- **Reads are always local.** The catalog and the user's loans are read from a Room database. The
  screens work without a network connection and show the last synced data.
- **Refresh on visit.** Opening the catalog or the loans screen triggers a sync with the backend.
  If the cache is younger than two minutes, the sync is skipped to avoid unnecessary requests.
- **Loading and errors.** On the first sync the catalog shows a spinner. If the sync fails and there
  is no cached data, the screen shows the reason and a **Retry** button, which forces a sync. If
  cached data exists, the screen shows it together with a message that it is the saved copy.
- **Writes need the network.** Borrowing, returning, editing and similar actions are sent to the
  backend first. The local cache is updated only from the server's response, so it never contains a
  change the server rejected. Without a connection, the user sees "No internet connection".
- **Guests** have no loans. Their cached loans are cleared on each sync.
- **Database migration.** Room version 3 adds the `borrowed` and `syncedAt` columns. Data from
  version 2 was local only (seed books and books created offline), so it is removed. The first sync
  fills the cache from the server.

## Network integration

- **Own backend (Ktor, REST, JSON):** authentication, profile, catalog, loans. Retrofit with
  coroutines. An OkHttp interceptor adds `Authorization: Bearer <token>` to every request, and
  clears the session when the server returns 401 for a token that was sent.
- **Open Library API:** search in the Discover screen. Results are debounced and cancelled when
  the query changes. Errors are shown with a Retry button.
- **Error mapping:** network failures, HTTP errors and server messages are converted to readable
  messages in one place (`backendCall`).

## Notifications and background tasks

- **Notification channel** "Loan reminders" is created at app start (required on Android 8+).
- **Permission:** on Android 13 and newer the app asks for `POST_NOTIFICATIONS` at start. If the
  permission is denied or notifications are turned off in system settings, nothing is shown.
- **WorkManager periodic job** (`LoanReminderWorker`), every 6 hours:
  - runs only when the device has a network connection (constraint);
  - refreshes the loans from the backend;
  - posts a reminder for each loan that is overdue or due within two days;
  - remembers the reminders it has already posted, so it does not repeat them;
  - retries transient failures with exponential backoff, and gives up after three attempts.
- Guests have no loans, so the job does nothing for them.

## Architecture

MVVM with a repository layer, following the separation of UI, application logic, local data and
remote data.

```
ui/<screen>/        Composable screen + ViewModel (StateFlow, one-off events via Channel)
ui/common/          Base ViewModel, UiEvent, SignInPrompts, SyncStatus
ui/components/      Reusable composables (BookCard, LoanCard, StateViews, dialogs)
ui/navigation/      Routes, NavHost, role guard for restricted screens
domain/             Book, Loan, Profile, Session, SessionState, business rules
data/               LibraryRepository (catalog and loans), AuthRepository
data/local/         Room: entities, DAOs, projections, migrations
data/remote/        Open Library API (Retrofit)
data/remote/backend Backend API (Retrofit), DTOs, mappers, error mapping
data/session/       DataStore: token and user info
work/               WorkManager job
notifications/      Notification channel and reminders
```

Network DTOs, Room entities and domain models are separate types, with mappers between them.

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
2. In the run configuration of `Application.kt`, set the environment variable
   `JWT_SECRET` to a random string of at least 32 characters. The secret is not stored in the repository.
3. Run `main()` in `backend/src/main/kotlin/kbtu/library/backend/Application.kt`.
   The server listens on `http://localhost:8080`. The SQLite database `library.db` is created
   automatically. If you have an older `library.db` from a previous version, delete it first.

Details of the endpoints and error format are in `backend/README.md`.

### 2. Android app

1. Open the project root (this folder) in Android Studio and sync Gradle.
2. The app reaches the backend at `BACKEND_URL` from `app/build.gradle.kts`.
   The default `http://10.0.2.2:8080/` works from the Android emulator.
   On a physical device, set your computer's LAN address, for example `http://192.168.1.20:8080/`,
   and make sure both devices are on the same network.
3. Run the `app` configuration on a device or emulator (API 26+).
4. Uninstall older builds before the first run, because the local database schema changed.

Without the backend running, the app still opens, shows a sync error with Retry, and the Discover
search still works.

## Project structure

```
hw4/
├── app/                 Android application (Kotlin, Compose)
├── backend/             Ktor REST API (see backend/README.md)
├── screenshots/         Screenshots for this README
└── README.md
```

## Known limitations

- The loan history shows only the signed-in user's loans. The catalog shows whether a book is
  borrowed by anyone, but not by whom.
- Changes made while offline are not queued. The user has to repeat them when the network is back.
- Reminders run about every six hours, so they can be up to six hours late.
- The backend uses SQLite and a single server instance, which suits a course project, not production.
