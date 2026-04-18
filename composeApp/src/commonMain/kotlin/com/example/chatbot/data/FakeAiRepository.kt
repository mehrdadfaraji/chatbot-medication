package com.example.chatbot.data

import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.Message
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Offline stand-in for a real LLM client. Walks through a hard-coded
 * reply word-by-word with a small delay between each emission so the
 * ViewModel / UI pipeline behaves the same as it will with a real
 * streaming HTTP client in Lesson 4.
 *
 * Each emission is a **delta** (matching the [AiRepository] contract):
 * the first token has no leading space, subsequent tokens include one.
 * Concatenating every delta yields the full reply.
 */
class FakeAiRepository(
    private val firstTokenDelayMs: Long = 450L,
    private val wordDelayMs: Long = 80L,
    private val replies: List<String> = DefaultReplies,
) : AiRepository {

    override fun sendMessage(history: List<Message>): Flow<String> = flow {
        // Simulate network latency / time-to-first-token so the UI's
        // Loading state (typing indicator) is actually observable.
        delay(firstTokenDelayMs)

        val reply = replies[history.size % replies.size]
        reply.split(' ').forEachIndexed { index, word ->
            val delta = if (index == 0) word else " $word"
            emit(delta)
            delay(wordDelayMs)
        }
    }

    private companion object {
        val DefaultReplies = listOf(
            "Sure — Kotlin Multiplatform is pretty neat. You write the shared logic once and both Android and iOS apps get it.",
            "That's a good question. Tell me more about what you'd like to build.",
            "Working on it — in a later lesson I'll call a real model, but for now I'm pretending.",
            "Got it. Streaming tokens like this is exactly how real LLM APIs behave over the wire.",
        )
    }
}
