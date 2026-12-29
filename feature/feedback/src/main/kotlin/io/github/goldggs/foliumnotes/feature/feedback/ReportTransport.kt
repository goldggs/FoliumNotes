package io.github.goldggs.foliumnotes.feature.feedback

import io.github.goldggs.foliumnotes.core.common.Endpoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

/** The result of posting a report. The failure carries no detail, so no error text reaches the user or logs. */
public sealed interface SendOutcome {
    /** The relay accepted the report. [issueNumber] is null when the relay did not return one. */
    public data class Sent(
        public val issueNumber: Int?,
    ) : SendOutcome

    /** The report was not accepted. The user can share the text instead. */
    public object Failed : SendOutcome
}

/** Posts a JSON report body. Tests replace this with a fake. */
public interface ReportTransport {
    /** Posts [body] to the bug report endpoint. */
    public suspend fun post(body: String): SendOutcome
}

/** Posts reports over HTTPS with the platform HTTP client. */
public class HttpReportTransport
    @Inject
    constructor() : ReportTransport {
        override suspend fun post(body: String): SendOutcome =
            withContext(Dispatchers.IO) {
                runCatching { send(body) }.getOrDefault(SendOutcome.Failed)
            }

        private fun send(body: String): SendOutcome {
            val connection = URL(Endpoints.BUG_REPORT_ENDPOINT).openConnection() as HttpURLConnection
            return try {
                connection.requestMethod = "POST"
                connection.connectTimeout = TIMEOUT_MILLIS
                connection.readTimeout = TIMEOUT_MILLIS
                connection.doOutput = true
                connection.setRequestProperty("content-type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                readOutcome(connection)
            } finally {
                connection.disconnect()
            }
        }

        private fun readOutcome(connection: HttpURLConnection): SendOutcome {
            if (connection.responseCode !in SUCCESS_RANGE) return SendOutcome.Failed
            val reply = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return SendOutcome.Sent(parseIssueNumber(reply))
        }

        internal companion object {
            const val TIMEOUT_MILLIS: Int = 15_000
            val SUCCESS_RANGE: IntRange = 200..299

            /** Reads "issueNumber" from the relay reply. Returns null for anything else. */
            fun parseIssueNumber(reply: String): Int? =
                runCatching {
                    Json
                        .parseToJsonElement(reply)
                        .jsonObject["issueNumber"]
                        ?.jsonPrimitive
                        ?.int
                }.getOrNull()
        }
    }
