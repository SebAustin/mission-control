package dev.missioncontrol.app.question

import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.BriefingOutcome
import dev.missioncontrol.app.briefing.FailureReason
import dev.missioncontrol.app.briefing.Panel
import dev.missioncontrol.app.briefing.PanelContent
import dev.missioncontrol.app.briefing.Slot
import dev.missioncontrol.app.expand.ExpandOutcome
import dev.missioncontrol.app.expand.ExpandRequest
import dev.missioncontrol.app.expand.PanelExpander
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
import org.junit.Assert.assertSame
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
        override suspend fun showMore(briefing: Briefing, newPanelIds: List<String>) { shown.add(newPanelIds) }
        val closedWindows = mutableListOf<String>()
        override fun closeWindows(panelIds: List<String>) { closedWindows += panelIds }
        var systemClosed = 0
        override fun closeSystem() { systemClosed++ }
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

    private val child = Panel("c1", "Deeper", Slot.CENTER, "p1", 1, false, PanelContent.Summary("More"))

    private class FakeExpander(private val outcome: (ExpandRequest, Briefing) -> ExpandOutcome) : PanelExpander {
        val requests = mutableListOf<ExpandRequest>()
        override suspend fun expand(request: ExpandRequest, current: Briefing): ExpandOutcome = outcome(request, current).also { requests += request }
    }

    private class MemoryWelcome(var seen: Boolean = false) : WelcomeMemory {
        override fun isSeen() = seen
        override fun markSeen() { seen = true }
    }

    private fun TestScope.session(
        source: BriefingSource,
        display: BriefingDisplay,
        store: BriefingStore = MemoryStore(),
        expander: PanelExpander = FakeExpander { _, _ -> ExpandOutcome.Failed(FailureReason.UPSTREAM) },
        welcome: WelcomeMemory = MemoryWelcome(seen = true),
    ) = BriefingSession(source, expander, display, store, welcome, this, StandardTestDispatcher(testScheduler))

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
    fun `an example tapped while a Question is in flight neither asks nor changes the Question Bar`() = runTest {
        val gate = CompletableDeferred<BriefingOutcome>()
        val asked = mutableListOf<String>()
        val source = BriefingSource { q -> asked += q; gate.await() }
        val session = session(source, FakeDisplay())

        session.askExample("How do the populations of the five largest cities compare?")
        advanceUntilIdle()
        session.askExample("How do reusable rockets land?")
        gate.complete(BriefingOutcome.Ready(briefing))
        advanceUntilIdle()

        assertEquals(listOf("How do the populations of the five largest cities compare?"), asked)
        assertEquals("How do the populations of the five largest cities compare?", session.state.value.prefill)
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

    @Test
    fun `Expand merges the children, saves the Briefing and opens only the new Panels`() = runTest {
        val store = MemoryStore()
        val display = FakeDisplay()
        val expander = FakeExpander { _, current -> ExpandOutcome.Ready(current.copy(panels = current.panels + child), listOf("c1")) }
        val session = session(ScriptedSource(BriefingOutcome.Ready(briefing)), display, store, expander)
        session.ask("Q?")
        advanceUntilIdle()

        session.expand("p1")
        assertEquals("p1", session.state.value.expandingPanelId)
        advanceUntilIdle()

        assertEquals("p1", expander.requests.single().parent.id)
        assertEquals(listOf<Any>(briefing, listOf("c1")), display.shown)
        assertEquals(listOf("p1", "c1"), store.saved.getValue("b1").panels.map { it.id })
        assertEquals(listOf("p1", "c1"), session.state.value.current?.panels?.map { it.id })
        assertEquals(null, session.state.value.expandingPanelId)
    }

    @Test
    fun `a failed Expand keeps the scene and leaves a notice on the Question Bar`() = runTest {
        val display = FakeDisplay()
        val session = session(ScriptedSource(BriefingOutcome.Ready(briefing)), display, expander = FakeExpander { _, _ -> ExpandOutcome.Failed(FailureReason.NETWORK) })
        session.ask("Q?")
        advanceUntilIdle()

        session.expand("p1")
        advanceUntilIdle()

        assertEquals(listOf<Any>(briefing), display.shown)
        assertEquals(FailureReason.NETWORK, session.state.value.notice)
        assertEquals(briefing, session.state.value.current)
    }

    @Test
    fun `a Panel that can't be expanded sends no request`() = runTest {
        val deep = briefing.copy(panels = listOf(briefing.panels[0], child, Panel("g1", "G", Slot.CENTER, "c1", 2, false, PanelContent.Summary("g"))))
        val expander = FakeExpander { _, _ -> ExpandOutcome.Failed(FailureReason.UPSTREAM) }
        val session = session(ScriptedSource(BriefingOutcome.Ready(deep)), FakeDisplay(), expander = expander)
        session.ask("Q?")
        advanceUntilIdle()

        session.expand("g1")
        advanceUntilIdle()

        assertTrue(expander.requests.isEmpty())
    }

    @Test
    fun `closing a Panel closes its descendants, saves the Briefing and closes their windows`() = runTest {
        val store = MemoryStore()
        val display = FakeDisplay()
        val grandchild = Panel("g1", "G", Slot.CENTER, "c1", 2, false, PanelContent.Summary("g"))
        val expanded = briefing.copy(panels = briefing.panels + child + grandchild)
        val session = session(ScriptedSource(BriefingOutcome.Ready(expanded)), display, store)
        session.ask("Q?")
        advanceUntilIdle()

        session.panelClosed("p1")
        advanceUntilIdle()

        assertEquals(listOf("c1", "g1"), display.closedWindows)
        assertEquals(true, store.saved.getValue("b1").panels.all { it.closed })
        assertEquals(true, session.state.value.current?.panels?.all { it.closed })
    }

    @Test
    fun `a close for a Panel that isn't on screen is ignored`() = runTest {
        val store = MemoryStore()
        val display = FakeDisplay()
        val session = session(ScriptedSource(BriefingOutcome.Ready(briefing)), display, store)
        session.ask("Q?")
        advanceUntilIdle()
        val savedBefore = store.saved.getValue("b1")

        session.panelClosed("not-here")
        advanceUntilIdle()

        assertTrue(display.closedWindows.isEmpty())
        assertSame(savedBefore, store.saved.getValue("b1"))
    }

    @Test
    fun `the Welcome Panel shows on first launch only`() = runTest {
        val display = FakeDisplay()
        session(ScriptedSource(), display, welcome = MemoryWelcome(seen = false)).showWelcomeIfFirstLaunch()
        advanceUntilIdle()
        assertEquals(listOf<Any>(SystemPanel.Welcome), display.shown)

        val later = FakeDisplay()
        session(ScriptedSource(), later, welcome = MemoryWelcome(seen = true)).showWelcomeIfFirstLaunch()
        advanceUntilIdle()
        assertTrue(later.shown.isEmpty())
    }

    @Test
    fun `dismissing the Welcome Panel remembers it and closes it`() = runTest {
        val welcome = MemoryWelcome()
        val display = FakeDisplay()
        val session = session(ScriptedSource(), display, welcome = welcome)
        session.showWelcomeIfFirstLaunch()
        advanceUntilIdle()

        session.dismissWelcome()

        assertTrue(welcome.seen)
        assertEquals(1, display.systemClosed)
    }

    @Test
    fun `tapping an example remembers the Welcome, fills the Question Bar and asks`() = runTest {
        val welcome = MemoryWelcome()
        val source = ScriptedSource(BriefingOutcome.Ready(briefing))
        val display = FakeDisplay()
        val session = session(source, display, welcome = welcome)
        session.showWelcomeIfFirstLaunch()
        advanceUntilIdle()

        session.askExample("How do rockets land?")
        assertEquals("How do rockets land?", session.state.value.prefill)
        advanceUntilIdle()

        assertTrue(welcome.seen)
        assertEquals(listOf("How do rockets land?"), source.asked)
        assertEquals(briefing, display.shown.last())
    }

    @Test
    fun `closing the Welcome window with its close button also remembers it`() = runTest {
        val welcome = MemoryWelcome()
        val session = session(ScriptedSource(), FakeDisplay(), welcome = welcome)
        session.showWelcomeIfFirstLaunch()
        advanceUntilIdle()

        session.systemPanelClosed()

        assertTrue(welcome.seen)
    }
}
