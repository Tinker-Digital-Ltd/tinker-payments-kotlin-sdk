package co.ke.tinker.exception

class NetworkException(
    message: String,
    val code: Int = ExceptionCode.NETWORK_ERROR,
    cause: Throwable? = null,
    val httpStatus: Int? = null,
) : RuntimeException(message, cause)
