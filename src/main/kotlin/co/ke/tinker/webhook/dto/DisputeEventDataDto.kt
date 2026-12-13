package co.ke.tinker.webhook.dto

data class DisputeEventDataDto(
    val disputeCaseId: String,
    val normalizedCaseStatus: String,
    val occurredAt: String? = null,
    val deadlineAt: String? = null,
    val amountMinor: Long? = null,
    val currency: String? = null,
    val submissionId: String? = null,
    val submissionType: String? = null,
    val submissionStatus: String? = null,
    val amountExponent: Int? = null,
) {
    companion object {
        fun fromMap(data: Map<String, Any?>): DisputeEventDataDto = DisputeEventDataDto(
            disputeCaseId = data["dispute_case_id"] as? String ?: "",
            normalizedCaseStatus = data["normalized_case_status"] as? String ?: "",
            occurredAt = data["occurred_at"] as? String,
            deadlineAt = data["deadline_at"] as? String,
            amountMinor = (data["amount_minor"] as? Number)?.toLong(),
            amountExponent = (data["amount_exponent"] as? Number)?.toInt(),
            currency = data["currency"] as? String,
            submissionId = data["submission_id"] as? String,
            submissionType = data["submission_type"] as? String,
            submissionStatus = data["submission_status"] as? String,
        )
    }

    fun toMap(): Map<String, Any?> = mapOf(
        "dispute_case_id" to disputeCaseId,
        "normalized_case_status" to normalizedCaseStatus,
        "occurred_at" to occurredAt,
        "deadline_at" to deadlineAt,
        "amount_minor" to amountMinor,
        "amount_exponent" to amountExponent,
        "currency" to currency,
        "submission_id" to submissionId,
        "submission_type" to submissionType,
        "submission_status" to submissionStatus,
    )
}
