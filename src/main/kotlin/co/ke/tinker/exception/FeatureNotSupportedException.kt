package co.ke.tinker.exception

class FeatureNotSupportedException(
    message: String,
    httpStatus: Int?,
    details: Map<String, Any?>?,
    headers: Map<String, List<String>> = emptyMap(),
) : ApiException(message, ExceptionCode.API_ERROR, httpStatus, details, headers) {
    val gateway: String? = errorDetails["gateway"] as? String
    val feature: String? = errorDetails["feature"] as? String
    val alternatives: List<String> = (errorDetails["alternatives"] as? List<*>)?.filterIsInstance<String>() ?: emptyList()
}
