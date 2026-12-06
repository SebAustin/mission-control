package dev.missioncontrol.app.history

import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.BriefingValidation
import dev.missioncontrol.app.briefing.BriefingValidator
import dev.missioncontrol.app.briefing.PanelContent
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleSeederTest {

    /** The Samples bundled in the APK (unit tests run from the app module's directory). */
    private val bundled: List<String> =
        File("src/main/assets/samples").listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }.map { it.readText() }

    private class MemoryStore : BriefingStore {
        val saved = linkedMapOf<String, Briefing>()
        override fun save(briefing: Briefing) { saved[briefing.id] = briefing }
        override fun list() = saved.values.map { BriefingSummary(it.id, it.question, it.createdAt, it.isSample) }
        override fun load(id: String) = saved[id]
        override fun delete(id: String) { saved.remove(id) }
    }

    private class MemoryFlag(var set: Boolean = false) : SeedMemory {
        override fun isSeeded() = set
        override fun markSeeded() { set = true }
    }

    @Test
    fun `there are 2 or 3 bundled Samples and each passes the Briefing validator as a Sample`() {
        assertTrue(bundled.size in 2..3)
        bundled.forEach { json ->
            val result = BriefingValidator.validate(json)
            assertTrue(result is BriefingValidation.Valid)
            assertTrue((result as BriefingValidation.Valid).briefing.isSample)
        }
    }

    @Test
    fun `together the Samples show every Panel Type and an Expanded child`() {
        val panels = bundled.map { (BriefingValidator.validate(it) as BriefingValidation.Valid).briefing }.flatMap { it.panels }
        val types = panels.map { it.content::class }.toSet()
        assertEquals(setOf(PanelContent.Summary::class, PanelContent.Sources::class, PanelContent.Chart::class, PanelContent.Timeline::class), types)
        assertTrue(panels.any { it.depth > 0 })
        assertTrue(panels.none { it.closed })
    }

    @Test
    fun `Samples are seeded into History once`() {
        val store = MemoryStore()
        val flag = MemoryFlag()

        assertEquals(bundled.size, SampleSeeder.seedOnce(store, bundled, flag))
        assertTrue(store.list().all { it.isSample })
        store.delete(store.list().first().id)

        assertEquals(0, SampleSeeder.seedOnce(store, bundled, flag))
        assertEquals(bundled.size - 1, store.list().size)
    }

    @Test
    fun `a broken Sample is skipped and the others still seed`() {
        val store = MemoryStore()
        assertEquals(bundled.size, SampleSeeder.seedOnce(store, bundled + "{not json", MemoryFlag()))
    }
}
