package com.bal1st1k.geminiwidget.gemini

import com.bal1st1k.geminiwidget.config.AiProvider
import com.bal1st1k.geminiwidget.notes.LocalNoteRepository
import com.bal1st1k.geminiwidget.tools.SaveNoteTool
import com.bal1st1k.geminiwidget.tools.ToolRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OpenAiCompatibleClientTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeTransport(
        private val responses: MutableList<HttpResponse>
    ) : HttpTransport {
        val urls = mutableListOf<String>()
        val headersList = mutableListOf<Map<String, String>>()
        val bodies = mutableListOf<JSONObject>()

        override fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse {
            urls.add(url)
            headersList.add(headers)
            bodies.add(JSONObject(body))
            return responses.removeAt(0)
        }
    }

    @Test
    fun toOpenAiToolsJsonArray_exportsOpenAiFunctionSchemaFormat() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        val registry = ToolRegistry(listOf(SaveNoteTool(repo)))

        val tools = registry.toOpenAiToolsJsonArray()
        assertEquals(1, tools.length())

        val first = tools.getJSONObject(0)
        assertEquals("function", first.getString("type"))
        val fn = first.getJSONObject("function")
        assertEquals("save_note", fn.getString("name"))
        assertTrue(fn.getString("description").isNotBlank())
        assertEquals("object", fn.getJSONObject("parameters").getString("type"))
    }

    @Test
    fun sendCommand_executesToolCallsRoundTripAndReturnsFinalReply() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        val registry = ToolRegistry(listOf(SaveNoteTool(repo)))

        val toolCallResponse = JSONObject().apply {
            put("id", "chatcmpl_1")
            put(
                "choices",
                JSONArray().put(
                    JSONObject().put(
                        "message",
                        JSONObject().apply {
                            put("role", "assistant")
                            put("content", JSONObject.NULL)
                            put(
                                "tool_calls",
                                JSONArray().put(
                                    JSONObject().apply {
                                        put("id", "call_abc")
                                        put("type", "function")
                                        put(
                                            "function",
                                            JSONObject().apply {
                                                put("name", "save_note")
                                                put("arguments", """{"text":"buy oat milk"}""")
                                            }
                                        )
                                    }
                                )
                            )
                        }
                    )
                )
            )
        }

        val finalResponse = JSONObject().apply {
            put("id", "chatcmpl_2")
            put(
                "choices",
                JSONArray().put(
                    JSONObject().put(
                        "message",
                        JSONObject()
                            .put("role", "assistant")
                            .put("content", "Saved note: buy oat milk.")
                    )
                )
            )
        }

        val transport = FakeTransport(
            mutableListOf(
                HttpResponse(200, toolCallResponse.toString()),
                HttpResponse(200, finalResponse.toString())
            )
        )

        val result = OpenAiCompatibleClient(transport).sendCommand(
            endpoint = AiProvider.GROQ.defaultEndpointUrl,
            apiKey = "gsk_test_123",
            model = "llama-3.3-70b-versatile",
            userText = "save a note to buy oat milk",
            systemInstruction = "Be concise.",
            toolRegistry = registry
        )

        assertEquals("Saved note: buy oat milk.", result.replyText)
        assertEquals(1, result.toolCalls.size)
        assertTrue(result.toolCalls[0].ok)
        assertEquals("save_note", result.toolCalls[0].name)

        val notes = repo.list()
        assertEquals(1, notes.size)
        assertEquals("buy oat milk", notes[0].text)

        assertEquals(2, transport.bodies.size)
        assertEquals("Bearer gsk_test_123", transport.headersList[0]["Authorization"])

        val secondTurnMessages = transport.bodies[1].getJSONArray("messages")
        assertEquals(4, secondTurnMessages.length()) // system, user, assistant(tool_calls), tool
        val toolMsg = secondTurnMessages.getJSONObject(3)
        assertEquals("tool", toolMsg.getString("role"))
        assertEquals("call_abc", toolMsg.getString("tool_call_id"))
        assertTrue(toolMsg.getString("content").contains("buy oat milk"))
    }

    @Test
    fun aiProviderDefaults_coverAllProvidersAndPresets() {
        assertEquals(AiProvider.GEMINI, AiProvider.fromName("unknown"))
        assertEquals("gemini-3.8-flash", AiProvider.GEMINI.defaultModel)
        assertTrue(AiProvider.GEMINI.presetModels.contains("gemini-4-hydrogen"))
        assertEquals("llama-3.3-70b-versatile", AiProvider.GROQ.defaultModel)
        assertTrue(AiProvider.GROQ.presetModels.contains("openai/gpt-oss-120b"))
        assertEquals("openrouter/free", AiProvider.OPENROUTER.defaultModel)
        assertTrue(AiProvider.OPENROUTER.presetModels.contains("qwen/qwen3-coder:free"))
        assertFalse(AiProvider.CUSTOM.requiresApiKey)
    }

    @Test
    fun sendCommand_malformedToolCallStillAppendsToolResponseMessage() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        val registry = ToolRegistry(listOf(SaveNoteTool(repo)))

        val badToolCallResponse = JSONObject().apply {
            put("id", "chatcmpl_bad")
            put(
                "choices",
                JSONArray().put(
                    JSONObject().put(
                        "message",
                        JSONObject().apply {
                            put("role", "assistant")
                            put("content", JSONObject.NULL)
                            put(
                                "tool_calls",
                                JSONArray().put(
                                    JSONObject().apply {
                                        put("id", "call_bad_1")
                                        put("type", "function")
                                        put("function", JSONObject().put("name", ""))
                                    }
                                )
                            )
                        }
                    )
                )
            )
        }
        val finalResponse = JSONObject().apply {
            put("id", "chatcmpl_ok")
            put(
                "choices",
                JSONArray().put(
                    JSONObject().put(
                        "message",
                        JSONObject().put("role", "assistant").put("content", "Recovered.")
                    )
                )
            )
        }

        val transport = FakeTransport(
            mutableListOf(
                HttpResponse(200, badToolCallResponse.toString()),
                HttpResponse(200, finalResponse.toString())
            )
        )
        val result = OpenAiCompatibleClient(transport).sendCommand(
            endpoint = AiProvider.GROQ.defaultEndpointUrl,
            apiKey = "gsk_test",
            model = "llama-3.3-70b-versatile",
            userText = "hi",
            systemInstruction = "sys",
            toolRegistry = registry
        )

        assertEquals("Recovered.", result.replyText)
        val secondTurnMessages = transport.bodies[1].getJSONArray("messages")
        assertEquals(4, secondTurnMessages.length())
        assertEquals("tool", secondTurnMessages.getJSONObject(3).getString("role"))
        assertEquals("call_bad_1", secondTurnMessages.getJSONObject(3).getString("tool_call_id"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun sendCommand_rejectsCleartextHttpEndpointWhenApiKeyIsProvided() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        val registry = ToolRegistry(listOf(SaveNoteTool(repo)))
        val transport = FakeTransport(mutableListOf())

        OpenAiCompatibleClient(transport).sendCommand(
            endpoint = "http://192.168.1.100:1234/v1/chat/completions",
            apiKey = "secret-key",
            model = "local-model",
            userText = "hi",
            systemInstruction = "sys",
            toolRegistry = registry
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun sendCommand_rejectsCleartextPublicHttpEndpointEvenWithoutApiKey() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        val registry = ToolRegistry(listOf(SaveNoteTool(repo)))
        val transport = FakeTransport(mutableListOf())

        OpenAiCompatibleClient(transport).sendCommand(
            endpoint = "http://api.example.com/v1/chat/completions",
            apiKey = null,
            model = "model",
            userText = "hi",
            systemInstruction = "sys",
            toolRegistry = registry
        )
    }
}
