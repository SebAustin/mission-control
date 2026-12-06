package dev.missioncontrol.app.briefing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyResponseTest {

    private val validBriefing =
        requireNotNull(javaClass.classLoader?.getResource("valid-summary-and-sources-briefing.json")).readText()

    @Test
    fun `ok envelope yields a valid Briefing`() {
        val result = ProxyResponse.parse("""{"ok":true,"data":{"briefing":$validBriefing}}""")
        assertTrue(result is BriefingOutcome.Ready)
    }

    @Test
    fun `error envelope yields its error code`() {
        val result = ProxyResponse.parse("""{"ok":false,"error":{"code":"rate_limited","message":"Slow down"}}""")
        assertEquals(BriefingOutcome.Failed(FailureReason.RATE_LIMITED), result)
    }

    @Test
    fun `unknown error code maps to upstream failure`() {
        val result = ProxyResponse.parse("""{"ok":false,"error":{"code":"teapot","message":"?"}}""")
        assertEquals(BriefingOutcome.Failed(FailureReason.UPSTREAM), result)
    }

    @Test
    fun `ok envelope with an invalid Briefing is a failure, not a crash`() {
        val result = ProxyResponse.parse("""{"ok":true,"data":{"briefing":{"id":"x"}}}""")
        assertEquals(BriefingOutcome.Failed(FailureReason.NOTHING_VALID), result)
    }

    @Test
    fun `garbage body is an upstream failure`() {
        assertEquals(BriefingOutcome.Failed(FailureReason.UPSTREAM), ProxyResponse.parse("<html>502</html>"))
    }
}
