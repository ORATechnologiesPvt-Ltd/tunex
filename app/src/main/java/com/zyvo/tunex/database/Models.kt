package com.zyvo.tunex.database

data class ConversationMessage(
    val id: Long = 0L,
    val role: String,
    val content: String,
    val ts: Long = System.currentTimeMillis()
)

data class TaskRecord(
    val id: Long = 0L,
    val instruction: String,
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long? = null,
    val status: String = "running",
    val steps: Int = 0,
    val summary: String = ""
)

data class StepRecord(
    val id: Long = 0L,
    val taskId: Long,
    val action: String,
    val result: String,
    val verified: Boolean = false,
    val ts: Long = System.currentTimeMillis()
)
