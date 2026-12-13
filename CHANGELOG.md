# Changelog

## Unreleased

Requires the next backend release.

- Dispute `amountExponent`; `RefundCapability.amountDecimals`.
- Initiate without a gateway; `operationId` and `executionStatus` while an initiation is processing.
- `ApiException.errorDetails` (`details`, the whole body, is deprecated).
- Token failures carry the HTTP status and error code.
- Initiate sends `product_id`, `external_customer_id`, `presented_offering_id`.
- A non-JSON success response throws `InvalidPayloadException`; an empty one no longer does.
- A bad idempotency key throws `InvalidPayloadException`, now an `IllegalArgumentException`.
- Promotional grants without a duration or end time send `lifetime: true`; the API no longer accepts an empty body.
- Subscription lists take `limit` and `status`; product lists take `limit` and `type`.
