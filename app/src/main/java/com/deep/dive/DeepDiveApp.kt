package com.deep.dive

import android.app.Application
import com.deep.dive.agent.AgentSessionManager
import com.deep.dive.agent.TaskSessionManager
import com.deep.dive.ai.AIProviderManager
import com.deep.dive.ai.SecureKeyStore
import com.deep.dive.automation.ActionPlanner
import com.deep.dive.automation.AppResolver
import com.deep.dive.automation.ScreenObservationManager
import com.deep.dive.automation.TaskExecutor
import com.deep.dive.core.AppPreferences
import com.deep.dive.data.local.AppDatabase
import com.deep.dive.data.repository.RoomHistoryRepository
import com.deep.dive.domain.agent.FoundationCommandProcessor
import com.deep.dive.domain.repository.HistoryRepository
import com.deep.dive.voice.SpeechRecognizerManager
import com.deep.dive.voice.TextToSpeechManager

/**
 * Application class wiring DEEP-DIVE V1 services, AI providers, automation, and persistence.
 */
class DeepDiveApp : Application() {

    lateinit var preferences: AppPreferences
        private set

    lateinit var secureKeyStore: SecureKeyStore
        private set

    lateinit var aiProviderManager: AIProviderManager
        private set

    lateinit var historyRepository: HistoryRepository
        private set

    lateinit var sessionManager: AgentSessionManager
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        secureKeyStore = SecureKeyStore(this)
        aiProviderManager = AIProviderManager(secureKeyStore)

        val database = AppDatabase.getInstance(this)
        historyRepository = RoomHistoryRepository(database.commandHistoryDao())

        val appResolver = AppResolver(this)
        val screenObserver = ScreenObservationManager(this)
        val actionPlanner = ActionPlanner(aiProviderManager)
        val taskExecutor = TaskExecutor(appResolver, screenObserver)
        val taskSessionManager = TaskSessionManager(actionPlanner, taskExecutor, screenObserver)

        val speechManager = SpeechRecognizerManager(this)
        val ttsManager = TextToSpeechManager(this)

        sessionManager = AgentSessionManager(
            speechEngine = speechManager,
            ttsEngine = ttsManager,
            commandProcessor = FoundationCommandProcessor(),
            historyRepository = historyRepository,
            taskSessionManager = taskSessionManager
        )
    }

    override fun onTerminate() {
        sessionManager.release()
        super.onTerminate()
    }
}
