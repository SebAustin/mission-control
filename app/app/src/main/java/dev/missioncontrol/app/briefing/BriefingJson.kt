package dev.missioncontrol.app.briefing

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Writes a [Briefing] in the contract's JSON shape (/contract/README.md), the inverse of [BriefingValidator]. */
object BriefingJson {

    fun encode(briefing: Briefing): String = buildJsonObject {
        put("id", briefing.id)
        put("question", briefing.question)
        put("createdAt", briefing.createdAt)
        put("isSample", briefing.isSample)
        put("panels", JsonArray(briefing.panels.map(::panel)))
    }.toString()

    private fun panel(panel: Panel): JsonObject = buildJsonObject {
        put("id", panel.id)
        put("type", typeOf(panel.content))
        put("title", panel.title)
        put("slot", panel.slot.wireName)
        put("parentId", panel.parentId?.let(::JsonPrimitive) ?: JsonNull)
        put("depth", panel.depth)
        put("closed", panel.closed)
        put("content", content(panel.content))
    }

    private fun typeOf(content: PanelContent): String = when (content) {
        is PanelContent.Summary -> "summary"
        is PanelContent.Sources -> "sources"
        is PanelContent.Chart -> "chart"
        is PanelContent.Timeline -> "timeline"
    }

    private fun content(content: PanelContent): JsonObject = when (content) {
        is PanelContent.Summary -> buildJsonObject { put("text", content.text) }
        is PanelContent.Sources -> buildJsonObject {
            put("items", JsonArray(content.items.map { item ->
                buildJsonObject {
                    put("title", item.title)
                    put("url", item.url)
                    put("publisher", item.publisher?.let(::JsonPrimitive) ?: JsonNull)
                }
            }))
        }
        is PanelContent.Chart -> buildJsonObject {
            put("kind", content.kind.wireName)
            put("xLabel", content.xLabel)
            put("yLabel", content.yLabel)
            put("points", JsonArray(content.points.map { buildJsonObject { put("label", it.label); put("value", it.value) } }))
        }
        is PanelContent.Timeline -> buildJsonObject {
            put("entries", JsonArray(content.entries.map { buildJsonObject { put("date", it.date); put("label", it.label) } }))
        }
    }
}
