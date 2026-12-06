package dev.missioncontrol.app.briefing

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

enum class FailureReason { RATE_LIMITED, INVALID_REQUEST, UPSTREAM, NETWORK, TIMEOUT, NOTHING_VALID, NOT_CONFIGURED }

sealed interface BriefingOutcome {
    data class Ready(val briefing: Briefing) : BriefingOutcome
    data class Failed(val reason: FailureReason) : BriefingOutcome
}

/** Parses the proxy's `{ ok, data | error }` envelope (see /contract/README.md). Never throws. */
object ProxyResponse {

    fun parse(body: String): BriefingOutcome {
        val root = try {
            BriefingValidator.json.parseToJsonElement(body) as? JsonObject
        } catch (e: SerializationException) {
            null
        } ?: return BriefingOutcome.Failed(FailureReason.UPSTREAM)

        return when (root["ok"]?.jsonPrimitive?.booleanOrNull) {
            true -> parseSuccess(root)
            false -> BriefingOutcome.Failed(reasonFor(root))
            null -> BriefingOutcome.Failed(FailureReason.UPSTREAM)
        }
    }

    private fun parseSuccess(root: JsonObject): BriefingOutcome {
        val briefing = (root["data"] as? JsonObject)?.get("briefing")
            ?: return BriefingOutcome.Failed(FailureReason.NOTHING_VALID)
        return when (val validation = BriefingValidator.validate(briefing)) {
            is BriefingValidation.Valid -> BriefingOutcome.Ready(validation.briefing)
            BriefingValidation.NothingSurvived -> BriefingOutcome.Failed(FailureReason.NOTHING_VALID)
        }
    }

    internal fun reasonFor(root: JsonObject): FailureReason {
        val code = (root["error"] as? JsonObject)?.get("code")?.jsonPrimitive?.contentOrNull
        return when (code) {
            "rate_limited" -> FailureReason.RATE_LIMITED
            "invalid_request" -> FailureReason.INVALID_REQUEST
            else -> FailureReason.UPSTREAM
        }
    }
}
