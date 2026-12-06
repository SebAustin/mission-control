package dev.missioncontrol.app.briefing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BriefingJsonTest {

    private fun fixture(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource(name)) { "Missing fixture $name" }.readText()

    private fun validated(json: String): Briefing {
        val result = BriefingValidator.validate(json)
        assertTrue(result is BriefingValidation.Valid)
        return (result as BriefingValidation.Valid).briefing
    }

    @Test
    fun `every Panel Type survives encoding and validating again unchanged`() {
        listOf("valid-summary-and-sources-briefing.json", "valid-chart-briefing.json", "valid-timeline-briefing.json").forEach { name ->
            val briefing = validated(fixture(name))
            assertEquals(name, briefing, validated(BriefingJson.encode(briefing)))
        }
    }

    @Test
    fun `closed Panels and child links are kept`() {
        val original = validated(fixture("valid-summary-and-sources-briefing.json"))
        val edited = original.copy(panels = original.panels.map { if (it.id == "p-sources") it.copy(closed = true, parentId = "p-summary", depth = 1) else it })
        assertEquals(edited, validated(BriefingJson.encode(edited)))
    }
}
