package com.ded4minside.songlinker.spotify

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AutomationDiagnosticsTest {
    @Test
    fun keepsOnlyMostRecentCategories() {
        val diagnostics = AutomationDiagnostics(capacity = 2)
        diagnostics.record(AutomationDiagnosticKind.POLL_STARTED, 1L)
        diagnostics.record(AutomationDiagnosticKind.RATE_LIMITED, 2L)
        diagnostics.record(AutomationDiagnosticKind.TRANSIENT_BACKOFF, 3L)
        assertEquals(
            listOf(
                AutomationDiagnostic(AutomationDiagnosticKind.RATE_LIMITED, 2L),
                AutomationDiagnostic(AutomationDiagnosticKind.TRANSIENT_BACKOFF, 3L)
            ),
            diagnostics.snapshot()
        )
    }

    @Test
    fun rejectsEmptyHistoryCapacity() {
        assertFailsWith<IllegalArgumentException> { AutomationDiagnostics(capacity = 0) }
    }
}
