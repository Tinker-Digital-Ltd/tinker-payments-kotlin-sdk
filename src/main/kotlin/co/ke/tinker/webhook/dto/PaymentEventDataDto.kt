package co.ke.tinker.webhook.dto

import co.ke.tinker.enums.PaymentStatus

data class PaymentEventDataDto(
    val id: String?,
    val status: PaymentStatus,
    val reference: String?,
    val amount: Double?,
    val currency: String?,
    val channel: String?,
    val createdAt: String?,
    val paidAt: String?,
    val country: String? = null,
    val refundedAmount: Double? = null,
    val refund: Map<String, Any?>? = null,
    val subscriptionId: String? = null,
    val externalCustomerId: String? = null,
) {
    companion object {
        fun fromMap(data: Map<String, Any?>): PaymentEventDataDto {
            val id = data["id"] as? String ?: data["payment_id"] as? String
            val statusValue = data["status"] as? String ?: "pending"
            val status = PaymentStatus.fromString(statusValue)
            val reference = data["reference"] as? String
            val amountObj = data["amount"]
            val amount = amountObj?.let { (it as? Number)?.toDouble() }
            val currency = data["currency"] as? String
            val channel = data["channel"] as? String
            val createdAt = data["created_at"] as? String
            val paidAt = data["paid_at"] as? String
            @Suppress("UNCHECKED_CAST")
            return PaymentEventDataDto(
                id,
                status,
                reference,
                amount,
                currency,
                channel,
                createdAt,
                paidAt,
                data["country"] as? String,
                (data["refunded_amount"] as? Number)?.toDouble(),
                data["refund"] as? Map<String, Any?>,
                data["subscription_id"] as? String,
                data["external_customer_id"] as? String,
            )
        }
    }

    fun toMap(): Map<String, Any?> {
        return mapOf(
            "id" to id,
            "status" to status.value,
            "reference" to reference,
            "amount" to amount,
            "currency" to currency,
            "channel" to channel,
            "created_at" to createdAt,
            "paid_at" to paidAt,
        ) + listOfNotNull(
            country?.let { "country" to it },
            refundedAmount?.let { "refunded_amount" to it },
            refund?.let { "refund" to it },
            subscriptionId?.let { "subscription_id" to it },
            externalCustomerId?.let { "external_customer_id" to it },
        )
    }
}
