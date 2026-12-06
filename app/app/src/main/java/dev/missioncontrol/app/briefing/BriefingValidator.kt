package dev.missioncontrol.app.briefing

import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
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

        val panels = dto.panels.take(MAX_PANELS).mapNotNull(::toPanel).distinctBy { it.id }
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
        else -> null
    }

    private inline fun <reified T> decodeOrNull(element: JsonElement): T? = try {
        json.decodeFromJsonElement<T>(element)
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }
}
