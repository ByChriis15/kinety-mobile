package com.apps.kinety_mobile.data.remote

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

sealed class ClerkAuthOutcome {
    data class Complete(
        val sessionId: String,
        val clientToken: String,
        val jwt: String
    ) : ClerkAuthOutcome()

    data class NeedsVerification(
        val attemptId: String,
        val clientToken: String,
        val isSignUp: Boolean,
        val hint: String
    ) : ClerkAuthOutcome()
}

data class ClerkOAuthStart(
    val signInId: String,
    val clientToken: String,
    val externalVerificationUrl: String
)

data class ClerkJwtRefresh(
    val jwt: String,
    val sessionId: String,
    val clientToken: String
)

class ClerkSessionExpiredException(message: String) : Exception(message)

private class ClerkHttpException(val code: Int, message: String) : Exception(message)

/**
 * Native REST client for Clerk Frontend API (?_is_native=true).
 * Dynamically derives the Clerk Frontend API host from any pk_test_* or pk_live_* publishable key.
 */
object ClerkAuthClient {

    fun decodeFrontendApiHost(publishableKey: String): String? {
        val clean = publishableKey.trim()
        val encoded = when {
            clean.startsWith("pk_test_") -> clean.removePrefix("pk_test_")
            clean.startsWith("pk_live_") -> clean.removePrefix("pk_live_")
            else -> return null
        }
        return try {
            val decoded = String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
                .trim()
                .removeSuffix("$")
            if (decoded.contains(".")) decoded else null
        } catch (_: Exception) {
            null
        }
    }

    private fun fapiBaseUrl(publishableKey: String): String {
        val host = decodeFrontendApiHost(publishableKey)
            ?: throw IllegalArgumentException("Clerk Publishable Key inválida (debe iniciar con pk_test_ o pk_live_)")
        return "https://$host/v1"
    }

