package dev.missioncontrol.app.network

import dev.missioncontrol.app.briefing.BriefingOutcome
import dev.missioncontrol.app.briefing.FailureReason
import dev.missioncontrol.app.briefing.ProxyResponse
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/** Asks the proxy for a Briefing. Never throws: every failure becomes a [BriefingOutcome.Failed]. */
fun interface BriefingSource {
    suspend fun ask(question: String): BriefingOutcome
}

data class HttpReply(val status: Int, val body: String)

/** One blocking HTTP POST. Implementations throw [IOException] on transport failures. */
fun interface HttpTransport {
    @Throws(IOException::class)
    fun post(url: String, jsonBody: String): HttpReply
}

class HttpBriefingSource(
    private val baseUrl: String,
    private val installId: () -> String,
    private val transport: HttpTransport = UrlConnectionTransport,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    /** Told about every transport failure before it becomes [FailureReason.NETWORK], so it isn't lost. */
    private val onTransportError: (IOException) -> Unit = {},
) : BriefingSource {

    override suspend fun ask(question: String): BriefingOutcome {
        if (baseUrl.isBlank()) return BriefingOutcome.Failed(FailureReason.NOT_CONFIGURED)
        val body = buildJsonObject {
            put("question", JsonPrimitive(question))
            put("installId", JsonPrimitive(installId()))
        }.toString()

        return withContext(dispatcher) {
            try {
                val reply = transport.post("${baseUrl.trimEnd('/')}/api/briefing", body)
                ProxyResponse.parse(reply.body)
            } catch (e: IOException) {
                onTransportError(e)
                BriefingOutcome.Failed(if (e is SocketTimeoutException) FailureReason.TIMEOUT else FailureReason.NETWORK)
            }
        }
    }
}

/** [HttpTransport] over [HttpURLConnection], with explicit timeouts (the model can take a while). */
object UrlConnectionTransport : HttpTransport {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 120_000

    override fun post(url: String, jsonBody: String): HttpReply {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return HttpReply(status, body)
        } finally {
            connection.disconnect()
        }
    }
}
