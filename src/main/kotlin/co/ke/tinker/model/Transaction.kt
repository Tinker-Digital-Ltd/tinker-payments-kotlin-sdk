package co.ke.tinker.model

import co.ke.tinker.enums.PaymentStatus
import co.ke.tinker.model.dto.CallbackDataDto
import co.ke.tinker.model.dto.InitiationDataDto
import co.ke.tinker.model.dto.QueryDataDto

class Transaction(data: Map<String, Any?>) {
    val operationId: String? = data["operation_id"] as? String
    val executionStatus: String? = data["execution_status"] as? String
    val status: PaymentStatus
    val initiationData: InitiationDataDto?
    val queryData: QueryDataDto?
    val callbackData: CallbackDataDto?

    init {
        when {
            (data.containsKey("paymentReference") || data.containsKey("payment_reference")) && !data.containsKey("id") -> {
                initiationData = InitiationDataDto.fromMap(data)
                queryData = null
                callbackData = null
                status = initiationData.status
            }
            data.containsKey("id") && data.containsKey("reference") -> {
                initiationData = null
                queryData = QueryDataDto.fromMap(data)
                callbackData = CallbackDataDto.fromMap(data)
                status = queryData.status
            }
            else -> {
                initiationData = null
                queryData = null
                callbackData = null
                status = PaymentStatus.fromString(data["status"] as? String)
            }
        }
    }

    val rawStatus: String = initiationData?.rawStatus ?: queryData?.rawStatus ?: PaymentStatus.normalize(data["status"] as? String)

    val isSuccessful: Boolean get() = status == PaymentStatus.SUCCESS
    val isPending: Boolean get() = status == PaymentStatus.PENDING
    val isCancelled: Boolean get() = status == PaymentStatus.CANCELLED
    val isFailed: Boolean get() = status == PaymentStatus.FAILED
}
