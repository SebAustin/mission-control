package dev.missioncontrol.app.panel

import dev.missioncontrol.app.R
import dev.missioncontrol.app.briefing.FailureReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SystemPanelsTest {

    @Test
    fun `rate limited opens an Error Panel that explains the limit and offers no Retry`() {
        val panel = SystemPanels.forFailure(FailureReason.RATE_LIMITED)

        assertEquals(R.string.error_rate_limited_title, panel?.title)
        assertEquals(R.string.error_rate_limited_body, panel?.body)
        assertFalse(panel!!.canRetry)
    }

    @Test
    fun `other failures stay as the one-line status until the Error Panel ticket`() {
        FailureReason.entries.filterNot { it == FailureReason.RATE_LIMITED }.forEach {
            assertNull("$it", SystemPanels.forFailure(it))
        }
    }
}
