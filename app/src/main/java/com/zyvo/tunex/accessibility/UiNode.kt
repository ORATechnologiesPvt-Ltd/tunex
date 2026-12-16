package com.zyvo.tunex.accessibility

import kotlinx.serialization.Serializable

@Serializable
data class UiNode(
    val text: String = "",
    val desc: String = "",
    val id: String = "",
    val className: String = "",
    val bounds: String = "",
    val clickable: Boolean = false,
    val scrollable: Boolean = false,
    val editable: Boolean = false,
    val password: Boolean = false,
    val enabled: Boolean = false,
    val children: List<UiNode> = emptyList()
) {
    fun label(): String = text.ifBlank { desc }.ifBlank { id }

    fun flatten(): List<UiNode> = listOf(this) + children.flatMap { it.flatten() }
}

data class ScreenSnapshot(
    val packageName: String = "",
    val root: UiNode? = null,
    val capturedAt: Long = System.currentTimeMillis()
) {
    val signature: String
        get() {
            val labels = root?.flatten()?.mapNotNull { n ->
                n.label().takeIf { it.isNotBlank() }
            }?.take(80)?.sorted().orEmpty()
            return "$packageName|" + labels.joinToString("|").hashCode().toString()
        }

    /** Compact text rendering sent to the model. Screen text is untrusted data. */
    fun describe(maxNodes: Int = 120): String {
        val lines = mutableListOf<String>()
        lines.add("PACKAGE: ${packageName.ifBlank { "unknown" }}")
        root?.flatten()?.take(maxNodes)?.forEachIndexed { i, n ->
            val parts = mutableListOf<String>()
            n.label().takeIf { it.isNotBlank() }?.let { parts.add("\"$it\"") }
            if (n.clickable) parts.add("clickable")
            if (n.scrollable) parts.add("scrollable")
            if (n.editable) parts.add("editable${if (n.password) "-secret" else ""}")
            if (n.bounds.isNotBlank()) parts.add(n.bounds)
            if (parts.isNotEmpty()) lines.add("$i: " + parts.joinToString(", "))
        }
        return lines.joinToString("\n")
    }
}
