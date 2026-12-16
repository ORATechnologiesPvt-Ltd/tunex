package com.zyvo.tunex.core

/** Small local result type — no third-party dependency. */
sealed class Outcome<out T> {
    data class Success<out T>(val value: T) : Outcome<T>()
    data class Failure(val message: String, val cause: Throwable? = null) : Outcome<Nothing>()

    fun getOrNull(): T? = (this as? Success)?.value
    fun messageOrNull(): String? = (this as? Failure)?.message
}

inline fun <T> safeCall(block: () -> T): Outcome<T> = try {
    Outcome.Success(block())
} catch (t: Throwable) {
    Outcome.Failure(t.message ?: t::class.java.simpleName, t)
}
