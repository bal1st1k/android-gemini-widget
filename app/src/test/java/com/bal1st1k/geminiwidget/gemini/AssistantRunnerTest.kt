package com.bal1st1k.geminiwidget.gemini

import com.bal1st1k.geminiwidget.config.AiProvider
import com.bal1st1k.geminiwidget.notes.LocalNoteRepository
import com.bal1st1k.geminiwidget.tools.SaveNoteTool
import com.bal1st1k.geminiwidget.tools.ToolRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.TimeUnit

class AssistantRunnerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class DirectExecutorService : AbstractExecutorService() {
        override fun shutdown() = Unit
        override fun shutdownNow(): MutableList<Runnable> = mutableListOf()
        override fun isShutdown(): Boolean = false
        override fun isTerminated(): Boolean = false
        override fun awaitTermination(timeout: Long, unit: TimeUnit): Boolean = true
        override fun execute(command: Runnable) = command.run()
    }

    private fun buildRunner(
        transport: HttpTransport,
        provider: AiProvider = AiProvider.GEMINI,
        apiKey: String? = "test-key",
        previewHistory: MutableList<String> = mutableListOf(),
        refreshCount: IntArray = intArrayOf(0)
    ): AssistantRunner {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        return AssistantRunner(
            noteRepository = repo,
            toolRegistry = ToolRegistry(listOf(SaveNoteTool(repo))),
            geminiClient = GeminiInteractionsClient(transport),
            openAiClient = OpenAiCompatibleClient(transport),
            providerSelector = { provider },
            endpointProvider = { it.defaultEndpointUrl },
            apiKeyProvider = { apiKey },
            modelProvider = { it.defaultModel },
            previewWriter = { preview -> previewHistory.add(preview) },
            systemInstructionProvider = { "Test instruction" },
            executor = DirectExecutorService(),
            mainDispatcher = { action -> action() },
            widgetRefresher = { refreshCount[0] += 1 }
        )
    }

    private fun geminiTextResponse(id: String, text: String): HttpResponse = HttpResponse(
        200,
        JSONObject().apply {
            put("id", id)
            put("status", "completed")
            put(
                "steps",
                JSONArray().put(
                    JSONObject().apply {
                        put("type", "model_output")
                        put(
                            "content",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("type", "text")
                                    put("text", text)
                                }
                            )
                        )
                    }
                )
            )
        }.toString()
    )

    private fun openAiTextResponse(id: String, text: String): HttpResponse = HttpResponse(
        200,
        JSONObject().apply {
            put("id", id)
            put(
                "choices",
                JSONArray().put(
                    JSONObject().put(
                        "message",
                        JSONObject().put("role", "assistant").put("content", text)
                    )
                )
            )
        }.toString()
    )

    @Test
    fun runQuickAskInBackground_setsThinkingThenFinalReplyAndRefreshesWidgetTwice() {
        val previewHistory = mutableListOf<String>()
        val refreshCount = intArrayOf(0)
        val transport = object : HttpTransport {
            override fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse {
                return geminiTextResponse("int_qa_1", "Kyiv is 5°C and clear.")
            }
        }

        val runner = buildRunner(transport, previewHistory = previewHistory, refreshCount = refreshCount)
        runner.runQuickAskInBackground("Weather in Kyiv")

        assertEquals(2, previewHistory.size)
        assertEquals("> Weather in Kyiv\nThinking...", previewHistory[0])
        assertEquals("Kyiv is 5°C and clear.", previewHistory[1])
        assertEquals(2, refreshCount[0])
    }

    @Test
    fun runQuickAskInBackground_missingApiKey_updatesPreviewWithHint() {
        val previewHistory = mutableListOf<String>()
        val refreshCount = intArrayOf(0)
        val transport = object : HttpTransport {
            override fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse {
                throw AssertionError("Network should not be called without API key")
            }
        }

        val runner = buildRunner(transport, apiKey = null, previewHistory = previewHistory, refreshCount = refreshCount)
        runner.runQuickAskInBackground("Hello")

        assertEquals(listOf(AssistantRunner.missingKeyMessage(AiProvider.GEMINI)), previewHistory)
        assertEquals(1, refreshCount[0])
    }

    @Test
    fun runQuickAskInBackground_apiError_writesErrorToWidgetPreview() {
        val previewHistory = mutableListOf<String>()
        val refreshCount = intArrayOf(0)
        val transport = object : HttpTransport {
            override fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse {
                return HttpResponse(500, """{"error":{"message":"Upstream failure"}}""")
            }
        }

        val runner = buildRunner(transport, previewHistory = previewHistory, refreshCount = refreshCount)
        runner.runQuickAskInBackground("Check schedule")

        assertEquals(2, previewHistory.size)
        assertEquals("> Check schedule\nThinking...", previewHistory[0])
        assertTrue(previewHistory[1].contains("[error]"))
        assertTrue(previewHistory[1].contains("Upstream failure"))
        assertEquals(2, refreshCount[0])
    }

    @Test
    fun runCommandAsync_invokesOnSuccessAndDispatchesGroqToOpenAiClient() {
        val previewHistory = mutableListOf<String>()
        val refreshCount = intArrayOf(0)
        var capturedUrl: String? = null
        val transport = object : HttpTransport {
            override fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse {
                capturedUrl = url
                return openAiTextResponse("chatcmpl_1", "Saved via Groq.")
            }
        }

        val runner = buildRunner(
            transport,
            provider = AiProvider.GROQ,
            previewHistory = previewHistory,
            refreshCount = refreshCount
        )
        var capturedReply: String? = null
        var capturedError: String? = null

        runner.runCommandAsync(
            command = "Hello Groq",
            onSuccess = { capturedReply = it.replyText },
            onError = { capturedError = it }
        )

        assertNull(capturedError)
        assertEquals("Saved via Groq.", capturedReply)
        assertEquals(AiProvider.GROQ.defaultEndpointUrl, capturedUrl)
        assertEquals(listOf("Saved via Groq."), previewHistory)
        assertEquals(1, refreshCount[0])
    }
}
