package com.zyvo.tunex.agent

import com.zyvo.tunex.core.ApprovalRequest
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** Human-in-the-loop gate. The agent suspends until the user answers. */
class ApprovalManager {
    @Volatile
    private var pending: ApprovalRequest? = null
    @Volatile
    private var continuation: Continuation<Boolean>? = null

    suspend fun request(request: ApprovalRequest): Boolean = suspendCancellableCoroutine { cont ->
        pending = request
        continuation = cont
        cont.invokeOnCancellation { clear() }
    }

    /** True when the user approved, false when rejected or cancelled. */
    fun answer(approved: Boolean): Boolean {
        val c = continuation ?: return false
        clear()
        c.resume(approved)
        return approved
    }

    fun cancel() {
        answer(false)
    }

    fun current(): ApprovalRequest? = pending

    private fun clear() {
        continuation = null
        pending = null
    }
}
