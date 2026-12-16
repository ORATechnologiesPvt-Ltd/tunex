package com.zyvo.tunex.actions

import android.content.Intent
import android.net.Uri
import com.zyvo.tunex.accessibility.TuneXAccessibilityService
import com.zyvo.tunex.ai.AgentAction
import com.zyvo.tunex.core.Outcome
import com.zyvo.tunex.security.SafetyPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data class ActionResult(
    val ok: Boolean,
    val message: String,
    val beforeSignature: String = "",
    val afterSignature: String = "",
    val screenChanged: Boolean = false
)

/** Validates, guards and executes one structured action, then records the screen delta. */
class ActionDispatcher(private val context: android.content.Context) {

    suspend fun execute(action: AgentAction): ActionResult = withContext(Dispatchers.Main.immediate) {
        val before = TuneXAccessibilityService.instance?.snapshot()?.getOrNull()?.signature.orEmpty()
        val outcome: Outcome<String> = when (action.type.lowercase()) {
            "inspect", "verify" -> Outcome.Success("Screen inspected")
            "tap_text" -> TuneXAccessibilityService.instance?.clickText(action.text)
                ?: Outcome.Failure("Accessibility service is not enabled")
            "tap_xy" -> TuneXAccessibilityService.instance?.tapAt(action.x, action.y)
                ?: Outcome.Failure("Accessibility service is not enabled")
            "scroll" -> TuneXAccessibilityService.instance?.scroll(action.direction)
                ?: Outcome.Failure("Accessibility service is not enabled")
            "type" -> {
                if (SafetyPolicy.isSecretLike(action.text)) {
                    Outcome.Failure("Refusing to enter password, PIN, OTP or card data")
                } else {
                    TuneXAccessibilityService.instance?.typeText(action.text)
                        ?: Outcome.Failure("Accessibility service is not enabled")
                }
            }
            "key" -> TuneXAccessibilityService.instance?.press(action.key)
                ?: Outcome.Failure("Accessibility service is not enabled")
            "open_app" -> openApp(action.packageName)
            "open_url" -> openUrl(action.url)
            "wait" -> {
                delay(action.ms.coerceIn(0, 3000))
                Outcome.Success("Waited ${action.ms.coerceIn(0, 3000)} ms")
            }
            else -> Outcome.Failure("Unsupported action: ${action.type}")
        }

        delay(320)
        val after = TuneXAccessibilityService.instance?.snapshot()?.getOrNull()?.signature.orEmpty()
        ActionResult(
            ok = outcome is Outcome.Success,
            message = outcome.messageOrNull() ?: "Action failed",
            beforeSignature = before,
            afterSignature = after,
            screenChanged = before != after
        )
    }

    private fun openApp(pkg: String): Outcome<String> {
        if (pkg.isBlank()) return Outcome.Failure("No package specified")
        if (SafetyPolicy.isForbiddenPackage(pkg)) {
            return Outcome.Failure("Blocked by safety policy: $pkg")
        }
        return try {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                ?: return Outcome.Failure("App is not installed: $pkg")
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            Outcome.Success("Opened $pkg")
        } catch (t: Throwable) {
            Outcome.Failure("Could not open app: ${t.message ?: t::class.java.simpleName}")
        }
    }

    private fun openUrl(url: String): Outcome<String> {
        val uri = runCatching { Uri.parse(url) }.getOrNull()
            ?: return Outcome.Failure("Invalid URL")
        if (uri.scheme !in setOf("http", "https")) return Outcome.Failure("Only http(s) URLs are allowed")
        val host = uri.host?.lowercase().orEmpty()
        if (SafetyPolicy.isForbiddenPackage(host) || SafetyPolicy.isSecretLike(host)) {
            return Outcome.Failure("Blocked by safety policy: $host")
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) == null) {
                return Outcome.Failure("No app can open this URL")
            }
            context.startActivity(intent)
            Outcome.Success("Opened $host")
        } catch (t: Throwable) {
            Outcome.Failure("Could not open URL: ${t.message ?: t::class.java.simpleName}")
        }
    }
}
