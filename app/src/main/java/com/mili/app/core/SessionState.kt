package com.mili.app.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withTimeoutOrNull

enum class Phase { IDLE, CONNECTING, LISTENING, THINKING, SPEAKING, ACTING, ERROR }

data class Step(val text: String, val ok: Boolean = true)

data class PendingAction(
    val title: String,
    val subtitle: String,
    val body: String,
    val primaryLabel: String
)

/** Shared between the foreground service, the live session and the UI. */
object SessionState {
    val phase = MutableStateFlow(Phase.IDLE)
    val youSaid = MutableStateFlow("")
    val miliSays = MutableStateFlow("")
    val steps = MutableStateFlow<List<Step>>(emptyList())
    val pending = MutableStateFlow<PendingAction?>(null)
    val notice = MutableStateFlow<String?>(null)
    val screenReading = MutableStateFlow(false)

    fun addStep(text: String, ok: Boolean = true) {
        steps.value = (steps.value + Step(text, ok)).takeLast(40)
    }

    fun clearSteps() {
        steps.value = emptyList()
    }

    fun resetSession() {
        youSaid.value = ""
        miliSays.value = ""
        steps.value = emptyList()
        pending.value = null
        notice.value = null
        phase.value = Phase.IDLE
    }
}

/**
 * Every send, post, payment or delete passes through here. The tool runner suspends
 * until the person taps Send or Cancel, and cancels if nobody answers.
 */
object ConfirmGate {
    private var deferred: CompletableDeferred<Boolean>? = null

    suspend fun ask(action: PendingAction, timeoutMs: Long = 90_000): Boolean {
        val d = CompletableDeferred<Boolean>()
        deferred = d
        SessionState.pending.value = action
        val answer = try {
            withTimeoutOrNull(timeoutMs) { d.await() }
        } finally {
            SessionState.pending.value = null
            deferred = null
        }
        return answer == true
    }

    fun answer(ok: Boolean) {
        deferred?.complete(ok)
    }
}
