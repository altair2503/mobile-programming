package kbtu.hw2.bookshelf.domain

/** Thrown when an operation violates a business rule; the message is shown to the user. */
open class BusinessRuleException(message: String) : Exception(message)

/** The backend rejected the request because no valid session exists (HTTP 401). */
class AuthRequiredException : BusinessRuleException("Please sign in to do this.")