    suspend fun startOAuth(
        publishableKey: String,
        strategy: String, // "oauth_google" or "oauth_github"
        redirectUrl: String = "kinety://oauth-callback"
    ): Result<ClerkOAuthStart> = withContext(Dispatchers.IO) {
        try {
            val base = fapiBaseUrl(publishableKey)
            val form = buildForm(
                "strategy" to strategy,
                "redirect_url" to redirectUrl
            )
            val resp = postForm("$base/client/sign_ins?_is_native=true", form, clientToken = null)
            val token = resp.authHeader
            val responseObj = resp.json.optJSONObject("response") ?: resp.json
            val signInId = responseObj.optString("id")
            val verification = responseObj.optJSONObject("first_factor_verification")
            val externalUrl = verification?.optString("external_verification_redirect_url").orEmpty()

            if (externalUrl.isBlank()) {
                Result.failure(Exception("Clerk no devolvió la URL de autorización OAuth para $strategy"))
            } else {
                Result.success(ClerkOAuthStart(signInId, token, externalUrl))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun completeOAuthCallback(
        publishableKey: String,
        signInId: String,
        clientToken: String,
        rotatingTokenNonce: String? = null
    ): Result<ClerkAuthOutcome.Complete> = withContext(Dispatchers.IO) {
        try {
            val base = fapiBaseUrl(publishableKey)
            val nonceQuery = if (!rotatingTokenNonce.isNullOrBlank()) {
                "&rotating_token_nonce=${URLEncoder.encode(rotatingTokenNonce, "UTF-8")}"
            } else ""

            // Exchange rotating_token_nonce on the sign_in attempt to get the rotated client token & session
            val signInResp = getJson(
                "$base/client/sign_ins/$signInId?_is_native=true$nonceQuery",
                clientToken
            )
            var activeToken = signInResp.authHeader.ifBlank { clientToken }
            val signInObj = signInResp.json.optJSONObject("response") ?: signInResp.json
            val metaClient = signInResp.json.optJSONObject("meta")?.optJSONObject("client")

            var sessionId = signInObj.optString("created_session_id")
            if (sessionId.isBlank() || sessionId == "null") {
                sessionId = metaClient?.optString("last_active_session_id").orEmpty()
            }
            if (sessionId.isBlank() || sessionId == "null") {
                val sessions = metaClient?.optJSONArray("sessions")
                if (sessions != null && sessions.length() > 0) {
                    sessionId = sessions.optJSONObject(0)?.optString("id").orEmpty()
                }
            }

            // If user is new via OAuth, Clerk marks sign_in verification as "transferable" -> transfer to sign_up
            if (sessionId.isBlank() || sessionId == "null") {
                val verStatus = signInObj.optJSONObject("first_factor_verification")?.optString("status")
                if (verStatus == "transferable") {
                    val transferResp = postForm(
                        "$base/client/sign_ups?_is_native=true",
                        buildForm("transfer" to "true"),
                        clientToken = activeToken
                    )
                    activeToken = transferResp.authHeader.ifBlank { activeToken }
                    val transferObj = transferResp.json.optJSONObject("response") ?: transferResp.json
                    sessionId = transferObj.optString("created_session_id")
                }
            }

            // Fallback: fetch /v1/client with the rotated token
            if (sessionId.isBlank() || sessionId == "null") {
                val clientResp = getJson("$base/client?_is_native=true", activeToken)
                activeToken = clientResp.authHeader.ifBlank { activeToken }
                val clientObj = clientResp.json.optJSONObject("response") ?: clientResp.json
                sessionId = clientObj.optString("last_active_session_id")
                if (sessionId.isBlank() || sessionId == "null") {
                    val sessions = clientObj.optJSONArray("sessions")
                    if (sessions != null && sessions.length() > 0) {
                        sessionId = sessions.optJSONObject(0)?.optString("id").orEmpty()
                    }
                }
            }

            if (sessionId.isBlank() || sessionId == "null") {
                Result.failure(Exception("No se pudo completar la sesión después de volver del navegador. Intenta de nuevo."))
            } else {
                val jwt = fetchJwt(base, sessionId, activeToken)
                Result.success(ClerkAuthOutcome.Complete(sessionId, activeToken, jwt))
            }
        } catch (e: Exception) {
            Result.failure(Exception(translateClerkError(e.message)))
        }
    }

    suspend fun signInWithPassword(
        publishableKey: String,
        email: String,
        password: String
    ): Result<ClerkAuthOutcome> = withContext(Dispatchers.IO) {
        try {
            val base = fapiBaseUrl(publishableKey)
            val form = buildForm(
                "identifier" to email.trim(),
                "password" to password,
                "strategy" to "password"
            )
            val resp = postForm("$base/client/sign_ins?_is_native=true", form, clientToken = null)
            parseSignInResponse(base, resp)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun requestEmailCodeSignIn(
        publishableKey: String,
        email: String
    ): Result<ClerkAuthOutcome> = withContext(Dispatchers.IO) {
        try {
            val base = fapiBaseUrl(publishableKey)
            val form = buildForm(
                "identifier" to email.trim(),
                "strategy" to "email_code"
            )
            val resp = postForm("$base/client/sign_ins?_is_native=true", form, clientToken = null)
            parseSignInResponse(base, resp)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifySignInEmailCode(
        publishableKey: String,
        signInId: String,
        code: String,
        clientToken: String
    ): Result<ClerkAuthOutcome> = withContext(Dispatchers.IO) {
        try {
            val base = fapiBaseUrl(publishableKey)
            val form = buildForm(
                "strategy" to "email_code",
                "code" to code.trim()
            )
            val resp = postForm(
                "$base/client/sign_ins/$signInId/attempt_first_factor?_is_native=true",
                form,
                clientToken = clientToken
            )
            parseSignInResponse(base, resp, fallbackToken = clientToken)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signUp(
        publishableKey: String,
        fullName: String,
        username: String,
        email: String,
        password: String
    ): Result<ClerkAuthOutcome> = withContext(Dispatchers.IO) {
        try {
            val base = fapiBaseUrl(publishableKey)
            val parts = fullName.trim().split(" ", limit = 2)
            val firstName = parts.firstOrNull().orEmpty()
            val lastName = parts.getOrNull(1).orEmpty()

            val form = buildForm(
                "first_name" to firstName,
                "last_name" to lastName,
                "username" to username.trim(),
                "email_address" to email.trim(),
                "password" to password
            )
            val resp = postForm("$base/client/sign_ups?_is_native=true", form, clientToken = null)
            val json = resp.json
            val token = resp.authHeader.ifBlank { "" }
            val responseObj = json.optJSONObject("response") ?: json
            val status = responseObj.optNonNullString("status")
            val signUpId = responseObj.optNonNullString("id")
            val sessionId = responseObj.optNonNullString("created_session_id")

            if (status == "complete" && sessionId.isNotBlank()) {
                val jwt = fetchJwt(base, sessionId, token)
                Result.success(ClerkAuthOutcome.Complete(sessionId, token, jwt))
            } else {
                // Prepare email_code verification
                postForm(
                    "$base/client/sign_ups/$signUpId/prepare_verification?_is_native=true",
                    buildForm("strategy" to "email_code"),
                    clientToken = token
                )
                Result.success(
                    ClerkAuthOutcome.NeedsVerification(
                        attemptId = signUpId,
                        clientToken = token,
                        isSignUp = true,
                        hint = "Enviamos un código de verificación a ${email.trim()}"
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifySignUpEmailCode(
        publishableKey: String,
        signUpId: String,
        code: String,
        clientToken: String
    ): Result<ClerkAuthOutcome> = withContext(Dispatchers.IO) {
        try {
            val base = fapiBaseUrl(publishableKey)
            val resp = postForm(
                "$base/client/sign_ups/$signUpId/attempt_verification?_is_native=true",
                buildForm("strategy" to "email_code", "code" to code.trim()),
                clientToken = clientToken
            )
            val responseObj = resp.json.optJSONObject("response") ?: resp.json
            val token = resp.authHeader.ifBlank { clientToken }
            val sessionId = responseObj.optNonNullString("created_session_id")
            if (sessionId.isNotBlank()) {
                val jwt = fetchJwt(base, sessionId, token)
                Result.success(ClerkAuthOutcome.Complete(sessionId, token, jwt))
            } else {
                val missing = extractStringList(responseObj.optJSONArray("missing_fields"))
                val unverified = extractStringList(responseObj.optJSONArray("unverified_fields"))
                val detail = when {
                    missing.isNotEmpty() ->
                        "Faltan campos requeridos para completar la cuenta: ${missing.joinToString(", ")}"
                    unverified.isNotEmpty() ->
                        "Aún quedan verificaciones pendientes: ${unverified.joinToString(", ")}"
                    else ->
                        "No se pudo completar la verificación de cuenta (estado: ${responseObj.optNonNullString("status")})"
                }
                Result.failure(Exception(detail))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshSessionJwt(
        publishableKey: String,
        sessionId: String,
        clientToken: String
    ): Result<ClerkJwtRefresh> = withContext(Dispatchers.IO) {
        try {
            val base = fapiBaseUrl(publishableKey)
            try {
                val resp = postForm("$base/client/sessions/$sessionId/tokens?_is_native=true", "", clientToken)
                val jwt = resp.json.optString("jwt")
                val rotatedToken = resp.authHeader.ifBlank { clientToken }
                if (jwt.isNotBlank()) {
                    return@withContext Result.success(ClerkJwtRefresh(jwt, sessionId, rotatedToken))
                }
            } catch (firstErr: ClerkHttpException) {
                if (firstErr.code !in listOf(401, 403, 404)) {
                    return@withContext Result.failure(firstErr)
                }
            }

            // Fallback recovery: query /v1/client to pick up any rotated token or active session
            val clientResp = getJson("$base/client?_is_native=true", clientToken)
            val rotatedToken = clientResp.authHeader.ifBlank { clientToken }
            val clientObj = clientResp.json.optJSONObject("response") ?: clientResp.json
            var activeSessionId = clientObj.optNonNullString("last_active_session_id")
            if (activeSessionId.isBlank()) {
                val sessions = clientObj.optJSONArray("sessions")
                if (sessions != null) {
                    for (i in 0 until sessions.length()) {
                        val s = sessions.optJSONObject(i) ?: continue
                        if (s.optString("status") == "active") {
                            activeSessionId = s.optNonNullString("id")
                            break
                        }
                    }
                }
            }

            if (activeSessionId.isBlank()) {
                return@withContext Result.failure(
                    ClerkSessionExpiredException("Tu sesión expiró. Inicia sesión nuevamente.")
                )
            }

            val retryResp = postForm("$base/client/sessions/$activeSessionId/tokens?_is_native=true", "", rotatedToken)
            val jwt = retryResp.json.optString("jwt")
            val finalToken = retryResp.authHeader.ifBlank { rotatedToken }
            if (jwt.isBlank()) {
                Result.failure(ClerkSessionExpiredException("Tu sesión expiró. Inicia sesión nuevamente."))
            } else {
                Result.success(ClerkJwtRefresh(jwt, activeSessionId, finalToken))
            }
        } catch (e: ClerkHttpException) {
            if (e.code == 401 || e.code == 403) {
                Result.failure(ClerkSessionExpiredException(e.message ?: "Tu sesión expiró. Inicia sesión nuevamente."))
            } else {
                Result.failure(e)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signOut(
        publishableKey: String,
        sessionId: String,
        clientToken: String
    ) = withContext(Dispatchers.IO) {
        try {
            if (publishableKey.isBlank() || sessionId.isBlank() || clientToken.isBlank()) return@withContext
            val base = fapiBaseUrl(publishableKey)
            postForm("$base/client/sessions/$sessionId/end?_is_native=true", "", clientToken)
        } catch (_: Exception) {
            // Best-effort remote sign-out
        }
    }

    private fun parseSignInResponse(
        base: String,
        resp: FapiResponse,
        fallbackToken: String = ""
    ): Result<ClerkAuthOutcome> {
        val token = resp.authHeader.ifBlank { fallbackToken }
        val responseObj = resp.json.optJSONObject("response") ?: resp.json
        val status = responseObj.optString("status")
        val signInId = responseObj.optString("id")

        return when (status) {
            "complete" -> {
                val sessionId = responseObj.optString("created_session_id")
                if (sessionId.isBlank()) {
                    Result.failure(Exception("Clerk no devolvió session_id"))
                } else {
                    val jwt = fetchJwt(base, sessionId, token)
                    Result.success(ClerkAuthOutcome.Complete(sessionId, token, jwt))
                }
            }
            "needs_first_factor", "needs_second_factor" -> {
                // Trigger email_code if available
                val factors = responseObj.optJSONArray("supported_first_factors")
                    ?: responseObj.optJSONArray("supported_second_factors")
                var emailAddressId: String? = null
                if (factors != null) {
                    for (i in 0 until factors.length()) {
                        val f = factors.optJSONObject(i)
                        if (f?.optString("strategy") == "email_code") {
                            emailAddressId = f.optString("email_address_id")
                            break
                        }
                    }
                }
                if (!emailAddressId.isNullOrBlank()) {
                    val endpoint = if (status == "needs_second_factor") {
                        "$base/client/sign_ins/$signInId/prepare_second_factor?_is_native=true"
                    } else {
                        "$base/client/sign_ins/$signInId/prepare_first_factor?_is_native=true"
                    }
                    postForm(
                        endpoint,
                        buildForm("strategy" to "email_code", "email_address_id" to emailAddressId),
                        clientToken = token
                    )
                }
                Result.success(
                    ClerkAuthOutcome.NeedsVerification(
                        attemptId = signInId,
                        clientToken = token,
                        isSignUp = false,
                        hint = "Ingresa el código enviado a tu correo electrónico"
                    )
                )
            }
            else -> Result.failure(Exception("Estado de inicio de sesión no soportado: $status"))
        }
    }

    private fun fetchJwt(base: String, sessionId: String, clientToken: String): String {
        val resp = postForm("$base/client/sessions/$sessionId/tokens?_is_native=true", "", clientToken)
        val jwt = resp.json.optString("jwt")
        if (jwt.isBlank()) {
            throw Exception("No se pudo obtener el token JWT de sesión de Clerk")
        }
        return jwt
    }

    private data class FapiResponse(val json: JSONObject, val authHeader: String)

    private fun getJson(urlStr: String, clientToken: String?): FapiResponse {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            if (!clientToken.isNullOrBlank()) {
                setRequestProperty("Authorization", clientToken)
            }
        }
        val code = conn.responseCode
        val authHeader = conn.getHeaderField("Authorization") ?: ""
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: "{}"
        val json = try { JSONObject(text) } catch (_: Exception) { JSONObject() }

        if (code !in 200..299) {
            val errors = json.optJSONArray("errors")
            val msg = errors?.optJSONObject(0)?.optString("long_message")
                ?.takeIf { it.isNotBlank() }
                ?: errors?.optJSONObject(0)?.optString("message")
                ?: "Error de autenticación (HTTP $code)"
            throw ClerkHttpException(code, translateClerkError(msg))
        }
        return FapiResponse(json, authHeader)
    }

    private fun postForm(urlStr: String, formBody: String, clientToken: String?): FapiResponse {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            setRequestProperty("Accept", "application/json")
            if (!clientToken.isNullOrBlank()) {
                setRequestProperty("Authorization", clientToken)
            }
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(formBody) }

        val code = conn.responseCode
        val authHeader = conn.getHeaderField("Authorization") ?: ""
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: "{}"
        val json = try { JSONObject(text) } catch (_: Exception) { JSONObject() }

        if (code !in 200..299) {
            val errors = json.optJSONArray("errors")
            val msg = errors?.optJSONObject(0)?.optString("long_message")
                ?.takeIf { it.isNotBlank() }
                ?: errors?.optJSONObject(0)?.optString("message")
                ?: "Error de autenticación (HTTP $code)"
            throw ClerkHttpException(code, translateClerkError(msg))
        }
        return FapiResponse(json, authHeader)
    }

    private fun translateClerkError(raw: String?): String {
        val m = raw?.trim().orEmpty()
        val lower = m.lowercase()
        return when {
            m.isBlank() -> "Error al iniciar sesión. Intenta nuevamente."
            "you are signed out" in lower || "signed out" in lower ->
                "La sesión expiró durante el inicio de sesión. Intenta nuevamente."
            "couldn't find your account" in lower ->
                "No encontramos una cuenta con ese correo electrónico."
            "password is incorrect" in lower || "incorrect password" in lower ->
                "Contraseña incorrecta. Verifica e intenta de nuevo."
            "verification code" in lower || "incorrect code" in lower ->
                "El código de verificación es incorrecto o ha expirado."
            "redirect url mismatch" in lower ->
                "La URL de redirección no está autorizada en Clerk."
            ("username" in lower) && ("already exists" in lower || "is taken" in lower) ->
                "Ese nombre de usuario ya está en uso. Prueba con otro."
            "already exists" in lower || "is taken" in lower ->
                "Este correo ya está registrado. Intenta iniciar sesión."
            "data breach" in lower || "pwned" in lower ->
                "Esta contraseña apareció en una filtración de datos. Por seguridad, elige una diferente."
            "not strong enough" in lower ->
                "La contraseña es muy débil o fácil de adivinar. Usa una combinación más única con mayúsculas, minúsculas, números y símbolos."
            "8 characters or more" in lower || "too short" in lower ->
                "La contraseña debe tener al menos 8 caracteres."
            "uppercase" in lower ->
                "La contraseña debe incluir al menos una letra mayúscula."
            "lowercase" in lower ->
                "La contraseña debe incluir al menos una letra minúscula."
            "special character" in lower ->
                "La contraseña debe incluir al menos un carácter especial (ej. !@#\$%)."
            "too many requests" in lower ->
                "Demasiados intentos. Espera unos segundos e intenta de nuevo."
            else -> m
        }
    }

    private fun JSONObject.optNonNullString(key: String): String {
        if (isNull(key)) return ""
        return optString(key, "").takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
    }

    private fun extractStringList(arr: org.json.JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val v = arr.optString(i, "")
                if (v.isNotBlank() && !v.equals("null", ignoreCase = true)) add(v)
            }
        }
    }

    private fun buildForm(vararg pairs: Pair<String, String>): String {
        return pairs
            .filter { it.second.isNotBlank() }
            .joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }
    }
}
