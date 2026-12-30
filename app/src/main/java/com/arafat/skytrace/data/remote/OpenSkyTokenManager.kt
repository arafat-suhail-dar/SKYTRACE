package com.arafat.skytrace.data.remote

import com.arafat.skytrace.data.local.PreferencesManager
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Manages optional user-supplied OpenSky OAuth2 client-credentials Bearer tokens.
 * Tokens expire after 30 minutes and are refreshed 30 seconds early.
 * No credentials are ever bundled or hardcoded in source code.
 */
class OpenSkyTokenManager(
    private val authService: OpenSkyAuthService,
    private val preferencesManager: PreferencesManager
) {
    private val mutex = Mutex()
    private var cachedToken: String? = null
    private var expiresAtMs: Long = 0L
    private var cachedClientId: String = ""

    suspend fun getAuthorizationHeader(forceRefresh: Boolean = false): String? = mutex.withLock {
        val prefs = preferencesManager.current()
        if (!prefs.hasOpenSkyCredentials) {
            cachedToken = null
            expiresAtMs = 0L
            cachedClientId = ""
            return@withLock null
        }

        val now = System.currentTimeMillis()
        if (
            !forceRefresh &&
            cachedToken != null &&
            cachedClientId == prefs.openSkyClientId &&
            now < expiresAtMs
        ) {
            return@withLock "Bearer $cachedToken"
        }

        return@withLock try {
            val response = authService.fetchToken(
                clientId = prefs.openSkyClientId,
                clientSecret = prefs.openSkyClientSecret
            )
            if (response.isSuccessful) {
                val body = response.body() ?: return@withLock null
                cachedToken = body.accessToken
                cachedClientId = prefs.openSkyClientId
                val refreshMarginMs = 30_000L
                expiresAtMs = now + (body.expiresIn * 1000L) - refreshMarginMs
                "Bearer ${body.accessToken}"
            } else {
                cachedToken = null
                expiresAtMs = 0L
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun invalidate() {
        cachedToken = null
        expiresAtMs = 0L
    }
}
