package kbtu.library.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall

/** Reads a route parameter; the routes always declare it, so a missing one is a server-side bug. */
fun ApplicationCall.pathParam(name: String): String =
    parameters[name] ?: throw ApiException(HttpStatusCode.BadRequest, "Missing path parameter: $name")
