package co.ke.tinker.webhook

import co.ke.tinker.exception.InvalidPayloadException
import co.ke.tinker.exception.WebhookException
import co.ke.tinker.model.Transaction
import com.fasterxml.jackson.core.JsonGenerator
import com.fasterxml.jackson.databind.JsonSerializer
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializerProvider
import com.fasterxml.jackson.databind.module.SimpleModule
import com.fasterxml.jackson.module.kotlin.KotlinModule
import com.fasterxml.jackson.module.kotlin.readValue
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class WebhookHandler {
    private val objectMapper = ObjectMapper().registerModule(KotlinModule.Builder().build())
    private val signingMapper = ObjectMapper().registerModule(
        SimpleModule().addSerializer(
            Double::class.javaObjectType,
            object : JsonSerializer<Double>() {
                override fun serialize(value: Double, generator: JsonGenerator, provider: SerializerProvider) {
                    val number = BigDecimal(value.toString()).stripTrailingZeros()
                    val exponent = number.precision() - number.scale() - 1
                    if (number.signum() == 0 || exponent in -6..20) {
                        generator.writeNumber(number.toPlainString())
                        return
                    }
                    val digits = number.unscaledValue().abs().toString()
                    val mantissa = (if (number.signum() < 0) "-" else "") + digits[0] + (if (digits.length > 1) "." + digits.substring(1) else "")
                    generator.writeNumber(mantissa + "e" + (if (exponent < 0) "-" else "+") + kotlin.math.abs(exponent))
                }
            },
        ),
    )

    fun handle(payload: String): WebhookEvent {
        val data: Map<String, Any?>
        try {
            data = objectMapper.readValue(payload)
        } catch (e: Exception) {
            throw InvalidPayloadException("Invalid JSON payload: ${e.message}")
        }
        return handle(data)
    }

    fun handle(payload: Map<String, Any?>): WebhookEvent {
        if (payload.isEmpty()) {
            throw InvalidPayloadException("Webhook payload must be a hash")
        }
        return WebhookEvent(payload)
    }

    fun handleFromRequest(requestBody: String): WebhookEvent {
        if (requestBody.isBlank()) {
            throw WebhookException("Unable to read request body")
        }
        return handle(requestBody)
    }

    fun handleAsTransaction(payload: String): Transaction? = handle(payload).toTransaction()
    fun handleAsTransaction(payload: Map<String, Any?>): Transaction? = handle(payload).toTransaction()

    fun verifySignature(event: WebhookEvent, webhookSecret: String): Boolean {
        if (webhookSecret.isBlank()) {
            return false
        }

        val signature = event.security.signature
        if (event.security.algorithm != "HMAC-SHA256" || !signature.startsWith("sha256=")) {
            return false
        }

        return try {
            val payloadWithoutSecurity = linkedMapOf<String, Any?>(
                "id" to event.id,
                "type" to event.type,
                "source" to event.source,
                "timestamp" to event.timestamp,
                "data" to sortMaps(event.rawData),
                "meta" to sortMaps(event.rawMeta),
            )
            val encoded = signingMapper.writeValueAsString(payloadWithoutSecurity)
                .replace("<", "\\u003c").replace(">", "\\u003e").replace("&", "\\u0026")
                .replace("\u2028", "\\u2028").replace("\u2029", "\\u2029")
            val computed = "sha256=${hmacSha256Hex(encoded, webhookSecret)}"
            java.security.MessageDigest.isEqual(signature.toByteArray(StandardCharsets.UTF_8), computed.toByteArray(StandardCharsets.UTF_8))
        } catch (_: Exception) {
            false
        }
    }

    fun verifySignature(payload: String, webhookSecret: String): Boolean = verifySignature(handle(payload), webhookSecret)
    fun verifySignature(payload: Map<String, Any?>, webhookSecret: String): Boolean = verifySignature(handle(payload), webhookSecret)

    private fun sortMaps(value: Any?): Any? = when (value) {
        is Map<*, *> -> value.entries.associate { (key, item) -> key.toString() to sortMaps(item) }.toSortedMap()
        is List<*> -> value.map { sortMaps(it) }
        else -> value
    }

    private fun hmacSha256Hex(payload: String, secret: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        val secretKey = SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256")
        mac.init(secretKey)
        val hash = mac.doFinal(payload.toByteArray(StandardCharsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }
}
