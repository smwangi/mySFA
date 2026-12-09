/**
 * Assistant (ADR 0016): a conversational assistant on Spring AI. It reads and acts through the
 * other modules' published APIs as the signed-in user, so it sees exactly what they may see.
 * Actions that change data wait for the user's confirmation.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Assistant")
package com.samwan.mysfa.assistant;
