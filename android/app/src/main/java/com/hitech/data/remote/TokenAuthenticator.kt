package com.hitech.data.remote

import com.hitech.data.local.TokenStore
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import retrofit2.HttpException

/**
 * Called by OkHttp when the server answers 401. Refreshes the token pair once and retries.
 * If the refresh token is rejected, the session is cleared => the UI drops back to Login.
 */
class TokenAuthenticator @Inject constructor(
    private val store: TokenStore,
    private val authApi: AuthApi,
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.header(RETRY_HEADER) != null) return null // already retried once

        // Serialise: parallel 401s must not refresh in parallel (refresh tokens are single-use)
        synchronized(this) {
            val session = runBlocking { store.session.first() } ?: return null
            val sentToken = response.request.header("Authorization")?.removePrefix("Bearer ")

            // Another call already refreshed while we waited for the lock
            if (sentToken != session.accessToken) return retryWith(response, session.accessToken)

            return try {
                val fresh = runBlocking { authApi.refresh(RefreshRequest(session.refreshToken)) }
                runBlocking { store.saveTokens(fresh) }
                retryWith(response, fresh.accessToken)
            } catch (e: HttpException) {
                if (e.code() == 401 || e.code() == 403) runBlocking { store.clear() }
                null
            } catch (e: IOException) {
                null // offline: keep the session, the call just fails
            }
        }
    }

    private fun retryWith(response: Response, token: String): Request =
        response.request.newBuilder()
            .header("Authorization", "Bearer $token")
            .header(RETRY_HEADER, "1")
            .build()

    private companion object {
        const val RETRY_HEADER = "X-Auth-Retry"
    }
}
