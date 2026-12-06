package dev.missioncontrol.app.briefing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BriefingValidatorTest {

    private fun fixture(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource(name)) { "Missing fixture $name" }.readText()

    @Test
    fun `valid summary fixture produces a Briefing with one Summary Panel in the center Slot`() {
        val result = BriefingValidator.validate(fixture("valid-summary-briefing.json"))

        assertTrue(result is BriefingValidation.Valid)
        val briefing = (result as BriefingValidation.Valid).briefing
        assertEquals("How do reusable rockets land?", briefing.question)
        assertEquals(1, briefing.panels.size)
        val panel = briefing.panels.single()
        assertEquals(Slot.CENTER, panel.slot)
        assertEquals("Landing on the engines", panel.title)
        assertTrue(panel.content is PanelContent.Summary)
    }

    @Test
    fun `blank summary text leaves nothing valid`() {
        assertTrue(BriefingValidator.validate(fixture("invalid-summary-blank-text.json")) is BriefingValidation.NothingSurvived)
    }

    @Test
    fun `unknown slot leaves nothing valid`() {
        assertTrue(BriefingValidator.validate(fixture("invalid-unknown-slot.json")) is BriefingValidation.NothingSurvived)
    }

    @Test
    fun `no panels leaves nothing valid`() {
        assertTrue(BriefingValidator.validate(fixture("invalid-no-panels.json")) is BriefingValidation.NothingSurvived)
    }

    @Test
    fun `malformed json leaves nothing valid`() {
        assertTrue(BriefingValidator.validate("{not json") is BriefingValidation.NothingSurvived)
    }

    @Test
    fun `invalid panels are dropped while valid ones survive`() {
        val mixed = fixture("valid-summary-briefing.json").replace(
            "\"panels\": [",
            """"panels": [{"id":"bad","type":"summary","title":"","slot":"left","parentId":null,"depth":0,"closed":false,"content":{"text":"x"}},""",
        )
        val result = BriefingValidator.validate(mixed)

        assertTrue(result is BriefingValidation.Valid)
        assertEquals(listOf("p-summary"), (result as BriefingValidation.Valid).briefing.panels.map { it.id })
    }
}
