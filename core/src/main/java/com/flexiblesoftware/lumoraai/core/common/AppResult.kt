package com.flexiblesoftware.lumoraai.core.common

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(
        val message: String,
        val cause: Throwable? = null,
        val code: ErrorCode = ErrorCode.UNKNOWN,
        val recoverable: Boolean = true,
    ) : AppResult<Nothing>
}

enum class ErrorCode {
    UNKNOWN,
    NETWORK_UNAVAILABLE,
    RATE_LIMITED,
    QUOTA_EXCEEDED,
    UNAUTHORIZED,
    MODEL_UNAVAILABLE,
    CAPABILITY_UNSUPPORTED,
    INVALID_INPUT,
    STORAGE_INSUFFICIENT,
    CHECKSUM_MISMATCH,
    PACKAGE_MISMATCH,
    SIGNATURE_MISMATCH,
    CANCELLED,
    OUT_OF_MEMORY,
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Error -> this
}
