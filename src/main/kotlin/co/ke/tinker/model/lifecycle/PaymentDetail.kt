package co.ke.tinker.model.lifecycle

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty

@JsonIgnoreProperties(ignoreUnknown = true)
data class PaymentDetail(
    @JsonProperty("id") val id: String,
    @JsonProperty("status") val status: String,
    @JsonProperty("amount") val amount: Double,
    @JsonProperty("currency") val currency: String,
    @JsonProperty("country") val country: String? = null,
    @JsonProperty("refundable_amount") val refundableAmount: Double? = null,
    @JsonProperty("refund_capability") val refundCapability: RefundCapability? = null,
    @JsonProperty("refunds") val refunds: List<Refund>? = null,
    @JsonProperty("gateway") val gateway: String? = null,
    @JsonProperty("payment_reference") val paymentReference: String? = null,
    @JsonProperty("merchant_reference") val merchantReference: String? = null,
    @JsonProperty("refunded_amount") val refundedAmount: Double? = null,
)
