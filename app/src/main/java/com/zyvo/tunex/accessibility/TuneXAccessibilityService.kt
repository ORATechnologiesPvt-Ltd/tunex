package com.zyvo.tunex.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.zyvo.tunex.core.Outcome
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Public-API screen reading and interaction. No root, no hidden APIs, no shell. */
class TuneXAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: TuneXAccessibilityService? = null
            private set

        fun isEnabled(context: Context): Boolean {
            return try {
                val flat = Settings.Secure.getString(
                    context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false
                val cmp = ComponentName(context, TuneXAccessibilityService::class.java).flattenToString()
                flat.split(':').any { it.equals(cmp, ignoreCase = true) }
            } catch (_: Throwable) {
                false
            }
        }
    }

    override fun onServiceConnected() {
        instance = this
        super.onServiceConnected()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() {
        instance = null
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun snapshot(): Outcome<ScreenSnapshot> {
        val s = instance ?: return Outcome.Failure("Accessibility service is not enabled")
        return try {
            val root = s.rootInActiveWindow
            val count = intArrayOf(0)
            val tree = dump(root, 0, count)
            Outcome.Success(
                ScreenSnapshot(
                    packageName = root?.packageName?.toString().orEmpty(),
                    root = tree
                )
            )
        } catch (t: Throwable) {
            Outcome.Failure(t.message ?: t::class.java.simpleName, t)
        }
    }

    fun currentPackage(): String =
        instance?.rootInActiveWindow?.packageName?.toString().orEmpty()

    private fun dump(node: AccessibilityNodeInfo?, depth: Int, count: IntArray): UiNode? {
        if (node == null || depth > 14 || count[0] >= 240) return null
        count[0]++
        val rect = Rect()
        node.getBoundsInScreen(rect)
        val kids = mutableListOf<UiNode>()
        for (i in 0 until node.childCount) {
            val child = try { node.getChild(i) } catch (_: Throwable) { null }
            dump(child, depth + 1, count)?.let { kids.add(it) }
        }
        return UiNode(
            text = node.text?.toString().orEmpty().take(160),
            desc = node.contentDescription?.toString().orEmpty().take(160),
            id = node.viewIdResourceName.orEmpty().take(160),
            className = node.className?.toString().orEmpty().take(120),
            bounds = "${rect.left},${rect.top},${rect.right},${rect.bottom}",
            clickable = node.isClickable,
            scrollable = node.isScrollable,
            editable = node.isEditable,
            password = node.isPassword,
            enabled = node.isEnabled,
            children = kids
        )
    }

    private fun allNodes(): List<Pair<AccessibilityNodeInfo, UiNode>> {
        val out = mutableListOf<Pair<AccessibilityNodeInfo, UiNode>>()
        val root = instance?.rootInActiveWindow ?: return out
        walk(root, 0, intArrayOf(0), out)
        return out
    }

    private fun walk(
        node: AccessibilityNodeInfo?, depth: Int, count: IntArray,
        out: MutableList<Pair<AccessibilityNodeInfo, UiNode>>
    ) {
        if (node == null || depth > 14 || count[0] >= 240) return
        count[0]++
        out.add(node to UiNode(
            text = node.text?.toString().orEmpty(),
            desc = node.contentDescription?.toString().orEmpty()
        ))
        for (i in 0 until node.childCount) {
            walk(try { node.getChild(i) } catch (_: Throwable) { null }, depth + 1, count, out)
        }
    }

    fun clickText(query: String): Outcome<String> {
        val s = instance ?: return Outcome.Failure("Accessibility service is not enabled")
        if (query.isBlank()) return Outcome.Failure("Empty element text")
        val nodes = allNodes()
        val q = query.trim()
        val candidates = nodes.filter { (_, ui) ->
            val label = ui.text.ifBlank { ui.desc }
            label.equals(q, ignoreCase = true) ||
                (label.length > 2 && label.contains(q, ignoreCase = true))
        }
        val exact = candidates.filter { (_, ui) ->
            (ui.text.ifBlank { ui.desc }).equals(q, ignoreCase = true)
        }
        val pool = (exact + candidates).distinctBy { it.first }
        for ((node, ui) in pool) {
            val target = clickableAncestor(node)
            if (target != null && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return Outcome.Success("Tapped \"${ui.text.ifBlank { ui.desc }}\"")
            }
        }
        return Outcome.Failure("No clickable element matching \"$q\"")
    }

    private fun clickableAncestor(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        var cur = node
        var hops = 0
        while (cur != null && hops < 6) {
            if (cur.isClickable && cur.isEnabled) return cur
            cur = cur.parent
            hops++
        }
        return null
    }

    fun tapAt(xNorm: Int, yNorm: Int): Outcome<String> {
        if (instance == null) return Outcome.Failure("Accessibility service is not enabled")
        val dm = resources.displayMetrics
        val x = (xNorm.coerceIn(0, 1000) * dm.widthPixels / 1000f).coerceAtLeast(1f)
        val y = (yNorm.coerceIn(0, 1000) * dm.heightPixels / 1000f).coerceAtLeast(1f)
        val path = Path().apply { moveTo(x, y); lineTo(x + 1f, y + 1f) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 70)).build()
        return dispatch(gesture, "Tapped at $xNorm,$yNorm")
    }

    fun scroll(direction: String): Outcome<String> {
        val s = instance ?: return Outcome.Failure("Accessibility service is not enabled")
        val forward = !direction.equals("up", ignoreCase = true)
        val scrollables = allNodes().map { it.first }.filter { n ->
            n.isScrollable && (if (forward) {
                n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            } else {
                n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            })
        }
        if (scrollables.isNotEmpty()) {
            return Outcome.Success("Scrolled ${if (forward) "down" else "up"}")
        }
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val startY = if (forward) dm.heightPixels * 0.82f else dm.heightPixels * 0.2f
        val endY = if (forward) dm.heightPixels * 0.2f else dm.heightPixels * 0.82f
        val path = Path().apply { moveTo(cx, startY); lineTo(cx, endY) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 320)).build()
        return dispatch(gesture, "Scrolled ${if (forward) "down" else "up"}")
    }

    fun typeText(text: String): Outcome<String> {
        val s = instance ?: return Outcome.Failure("Accessibility service is not enabled")
        if (text.isBlank()) return Outcome.Failure("Empty text")
        val nodes = allNodes().map { it.first }
        val focused = nodes.firstOrNull { it.isFocused && it.isEditable }
        val target = focused ?: nodes.firstOrNull { it.isEditable && !it.isPassword }
        if (target == null) return Outcome.Failure("No editable text field is available")
        if (target.isPassword) return Outcome.Failure("Refusing to type into a secret field")
        val args = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text
            )
        }
        return if (target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            Outcome.Success("Entered text")
        } else Outcome.Failure("The text field rejected input")
    }

    fun press(key: String): Outcome<String> {
        if (instance == null) return Outcome.Failure("Accessibility service is not enabled")
        val action = when (key.lowercase()) {
            "back" -> AccessibilityService.GLOBAL_ACTION_BACK
            "home" -> AccessibilityService.GLOBAL_ACTION_HOME
            "recents" -> AccessibilityService.GLOBAL_ACTION_RECENTS
            else -> return Outcome.Failure("Unsupported key: $key")
        }
        return if (s().performGlobalAction(action)) Outcome.Success("Pressed $key")
        else Outcome.Failure("Key $key was not delivered")
    }

    private fun s(): AccessibilityService = instance!!

    private fun dispatch(gesture: GestureDescription, okMessage: String): Outcome<String> {
        val latch = CountDownLatch(1)
        var ok = false
        var err = ""
        dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                ok = true; latch.countDown()
            }
            override fun onCancelled(gestureDescription: GestureDescription?) {
                err = "Gesture cancelled"; latch.countDown()
            }
        }, null)
        return if (latch.await(2, TimeUnit.SECONDS) && ok) Outcome.Success(okMessage)
        else Outcome.Failure(err.ifBlank { "Gesture timed out" })
    }
}
