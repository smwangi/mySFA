package com.samwan.mysfa.integrations.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Stores event types by their stable wire name. */
@Converter
class WebhookEventTypeConverter implements AttributeConverter<WebhookEventType, String> {

    @Override
    public String convertToDatabaseColumn(WebhookEventType type) {
        return type == null ? null : type.wireName();
    }

    @Override
    public WebhookEventType convertToEntityAttribute(String name) {
        return name == null ? null : WebhookEventType.fromWireName(name)
                .orElseThrow(() -> new IllegalStateException("Unknown webhook event type " + name));
    }
}
