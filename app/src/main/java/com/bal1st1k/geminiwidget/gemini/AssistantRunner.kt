package com.bal1st1k.geminiwidget.gemini

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import com.bal1st1k.geminiwidget.calendar.AndroidCalendarClient
import com.bal1st1k.geminiwidget.config.AiProvider
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.notes.LocalNoteRepository
import com.bal1st1k.geminiwidget.notes.NoteRepository
import com.bal1st1k.geminiwidget.notifications.ReminderScheduler
import com.bal1st1k.geminiwidget.schedule.JsonScheduleRepository
import com.bal1st1k.geminiwidget.security.SecureKeyStore
import com.bal1st1k.geminiwidget.tools.CreateCalendarEventTool
import com.bal1st1k.geminiwidget.tools.DeleteNoteTool
import com.bal1st1k.geminiwidget.tools.GetCalendarEventsTool
import com.bal1st1k.geminiwidget.tools.GetClassScheduleTool
import com.bal1st1k.geminiwidget.tools.GetNotesTool
import com.bal1st1k.geminiwidget.tools.GetWeatherTool
import com.bal1st1k.geminiwidget.tools.SaveClassScheduleTool
import com.bal1st1k.geminiwidget.tools.SaveNoteTool
import com.bal1st1k.geminiwidget.tools.ScheduleNotificationTool
import com.bal1st1k.geminiwidget.tools.ToggleScheduleRemindersTool
import com.bal1st1k.geminiwidget.tools.UpdateNoteTool
import com.bal1st1k.geminiwidget.tools.ToolRegistry
import com.bal1st1k.geminiwidget.tools.WakeLaptopTool
import com.bal1st1k.geminiwidget.weather.OpenMeteoClient
import com.bal1st1k.geminiwidget.widget.AssistantWidgetProvider
import java.io.File
import java.time.ZonedDateTime
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Shared application-scoped assistant coordinator used by both [com.bal1st1k.geminiwidget.ui.MainActivity]
 * and [com.bal1st1k.geminiwidget.ui.QuickAskActivity] so tool wiring, multi-provider dispatch,
 * system prompt, and background execution survive overlay dismissal.
 */
