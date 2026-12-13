package co.ke.tinker.exception

class AuthenticationException(
    message: String,
    val code: Int = ExceptionCode.AUTHENTICATION_ERROR,
    val httpStatus: Int? = null,
    val errorCode: String? = null,
) : RuntimeException(message)
