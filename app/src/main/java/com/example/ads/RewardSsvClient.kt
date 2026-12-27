package com.example.ads

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.delay
import org.json.JSONObject

sealed interface RewardSsvSessionResult {
  data class Prepared(
    val sessionId: String,
    val sessionNonce: String,
    val sessionToken: String,
    val customData: String,
  ) : RewardSsvSessionResult

  data class Unconfigured(val reason: String) : RewardSsvSessionResult

  data class Rejected(val reason: String) : RewardSsvSessionResult

  data class NetworkError(val reason: String) : RewardSsvSessionResult
}

sealed interface RewardSsvClaimResult {
  data class Verified(
    val sessionId: String,
    val transactionId: String,
    val targetId: String,
    val creditsGranted: Int,
  ) : RewardSsvClaimResult

  data class Pending(val reason: String) : RewardSsvClaimResult

  data class Rejected(val reason: String) : RewardSsvClaimResult

  data class Unconfigured(val reason: String) : RewardSsvClaimResult

  data class NetworkError(val reason: String) : RewardSsvClaimResult
}

interface RewardSsvVerifier {
  suspend fun prepareRewardSession(adUnitId: String, targetId: String): RewardSsvSessionResult

  suspend fun claimVerifiedReward(sessionId: String, sessionToken: String): RewardSsvClaimResult
}

/**
 * HTTPS client communicating with Pocket PDF's Cloudflare Worker SSV endpoints:
 * - POST /createRewardAdSession
 * - POST /claimRewardAdSession (with Authorization: Bearer <sessionToken>)
 *
 * Strictly enforces HTTPS, bounded response reading (64 KB), and fail-closed verification.
 */
