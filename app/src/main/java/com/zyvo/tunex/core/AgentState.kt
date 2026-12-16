package com.zyvo.tunex.core

import kotlinx.serialization.Serializable

/** Public agent states, mirrored in the UI and over the local WebSocket. */
@Serializable
enum class AgentState {
    STANDBY, LISTENING, THINKING, OBSERVING, EXECUTING, VERIFYING,
    SPEAKING, WAITING_FOR_APPROVAL, COMPLETED, ERROR
}

@Serializable
data class AgentEvent(
    val time: Long = System.currentTimeMillis(),
    val state: AgentState,
    val message: String,
    val kind: Kind = Kind.INFO
) {
    @Serializable
    enum class Kind { INFO, ACTION, VERIFY, APPROVAL, ERROR, SUCCESS }
}

@Serializable
data class ApprovalRequest(
    val id: String,
    val title: String,
    val detail: String,
    val actionType: String
)

@Serializable
data class AgentSnapshot(
    val state: AgentState = AgentState.STANDBY,
    val currentTask: String? = null,
    val currentStep: String? = null,
    val statusText: String = "Ready",
    val stepCount: Int = 0,
    val maxSteps: Int = 30,
    val events: List<AgentEvent> = emptyList(),
    val approval: ApprovalRequest? = null,
    val lastVerification: String? = null,
    val error: String? = null
)
