package com.apps.kinety_mobile.platform.http

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.headers
import io.ktor.client.request.prepareRequest
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpMethod
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.ContentType
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

/** Respuesta HTTP ya leída: código, cuerpo y cabeceras. */
class HttpResult(
    val code: Int,
    val bytes: ByteArray,
    private val headers: Map<String, String>
) {
    val body: String get() = bytes.decodeToString()
    fun header(name: String): String? = headers[name.lowercase()]
}

/** Motor HTTP de cada plataforma: OkHttp en Android, NSURLSession en iOS. */
internal expect fun createPlatformHttpClient(): HttpClient

/**
 * Cliente HTTP común. Reemplaza a `HttpURLConnection`, que solo existe en Android:
 * mismos tiempos de espera y el cuerpo de error se lee igual que el de éxito.
 */
object KinetyHttp {
    private val client: HttpClient by lazy {
        createPlatformHttpClient().config {
            expectSuccess = false
            followRedirects = true
            install(HttpTimeout)
        }
    }

    suspend fun send(
        method: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null,
        contentType: String? = null,
        connectTimeoutMs: Long = 10_000,
        readTimeoutMs: Long = 15_000
    ): HttpResult {
        // Ktor no deja poner Content-Type como cabecera suelta: va con el cuerpo.
        val headerContentType = headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value
        val plainHeaders = headers.filterKeys { !it.equals("Content-Type", true) }
        val bodyContentType = contentType ?: headerContentType
        val response: HttpResponse = client.request {
            this.method = HttpMethod.parse(method.uppercase())
            url(url)
            timeout {
                connectTimeoutMillis = connectTimeoutMs
                socketTimeoutMillis = readTimeoutMs
                requestTimeoutMillis = connectTimeoutMs + readTimeoutMs * 2
            }
            headers { plainHeaders.forEach { (k, v) -> append(k, v) } }
            if (body != null) {
                setBody(ByteArrayContent(body, bodyContentType?.let { ContentType.parse(it) }))
            }
        }
        val bytes = response.bodyAsBytes()
        val responseHeaders = buildMap {
            response.headers.names().forEach { name ->
                response.headers[name]?.let { put(name.lowercase(), it) }
            }
        }
        return HttpResult(response.status.value, bytes, responseHeaders)
    }

    suspend fun sendText(
        method: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
        body: String? = null,
        contentType: String? = null,
        connectTimeoutMs: Long = 10_000,
        readTimeoutMs: Long = 15_000
    ): HttpResult = send(
        method = method,
        url = url,
        headers = headers,
        body = body?.encodeToByteArray(),
        contentType = contentType,
        connectTimeoutMs = connectTimeoutMs,
        readTimeoutMs = readTimeoutMs
    )

    /**
     * Abre un flujo de texto (Server-Sent Events) y entrega cada línea a [onLine].
     * Si el servidor responde con error, se llama a [onError] con el código y el cuerpo.
     */
    suspend fun streamLines(
        url: String,
        headers: Map<String, String>,
        connectTimeoutMs: Long,
        readTimeoutMs: Long,
        onError: (code: Int, body: String) -> Nothing,
        onLine: suspend (String) -> Unit
    ) {
        client.prepareRequest {
            method = HttpMethod.Get
            url(url)
            timeout {
                connectTimeoutMillis = connectTimeoutMs
                socketTimeoutMillis = readTimeoutMs
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
            headers { headers.forEach { (k, v) -> append(k, v) } }
        }.execute { response ->
            val code = response.status.value
            if (code !in 200..299) {
                onError(code, response.bodyAsBytes().decodeToString())
            }
            val channel = response.bodyAsChannel()
            while (currentCoroutineContext().isActive) {
                val line = channel.readUTF8Line() ?: break
                onLine(line)
            }
        }
    }

    /** Cuerpo multipart/form-data con un solo archivo, igual al que armaba Android a mano. */
    fun multipartBody(
        boundary: String,
        fieldName: String,
        filename: String,
        contentType: String,
        bytes: ByteArray
    ): ByteArray {
        val lineEnd = "\r\n"
        val head = buildString {
            append("--$boundary$lineEnd")
            append("Content-Disposition: form-data; name=\"$fieldName\"; filename=\"$filename\"$lineEnd")
            append("Content-Type: $contentType$lineEnd$lineEnd")
        }.encodeToByteArray()
        val tail = "$lineEnd--$boundary--$lineEnd".encodeToByteArray()
        return head + bytes + tail
    }
}

/** Codifica un valor para una URL o un formulario, como `URLEncoder.encode(value, "UTF-8")`. */
fun urlEncode(value: String): String {
    val sb = StringBuilder()
    for (byte in value.encodeToByteArray()) {
        val c = (byte.toInt() and 0xFF)
        val ch = c.toChar()
        when {
            ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '.' || ch == '-' || ch == '*' || ch == '_' -> sb.append(ch)
            ch == ' ' -> sb.append('+')
            else -> {
                sb.append('%')
                sb.append("0123456789ABCDEF"[c shr 4])
                sb.append("0123456789ABCDEF"[c and 0x0F])
            }
        }
    }
    return sb.toString()
}