class HttpRewardSsvVerifier(
  private val baseUrlProvider: () -> String = { AdConfig.ssvBaseUrl },
  private val pollAttempts: Int = 6,
  private val initialPollDelayMs: Long = 800L,
) : RewardSsvVerifier {

  override suspend fun prepareRewardSession(
    adUnitId: String,
    targetId: String,
  ): RewardSsvSessionResult {
    val baseUrl = baseUrlProvider().trim().trimEnd('/')
    if (!AdConfig.isValidHttpsSsvUrl(baseUrl)) {
      return RewardSsvSessionResult.Unconfigured(
        "Server-side reward verification endpoint is not configured for this build."
      )
    }

    val payload =
      JSONObject()
        .put("ad_unit_id", adUnitId)
        .put("target_id", targetId)
        .toString()

    val http =
      executeHttpsJsonPost(
        endpointUrl = "$baseUrl/createRewardAdSession",
        jsonBody = payload,
        bearerToken = null,
      )
        ?: return RewardSsvSessionResult.NetworkError(
          "Could not reach reward verification server. Please check your connection."
        )

    val body = http.json
    if (http.statusCode !in 200..299 || body == null || !body.optBoolean("ok", false)) {
      val err = body?.optString("error").orEmpty().ifBlank {
        "Unable to start verified reward session (HTTP ${http.statusCode})."
      }
      return RewardSsvSessionResult.Rejected(err)
    }

    val sessionId = body.optString("sessionId", "").trim()
    val sessionNonce = body.optString("sessionNonce", "").trim()
    val sessionToken = body.optString("sessionToken", "").trim()
    val customData = body.optString("customData", "").trim()

    if (sessionId.isBlank() || sessionNonce.isBlank() || sessionToken.length < 32 || customData.isBlank()) {
      return RewardSsvSessionResult.Rejected("Incomplete verification session returned by server.")
    }

    return RewardSsvSessionResult.Prepared(
      sessionId = sessionId,
      sessionNonce = sessionNonce,
      sessionToken = sessionToken,
      customData = customData,
    )
  }

  override suspend fun claimVerifiedReward(
    sessionId: String,
    sessionToken: String,
  ): RewardSsvClaimResult {
    val baseUrl = baseUrlProvider().trim().trimEnd('/')
    if (!AdConfig.isValidHttpsSsvUrl(baseUrl)) {
      return RewardSsvClaimResult.Unconfigured(
        "Server-side reward verification endpoint is not configured for this build."
      )
    }
    if (sessionId.isBlank() || sessionToken.length < 32) {
      return RewardSsvClaimResult.Rejected("Missing reward verification session credentials.")
    }

    val payload = JSONObject().put("session_id", sessionId).toString()
    var lastPendingReason = "Awaiting Google AdMob server-side verification."

    for (attempt in 0 until pollAttempts.coerceAtLeast(1)) {
      if (attempt > 0) {
        val backoff = (initialPollDelayMs * (1L shl (attempt - 1).coerceAtMost(3))).coerceAtMost(2_500L)
        delay(backoff)
      }

      val http =
        executeHttpsJsonPost(
          endpointUrl = "$baseUrl/claimRewardAdSession",
          jsonBody = payload,
          bearerToken = sessionToken,
        )
          ?: continue

      val body = http.json
      val granted = body?.optBoolean("granted", false) == true
      if (http.statusCode == 200 && granted) {
        val txId = body?.optString("transactionId", "").orEmpty().trim()
        val targetId = body?.optString("targetId", "").orEmpty().trim()
        val credits = body?.optInt("creditsGranted", 0) ?: 0
        if (txId.isBlank() || targetId.isBlank()) {
          return RewardSsvClaimResult.Rejected("Server verification response omitted transaction proof.")
        }
        return RewardSsvClaimResult.Verified(
          sessionId = sessionId,
          transactionId = txId,
          targetId = targetId,
          creditsGranted = credits,
        )
      }

      val status = body?.optString("status", "").orEmpty()
      val errMsg = body?.optString("error", "").orEmpty()

      if (http.statusCode == 202 || status == "pending") {
        lastPendingReason = errMsg.ifBlank { lastPendingReason }
        continue
      }

      if (http.statusCode in listOf(400, 401, 403, 404, 409, 410)) {
        return RewardSsvClaimResult.Rejected(
          errMsg.ifBlank { "Reward claim rejected by verification server (HTTP ${http.statusCode})." }
        )
      }
    }

    return RewardSsvClaimResult.Pending(
      "$lastPendingReason Credits are only awarded after AdMob server verification succeeds."
    )
  }

  private data class HttpJsonResult(
    val statusCode: Int,
    val json: JSONObject?,
  )

  private fun executeHttpsJsonPost(
    endpointUrl: String,
    jsonBody: String,
    bearerToken: String?,
  ): HttpJsonResult? {
    val parsedUrl = runCatching { URL(endpointUrl) }.getOrNull() ?: return null
    if (!parsedUrl.protocol.equals("https", ignoreCase = true)) return null
    if (parsedUrl.host.isNullOrBlank() || !parsedUrl.userInfo.isNullOrBlank()) return null

    var conn: HttpsURLConnection? = null
    return runCatching {
      conn = (parsedUrl.openConnection() as? HttpsURLConnection) ?: return null
      conn!!.apply {
        requestMethod = "POST"
        instanceFollowRedirects = false
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        useCaches = false
        doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        setRequestProperty("Accept", "application/json")
        setRequestProperty("Cache-Control", "no-store")
        if (!bearerToken.isNullOrBlank()) {
          setRequestProperty("Authorization", "Bearer $bearerToken")
        }
      }
      val payloadBytes = jsonBody.toByteArray(Charsets.UTF_8)
      conn!!.outputStream.use { out ->
        out.write(payloadBytes)
        out.flush()
      }
      val code = conn!!.responseCode
      val stream: InputStream? = if (code >= HttpURLConnection.HTTP_BAD_REQUEST) {
        conn!!.errorStream
      } else {
        conn!!.inputStream
      }
      val rawText = stream?.use { readBoundedUtf8(it, MAX_RESPONSE_BYTES) }.orEmpty()
      val parsedJson = runCatching {
        if (rawText.isBlank()) null else JSONObject(rawText)
      }.getOrNull()
      HttpJsonResult(statusCode = code, json = parsedJson)
    }.getOrNull().also {
      runCatching { conn?.disconnect() }
    }
  }

  private fun readBoundedUtf8(input: InputStream, maxBytes: Int): String {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(2048)
    var total = 0
    while (true) {
      val n = input.read(buf)
      if (n <= 0) break
      total += n
      if (total > maxBytes) break
      out.write(buf, 0, n)
    }
    return String(out.toByteArray(), Charsets.UTF_8)
  }

  companion object {
    private const val TIMEOUT_MS = 8_000
    private const val MAX_RESPONSE_BYTES = 64 * 1024
  }
}
