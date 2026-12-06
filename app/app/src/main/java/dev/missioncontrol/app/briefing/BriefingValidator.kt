package dev.missioncontrol.app.briefing

import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonPrimitive

sealed interface BriefingValidation {
    data class Valid(val briefing: Briefing) : BriefingValidation
    data object NothingSurvived : BriefingValidation
}

/**
 * Turns untrusted JSON into a [Briefing]. Each Panel is checked on its own: invalid Panels are dropped,
 * and if none survive the result is [BriefingValidation.NothingSurvived]. Limits mirror the proxy's zod schema.
 */
object BriefingValidator {

    private const val MAX_ID = 64
    private const val MAX_TITLE = 120
    private const val MAX_SUMMARY = 4000
    private const val MAX_PANELS = 12
    private const val MAX_DEPTH = 2
    private const val MAX_SOURCES = 12
    private const val MAX_SOURCE_TITLE = 200
    private const val MAX_URL = 2000
    private const val MAX_PUBLISHER = 80
    private const val MIN_CHART_POINTS = 2
    private const val MAX_CHART_POINTS = 12
    private const val MAX_AXIS_LABEL = 40
    private const val MAX_POINT_LABEL = 24
    private const val MIN_TIMELINE_ENTRIES = 2
    private const val MAX_TIMELINE_ENTRIES = 12
    private const val MAX_TIMELINE_LABEL = 140
    private val WEB_URL = Regex("^https?://[^\\s]+$", RegexOption.IGNORE_CASE)

    internal val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class BriefingDto(
        val id: String,
        val question: String,
        val createdAt: String,
        val isSample: Boolean,
        val panels: List<JsonElement>,
    )

    @Serializable
    private data class PanelDto(
        val id: String,
        val type: String,
        val title: String,
        val slot: String,
        val parentId: String? = null,
        val depth: Int,
        val closed: Boolean,
        val content: JsonObject,
    )

    fun validate(raw: String): BriefingValidation {
        val element = try {
            json.parseToJsonElement(raw)
        } catch (e: SerializationException) {
            return BriefingValidation.NothingSurvived
        }
        return validate(element)
    }

    fun validate(element: JsonElement): BriefingValidation {
        val dto = decodeOrNull<BriefingDto>(element) ?: return BriefingValidation.NothingSurvived
        if (dto.id.isBlank() || dto.question.isBlank()) return BriefingValidation.NothingSurvived

        val panels = dto.panels.take(MAX_PANELS).mapNotNull(::toPanel).distinctBy { it.id }.withUniqueTopLevelSlots().withValidParents()
        if (panels.isEmpty()) return BriefingValidation.NothingSurvived

        return BriefingValidation.Valid(
            Briefing(
                id = dto.id,
                question = dto.question.trim(),
                createdAt = dto.createdAt,
                isSample = dto.isSample,
                panels = panels,
            ),
        )
    }

    private fun toPanel(element: JsonElement): Panel? {
        val dto = decodeOrNull<PanelDto>(element) ?: return null
        val slot = Slot.fromWire(dto.slot) ?: return null
        val valid = dto.id.isNotBlank() && dto.id.length <= MAX_ID &&
            dto.title.isNotBlank() && dto.title.length <= MAX_TITLE &&
            dto.depth in 0..MAX_DEPTH
        if (!valid) return null
        val content = toContent(dto.type, dto.content) ?: return null
        return Panel(dto.id, dto.title.trim(), slot, dto.parentId, dto.depth, dto.closed, content)
    }

