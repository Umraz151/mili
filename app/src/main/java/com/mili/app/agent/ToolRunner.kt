package com.mili.app.agent

import android.content.Context
import android.content.Intent
import android.util.Base64
import com.mili.app.Graph
import com.mili.app.MiliPrefs
import com.mili.app.core.ConfirmGate
import com.mili.app.core.PendingAction
import com.mili.app.core.SessionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Runs the actions the model asks for against the phone.
 * Anything that sends, posts, pays or deletes goes through ConfirmGate first.
 */
class ToolRunner(
    private val context: Context,
    private val sendFrame: (ByteArray) -> Unit
) {

    private val prefs: MiliPrefs get() = Graph.prefs

    private val riskyWords = listOf(
        "send", "post", "publish", "pay", "payment", "buy", "purchase", "order",
        "delete", "remove", "unfollow", "block", "report", "transfer", "confirm",
        "submit", "subscribe", "unsubscribe", "logout", "log out", "sign out",
        "call", "share", "checkout", "place order", "donate", "tip"
    )

    suspend fun run(name: String, args: JSONObject): JSONObject = withContext(Dispatchers.Main) {
        try {
            when (name) {
                "read_screen" -> readScreen()
                "look_at_screen" -> lookAtScreen()
                "tap" -> tap(args.optInt("index", -1))
                "tap_text" -> tapText(args.optString("text", ""))
                "type_text" -> typeText(args.optInt("index", -1), args.optString("text", ""))
                "scroll" -> scroll(args.optString("direction", "down"))
                "press_back" -> simple(MiliAccessibility.back(), "went back")
                "press_home" -> simple(MiliAccessibility.home(), "went to the home screen")
                "open_app" -> openApp(args.optString("name", ""))
                "wait" -> waitFor(args.optDouble("seconds", 1.0))
                "done" -> {
                    SessionState.addStep("Done: " + args.optString("summary", "finished"))
                    ok("finished")
                }
                else -> err("Unknown action: $name")
            }
        } catch (t: Throwable) {
            err(t.message ?: "action failed")
        }
    }

    private fun ok(result: String): JSONObject = JSONObject().put("result", result)

    private fun err(result: String): JSONObject = JSONObject().put("error", result)

    private fun simple(done: Boolean, message: String): JSONObject =
        if (done) ok(message) else err("Could not do that. Accessibility may be off.")

    private fun readScreen(): JSONObject {
        if (!MiliAccessibility.connected) {
            SessionState.screenReading.value = false
            return err("Accessibility service is not running. Ask him to turn on Mili screen control in Settings.")
        }
        SessionState.screenReading.value = true
        val text = MiliAccessibility.describe()
        SessionState.addStep("Read the screen")
        return ok(text)
    }

    private suspend fun lookAtScreen(): JSONObject {
        val jpeg = MiliAccessibility.screenshot()
            ?: return err("Could not take a screenshot on this screen. Use read_screen instead.")
        sendFrame(jpeg)
        SessionState.addStep("Looked at the screen")
        return ok("Screenshot sent to you. It shows the screen as it is right now.")
    }

    private suspend fun tap(index: Int): JSONObject {
        val element = MiliAccessibility.collect().firstOrNull { it.index == index }
            ?: return err("No element with index $index. Call read_screen again.")
        if (needsConfirm(element.label)) {
            val allowed = ConfirmGate.ask(
                PendingAction(
                    title = confirmTitle(element.label),
                    subtitle = MiliAccessibility.currentPackage() ?: "this app",
                    body = "Mili is about to tap \"${element.label}\" for you.",
                    primaryLabel = "Yes, do it"
                )
            )
            if (!allowed) {
                SessionState.addStep("You cancelled \"${element.label}\"", ok = false)
                return ok("He cancelled that action. Do not repeat it.")
            }
        }
        val done = MiliAccessibility.tapElement(element)
        SessionState.addStep(if (done) "Tapped \"${element.label}\"" else "Could not tap \"${element.label}\"", done)
        return if (done) ok("Tapped \"${element.label}\"") else err("Tap did not go through.")
    }

    private suspend fun tapText(text: String): JSONObject {
        val needle = text.trim().lowercase()
        if (needle.isEmpty()) return err("No text given.")
        val element = MiliAccessibility.collect().firstOrNull {
            it.label.lowercase() == needle
        } ?: MiliAccessibility.collect().firstOrNull {
            it.label.lowercase().contains(needle)
        } ?: return err("Nothing on screen says \"$text\". Call read_screen to see what is there.")
        return tap(element.index)
    }

    private fun typeText(index: Int, text: String): JSONObject {
        val element = MiliAccessibility.collect().firstOrNull { it.index == index }
            ?: return err("No element with index $index.")
        val done = MiliAccessibility.typeInto(element, text)
        SessionState.addStep(if (done) "Typed into \"${element.label}\"" else "Could not type there", done)
        return if (done) ok("Typed the text in.") else err("That field did not accept text.")
    }

    private fun scroll(direction: String): JSONObject {
        val forward = direction != "up"
        val done = MiliAccessibility.scroll(forward)
        SessionState.addStep(if (done) "Scrolled $direction" else "Could not scroll", done)
        return if (done) ok("Scrolled $direction.") else err("Nothing scrolled.")
    }

    private fun openApp(name: String): JSONObject {
        val wanted = name.trim().lowercase()
        if (wanted.isEmpty()) return err("No app name given.")
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
        val match = apps.firstOrNull { it.loadLabel(pm).toString().lowercase() == wanted }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase().contains(wanted) }
            ?: return err("No app called \"$name\" on this phone.")
        val label = match.loadLabel(pm).toString()
        val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?: return err("$label has no launch screen.")
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        SessionState.addStep("Opened $label")
        return ok("Opened $label.")
    }

    private suspend fun waitFor(seconds: Double): JSONObject {
        val ms = (seconds.coerceIn(0.2, 10.0) * 1000).toLong()
        delay(ms)
        return ok("Waited ${ms / 1000.0} seconds.")
    }

    private fun needsConfirm(label: String): Boolean {
        if (!prefs.confirmSends) return false
        val lower = label.lowercase()
        return riskyWords.any { lower.contains(it) }
    }

    private fun confirmTitle(label: String): String {
        val lower = label.lowercase()
        return when {
            lower.contains("pay") || lower.contains("buy") || lower.contains("order") ||
                lower.contains("checkout") -> "Pay for this?"
            lower.contains("delete") || lower.contains("remove") -> "Delete this?"
            lower.contains("send") || lower.contains("post") || lower.contains("share") ||
                lower.contains("publish") -> "Send this?"
            else -> "Do this?"
        }
    }

    /** Used by the build's smoke test. */
    fun debugNeedsConfirm(label: String): Boolean = needsConfirm(label)

    companion object {
        fun base64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}
