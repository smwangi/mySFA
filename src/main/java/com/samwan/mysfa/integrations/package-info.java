/**
 * Integrations (ADR 0017): the registry of machine clients that may call the API, and outbound
 * webhooks that tell those clients about business events. Webhook deliveries go through an
 * outbox: queued in the transaction that causes them, sent afterwards, signed, with retries,
 * and every attempt is logged.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Integrations")
package com.samwan.mysfa.integrations;
