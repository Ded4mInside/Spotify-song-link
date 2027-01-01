package com.ded4minside.songlinker.spotify

/** Diagnostic categories contain no account, track, token, or request data. */
enum class AutomationDiagnosticKind {
    POLL_STARTED,
    QUEUE_ADDED,
    QUEUE_FAILED,
    PLAYBACK_FAILED,
    RATE_LIMITED,
    TRANSIENT_BACKOFF
}

data class AutomationDiagnostic(val kind: AutomationDiagnosticKind, val atMillis: Long)

/**
 * Bounded in-memory history for troubleshooting a monitoring session.
 * The owner calls this from the monitoring worker.
 */
class AutomationDiagnostics(private val capacity: Int = 64) {
    init {
        require(capacity > 0)
    }

    private val events = mutableListOf<AutomationDiagnostic>()

    fun record(kind: AutomationDiagnosticKind, atMillis: Long) {
        if (events.size == capacity) events.removeAt(0)
        events.add(AutomationDiagnostic(kind, atMillis))
    }

    fun snapshot(): List<AutomationDiagnostic> = events.toList()
}
