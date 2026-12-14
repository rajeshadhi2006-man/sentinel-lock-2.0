package com.sentinel.intruderguard.data.remote

import com.sentinel.intruderguard.BuildConfig
import com.sentinel.intruderguard.domain.model.SecurityIncident
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HttpResponseData(
    val code: Int,
    val body: String
)

interface SupabaseHttpTransport {
    fun request(
        method: String,
        url: String,
        headers: Map<String, String>,
        bodyBytes: ByteArray?
    ): HttpResponseData
}

class UrlConnectionSupabaseTransport : SupabaseHttpTransport {
    override fun request(
        method: String,
        url: String,
        headers: Map<String, String>,
        bodyBytes: ByteArray?
    ): HttpResponseData {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            doInput = true
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (bodyBytes != null) {
                doOutput = true
                setFixedLengthStreamingMode(bodyBytes.size)
            }
        }

        return try {
            if (bodyBytes != null) {
                connection.outputStream.use { it.write(bodyBytes) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            }.orEmpty()
            HttpResponseData(code, text)
        } finally {
            connection.disconnect()
        }
    }
}

sealed class CloudUploadResult {
    data class Success(
        val storageObjectPath: String?,
        val detail: String
    ) : CloudUploadResult()

    data class Failure(
        val reason: String
    ) : CloudUploadResult()
}

data class SupabaseConnectionReport(
    val reachable: Boolean,
    val storageReady: Boolean,
    val tableReady: Boolean,
    val summary: String
)

interface CloudEvidenceClient {
    suspend fun uploadIncident(incident: SecurityIncident, decryptedJpegBytes: ByteArray?): CloudUploadResult
    suspend fun testConnection(): SupabaseConnectionReport
}

class SupabaseClient(
    private val baseUrl: String = BuildConfig.SUPABASE_URL.trimEnd('/'),
    private val publishableKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
    private val bucketName: String = BuildConfig.SUPABASE_STORAGE_BUCKET,
    private val tableName: String = BuildConfig.SUPABASE_INCIDENTS_TABLE,
    private val transport: SupabaseHttpTransport = UrlConnectionSupabaseTransport()
) : CloudEvidenceClient {

    override suspend fun uploadIncident(
        incident: SecurityIncident,
        decryptedJpegBytes: ByteArray?
    ): CloudUploadResult = withContext(Dispatchers.IO) {
        try {
            var uploadedObjectPath: String? = null

            if (decryptedJpegBytes != null && decryptedJpegBytes.isNotEmpty()) {
                val objectPath = "incidents/${incident.id}.jpg"
                val storageUrl = "$baseUrl/storage/v1/object/$bucketName/$objectPath"
                val storageResp = transport.request(
                    method = "POST",
                    url = storageUrl,
                    headers = mapOf(
                        "apikey" to publishableKey,
                        "Content-Type" to "image/jpeg",
                        "x-upsert" to "true"
                    ),
                    bodyBytes = decryptedJpegBytes
                )
                if (storageResp.code !in 200..299) {
                    return@withContext CloudUploadResult.Failure(
                        "Supabase Storage upload failed (HTTP ${storageResp.code}): ${storageResp.body.ifBlank { "Check bucket '$bucketName' & storage RLS policies." }}"
                    )
                }
                uploadedObjectPath = "$bucketName/$objectPath"
            }

            val payload = buildIncidentJson(incident, uploadedObjectPath).toByteArray(Charsets.UTF_8)

            val restUrl = "$baseUrl/rest/v1/$tableName?on_conflict=id"
            val restResp = transport.request(
                method = "POST",
                url = restUrl,
                headers = mapOf(
                    "apikey" to publishableKey,
                    "Content-Type" to "application/json",
                    "Prefer" to "resolution=merge-duplicates,return=minimal"
                ),
                bodyBytes = payload
            )

            if (restResp.code !in 200..299) {
                return@withContext CloudUploadResult.Failure(
                    "Supabase DB upsert failed (HTTP ${restResp.code}): ${restResp.body.ifBlank { "Ensure table '$tableName' & RLS policies exist (run supabase_setup.sql)." }}"
                )
            }

            val detail = if (uploadedObjectPath != null) {
                "Uploaded JPEG (${decryptedJpegBytes?.size ?: 0} bytes) to '$uploadedObjectPath' and synced metadata to '$tableName'."
            } else {
                "Synced incident metadata to '$tableName' (no photo attached)."
            }
            CloudUploadResult.Success(uploadedObjectPath, detail)
        } catch (t: Throwable) {
            CloudUploadResult.Failure("Network/Supabase error: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    override suspend fun testConnection(): SupabaseConnectionReport = withContext(Dispatchers.IO) {
        try {
            val bucketResp = transport.request(
                method = "GET",
                url = "$baseUrl/storage/v1/bucket",
                headers = mapOf("apikey" to publishableKey),
                bodyBytes = null
            )
            val tableResp = transport.request(
                method = "GET",
                url = "$baseUrl/rest/v1/$tableName?select=id&limit=1",
                headers = mapOf("apikey" to publishableKey),
                bodyBytes = null
            )

            val storageOk = bucketResp.code in 200..299 && bucketResp.body.contains(bucketName)
            val tableOk = tableResp.code in 200..299

            val summary = buildString {
                append("Endpoint: $baseUrl\n")
                append("Storage bucket '$bucketName': ")
                append(if (storageOk) "Ready" else "Not found or hidden by RLS (HTTP ${bucketResp.code})")
                append("\nTable '$tableName': ")
                append(if (tableOk) "Ready" else "Missing or RLS-blocked (HTTP ${tableResp.code})")
                if (!storageOk || !tableOk) {
                    append("\nRun supabase_setup.sql in your Supabase SQL Editor to create the bucket, table, and policies.")
                }
            }

            SupabaseConnectionReport(
                reachable = bucketResp.code > 0 || tableResp.code > 0,
                storageReady = storageOk,
                tableReady = tableOk,
                summary = summary
            )
        } catch (t: Throwable) {
            SupabaseConnectionReport(
                reachable = false,
                storageReady = false,
                tableReady = false,
                summary = "Connection failed: ${t.javaClass.simpleName}: ${t.message}"
            )
        }
    }

    private fun buildIncidentJson(incident: SecurityIncident, uploadedObjectPath: String?): String {
        val bucketJson = if (uploadedObjectPath != null) jsonString(bucketName) else "null"
        val objectJson = if (uploadedObjectPath != null) jsonString(uploadedObjectPath) else "null"
        return buildString {
            append('{')
            append("\"id\":").append(jsonString(incident.id)).append(',')
            append("\"occurred_at_epoch_millis\":").append(incident.occurredAtEpochMillis).append(',')
            append("\"failed_attempt_count\":").append(incident.failedAttemptCount).append(',')
            append("\"capture_status\":").append(jsonString(incident.captureStatus.name)).append(',')
            append("\"capture_detail\":").append(jsonString(incident.captureDetail)).append(',')
            append("\"incident_status\":").append(jsonString(incident.incidentStatus.name)).append(',')
            append("\"trigger_source\":").append(jsonString(incident.triggerSource)).append(',')
            append("\"android_api_level\":").append(incident.androidApiLevel).append(',')
            append("\"storage_bucket\":").append(bucketJson).append(',')
            append("\"storage_object_path\":").append(objectJson)
            append('}')
        }
    }

    private fun jsonString(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch < ' ') {
                    sb.append(String.format("\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }
}
