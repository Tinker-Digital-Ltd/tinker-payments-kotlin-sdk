package co.ke.tinker.api

import co.ke.tinker.Payments
import co.ke.tinker.exception.AuthenticationException
import co.ke.tinker.exception.InvalidPayloadException
import co.ke.tinker.exception.NetworkException
import co.ke.tinker.model.dto.CreateSubscriptionRequestDto
import co.ke.tinker.model.dto.InitiatePaymentRequestDto
import co.ke.tinker.model.dto.ManagedCheckout
import co.ke.tinker.model.dto.SubscriptionCustomerDto
import co.ke.tinker.model.lifecycle.RefundCapability
import co.ke.tinker.webhook.WebhookHandler
import com.fasterxml.jackson.databind.ObjectMapper
import com.sun.net.httpserver.Headers
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.net.InetSocketAddress
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class ParityTest {
    private lateinit var server: HttpServer
    private lateinit var client: Payments
    private var status = 200
    private var reply = """{"success":true,"data":{"ok":true}}"""
    private var authStatus = 200
    private var authReply = """{"token":"token","expires_in":3600}"""
    private val mapper = ObjectMapper()
    private val authContentTypes = mutableListOf<String?>()
    private val authBodies = mutableListOf<String>()
    private val paths = mutableListOf<String>()
    private val queries = mutableListOf<String?>()
    private val headers = mutableListOf<Headers>()
    private val bodies = mutableListOf<Map<*, *>?>()

    @BeforeEach
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val body = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            val response: String
            if (exchange.requestURI.path.endsWith("/auth/token")) {
                authContentTypes.add(exchange.requestHeaders.getFirst("Content-Type"))
                authBodies.add(body)
                response = authReply
            } else {
                paths.add(exchange.requestURI.rawPath)
                queries.add(exchange.requestURI.rawQuery)
                headers.add(exchange.requestHeaders)
                bodies.add(if (body.isEmpty()) null else mapper.readValue(body, Map::class.java))
                response = reply
            }
            val bytes = response.toByteArray(Charsets.UTF_8)
            val code = if (exchange.requestURI.path.endsWith("/auth/token")) authStatus else status
            exchange.sendResponseHeaders(code, if (bytes.isEmpty()) -1L else bytes.size.toLong())
            exchange.responseBody.write(bytes)
            exchange.close()
        }
        server.start()
        client = Payments("public", "secret", null, "http://127.0.0.1:${server.address.port}")
    }

    @AfterEach
    fun tearDown() {
        if (::server.isInitialized) server.stop(0)
    }

    @Test
    fun initiateStillProcessingExposesOperation() {
        val request = InitiatePaymentRequestDto(amount = 1.0, currency = "KES", merchantReference = "m1", returnUrl = "https://e.com")
        assertNull(client.transactions().initiate(request).operationId)
        status = 202
        reply = """{"success":true,"data":{"operation_id":"op1","execution_status":"executing","retry_allowed":false}}"""
        val pending = client.transactions().initiate(request, "key")
        assertEquals("op1", pending.operationId)
        assertEquals("executing", pending.executionStatus)
        assertNull(pending.initiationData)
    }

    @Test
    fun listsSendOptionalFilters() {
        reply = """{"success":true,"data":[]}"""
        client.subscriptions().list()
        client.subscriptions().list(limit = 5, status = "past_due")
        client.products().list()
        client.products().list(500, "one_time")
        assertEquals(listOf(null, "limit=5&status=past_due", null, "limit=500&type=one_time"), queries)
    }

    @Test
    fun nonJsonSuccessResponseIsAnInvalidPayload() {
        status = 204
        reply = ""
        client.metrics().get()
        status = 200
        reply = "<html>"
        assertThrows(InvalidPayloadException::class.java) { client.metrics().get() }
    }

    @Test
    fun nonJsonTokenResponseIsAnInvalidPayload() {
        authReply = "<html>"
        assertThrows(InvalidPayloadException::class.java) { client.metrics().get() }
    }

    @Test
    fun tokenFailuresCarryStatusAndErrorCode() {
        authStatus = 401
        authReply = """{"success":false,"error":{"code":"UNAUTHORIZED","message":"bad"}}"""
        val rejected = assertThrows(AuthenticationException::class.java) { client.metrics().get() }
        assertEquals(401, rejected.httpStatus)
        assertEquals("UNAUTHORIZED", rejected.errorCode)
        authStatus = 502
        authReply = "<html>"
        val gateway = assertThrows(NetworkException::class.java) { client.metrics().get() }
        assertEquals(502, gateway.httpStatus)
    }

    @Test
    fun authTokenIsSentAsForm() {
        client.metrics().get()
        assertEquals(1, authContentTypes.size)
        assertTrue(authContentTypes[0]!!.startsWith("application/x-www-form-urlencoded"))
        assertTrue(authBodies[0].startsWith("credentials="))
    }

    @Test
    fun initiateSendsOptionalIdempotencyKey() {
        val request = InitiatePaymentRequestDto(10.0, "KES", "paystack", "m1", "https://e.com")
        client.transactions().initiate(request, "key-1")
        assertEquals("key-1", headers[0].getFirst("Idempotency-Key"))
        client.transactions().initiate(request)
        assertNull(headers[1].getFirst("Idempotency-Key"))
        assertThrows(InvalidPayloadException::class.java) { client.transactions().initiate(request, " ") }
    }

    @Test
    fun subscriptionCreateSendsReturnUrlAndEscapesIds() {
        client.subscriptions().create(
            CreateSubscriptionRequestDto("p", "paystack", SubscriptionCustomerDto("c1", "n"), "pm", "monthly", "KE", "https://e.com/r"),
        )
        assertEquals("https://e.com/r", bodies.last()!!["return_url"])
        assertEquals("pm", bodies.last()!!["payment_method_id"])
        client.subscriptions().cancel("a/b")
        assertTrue(paths[1].endsWith("/subscriptions/a%2Fb/cancel"))
        client.subscriptions().uncancel("a/b")
        assertTrue(paths[2].endsWith("/subscriptions/a%2Fb/uncancel"))
    }

    @Test
    fun managedCheckoutSendsEntitlements() {
        client.subscriptions().checkout(ManagedCheckout("c", "e@x.com", "n", "KES", 100, 1, "month", "https://e.com", "k", entitlements = listOf("pro")))
        assertEquals(listOf("pro"), bodies.last()!!["entitlements"])
        client.subscriptions().checkout(ManagedCheckout("c", "e@x.com", "n", "KES", 100, 1, "month", "https://e.com", "k"))
        assertFalse(bodies.last()!!.containsKey("entitlements"))
    }

    @Test
    fun initiateOmitsAnUnsetGateway() {
        client.transactions().initiate(InitiatePaymentRequestDto(amount = 1.234, currency = "KWD", merchantReference = "m1", returnUrl = "https://e.com"))
        assertFalse(bodies.last()!!.containsKey("gateway"))
        assertEquals(1.234, bodies.last()!!["amount"])
    }

    @Test
    fun refundCapabilityKeepsAmountDecimals() {
        val json = """{"supported":true,"partial":true,"reasons":[],"max_amount":1.234,"review_required":false,"execution":"manual","amount_decimals":3,"unavailable_reason":"collection_unposted"}"""
        val capability = mapper.readValue(json, RefundCapability::class.java)
        assertEquals(3, capability.amountDecimals)
        assertEquals("collection_unposted", capability.unavailableReason)
    }

    @Test
    fun parsesDisputeWebhooks() {
        val handler = WebhookHandler()
        val opened = handler.handle("""{"id":"e","type":"dispute.opened","source":"dispute","data":{"dispute_case_id":"d1","occurred_at":"2026-12-07T10:00:00Z","normalized_case_status":"open","deadline_at":null,"amount_minor":5000,"amount_exponent":2,"currency":"KES"}}""")
        assertTrue(opened.isDisputeEvent)
        val dispute = opened.disputeData!!
        assertEquals("d1", dispute.disputeCaseId)
        assertEquals("open", dispute.normalizedCaseStatus)
        assertEquals(5000L, dispute.amountMinor)
        assertEquals(2, dispute.amountExponent)
        assertEquals("KES", dispute.currency)
        assertNull(dispute.deadlineAt)
        val pending = handler.handle("""{"id":"e","type":"dispute.accept_pending","source":"dispute","data":{"dispute_case_id":"d1","submission_id":"s1","submission_type":"accept","submission_status":"pending","normalized_case_status":"open"}}""")
        assertEquals("s1", pending.disputeData!!.submissionId)
        assertNull(pending.disputeData!!.amountMinor)
        assertNull(pending.toTransaction())
    }

    @Test
    fun paymentWebhooksKeepRefundAndManagedFields() {
        val handler = WebhookHandler()
        val refunded = handler.handle("""{"id":"e","type":"payment.partially_refunded","source":"payment","data":{"id":"p","status":"partially_refunded","reference":"r","amount":100,"currency":"KES","refunded_amount":40,"refund":{"id":"rf","amount":40}}}""").paymentData!!
        assertEquals(40.0, refunded.refundedAmount)
        assertEquals("rf", refunded.refund!!["id"])
        assertEquals(40.0, refunded.toMap()["refunded_amount"])
        val managed = handler.handle("""{"id":"e","type":"payment.updated","source":"payment","data":{"payment_id":"p9","subscription_id":"s1","external_customer_id":"c1","amount":10,"currency":"USD","status":"success"}}""").paymentData!!
        assertEquals("p9", managed.id)
        assertEquals("s1", managed.subscriptionId)
        assertEquals("c1", managed.externalCustomerId)
    }

    @Test
    fun verifiesSignaturesWithGoFloatFormatting() {
        val canonical = """{"id":"e","type":"payment.updated","source":"payment","timestamp":"t","data":{"a":2e-7,"b":10,"big":1e+21,"c":100.5},"meta":{}}"""
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec("s".toByteArray(), "HmacSHA256"))
        val hex = mac.doFinal(canonical.toByteArray()).joinToString("") { "%02x".format(it) }
        val payload = """{"id":"e","type":"payment.updated","source":"payment","timestamp":"t","data":{"c":100.5,"big":1e+21,"b":10.0,"a":2e-07},"meta":{},"security":{"algorithm":"HMAC-SHA256","signature":"sha256=$hex"}}"""
        assertTrue(WebhookHandler().verifySignature(payload, "s"))
    }

    @Test
    fun incompleteLifecycleResourcesRaiseInvalidPayload() {
        assertThrows(co.ke.tinker.exception.InvalidPayloadException::class.java) {
            WebhookHandler().handle("""{"id":"e","type":"refund.updated.v1","source":"payment","data":{"resource":{"id":"x"}}}""")
        }
    }
}
