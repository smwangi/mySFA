package com.samwan.mysfa.ai;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

/**
 * Thin wrapper around Spring AI's {@link ChatClient}. Build real features (tool calling into the
 * services, RAG over accounts/opportunities, etc.) on top of this.
 */
@Service
public class SalesAssistant {

    private static final String SYSTEM_PROMPT = """
            You are the assistant built into mySFA, a sales force automation system that tracks
            accounts, contacts, opportunities, sales stages and customer visits.
            Answer concisely and say so when you do not know something.
            """;

    private final ChatClient chatClient;

    public SalesAssistant(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.defaultSystem(SYSTEM_PROMPT).build();
    }

    public String ask(String question) {
        return chatClient.prompt()
                .user(question)
                .call()
                .content();
    }
}
