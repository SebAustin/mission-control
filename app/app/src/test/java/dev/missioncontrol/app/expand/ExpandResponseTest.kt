package dev.missioncontrol.app.expand

import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.FailureReason
import dev.missioncontrol.app.briefing.Panel
import dev.missioncontrol.app.briefing.PanelContent
import dev.missioncontrol.app.briefing.Slot
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpandResponseTest {

    private val current = Briefing(
        "b", "Q?", "2026-12-06T00:00:00Z", false,
        listOf(
            Panel("p", "Parent", Slot.CENTER, null, 0, false, PanelContent.Summary("x")),
            Panel("s", "Side", Slot.LEFT, null, 0, false, PanelContent.Summary("y")),
        ),
    )

    private fun child(id: String, parentId: String = "p", depth: Int = 1, text: String = "More") =
        """{"id":"$id","type":"summary","title":"Child $id","slot":"center","parentId":"$parentId","depth":$depth,"closed":false,"content":{"text":"$text"}}"""

    @Test
    fun `valid children are appended to the Briefing`() {
        val outcome = ExpandResponse.parse("""{"ok":true,"data":{"panels":[${child("c1")},${child("c2")}]}}""", current)

        val merged = (outcome as ExpandOutcome.Ready).briefing
        assertEquals(listOf("p", "s", "c1", "c2"), merged.panels.map { it.id })
        assertEquals(listOf("c1", "c2"), outcome.newPanelIds)
    }

    @Test
    fun `invalid children are dropped and the valid ones kept`() {
        val outcome = ExpandResponse.parse("""{"ok":true,"data":{"panels":[${child("c1", text = "")},${child("c2")},${child("c3", parentId = "nope")}]}}""", current)
        assertEquals(listOf("c2"), (outcome as ExpandOutcome.Ready).newPanelIds)
    }

    @Test
    fun `no usable child is a failure`() {
        assertEquals(ExpandOutcome.Failed(FailureReason.NOTHING_VALID), ExpandResponse.parse("""{"ok":true,"data":{"panels":[${child("c1", depth = 2)}]}}""", current))
    }

    @Test
    fun `error envelopes keep their reason`() {
        assertEquals(ExpandOutcome.Failed(FailureReason.RATE_LIMITED), ExpandResponse.parse("""{"ok":false,"error":{"code":"rate_limited","message":"m"}}""", current))
        assertEquals(ExpandOutcome.Failed(FailureReason.UPSTREAM), ExpandResponse.parse("garbage", current))
    }
}
