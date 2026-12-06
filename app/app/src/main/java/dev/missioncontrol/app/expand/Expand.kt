package dev.missioncontrol.app.expand

import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.BriefingJson
import dev.missioncontrol.app.briefing.BriefingValidation
import dev.missioncontrol.app.briefing.BriefingValidator
import dev.missioncontrol.app.briefing.FailureReason
import dev.missioncontrol.app.briefing.Panel
import dev.missioncontrol.app.briefing.PanelContent
import dev.missioncontrol.app.briefing.ProxyResponse
import dev.missioncontrol.app.panel.ChartScale
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Why a Panel's Expand action is disabled. */
enum class ExpandBlocker { TOO_DEEP, FULL }

/** The parent Panel as the proxy's /api/expand expects it (plain text, not the full content). */
data class ExpandParent(val id: String, val type: String, val slot: String, val depth: Int, val title: String, val text: String)

data class ExpandRequest(val question: String, val parent: ExpandParent, val context: List<String>, val panelCount: Int)

sealed interface ExpandOutcome {
    /** [briefing] is the current Briefing with the children appended; [newPanelIds] are the children that survived. */
    data class Ready(val briefing: Briefing, val newPanelIds: List<String>) : ExpandOutcome
    data class Failed(val reason: FailureReason) : ExpandOutcome
}

/** Expands a Panel through the proxy. Never throws. */
fun interface PanelExpander {
    suspend fun expand(request: ExpandRequest, current: Briefing): ExpandOutcome
}

/** Caps and request building for Expand (spec: depth 2, 12 Panels; an Expand adds up to 3). */
object ExpandRules {

    const val MAX_PANELS = 12
    private const val MAX_DEPTH = 2
    private const val ROOM_NEEDED = 2
    private const val MAX_TEXT = 4000

    fun blocker(briefing: Briefing, panel: Panel): ExpandBlocker? = when {
        panel.depth >= MAX_DEPTH -> ExpandBlocker.TOO_DEEP
        briefing.panels.size > MAX_PANELS - ROOM_NEEDED -> ExpandBlocker.FULL
        else -> null
    }

    fun request(briefing: Briefing, panel: Panel) = ExpandRequest(
        question = briefing.question,
        parent = ExpandParent(panel.id, typeOf(panel.content), panel.slot.wireName, panel.depth, panel.title, textOf(panel.content)),
        context = briefing.panels.filter { !it.closed && it.id != panel.id }.map { it.title }.take(MAX_PANELS),
        panelCount = briefing.panels.size,
    )

    /** A Panel's content as plain text, so the model can read what the user wants to dig into. */
    fun textOf(content: PanelContent): String = when (content) {
        is PanelContent.Summary -> content.text
        is PanelContent.Sources -> content.items.mapIndexed { i, s -> "${i + 1}. ${s.title}" + (s.publisher?.let { " ($it)" } ?: "") }.joinToString("\n")
        is PanelContent.Chart -> "${content.yLabel} by ${content.xLabel}: " + content.points.joinToString { "${it.label} = ${ChartScale.format(it.value)}" }
        is PanelContent.Timeline -> content.entries.joinToString("\n") { "${it.`when`.display()}: ${it.label}" }
    }.take(MAX_TEXT)

    private fun typeOf(content: PanelContent): String = when (content) {
        is PanelContent.Summary -> "summary"
        is PanelContent.Sources -> "sources"
        is PanelContent.Chart -> "chart"
        is PanelContent.Timeline -> "timeline"
    }
}

/** Parses /api/expand's envelope and merges the children into [current] through the same validator as a Briefing. */
object ExpandResponse {

    fun parse(body: String, current: Briefing): ExpandOutcome {
        val root = try {
            BriefingValidator.json.parseToJsonElement(body) as? JsonObject
        } catch (e: SerializationException) {
            null
        } ?: return ExpandOutcome.Failed(FailureReason.UPSTREAM)

        if (root["ok"]?.jsonPrimitive?.booleanOrNull != true) {
            return ExpandOutcome.Failed(if (root["ok"] == null) FailureReason.UPSTREAM else ProxyResponse.reasonFor(root))
        }
        val children = (root["data"] as? JsonObject)?.get("panels") as? JsonArray
            ?: return ExpandOutcome.Failed(FailureReason.NOTHING_VALID)

        val currentJson = BriefingValidator.json.parseToJsonElement(BriefingJson.encode(current)).jsonObject
        val merged = JsonObject(currentJson + ("panels" to JsonArray(currentJson.getValue("panels") as JsonArray + children)))
        val briefing = (BriefingValidator.validate(merged) as? BriefingValidation.Valid)?.briefing
            ?: return ExpandOutcome.Failed(FailureReason.NOTHING_VALID)

        val existing = current.panels.map { it.id }.toSet()
        val added = briefing.panels.map { it.id }.filterNot { it in existing }
        return if (added.isEmpty()) ExpandOutcome.Failed(FailureReason.NOTHING_VALID) else ExpandOutcome.Ready(briefing, added)
    }
}
