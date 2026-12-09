package com.samwan.mysfa.assistant.application;

import com.samwan.mysfa.assistant.domain.StoredMessage;
import com.samwan.mysfa.assistant.domain.StoredMessage.Role;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Converts between Spring AI messages and stored rows. Only user, assistant and tool messages are kept. */
@Component
class MessageCodec {

    record Call(String id, String type, String name, String arguments) {}

    record Response(String id, String name, String responseData) {}

    private final JsonMapper json;

    MessageCodec(JsonMapper json) {
        this.json = json;
    }

    StoredMessage store(Message message, UUID id, UUID conversationId, int position, Instant at) {
        return switch (message) {
            case UserMessage user -> new StoredMessage(id, conversationId, position, Role.USER, user.getText(), null, null, at);
            case AssistantMessage assistant -> new StoredMessage(id, conversationId, position, Role.ASSISTANT,
                    assistant.getText(), assistant.hasToolCalls() ? json.writeValueAsString(assistant.getToolCalls().stream()
                            .map(c -> new Call(c.id(), c.type(), c.name(), c.arguments())).toList()) : null, null, at);
            case ToolResponseMessage tool -> new StoredMessage(id, conversationId, position, Role.TOOL, null, null,
                    json.writeValueAsString(tool.getResponses().stream()
                            .map(r -> new Response(r.id(), r.name(), r.responseData())).toList()), at);
            default -> throw new IllegalArgumentException("Not stored: " + message.getMessageType());
        };
    }

    Message load(StoredMessage row) {
        return switch (row.role()) {
            case USER -> new UserMessage(row.content());
            case ASSISTANT -> AssistantMessage.builder()
                    .content(row.content())
                    .toolCalls(row.toolCalls() == null ? List.of() : json.readValue(row.toolCalls(), new TypeReference<List<Call>>() {})
                            .stream().map(c -> new AssistantMessage.ToolCall(c.id(), c.type(), c.name(), c.arguments())).toList())
                    .build();
            case TOOL -> ToolResponseMessage.builder()
                    .responses(json.readValue(row.toolResponses(), new TypeReference<List<Response>>() {}).stream()
                            .map(r -> new ToolResponseMessage.ToolResponse(r.id(), r.name(), r.responseData())).toList())
                    .build();
        };
    }
}
