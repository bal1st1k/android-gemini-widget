package com.bal1st1k.geminiwidget.gemini

import com.bal1st1k.geminiwidget.notes.LocalNoteRepository
import com.bal1st1k.geminiwidget.tools.SaveNoteTool
import com.bal1st1k.geminiwidget.tools.ToolRegistry
import com.bal1st1k.geminiwidget.tools.WakeLaptopTool
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GeminiInteractionsClientTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeTransport(
        private val responses: MutableList<HttpResponse>
    ) : HttpTransport {
        val recordedRequests = mutableListOf<RecordedRequest>()

        override fun postJson(
            url: String,
            headers: Map<String, String>,
            body: String
        ): HttpResponse {
            recordedRequests.add(RecordedRequest(url, headers, JSONObject(body)))
            return responses.removeAt(0)
        }
    }

    private data class RecordedRequest(
        val url: String,
        val headers: Map<String, String>,
        val body: JSONObject
    )

    private fun buildRegistry(
        wifiConnected: Boolean = true,
        sentPackets: MutableList<Triple<String, String, Int>> = mutableListOf(),
        noteRepo: LocalNoteRepository = LocalNoteRepository(File(tempFolder.root, "notes.json"))
    ): ToolRegistry = ToolRegistry(
        listOf(
            WakeLaptopTool(
                macProvider = { "d4:25:8b:dc:4c:cc" },
                broadcastIpProvider = { "255.255.255.255" },
                portProvider = { 9 },
                isWifiConnected = { wifiConnected },
                packetSender = { mac, ip, port -> sentPackets.add(Triple(mac, ip, port)) }
            ),
            SaveNoteTool(noteRepo)
        )
    )

    @Test
    fun directTextResponse_returnsModelOutputWithoutToolExecution() {
        val transport = FakeTransport(
            mutableListOf(
                HttpResponse(
                    200,
                    JSONObject().apply {
                        put("id", "int_direct_1")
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
                                                put("text", "I can wake your laptop or save a note.")
                                            }
                                        )
                                    )
                                }
                            )
                        )
                    }.toString()
                )
            )
        )

        val client = GeminiInteractionsClient(transport)
        val result = client.sendCommand(
            apiKey = "test-key",
            model = "gemini-4-hydrogen",
            userText = "what can you do",
            systemInstruction = AssistantPrompt.SYSTEM_INSTRUCTION,
            toolRegistry = buildRegistry()
        )

        assertEquals("I can wake your laptop or save a note.", result.replyText)
        assertTrue(result.toolCalls.isEmpty())
        assertEquals("int_direct_1", result.interactionId)

        assertEquals(1, transport.recordedRequests.size)
        val req = transport.recordedRequests[0]
        assertEquals("test-key", req.headers["x-goog-api-key"])
        assertEquals("gemini-4-hydrogen", req.body.getString("model"))
        assertEquals("what can you do", req.body.getString("input"))
        assertEquals(2, req.body.getJSONArray("tools").length())
    }

    @Test
    fun wakeLaptopToolCall_sendsWolPacketAndSubmitsFunctionResultWithPreviousId() {
        val sentPackets = mutableListOf<Triple<String, String, Int>>()
        val transport = FakeTransport(
            mutableListOf(
                HttpResponse(
                    200,
                    JSONObject().apply {
                        put("id", "int_wol_1")
                        put("status", "requires_action")
                        put(
                            "steps",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("type", "function_call")
                                    put("id", "fc_1")
                                    put("name", "wake_laptop")
                                    put("arguments", JSONObject())
                                }
                            )
                        )
                    }.toString()
                ),
                HttpResponse(
                    200,
                    JSONObject().apply {
                        put("id", "int_wol_2")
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
                                                put("text", "Magic packet sent. Works only on the same Wi-Fi network while the laptop is in suspend.")
                                            }
                                        )
                                    )
                                }
                            )
                        )
                    }.toString()
                )
            )
        )

        val client = GeminiInteractionsClient(transport)
        val result = client.sendCommand(
            apiKey = "test-key",
            model = "gemini-4-hydrogen",
            userText = "wake up my laptop",
            systemInstruction = AssistantPrompt.SYSTEM_INSTRUCTION,
            toolRegistry = buildRegistry(wifiConnected = true, sentPackets = sentPackets)
        )

        assertEquals(1, sentPackets.size)
        assertEquals(Triple("d4:25:8b:dc:4c:cc", "255.255.255.255", 9), sentPackets[0])
        assertEquals(1, result.toolCalls.size)
        assertTrue(result.toolCalls[0].ok)
        assertEquals("wake_laptop", result.toolCalls[0].name)
        assertEquals("int_wol_2", result.interactionId)

        assertEquals(2, transport.recordedRequests.size)
        val turn2 = transport.recordedRequests[1].body
        assertEquals("int_wol_1", turn2.getString("previous_interaction_id"))
        assertTrue(turn2.has("tools"))
        assertTrue(turn2.has("system_instruction"))

        val inputSteps = turn2.getJSONArray("input")
        assertEquals(1, inputSteps.length())
        val fnResult = inputSteps.getJSONObject(0)
        assertEquals("function_result", fnResult.getString("type"))
        assertEquals("wake_laptop", fnResult.getString("name"))
        assertEquals("fc_1", fnResult.getString("call_id"))
        assertFalse(fnResult.getBoolean("is_error"))
    }

    @Test
    fun saveNoteToolCall_persistsNoteAndReturnsReply() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        val transport = FakeTransport(
            mutableListOf(
                HttpResponse(
                    200,
                    JSONObject().apply {
                        put("id", "int_note_1")
                        put("status", "requires_action")
                        put(
                            "steps",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("type", "function_call")
                                    put("id", "fc_note")
                                    put("name", "save_note")
                                    put("arguments", JSONObject().put("text", "buy coffee"))
                                }
                            )
                        )
                    }.toString()
                ),
                HttpResponse(
                    200,
                    JSONObject().apply {
                        put("id", "int_note_2")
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
                                                put("text", "Note saved: buy coffee.")
                                            }
                                        )
                                    )
                                }
                            )
                        )
                    }.toString()
                )
            )
        )

        val result = GeminiInteractionsClient(transport).sendCommand(
            apiKey = "test-key",
            model = "gemini-4-hydrogen",
            userText = "save a note to buy coffee",
            systemInstruction = AssistantPrompt.SYSTEM_INSTRUCTION,
            toolRegistry = buildRegistry(noteRepo = repo)
        )

        assertEquals("Note saved: buy coffee.", result.replyText)
        val notes = repo.list()
        assertEquals(1, notes.size)
        assertEquals("buy coffee", notes[0].text)
    }

    @Test
    fun wakeLaptopWithoutWifi_reportsToolErrorBackToGemini() {
        val sentPackets = mutableListOf<Triple<String, String, Int>>()
        val transport = FakeTransport(
            mutableListOf(
                HttpResponse(
                    200,
                    JSONObject().apply {
                        put("id", "int_err_1")
                        put("status", "requires_action")
                        put(
                            "steps",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("type", "function_call")
                                    put("id", "fc_err")
                                    put("name", "wake_laptop")
                                    put("arguments", JSONObject())
                                }
                            )
                        )
                    }.toString()
                ),
                HttpResponse(
                    200,
                    JSONObject().apply {
                        put("id", "int_err_2")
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
                                                put("text", "Connect your phone to the laptop's Wi-Fi network first.")
                                            }
                                        )
                                    )
                                }
                            )
                        )
                    }.toString()
                )
            )
        )

        val result = GeminiInteractionsClient(transport).sendCommand(
            apiKey = "test-key",
            model = "gemini-4-hydrogen",
            userText = "wake laptop",
            systemInstruction = AssistantPrompt.SYSTEM_INSTRUCTION,
            toolRegistry = buildRegistry(wifiConnected = false, sentPackets = sentPackets)
        )

        assertTrue(sentPackets.isEmpty())
        assertEquals(1, result.toolCalls.size)
        assertFalse(result.toolCalls[0].ok)
        val fnResult = transport.recordedRequests[1].body.getJSONArray("input").getJSONObject(0)
        assertTrue(fnResult.getBoolean("is_error"))
    }

    @Test(expected = GeminiApiException::class)
    fun non2xxHttpResponse_throwsGeminiApiException() {
        val transport = FakeTransport(
            mutableListOf(
                HttpResponse(
                    401,
                    JSONObject().put("error", JSONObject().put("message", "API key invalid")).toString()
                )
            )
        )
        GeminiInteractionsClient(transport).sendCommand(
            apiKey = "bad-key",
            model = "gemini-4-hydrogen",
            userText = "hello",
            systemInstruction = AssistantPrompt.SYSTEM_INSTRUCTION,
            toolRegistry = buildRegistry()
        )
    }

    @Test
    fun stringifiedFunctionCallArguments_areParsedAndExecuted() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        val transport = FakeTransport(
            mutableListOf(
                HttpResponse(
                    200,
                    JSONObject().apply {
                        put("id", "int_str_1")
                        put(
                            "steps",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("type", "function_call")
                                    put("id", "fc_str")
                                    put("name", "save_note")
                                    put("arguments", """{"text":"buy tea"}""")
                                }
                            )
                        )
                    }.toString()
                ),
                HttpResponse(
                    200,
                    JSONObject().apply {
                        put("id", "int_str_2")
                        put(
                            "steps",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("type", "model_output")
                                    put(
                                        "content",
                                        JSONArray().put(
                                            JSONObject().put("type", "text").put("text", "Saved tea.")
                                        )
                                    )
                                }
                            )
                        )
                    }.toString()
                )
            )
        )

        val result = GeminiInteractionsClient(transport).sendCommand(
            apiKey = "test-key",
            model = "gemini-3.8-flash",
            userText = "save tea",
            systemInstruction = AssistantPrompt.SYSTEM_INSTRUCTION,
            toolRegistry = buildRegistry(noteRepo = repo)
        )

        assertEquals("Saved tea.", result.replyText)
        assertEquals("buy tea", repo.list().single().text)
    }
}
