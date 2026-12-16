package com.zyvo.tunex.server

import com.zyvo.tunex.actions.ActionResult
import com.zyvo.tunex.ai.AgentAction
import com.zyvo.tunex.core.AgentSnapshot
import com.zyvo.tunex.core.TuneXRuntime
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.engine.stop
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.send
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit

@Serializable data class TaskRequest(val instruction: String = "")
@Serializable data class ApprovalAnswer(val approved: Boolean = false)
@Serializable data class OkResponse(val ok: Boolean = true, val message: String = "")

/**
 * Embedded Ktor server, bound ONLY to loopback. It is a local control plane for
 * the app/modules — not a cloud backend and not exposed to the LAN.
 */
object LocalServer {
    const val PORT = 8787
    const val HOST = "127.0.0.1"

    private val json = Json { ignoreUnknownKeys = true }
    private var engine: ApplicationEngine? = null

    fun start(): Boolean {
        if (engine != null) return true
        return try {
            engine = embeddedServer(CIO, port = PORT, host = HOST) {
                install(ContentNegotiation) { json(json) }
                install(WebSockets)
                routing {
                    get("/") {
                        call.respond(mapOf("app" to "TUNEX", "loopback" to "$HOST:$PORT"))
                    }
                    get("/health") {
                        call.respond(mapOf("status" to "ok", "running" to TuneXRuntime.engine.isRunning))
                    }
                    get("/status") {
                        call.respond(TuneXRuntime.snapshot.value)
                    }
                    post("/task") {
                        val req = call.receive<TaskRequest>()
                        if (req.instruction.isBlank()) {
                            call.respond(HttpStatusCode.BadRequest, OkResponse(false, "instruction is empty"))
                            return@post
                        }
                        TuneXRuntime.engine.start(req.instruction)
                        call.respond(OkResponse(message = "Task started"))
                    }
                    post("/cancel") {
                        TuneXRuntime.engine.cancel()
                        call.respond(OkResponse(message = "Cancellation requested"))
                    }
                    get("/approval") {
                        val a = TuneXRuntime.approvals.current()
                        call.respond(
                            mapOf(
                                "pending" to (a != null),
                                "id" to (a?.id ?: ""),
                                "title" to (a?.title ?: ""),
                                "detail" to (a?.detail ?: "")
                            )
                        )
                    }
                    post("/approval") {
                        val answer = call.receive<ApprovalAnswer>()
                        val applied = TuneXRuntime.approvals.answer(answer.approved)
                        call.respond(OkResponse(applied, if (applied) "Answer recorded" else "No pending approval"))
                    }
                    get("/screen") {
                        val accessibility = com.zyvo.tunex.accessibility.TuneXAccessibilityService.instance
                            ?.snapshot()?.getOrNull()
                        call.respond(
                            mapOf(
                                "package" to (accessibility?.packageName ?: ""),
                                "accessible" to (accessibility != null),
                                "visual" to !TuneXRuntime.capture.isStale(),
                                "description" to (accessibility?.describe() ?: "unavailable").take(6000)
                            )
                        )
                    }
                    post("/action") {
                        val action = call.receive<AgentAction>()
                        val result = withContext(Dispatchers.Main) { TuneXRuntime.dispatcher.execute(action) }
                        call.respond(result)
                    }
                    webSocket("/events") {
                        send(json.encodeToString(AgentSnapshot.serializer(), TuneXRuntime.snapshot.value))
                        TuneXRuntime.snapshot.distinctUntilChanged().collect { snap ->
                            send(json.encodeToString(AgentSnapshot.serializer(), snap))
                        }
                    }
                }
            }.also { it.start(wait = false) }
            TuneXRuntime.setServerRunning(true)
            true
        } catch (t: Throwable) {
            TuneXRuntime.setServerRunning(false)
            false
        }
    }

    fun stop() {
        try {
            engine?.stop(1, 2, TimeUnit.SECONDS)
        } catch (_: Throwable) {
        }
        engine = null
        TuneXRuntime.setServerRunning(false)
    }

    fun isRunning(): Boolean = engine != null
}
