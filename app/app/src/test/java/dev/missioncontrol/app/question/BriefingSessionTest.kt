package dev.missioncontrol.app.question

import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.BriefingOutcome
import dev.missioncontrol.app.briefing.FailureReason
import dev.missioncontrol.app.briefing.Panel
import dev.missioncontrol.app.briefing.PanelContent
import dev.missioncontrol.app.briefing.Slot
import dev.missioncontrol.app.history.BriefingStore
import dev.missioncontrol.app.history.BriefingSummary
import dev.missioncontrol.app.network.BriefingSource
import dev.missioncontrol.app.panel.SystemPanel
import dev.missioncontrol.app.panel.SystemPanels
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BriefingSessionTest {

    private val briefing = Briefing(
        id = "b1", question = "Q?", createdAt = "2026-12-06T00:00:00Z", isSample = false,
        panels = listOf(Panel("p1", "T", Slot.CENTER, null, 0, false, PanelContent.Summary("x"))),
    )

    /** Records what the session asked to show. */
    private class FakeDisplay : BriefingDisplay {
        val shown = mutableListOf<Any>()
        override suspend fun showBriefing(briefing: Briefing) { shown += briefing }
        override fun showSystem(panel: SystemPanel) { shown += panel }
    }

    private class ScriptedSource(vararg outcomes: BriefingOutcome) : BriefingSource {
        private val queue = ArrayDeque(outcomes.toList())
        val asked = mutableListOf<String>()
        override suspend fun ask(question: String): BriefingOutcome = queue.removeFirst().also { asked += question }
    }

    /** In-memory BriefingStore, newest first like the file store. */
    private class MemoryStore : BriefingStore {
        val saved = linkedMapOf<String, Briefing>()
        override fun save(briefing: Briefing) { saved[briefing.id] = briefing }
        override fun list() = saved.values.sortedByDescending { it.createdAt }.map { BriefingSummary(it.id, it.question, it.createdAt, it.isSample) }
        override fun load(id: String) = saved[id]
        override fun delete(id: String) { saved.remove(id) }
    }

    private fun TestScope.session(source: BriefingSource, display: BriefingDisplay, store: BriefingStore = MemoryStore()) =
        BriefingSession(source, display, store, this, StandardTestDispatcher(testScheduler))

    @Test
    fun `a ready Briefing is shown and the session stops asking`() = runTest {
        val display = FakeDisplay()
        val session = session(ScriptedSource(BriefingOutcome.Ready(briefing)), display)

        session.ask("Q?")
        assertTrue(session.state.value.isAsking)
        advanceUntilIdle()

        assertEquals(listOf<Any>(briefing), display.shown)
        assertFalse(session.state.value.isAsking)
    }

    @Test
    fun `a failure shows the matching Error Panel`() = runTest {
        val display = FakeDisplay()
        session(ScriptedSource(BriefingOutcome.Failed(FailureReason.NETWORK)), display).ask("Q?")
        advanceUntilIdle()

        assertEquals(listOf<Any>(SystemPanels.forFailure(FailureReason.NETWORK)), display.shown)
    }

    @Test
    fun `Retry re-sends the same Question and replaces the Error Panel with the result`() = runTest {
        val display = FakeDisplay()
        val source = ScriptedSource(BriefingOutcome.Failed(FailureReason.TIMEOUT), BriefingOutcome.Ready(briefing))
        val session = session(source, display)

        session.ask("How do rockets land?")
        advanceUntilIdle()
        session.retry()
        advanceUntilIdle()

        assertEquals(listOf("How do rockets land?", "How do rockets land?"), source.asked)
        assertEquals(briefing, display.shown.last())
    }

    @Test
    fun `Retry before any Question does nothing`() = runTest {
        val source = ScriptedSource()
        session(source, FakeDisplay()).retry()
        advanceUntilIdle()
        assertTrue(source.asked.isEmpty())
    }

    @Test
    fun `a second Ask while one is in flight is ignored`() = runTest {
        val gate = CompletableDeferred<BriefingOutcome>()
        val asked = mutableListOf<String>()
        val source = BriefingSource { q -> asked += q; gate.await() }
        val session = session(source, FakeDisplay())

        session.ask("first")
        advanceUntilIdle()
        session.ask("second")
        gate.complete(BriefingOutcome.Ready(briefing))
        advanceUntilIdle()

        assertEquals(listOf("first"), asked)
    }

    @Test
    fun `every ready Briefing is saved to History, failures are not`() = runTest {
        val store = MemoryStore()
        val source = ScriptedSource(BriefingOutcome.Ready(briefing), BriefingOutcome.Failed(FailureReason.UPSTREAM))
        val session = session(source, FakeDisplay(), store)

        session.ask("Q?")
        advanceUntilIdle()
        session.ask("Q2?")
        advanceUntilIdle()

        assertEquals(listOf("b1"), store.saved.keys.toList())
    }

    @Test
    fun `History lists saved Briefings newest first and shows the History Panel`() = runTest {
        val store = MemoryStore().apply {
            save(briefing.copy(id = "old", createdAt = "2026-12-01T00:00:00Z"))
            save(briefing.copy(id = "new", createdAt = "2026-12-05T00:00:00Z"))
        }
        val display = FakeDisplay()
        val session = session(ScriptedSource(), display, store)

        session.showHistory()
        advanceUntilIdle()

        assertEquals(listOf<Any>(SystemPanel.History), display.shown)
        assertEquals(listOf("new", "old"), session.state.value.history.map { it.id })
    }

    @Test
    fun `reopening a saved Briefing shows it without asking the proxy`() = runTest {
        val store = MemoryStore().apply { save(briefing) }
        val source = ScriptedSource()
        val display = FakeDisplay()
        val session = session(source, display, store)

        session.openSaved("b1")
        advanceUntilIdle()

        assertEquals(listOf<Any>(briefing), display.shown)
        assertTrue(source.asked.isEmpty())
    }

    @Test
    fun `deleting a saved Briefing removes it from the store and the list`() = runTest {
        val store = MemoryStore().apply {
            save(briefing.copy(id = "keep"))
            save(briefing.copy(id = "gone", createdAt = "2026-12-07T00:00:00Z"))
        }
        val session = session(ScriptedSource(), FakeDisplay(), store)
        session.showHistory()
        advanceUntilIdle()

        session.deleteSaved("gone")
        advanceUntilIdle()

        assertEquals(listOf("keep"), store.saved.keys.toList())
        assertEquals(listOf("keep"), session.state.value.history.map { it.id })
    }
}