    private fun toContent(type: String, content: JsonObject): PanelContent? = when (type) {
        "summary" -> content["text"]?.jsonPrimitive?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it.length <= MAX_SUMMARY }
            ?.let(PanelContent::Summary)
        "sources" -> toSources(content["items"])
        "chart" -> toChart(content)
        "timeline" -> toTimeline(content)
        else -> null
    }

    private fun JsonObject.text(key: String, max: Int): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotEmpty() && it.length <= max }

    /** A Chart needs a known kind, both axis labels, and 2-12 points whose values are JSON numbers (not strings). */
    private fun toChart(content: JsonObject): PanelContent.Chart? {
        val kind = ChartKind.fromWire((content["kind"] as? JsonPrimitive)?.contentOrNull) ?: return null
        val xLabel = content.text("xLabel", MAX_AXIS_LABEL) ?: return null
        val yLabel = content.text("yLabel", MAX_AXIS_LABEL) ?: return null
        val raw = (content["points"] as? JsonArray)?.takeIf { it.size in MIN_CHART_POINTS..MAX_CHART_POINTS } ?: return null
        val points = raw.map { toChartPoint(it) ?: return null }
        return PanelContent.Chart(kind, xLabel, yLabel, points)
    }

    private fun toChartPoint(element: JsonElement): ChartPoint? {
        val point = element as? JsonObject ?: return null
        val label = point.text("label", MAX_POINT_LABEL) ?: return null
        val value = (point["value"] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull?.takeIf { it.isFinite() } ?: return null
        return ChartPoint(label, value)
    }

    /** A Timeline needs 2-12 entries with real dates, already in chronological order (the proxy sorts them). */
    private fun toTimeline(content: JsonObject): PanelContent.Timeline? {
        val raw = (content["entries"] as? JsonArray)?.takeIf { it.size in MIN_TIMELINE_ENTRIES..MAX_TIMELINE_ENTRIES } ?: return null
        val entries = raw.map { element ->
            val entry = element as? JsonObject ?: return null
            val date = entry.text("date", MAX_ID) ?: return null
            TimelineEntry(date, TimelineDate.parse(date) ?: return null, entry.text("label", MAX_TIMELINE_LABEL) ?: return null)
        }
        if (entries.zipWithNext().any { (a, b) -> a.`when` > b.`when` }) return null
        return PanelContent.Timeline(entries)
    }

    /** A Sources Panel is valid only if every item is: the proxy builds them from real citations. */
    private fun toSources(element: JsonElement?): PanelContent.Sources? {
        val items = (element as? JsonArray)?.takeIf { it.size in 1..MAX_SOURCES } ?: return null
        val parsed = items.map { toSourceItem(it) ?: return null }
        return PanelContent.Sources(parsed)
    }

    private fun toSourceItem(element: JsonElement): SourceItem? {
        val item = element as? JsonObject ?: return null
        val title = item["title"]?.jsonPrimitive?.contentOrNull?.trim()
            ?.takeIf { it.isNotEmpty() && it.length <= MAX_SOURCE_TITLE } ?: return null
        val url = item["url"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.length <= MAX_URL && WEB_URL.matches(it) } ?: return null
        val publisher = when (val p = item["publisher"]) {
            null, JsonNull -> null
            else -> p.jsonPrimitive.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_PUBLISHER }
        }
        return SourceItem(title, url, publisher)
    }

    /**
     * Expand children must point at a Panel that is itself kept, exactly one level deeper; top-level Panels have
     * no parent. Anything else is dropped, and so are its own children.
     */
    private fun List<Panel>.withValidParents(): List<Panel> {
        val byId = associateBy { it.id }
        val verdicts = mutableMapOf<String, Boolean>()
        fun keep(panel: Panel): Boolean = verdicts.getOrPut(panel.id) {
            val parentId = panel.parentId
            when {
                parentId == null -> panel.depth == 0
                panel.depth == 0 -> false
                else -> byId[parentId]?.let { parent -> panel.depth == parent.depth + 1 && keep(parent) } ?: false
            }
        }
        return filter(::keep)
    }

    /** Two top-level Panels can't share a Slot (they'd open on top of each other): the later one is dropped. */
    private fun List<Panel>.withUniqueTopLevelSlots(): List<Panel> {
        val taken = mutableSetOf<Slot>()
        return filter { it.depth != 0 || taken.add(it.slot) }
    }

    private inline fun <reified T> decodeOrNull(element: JsonElement): T? = try {
        json.decodeFromJsonElement<T>(element)
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }
}
