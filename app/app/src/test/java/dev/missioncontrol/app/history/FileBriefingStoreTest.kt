package dev.missioncontrol.app.history

import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.Panel
import dev.missioncontrol.app.briefing.PanelContent
import dev.missioncontrol.app.briefing.Slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileBriefingStoreTest {

    @get:Rule val folder = TemporaryFolder()

    private fun briefing(id: String, question: String, createdAt: String, isSample: Boolean = false) = Briefing(
        id = id, question = question, createdAt = createdAt, isSample = isSample,
        panels = listOf(
            Panel("$id-a", "Answer", Slot.CENTER, null, 0, false, PanelContent.Summary("Text for $question")),
            Panel("$id-b", "More", Slot.LEFT, null, 0, true, PanelContent.Summary("Closed one")),
        ),
    )

    private fun store() = FileBriefingStore(folder.root)

    @Test
    fun `a saved Briefing reopens with its Question, Panels, Slots, close state and date`() {
        val saved = briefing("b1", "How do rockets land?", "2026-12-06T10:00:00Z")
        store().save(saved)

        assertEquals(saved, store().load("b1"))
    }

    @Test
    fun `the list shows Question and date, newest first`() {
        val store = store()
        store.save(briefing("old", "Old question", "2026-12-01T09:00:00Z"))
        store.save(briefing("new", "New question", "2026-12-06T09:00:00Z"))
        store.save(briefing("mid", "Middle question", "2026-12-03T09:00:00Z"))

        assertEquals(
            listOf(
                BriefingSummary("new", "New question", "2026-12-06T09:00:00Z", isSample = false),
                BriefingSummary("mid", "Middle question", "2026-12-03T09:00:00Z", isSample = false),
                BriefingSummary("old", "Old question", "2026-12-01T09:00:00Z", isSample = false),
            ),
            store.list(),
        )
    }

    @Test
    fun `saving the same Briefing again replaces it`() {
        val store = store()
        store.save(briefing("b1", "First", "2026-12-06T10:00:00Z"))
        store.save(briefing("b1", "Edited", "2026-12-06T10:00:00Z"))

        assertEquals(listOf("Edited"), store.list().map { it.question })
    }

    @Test
    fun `deleting removes the Briefing from the list and the disk`() {
        val store = store()
        store.save(briefing("b1", "Keep", "2026-12-06T10:00:00Z"))
        store.save(briefing("b2", "Delete me", "2026-12-06T11:00:00Z"))

        store.delete("b2")

        assertEquals(listOf("b1"), store.list().map { it.id })
        assertNull(store.load("b2"))
        assertEquals(1, folder.root.listFiles()!!.count { it.isFile })
    }

    @Test
    fun `a damaged file is left out of the list instead of breaking History`() {
        val store = store()
        store.save(briefing("b1", "Fine", "2026-12-06T10:00:00Z"))
        folder.newFile("broken.json").writeText("{not json")

        assertEquals(listOf("b1"), store.list().map { it.id })
    }

    @Test
    fun `ids can't escape the store's folder`() {
        val store = store()
        store.save(briefing("../../evil", "Sneaky", "2026-12-06T10:00:00Z"))

        assertTrue(folder.root.listFiles()!!.all { it.parentFile == folder.root })
        assertEquals("Sneaky", store.load("../../evil")?.question)
    }

    @Test
    fun `loading an unknown id gives nothing`() {
        assertNull(store().load("missing"))
    }

    @Test
    fun `closing a parent with two levels of children is saved and survives reopening`() {
        val store = store()
        val expanded = briefing("b1", "Q", "2026-12-06T10:00:00Z").let { b ->
            b.copy(panels = b.panels + listOf(
                Panel("c1", "Child", Slot.CENTER, "b1-a", 1, false, PanelContent.Summary("c")),
                Panel("g1", "Grandchild", Slot.CENTER, "c1", 2, false, PanelContent.Summary("g")),
            ))
        }
        store.save(expanded)

        store.save(dev.missioncontrol.app.briefing.CloseCascade.close(expanded, "b1-a").first)

        val reopened = store.load("b1")!!
        assertEquals(setOf("b1-a", "b1-b", "c1", "g1"), reopened.panels.filter { it.closed }.map { it.id }.toSet())
    }
}
