package com.example.core

import android.content.Context
import com.google.firebase.FirebaseApp

data class FirebaseStatus(
  val isConfigured: Boolean,
  val webClientIdAvailable: Boolean,
  val messageAr: String,
)

object FirebaseAvailability {
  fun inspect(context: Context): FirebaseStatus {
    val hasFirebaseApp =
      try {
        FirebaseApp.getApps(context).isNotEmpty()
      } catch (_: Throwable) {
        false
      }

    val webClientIdRes =
      context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    val hasWebClientId =
      webClientIdRes != 0 &&
        runCatching { context.getString(webClientIdRes).isNotBlank() }.getOrDefault(false)

    val message =
      if (hasFirebaseApp) {
        "خدمات Firebase السحابية مفعّلة وجاهزة."
      } else {
        "الوضع المحلي نشط (google-services.json غير مضاف — جميع السجلات محفوظة محلياً ومحرك البناء يعمل بشكل كامل)."
      }

    return FirebaseStatus(
      isConfigured = hasFirebaseApp,
      webClientIdAvailable = hasWebClientId,
      messageAr = message,
    )
  }
}
