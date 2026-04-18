package com.example.chatbot.ui

import app.cash.turbine.test
import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.Role
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/**
 * Unit tests for [ChatViewModel].
 *
 * Notes on the setup:
 *
 *  - We swap [Dispatchers.Main] with an [UnconfinedTestDispatcher] so
 *    `viewModelScope.launch { }` runs eagerly up to the first real
 *    suspension point. That makes the pre-emission `Loading` state
 *    observable without any `advanceUntilIdle()` dance.
 *
 *  - The streaming-transition test uses a [Channel] to drive token
 *    delivery deterministically — we can send one token, assert a
 *    `Streaming(partial)` emission, send the next, and so on, without
 *    relying on wall-clock delays.
 *
 *  - StateFlow conflates *equal* values, never adjacent-but-distinct
 *    values. Since every state we care about is distinct
 *    (Idle ≠ Loading ≠ Streaming("a") ≠ Streaming("ab")), Turbine
 *    receives each transition.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun sendMessage_appends_user_then_streamed_assistant_message() = runTest {
        val viewModel = ChatViewModel(ScriptedRepository("Hello", " there"))

        viewModel.sendMessage("hi")

        val messages = viewModel.messages.value
        assertEquals(2, messages.size, "expected one user + one assistant message")
        assertEquals(Role.User, messages[0].role)
        assertEquals("hi", messages[0].content)
        assertEquals(Role.Assistant, messages[1].role)
        assertEquals("Hello there", messages[1].content)
        assertEquals(ChatUiState.Idle, viewModel.state.value)
    }

    @Test
    fun sendMessage_trims_and_rejects_blank_input() = runTest {
        val viewModel = ChatViewModel(ScriptedRepository("ignored"))

        viewModel.sendMessage("   ")

        assertTrue(viewModel.messages.value.isEmpty())
        assertEquals(ChatUiState.Idle, viewModel.state.value)
    }

    @Test
    fun state_transitions_Idle_Loading_Streaming_Idle_for_a_happy_turn() = runTest {
        val tokens = Channel<String>(capacity = Channel.UNLIMITED)
        val viewModel = ChatViewModel(ChannelRepository(tokens))

        viewModel.state.test {
            assertEquals(ChatUiState.Idle, awaitItem())

            viewModel.sendMessage("hello?")
            assertEquals(ChatUiState.Loading, awaitItem())

            tokens.send("Hel")
            assertEquals(ChatUiState.Streaming("Hel"), awaitItem())

            tokens.send("lo")
            assertEquals(ChatUiState.Streaming("Hello"), awaitItem())

            tokens.send("!")
            assertEquals(ChatUiState.Streaming("Hello!"), awaitItem())

            tokens.close()
            assertEquals(ChatUiState.Idle, awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun error_during_streaming_transitions_state_to_Error() = runTest {
        val boom = IllegalStateException("network down")
        val viewModel = ChatViewModel(FailingRepository(boom))

        viewModel.state.test {
            assertEquals(ChatUiState.Idle, awaitItem())

            viewModel.sendMessage("hi")
            assertEquals(ChatUiState.Loading, awaitItem())

            val error = awaitItem()
            assertIs<ChatUiState.Error>(error)
            assertEquals("network down", error.message)
            assertEquals(boom, error.cause)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun assistant_bubble_grows_in_place_as_tokens_arrive() = runTest {
        val tokens = Channel<String>(capacity = Channel.UNLIMITED)
        val viewModel = ChatViewModel(ChannelRepository(tokens))

        viewModel.sendMessage("hi")
        assertEquals(1, viewModel.messages.value.size) // only the user message so far

        tokens.send("Hel")
        assertEquals(2, viewModel.messages.value.size)
        val assistantId = viewModel.messages.value[1].id
        assertEquals("Hel", viewModel.messages.value[1].content)

        tokens.send("lo")
        // same message, updated in place — id must not change
        assertEquals(2, viewModel.messages.value.size)
        assertEquals(assistantId, viewModel.messages.value[1].id)
        assertEquals("Hello", viewModel.messages.value[1].content)

        tokens.close()
        assertEquals(ChatUiState.Idle, viewModel.state.value)
    }

    private class ScriptedRepository(private vararg val tokens: String) : AiRepository {
        override fun sendMessage(history: List<Message>): Flow<String> = flow {
            tokens.forEach { emit(it) }
        }
    }

    private class ChannelRepository(private val channel: Channel<String>) : AiRepository {
        override fun sendMessage(history: List<Message>): Flow<String> = channel.consumeAsFlow()
    }

    private class FailingRepository(private val cause: Throwable) : AiRepository {
        override fun sendMessage(history: List<Message>): Flow<String> = flow { throw cause }
    }
}
