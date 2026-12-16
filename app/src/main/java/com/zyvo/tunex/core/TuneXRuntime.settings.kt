package com.zyvo.tunex.core

import android.content.Context
import android.content.SharedPreferences
import com.zyvo.tunex.ai.AiProvider
import com.zyvo.tunex.ai.OpenAiCompatibleProvider
import com.zyvo.tunex.ai.ProviderCatalog
import com.zyvo.tunex.actions.ActionDispatcher
import com.zyvo.tunex.agent.AgentEngine
import com.zyvo.tunex.agent.ApprovalManager
import com.zyvo.tunex.database.TuneXDatabase
import com.zyvo.tunex.security.SecurePrefs
import com.zyvo.tunex.vision.ScreenCapture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AiSettings(
    val providerId: String = "openai",
    val baseUrl: String = ProviderCatalog.presets.first().baseUrl,
    val model: String = ProviderCatalog.presets.first().exampleModel,
    val useVision: Boolean = true,
    val hasKey: Boolean = false,
    val voiceEnabled: Boolean = true,
    val speakResults: Boolean = true
)

/** Single in-process owner of agent state and services. UI and local server both use it. */
object TuneXRuntime {
    private lateinit var app: Context
    private lateinit var prefs: SharedPreferences

    private val _settings = MutableStateFlow(AiSettings())
    val settings: StateFlow<AiSettings> = _settings

    private val _snapshot = MutableStateFlow(AgentSnapshot())
    val snapshot: StateFlow<AgentSnapshot> = _snapshot

    private val _serverRunning = MutableStateFlow(false)
    val serverRunning: StateFlow<Boolean> = _serverRunning

    private val _captureConsent = MutableStateFlow(false)
    val captureConsent: StateFlow<Boolean> = _captureConsent

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val approvals = ApprovalManager()

    val db: TuneXDatabase by lazy { TuneXDatabase(app) }
    val capture: ScreenCapture by lazy { ScreenCapture(app) }
    val dispatcher: ActionDispatcher by lazy { ActionDispatcher(app) }
    val engine: AgentEngine by lazy { AgentEngine(this) }

    fun init(context: Context) {
        app = context.applicationContext
        prefs = app.getSharedPreferences("tunex_settings", Context.MODE_PRIVATE)
        val preset = ProviderCatalog.byId(prefs.getString("provider_id", "openai") ?: "openai")
        _settings.value = AiSettings(
            providerId = preset.id,
            baseUrl = prefs.getString("base_url", preset.baseUrl) ?: preset.baseUrl,
            model = prefs.getString("model", preset.exampleModel) ?: preset.exampleModel,
            useVision = prefs.getBoolean("use_vision", preset.vision),
            hasKey = !SecurePrefs.get(app, "api_key").isNullOrBlank(),
            voiceEnabled = prefs.getBoolean("voice_enabled", true),
            speakResults = prefs.getBoolean("speak_results", true)
        )
    }

    fun provider(): AiProvider {
        val s = _settings.value
        return OpenAiCompatibleProvider(
            baseUrl = s.baseUrl,
            model = s.model,
            apiKey = SecurePrefs.get(app, "api_key").orEmpty(),
            useVision = s.useVision,
            label = ProviderCatalog.byId(s.providerId).label
        )
    }

    fun saveSettings(
        providerId: String,
        baseUrl: String,
        model: String,
        useVision: Boolean,
        apiKey: String?,
        voiceEnabled: Boolean,
        speakResults: Boolean
    ) {
        prefs.edit()
            .putString("provider_id", providerId)
            .putString("base_url", baseUrl.trim())
            .putString("model", model.trim())
            .putBoolean("use_vision", useVision)
            .putBoolean("voice_enabled", voiceEnabled)
            .putBoolean("speak_results", speakResults)
            .apply()
        if (apiKey != null) {
            if (apiKey.isBlank()) SecurePrefs.remove(app, "api_key")
            else SecurePrefs.put(app, "api_key", apiKey.trim())
        }
        _settings.update {
            it.copy(
                providerId = providerId, baseUrl = baseUrl.trim(), model = model.trim(),
                useVision = useVision,
                hasKey = !SecurePrefs.get(app, "api_key").isNullOrBlank(),
                voiceEnabled = voiceEnabled, speakResults = speakResults
            )
        }
    }

    fun setServerRunning(running: Boolean) {
        _serverRunning.value = running
    }

    fun setCaptureConsent(granted: Boolean) {
        _captureConsent.value = granted
    }

    fun emit(state: AgentState, message: String, kind: AgentEvent.Kind = AgentEvent.Kind.INFO) {
        _snapshot.update { s ->
            s.copy(
                state = state,
                statusText = message,
                events = (s.events + AgentEvent(state = state, message = message, kind = kind))
                    .takeLast(60)
            )
        }
    }

    fun beginTask(instruction: String) {
        _snapshot.update {
            it.copy(
                currentTask = instruction, currentStep = null, stepCount = 0,
                events = emptyList(), approval = null, error = null,
                lastVerification = null, state = AgentState.OBSERVING, statusText = "Starting task"
            )
        }
    }

    fun setCurrentStep(step: String) = _snapshot.update { it.copy(currentStep = step) }

    fun setCounts(step: Int, max: Int) = _snapshot.update { it.copy(stepCount = step, maxSteps = max) }

    fun setVerification(text: String) = _snapshot.update { it.copy(lastVerification = text) }

    fun setApproval(request: ApprovalRequest?) = _snapshot.update { it.copy(approval = request) }

    fun finishUi(message: String, success: Boolean, state: AgentState) {
        _snapshot.update {
            it.copy(
                state = state, statusText = message, currentStep = null, approval = null,
                error = if (success) null else message
            )
        }
    }

    fun log(role: String, content: String) {
        scope.launch(Dispatchers.IO) { db.addMessage(role, content) }
    }

    fun clearHistory() {
        engine.cancel()
        scope.launch(Dispatchers.IO) { db.clearHistory() }
        _snapshot.value = AgentSnapshot()
    }
}
