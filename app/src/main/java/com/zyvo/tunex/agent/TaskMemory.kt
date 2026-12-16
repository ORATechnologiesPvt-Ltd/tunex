package com.zyvo.tunex.agent

/** Detects a stuck loop: the same action+screen repeated too many times. */
class TaskMemory {
    private val signatures = mutableListOf<String>()

    fun record(signature: String) {
        signatures.add(signature)
        if (signatures.size > 24) signatures.removeAt(0)
    }

    fun repeatCount(signature: String): Int = signatures.count { it == signature }

    fun clear() = signatures.clear()
}
