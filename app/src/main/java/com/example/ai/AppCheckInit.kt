package com.example.ai

import android.content.Context
import android.content.Intent
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

/**
 * Configures Firebase App Check before any Firebase AI Logic call is made.
 * Safely no-ops when Firebase is not configured in the build (e.g. GitHub APKs without google-services.json).
 */
fun configureAppCheck(context: Context, intent: Intent? = null) {
    val app = FirebaseApp.getApps(context).firstOrNull()
        ?: FirebaseApp.initializeApp(context)
        ?: return

    val appCheck = Firebase.appCheck(app)
    if (BuildConfig.DEBUG) {
        val token = intent?.getStringExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")
        if (!token.isNullOrBlank()) {
            context.getSharedPreferences(
                "com.google.firebase.appcheck.debug.store.${app.persistenceKey}",
                Context.MODE_PRIVATE
            )
                .edit()
                .putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", token)
                .commit()
        }
        appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    } else {
        val resId = context.resources.getIdentifier("recaptcha_site_key", "string", context.packageName)
        val siteKey = if (resId != 0) context.getString(resId) else ""
        if (siteKey.isNotBlank()) {
            appCheck.installAppCheckProviderFactory(RecaptchaAppCheckProviderFactory.getInstance(siteKey))
        }
    }
}
