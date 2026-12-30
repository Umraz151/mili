package com.mili.app.live

import android.content.Context
import android.util.Base64
import android.util.Log
import com.mili.app.MiliPrefs
import com.mili.app.agent.MiliAccessibility
import com.mili.app.agent.ToolRunner
import com.mili.app.core.Phase
import com.mili.app.core.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * One live voice session with Gemini Live over the BidiGenerateContent WebSocket.
 * Model: models/gemini-live-1, key straight from Google AI Studio.
 */
class LiveSession(
    private val context: Context,
    private val prefs: MiliPrefs
) {

    private val client = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var socket: WebSocket? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audio = AudioEngine()
    private val runner = ToolRunner(context) { frame -> sendFrame(frame) }

    @Volatile
    private var ready = false

    @Volatile
    private var stopped = false

    var onReady: (() -> Unit)? = null
    var onEnded: ((String) -> Unit)? = null

    fun start() {
        val key = prefs.apiKey.trim()
        if (key.isEmpty()) {
            SessionState.notice.value = "Add your Google AI Studio key first."
            SessionState.phase.value = Phase.ERROR
            return
        }
        stopped = false
        SessionState.phase.value = Phase.CONNECTING
        SessionState.clearSteps()

        val url = "wss://generativelanguage.googleapis.com/ws/" +
            "google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$key"
        val request = Request.Builder().url(url).build()
        socket = client.newWebSocket(request, listener)
        audio.onMic = { bytes -> sendAudio(bytes) }
    }

    fun stop(reason: String = "Stopped") {
        stopped = true
        ready = false
        audio.stop()
        try {
            socket?.close(1000, "bye")
        } catch (t: Throwable) {
        }
        socket = null
        SessionState.phase.value = Phase.IDLE
        onEnded?.invoke(reason)
    }

    fun interrupt() {
        audio.interrupt()
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            webSocket.send(setupMessage().toString())
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            try {
                handle(text)
            } catch (t: Throwable) {
                Log.w("Mili", "bad frame", t)
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (stopped) return
            ready = false
            audio.stop()
            SessionState.phase.value = Phase.ERROR
            val detail = response?.let { " (HTTP ${it.code})" } ?: ""
            val message = when {
                t.message?.contains("401", true) == true -> "Google rejected the key. Check it in Settings."
                t.message?.contains("403", true) == true -> "This key cannot use the Live model. Check it in Google AI Studio."
                else -> "Connection lost: ${t.message ?: "unknown"}$detail"
            }
            SessionState.notice.value = message
            onEnded?.invoke(message)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (stopped) return
            ready = false
            audio.stop()
            SessionState.phase.value = Phase.IDLE
            onEnded?.invoke(reason.ifBlank { "Session closed" })
        }
    }

    private fun handle(text: String) {
        val obj = JSONObject(text)

        if (obj.has("setupComplete")) {
            ready = true
            val started = audio.start()
            SessionState.phase.value = Phase.LISTENING
            if (!started) {
                SessionState.notice.value = "Microphone is busy. Close any call and try again."
            }
            onReady?.invoke()
            return
        }

        obj.optJSONObject("serverContent")?.let { sc ->
            if (sc.optBoolean("interrupted")) audio.interrupt()

            sc.optJSONObject("inputTranscription")?.optString("text")?.let { t ->
                if (t.isNotEmpty()) {
                    SessionState.youSaid.value = (SessionState.youSaid.value + t).takeLast(400)
                    SessionState.phase.value = Phase.THINKING
                }
            }
            sc.optJSONObject("outputTranscription")?.optString("text")?.let { t ->
                if (t.isNotEmpty()) {
                    SessionState.miliSays.value = (SessionState.miliSays.value + t).takeLast(600)
                    if (SessionState.phase.value != Phase.ACTING) SessionState.phase.value = Phase.SPEAKING
                }
            }
            sc.optJSONObject("modelTurn")?.optJSONArray("parts")?.let { parts ->
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    part.optJSONObject("inlineData")?.optString("data")?.let { data ->
                        if (data.isNotEmpty()) {
                            if (prefs.spokenReplies) audio.play(Base64.decode(data, Base64.DEFAULT))
                            if (SessionState.phase.value != Phase.ACTING) {
                                SessionState.phase.value = Phase.SPEAKING
                            }
                        }
                    }
                }
            }
            if (sc.optBoolean("turnComplete")) {
                if (SessionState.phase.value != Phase.ACTING) SessionState.phase.value = Phase.LISTENING
            }
        }

        obj.optJSONObject("toolCall")?.let { call -> handleToolCall(call) }

        obj.optJSONObject("goAway")?.let {
            SessionState.notice.value = "The session is about to time out. Say Mili again to continue."
        }
    }

    private fun handleToolCall(call: JSONObject) {
        val calls = call.optJSONArray("functionCalls") ?: return
        scope.launch {
            val responses = JSONArray()
            for (i in 0 until calls.length()) {
                val c = calls.optJSONObject(i) ?: continue
                val name = c.optString("name")
                val id = c.optString("id")
                val args = c.optJSONObject("args") ?: JSONObject()
                if (SessionState.phase.value != Phase.ACTING) {
                    SessionState.phase.value = Phase.ACTING
                }
                val result = runner.run(name, args)
                responses.put(
                    JSONObject()
                        .put("id", id)
                        .put("name", name)
                        .put("response", result)
                )
            }
            val payload = JSONObject().put(
                "toolResponse",
                JSONObject().put("functionResponses", responses)
            )
            socket?.send(payload.toString())
            if (SessionState.phase.value == Phase.ACTING) {
                SessionState.phase.value = Phase.LISTENING
            }
        }
    }

    private fun sendAudio(bytes: ByteArray) {
        if (!ready) return
        val payload = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "audio",
                JSONObject()
                    .put("mimeType", "audio/pcm;rate=16000")
                    .put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
            )
        )
        socket?.send(payload.toString())
    }

    private fun sendFrame(jpeg: ByteArray) {
        if (!ready) return
        val payload = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "video",
                JSONObject()
                    .put("mimeType", "image/jpeg")
                    .put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP))
            )
        )
        socket?.send(payload.toString())
    }

    private fun setupMessage(): JSONObject {
        val language = prefs.language
        val system = """
            You are Mili, a voice assistant living on this Android phone. The person's name is Mohammed.
            You can hear him, you can see his screen, and you can operate the phone for him.
            Speak first, act second, and keep spoken answers short - one or two sentences, like a person talking.
            Reply in $language. If he speaks Hinglish, answer in Hinglish.
            Before you touch anything on screen, call read_screen to see what is really there.
            After each action, call read_screen again to check it worked.
            If the accessibility service is off, say so plainly and ask him to turn on Mili screen control.
            Never tap anything that sends, posts, pays, deletes or calls without him saying yes first.
            If he says stop, stop immediately and confirm you stopped.
            Do not invent what is on screen. If read_screen shows nothing useful, say you cannot see it.
        """.trimIndent()

        val functions = JSONArray()
        functions.put(
            fn(
                "read_screen",
                "Read the current screen and return a numbered list of everything on it. Always call this before acting.",
                null
            )
        )
        functions.put(
            fn(
                "look_at_screen",
                "Take a picture of the current screen and look at it. Use when text alone is not enough, for images or layout.",
                null
            )
        )
        functions.put(
            fn(
                "tap",
                "Tap the element with this index from the last read_screen result.",
                params(mapOf("index" to prop("integer", "Element index from read_screen")), listOf("index"))
            )
        )
        functions.put(
            fn(
                "tap_text",
                "Tap whatever on screen says this text, or contains it. Use when you have not called read_screen.",
                params(mapOf("text" to prop("string", "Visible text of the thing to tap")), listOf("text"))
            )
        )
        functions.put(
            fn(
                "type_text",
                "Type text into a text field on screen.",
                params(
                    mapOf(
                        "index" to prop("integer", "Element index of the text field"),
                        "text" to prop("string", "Text to type")
                    ),
                    listOf("index", "text")
                )
            )
        )
        functions.put(
            fn(
                "scroll",
                "Scroll the current screen up or down.",
                params(
                    mapOf("direction" to enumProp(listOf("up", "down"))),
                    listOf("direction")
                )
            )
        )
        functions.put(fn("press_back", "Go back one screen.", null))
        functions.put(fn("press_home", "Go to the phone home screen.", null))
        functions.put(
            fn(
                "open_app",
                "Open an app by its name as it appears on the phone.",
                params(mapOf("name" to prop("string", "App name, for example WhatsApp")), listOf("name"))
            )
        )
        functions.put(
            fn(
                "wait",
                "Wait a moment for a screen to load.",
                params(mapOf("seconds" to prop("number", "Seconds to wait, 0.2 to 10")), listOf("seconds"))
            )
        )
        functions.put(
            fn(
                "done",
                "Call this when the task is finished and say in one line what you did.",
                params(mapOf("summary" to prop("string", "One line summary")), listOf("summary"))
            )
        )

        val generationConfig = JSONObject()
            .put("responseModalities", JSONArray().put("AUDIO"))
            .put(
                "speechConfig",
                JSONObject().put(
                    "voiceConfig",
                    JSONObject().put(
                        "prebuiltVoiceConfig",
                        JSONObject().put("voiceName", prefs.voice)
                    )
                )
            )

        return JSONObject().put(
            "setup",
            JSONObject()
                .put("model", "models/gemini-live-1")
                .put("generationConfig", generationConfig)
                .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
                .put("tools", JSONArray().put(JSONObject().put("functionDeclarations", functions)))
                .put("inputAudioTranscription", JSONObject())
                .put("outputAudioTranscription", JSONObject())
        )
    }

    private fun fn(name: String, description: String, parameters: JSONObject?): JSONObject {
        val o = JSONObject()
            .put("name", name)
            .put("description", description)
            .put("behavior", "BLOCKING")
        if (parameters != null) o.put("parameters", parameters)
        return o
    }

    private fun prop(type: String, description: String): JSONObject =
        JSONObject().put("type", type.uppercase()).put("description", description)

    private fun enumProp(values: List<String>): JSONObject =
        JSONObject()
            .put("type", "STRING")
            .put("enum", JSONArray(values))

    private fun params(properties: Map<String, JSONObject>, required: List<String>): JSONObject {
        val props = JSONObject()
        properties.forEach { (k, v) -> props.put(k, v) }
        return JSONObject()
            .put("type", "OBJECT")
            .put("properties", props)
            .put("required", JSONArray(required))
    }

    val accessibilityOn: Boolean get() = MiliAccessibility.connected

    /** Used by the build's smoke test to check the request we send to Google. */
    fun debugSetupMessage(): JSONObject = setupMessage()
}
