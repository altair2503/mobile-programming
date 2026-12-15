package kbtu.hw2.bookshelf.domain

/** Failure of a remote request, independent of the networking library. */
sealed class RemoteException(message: String) : Exception(message) {
    class NoConnection : RemoteException("No internet connection. Check your network and try again.")
    class Server(val code: Int) : RemoteException("Server error ($code). Please try again later.")
    class Unknown(cause: Throwable) : RemoteException("Something went wrong: ${cause.message ?: "unknown error"}")
}