class AssistantRunner internal constructor(
    val noteRepository: NoteRepository,
    val toolRegistry: ToolRegistry,
    private val geminiClient: GeminiInteractionsClient,
    private val openAiClient: OpenAiCompatibleClient,
    private val providerSelector: () -> AiProvider,
    private val endpointProvider: (AiProvider) -> String,
    private val apiKeyProvider: (AiProvider) -> String?,
    private val modelProvider: (AiProvider) -> String,
    private val previewWriter: (String) -> Unit,
    private val systemInstructionProvider: () -> String = { AssistantPrompt.SYSTEM_INSTRUCTION },
    private val executor: ExecutorService = Executors.newSingleThreadExecutor(),
    private val mainDispatcher: (() -> Unit) -> Unit,
    private val widgetRefresher: () -> Unit,
    private val appConfigRef: AppConfig? = null
) {

    val appConfig: AppConfig
        get() = appConfigRef ?: error("AppConfig is only available in Android runtime instances")

    fun hasApiKey(): Boolean {
        val provider = providerSelector()
        return !provider.requiresApiKey || !apiKeyProvider(provider).isNullOrBlank()
    }

    fun runCommandAsync(
        command: String,
        onSuccess: (AssistantTurnResult) -> Unit,
        onError: (String) -> Unit
    ) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return

        val provider = providerSelector()
        val apiKey = apiKeyProvider(provider)
        if (provider.requiresApiKey && apiKey.isNullOrBlank()) {
            mainDispatcher {
                onError(missingKeyMessage(provider))
            }
            return
        }

        val model = modelProvider(provider)
        val endpoint = endpointProvider(provider)
        executor.execute {
            try {
                val result = executeTurn(provider, endpoint, apiKey, model, trimmed)
                previewWriter(result.replyText)
                mainDispatcher {
                    widgetRefresher()
                    onSuccess(result)
                }
            } catch (e: Exception) {
                val msg = e.message ?: e::class.java.simpleName
                mainDispatcher {
                    onError(msg)
                }
            }
        }
    }

    fun runQuickAskInBackground(command: String) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return

        val provider = providerSelector()
        val apiKey = apiKeyProvider(provider)
        if (provider.requiresApiKey && apiKey.isNullOrBlank()) {
            previewWriter(missingKeyMessage(provider))
            mainDispatcher { widgetRefresher() }
            return
        }

        val model = modelProvider(provider)
        val endpoint = endpointProvider(provider)
        executor.execute {
            previewWriter("> $trimmed\nThinking...")
            mainDispatcher { widgetRefresher() }
            try {
                val result = executeTurn(provider, endpoint, apiKey, model, trimmed)
                previewWriter(result.replyText)
            } catch (e: Exception) {
                val msg = e.message ?: e::class.java.simpleName
                previewWriter("> $trimmed\n[error] $msg")
            }
            mainDispatcher { widgetRefresher() }
        }
    }

    private fun executeTurn(
        provider: AiProvider,
        endpoint: String,
        apiKey: String?,
        model: String,
        userText: String
    ): AssistantTurnResult {
        val systemInstruction = systemInstructionProvider()
        return when (provider) {
            AiProvider.GEMINI -> geminiClient.sendCommand(
                apiKey = apiKey.orEmpty(),
                model = model,
                userText = userText,
                systemInstruction = systemInstruction,
                toolRegistry = toolRegistry
            )

            AiProvider.GROQ, AiProvider.OPENROUTER, AiProvider.CUSTOM -> openAiClient.sendCommand(
                endpoint = endpoint,
                apiKey = apiKey,
                model = model,
                userText = userText,
                systemInstruction = systemInstruction,
                toolRegistry = toolRegistry
            )
        }
    }

    companion object {
        const val MISSING_KEY_MESSAGE = "Save your API key in Settings first."

        fun missingKeyMessage(provider: AiProvider): String =
            "Save your ${provider.displayName} API key in Settings first."

        @Volatile
        private var instance: AssistantRunner? = null

        fun getInstance(context: Context): AssistantRunner {
            return instance ?: synchronized(this) {
                instance ?: createDefault(context.applicationContext).also { instance = it }
            }
        }

        private fun createDefault(appContext: Context): AssistantRunner {
            val appConfig = AppConfig(appContext)
            val secureKeyStore = SecureKeyStore(appContext)
            val noteRepository = LocalNoteRepository(File(appContext.filesDir, "notes.json"))
            val scheduleRepository = JsonScheduleRepository(File(appContext.filesDir, "schedule.json"))
            val reminderScheduler = ReminderScheduler(appContext, scheduleRepository)
            val httpTransport = UrlConnectionHttpTransport()
            val geminiClient = GeminiInteractionsClient(httpTransport)
            val openAiClient = OpenAiCompatibleClient(httpTransport)
            val weatherClient = OpenMeteoClient(
                transport = httpTransport,
                languageProvider = { appConfig.responseLanguage.geocodingLangCode }
            )
            val calendarClient = AndroidCalendarClient(
                context = appContext,
                includeHolidayCalendarsProvider = { appConfig.includeHolidayCalendars }
            )
            val mainHandler = Handler(Looper.getMainLooper())

            val toolRegistry = ToolRegistry(
                listOf(
                    WakeLaptopTool(
                        macProvider = { appConfig.laptopMac },
                        broadcastIpProvider = { appConfig.wolBroadcastIp },
                        portProvider = { appConfig.wolPort },
                        isWifiConnected = { isWifiConnected(appContext) }
                    ),
                    SaveNoteTool(noteRepository),
                    GetNotesTool(noteRepository),
                    UpdateNoteTool(noteRepository),
                    DeleteNoteTool(noteRepository),
                    GetWeatherTool(
                        weatherClient = weatherClient,
                        defaultCityProvider = { appConfig.defaultCity }
                    ),
                    CreateCalendarEventTool(calendarClient),
                    GetCalendarEventsTool(calendarClient),
                    SaveClassScheduleTool(scheduleRepository, reminderScheduler),
                    GetClassScheduleTool(scheduleRepository),
                    ToggleScheduleRemindersTool(scheduleRepository, reminderScheduler),
                    ScheduleNotificationTool(reminderScheduler)
                )
            )

            return AssistantRunner(
                noteRepository = noteRepository,
                toolRegistry = toolRegistry,
                geminiClient = geminiClient,
                openAiClient = openAiClient,
                providerSelector = { appConfig.selectedProvider },
                endpointProvider = { provider -> appConfig.resolvedEndpointUrl(provider) },
                apiKeyProvider = { provider -> secureKeyStore.getApiKey(provider) },
                modelProvider = { provider -> appConfig.getModelForProvider(provider) },
                previewWriter = { preview -> appConfig.lastAssistantPreview = preview },
                systemInstructionProvider = {
                    AssistantPrompt.buildSystemInstruction(ZonedDateTime.now(), appConfig.responseLanguage)
                },
                mainDispatcher = { action -> mainHandler.post(action) },
                widgetRefresher = { AssistantWidgetProvider.updateAllWidgets(appContext) },
                appConfigRef = appConfig
            )
        }

        private fun isWifiConnected(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val activeNetwork = cm.activeNetwork ?: return false
            val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
            return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        }
    }
}
