package com.example.youtube

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.util.Log
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object YouTubeOAuthHelper {

    private const val TAG = "YouTubeOAuth"
    const val SCOPE_YOUTUBE_READONLY = "https://www.googleapis.com/auth/youtube.readonly"
    const val SCOPE_YOUTUBE_UPLOAD = "https://www.googleapis.com/auth/youtube.upload"

    val requestedScopes: List<Scope> = listOf(
        Scope(SCOPE_YOUTUBE_READONLY),
        Scope(SCOPE_YOUTUBE_UPLOAD)
    )

    private val revokeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    sealed interface AuthorizationOutcome {
        data class Authorized(val accessToken: String) : AuthorizationOutcome
        data class NeedsConsent(val intentSenderRequest: IntentSenderRequest) : AuthorizationOutcome
        data class Error(val message: String) : AuthorizationOutcome
    }

    tailrec fun Context?.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    suspend fun requestYouTubeAuthorization(context: Context): AuthorizationOutcome {
        val activity = context.findActivity()
            ?: return AuthorizationOutcome.Error("Unable to start YouTube authorization without an Activity.")
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(requestedScopes)
                .build()
            val result = Identity.getAuthorizationClient(activity).authorize(request).await()
            val pendingIntent = result.pendingIntent
            if (result.hasResolution() && pendingIntent != null) {
                AuthorizationOutcome.NeedsConsent(
                    IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                )
            } else {
                val token = result.accessToken
                if (!token.isNullOrBlank()) {
                    AuthorizationOutcome.Authorized(token)
                } else {
                    AuthorizationOutcome.Error("No access token returned by Google Play services.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            Log.w(TAG, "YouTube OAuth authorization ApiException code=${e.statusCode}", e)
            AuthorizationOutcome.Error(mapApiErrorMessage(e))
        } catch (e: Exception) {
            Log.w(TAG, "YouTube OAuth authorization failed", e)
            AuthorizationOutcome.Error(e.localizedMessage ?: "YouTube authorization failed.")
        }
    }

    fun parseAuthorizationResult(context: Context, intent: Intent?): Result<String> {
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Missing Activity context"))
        if (intent == null) {
            return Result.failure(IllegalStateException("Authorization response was empty."))
        }
        return try {
            val authResult = Identity.getAuthorizationClient(activity)
                .getAuthorizationResultFromIntent(intent)
            val token = authResult.accessToken
            if (!token.isNullOrBlank()) {
                Result.success(token)
            } else {
                Result.failure(IllegalStateException("No YouTube access token returned."))
            }
        } catch (e: ApiException) {
            Log.w(TAG, "Failed to parse authorization intent code=${e.statusCode}", e)
            Result.failure(IllegalStateException(mapApiErrorMessage(e), e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun disconnectYouTubeAccess(
        accessToken: String?
    ) {
        if (accessToken.isNullOrBlank()) return
        withContext(Dispatchers.IO) {
            try {
                val body = FormBody.Builder()
                    .add("token", accessToken)
                    .build()
                val req = Request.Builder()
                    .url("https://oauth2.googleapis.com/revoke")
                    .post(body)
                    .build()
                revokeClient.newCall(req).execute().close()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "OAuth token revocation request failed: ${e.message}")
            }
        }
    }

    private fun mapApiErrorMessage(e: ApiException): String = when (e.statusCode) {
        16 -> "Authorization was cancelled."
        10 -> "OAuth client configuration mismatch (check Google Cloud OAuth consent & SHA-1)."
        7 -> "Network error while contacting Google authorization services."
        else -> e.localizedMessage ?: "Google authorization failed (code ${e.statusCode})."
    }
}
