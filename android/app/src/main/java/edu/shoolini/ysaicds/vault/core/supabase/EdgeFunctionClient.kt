package edu.shoolini.ysaicds.vault.core.supabase

import edu.shoolini.ysaicds.vault.BuildConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class EdgeFunctionException(
    val httpStatus: Int,
    override val message: String
) : Exception(message)

/**
 * Lightweight HTTP client for Supabase Edge Functions using only public Supabase URL & publishable key.
 */
object EdgeFunctionClient {

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun post(
        functionName: String,
        bodyJson: String,
        accessToken: String? = null,
        supabaseUrl: String = BuildConfig.SUPABASE_URL,
        publishableKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    ): String = withContext(Dispatchers.IO) {
        val cleanBase = supabaseUrl.trimEnd('/')
        val url = URL("$cleanBase/functions/v1/$functionName")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("apikey", publishableKey)
            if (!accessToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
        }

        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(bodyJson)
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = if (stream != null) {
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }

            if (code !in 200..299) {
                val parsedError = extractErrorMessage(rawResponse)
                    ?: "Server request failed ($code)"
                throw EdgeFunctionException(code, parsedError)
            }

            rawResponse
        } finally {
            conn.disconnect()
        }
    }

    private fun extractErrorMessage(raw: String): String? {
        if (raw.isBlank()) return null
        return try {
            val obj: JsonObject = jsonParser.parseToJsonElement(raw).jsonObject
            obj["error"]?.jsonPrimitive?.contentOrNull
                ?: obj["message"]?.jsonPrimitive?.contentOrNull
        } catch (_: Exception) {
            null
        }
    }
}
