package dev.missioncontrol.app.network

import dev.missioncontrol.app.briefing.BriefingOutcome
import dev.missioncontrol.app.briefing.FailureReason
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class HttpBriefingSourceTest {

    private val installId = "3f6c1a52-9a0e-4c1e-8f3c-2b8f9c1d7e41"
    private val validBriefing =
        requireNotNull(javaClass.classLoader?.getResource("valid-summary-and-sources-briefing.json")).readText()

    private fun source(baseUrl: String, transport: HttpTransport) = HttpBriefingSource(
        baseUrl = baseUrl,
        installId = { installId },
        transport = transport,
        dispatcher = StandardTestDispatcher(),
    )

    @Test
    fun `posts the question and install id as JSON to the briefing endpoint`() = runTest {
        var seenUrl = ""
        var seenBody = ""
        val transport = HttpTransport { url, body ->
            seenUrl = url
            seenBody = body
            HttpReply(200, """{"ok":true,"data":{"briefing":$validBriefing}}""")
        }

        val outcome = HttpBriefingSource(
            baseUrl = "https://proxy.example/",
            installId = { installId },
            transport = transport,
            dispatcher = testScheduler.let { StandardTestDispatcher(it) },
        ).ask("Why is the sky \"blue\"?")

        assertTrue(outcome is BriefingOutcome.Ready)
        assertEquals("https://proxy.example/api/briefing", seenUrl)
        val sent = Json.parseToJsonElement(seenBody).jsonObject
        assertEquals("Why is the sky \"blue\"?", sent.getValue("question").jsonPrimitive.content)
        assertEquals(installId, sent.getValue("installId").jsonPrimitive.content)
    }

    @Test
    fun `error envelopes on non-2xx statuses are still parsed`() = runTest {
        val transport = HttpTransport { _, _ -> HttpReply(429, """{"ok":false,"error":{"code":"rate_limited","message":"x"}}""") }
        val outcome = HttpBriefingSource("https://p.example", { installId }, transport, StandardTestDispatcher(testScheduler)).ask("Q?")
        assertEquals(BriefingOutcome.Failed(FailureReason.RATE_LIMITED), outcome)
    }

    @Test
    fun `io failures become network failures`() = runTest {
        val transport = HttpTransport { _, _ -> throw IOException("offline") }
        val reported = mutableListOf<String?>()
        val outcome = HttpBriefingSource(
            "https://p.example", { installId }, transport, StandardTestDispatcher(testScheduler),
            onTransportError = { reported += it.message },
        ).ask("Q?")
        assertEquals(BriefingOutcome.Failed(FailureReason.NETWORK), outcome)
        assertEquals("the cause is reported, not swallowed", listOf("offline"), reported)
    }

    @Test
    fun `a missing proxy url is reported without calling the network`() = runTest {
        var called = false
        val transport = HttpTransport { _, _ -> called = true; HttpReply(200, "") }
        val outcome = source("", transport).ask("Q?")
        assertEquals(BriefingOutcome.Failed(FailureReason.NOT_CONFIGURED), outcome)
        assertEquals(false, called)
    }

    @Test
    fun `a read timeout is reported as a timeout, not a network failure`() = runTest {
        val transport = HttpTransport { _, _ -> throw java.net.SocketTimeoutException("Read timed out") }
        val outcome = HttpBriefingSource("https://p.example", { installId }, transport, StandardTestDispatcher(testScheduler)).ask("Q?")
        assertEquals(BriefingOutcome.Failed(FailureReason.TIMEOUT), outcome)
    }

    @Test
    fun `expand posts the request to the expand endpoint and merges the children`() = runTest {
        val current = (dev.missioncontrol.app.briefing.BriefingValidator.validate(validBriefing) as dev.missioncontrol.app.briefing.BriefingValidation.Valid).briefing
        val parent = current.panels.first()
        var seenUrl = ""
        var seenBody = ""
        val child = """{"id":"c1","type":"summary","title":"Deeper","slot":"center","parentId":"${parent.id}","depth":1,"closed":false,"content":{"text":"More."}}"""
        val transport = HttpTransport { url, body -> seenUrl = url; seenBody = body; HttpReply(200, """{"ok":true,"data":{"panels":[$child]}}""") }

        val outcome = HttpBriefingSource("https://proxy.example", { installId }, transport, StandardTestDispatcher(testScheduler))
            .expand(dev.missioncontrol.app.expand.ExpandRules.request(current, parent), current)

        assertEquals("https://proxy.example/api/expand", seenUrl)
        val sent = Json.parseToJsonElement(seenBody).jsonObject
        assertEquals(installId, sent.getValue("installId").jsonPrimitive.content)
        assertEquals(parent.id, sent.getValue("parent").jsonObject.getValue("id").jsonPrimitive.content)
        assertEquals(current.panels.size.toString(), sent.getValue("panelCount").jsonPrimitive.content)
        assertEquals(listOf("c1"), (outcome as dev.missioncontrol.app.expand.ExpandOutcome.Ready).newPanelIds)
    }
}
