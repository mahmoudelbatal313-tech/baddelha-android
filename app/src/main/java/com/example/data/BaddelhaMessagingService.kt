package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.DeepLinkValidator
import com.example.MainActivity
import com.example.R
import com.example.security.DeviceIdentityManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Handles incoming Firebase Cloud Messaging (FCM) push notifications and multi-device token refreshes
 * for Baddelha (بدّلها), validating deep-link payloads before displaying notifications.
 */
class BaddelhaMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Suppress("DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val cleanToken = token.trim()
        if (cleanToken.length < 10 || cleanToken.length > 512) return
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull() ?: return

        serviceScope.launch {
            runCatching {
                val deviceId = DeviceIdentityManager(applicationContext)
                    .getOrCreateDeviceId()
                    .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                    .take(128)
                val dbId = applicationContext.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                db.collection("users")
                    .document(uid)
                    .collection("fcm_tokens")
                    .document(deviceId)
                    .set(
                        mapOf(
                            "deviceId" to deviceId,
                            "token" to cleanToken,
                            "platform" to "android",
                            "appVersion" to BuildConfig.VERSION_NAME,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                runCatching {
                    db.collection("users").document(uid).update(
                        mapOf(
                            "fcmToken" to cleanToken,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }.onFailure { err ->
                Log.w(TAG, "Deferred multi-device FCM token sync: ${err.message}")
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val title = message.notification?.title
            ?: data["titleAr"]?.takeIf { it.isNotBlank() }
            ?: data["title"]
            ?: getString(R.string.app_name)
        val body = message.notification?.body
            ?: data["bodyAr"]?.takeIf { it.isNotBlank() }
            ?: data["body"]
            ?: return

        val rawType = data["type"] ?: data[BaddelhaNotificationHelper.EXTRA_DEEP_LINK_TYPE] ?: "SYSTEM"
        val rawRefId = data["refId"] ?: data[BaddelhaNotificationHelper.EXTRA_DEEP_LINK_REF_ID] ?: ""
        val validated = DeepLinkValidator.validateNotificationExtra(rawType, rawRefId)
        val safeType = validated?.first ?: "SYSTEM"
        val safeRefId = validated?.second.orEmpty()
        val notificationId = message.messageId ?: "${safeType}_${safeRefId}_${System.currentTimeMillis()}"

        BaddelhaNotificationHelper.showRealtimeNotification(
            context = applicationContext,
            notificationId = notificationId,
            title = title,
            body = body,
            deepLinkType = safeType,
            deepLinkRefId = safeRefId
        )
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "BaddelhaFCM"
    }
}

object FcmTokenSyncManager {
    private const val TAG = "FcmTokenSync"

    @Suppress("DEPRECATION")
    suspend fun syncCurrentToken(
        context: Context,
        repository: BaddelhaRepository,
        uid: String
    ) {
        if (uid.isBlank()) return
        runCatching {
            val deviceId = DeviceIdentityManager(context.applicationContext).getOrCreateDeviceId()
            val token = FirebaseMessaging.getInstance().token.await()?.trim().orEmpty()
            if (token.length in 10..512) {
                repository.updateFcmToken(
                    uid = uid,
                    token = token,
                    deviceId = deviceId,
                    appVersion = BuildConfig.VERSION_NAME
                )
            }
        }.onFailure { err ->
            // Gracefully degrade on emulators/devices without Play Services push connectivity
            Log.w(TAG, "FCM token fetch skipped: ${err.message}")
        }
    }

    @Suppress("DEPRECATION")
    suspend fun clearTokenForUser(
        context: Context,
        repository: BaddelhaRepository,
        uid: String?
    ) {
        if (!uid.isNullOrBlank()) {
            val deviceId = runCatching {
                DeviceIdentityManager(context.applicationContext).getOrCreateDeviceId()
            }.getOrNull()
            runCatching { repository.clearFcmToken(uid, deviceId = deviceId) }
        }
        runCatching {
            FirebaseMessaging.getInstance().deleteToken().await()
        }.onFailure { err ->
            Log.w(TAG, "FCM local token deletion skipped: ${err.message}")
        }
    }
}

/**
 * Displays real-time Android notifications driven by FCM or Firestore notification streams
 * with validated deep-link support.
 */
object BaddelhaNotificationHelper {

    const val CHANNEL_ID = "baddelha_realtime"
    const val EXTRA_DEEP_LINK_TYPE = "deep_link_type"
    const val EXTRA_DEEP_LINK_REF_ID = "deep_link_ref_id"

    fun showRealtimeNotification(
        context: Context,
        notificationId: String,
        title: String,
        body: String,
        deepLinkType: String,
        deepLinkRefId: String
    ) {
        if (title.isBlank() || body.isBlank()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "إشعارات بدّلها الفورية",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "إشعارات العروض، المقايضات، التبرعات، والرسائل المباشرة"
            }
            manager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DEEP_LINK_TYPE, deepLinkType)
            putExtra(EXTRA_DEEP_LINK_REF_ID, deepLinkRefId)
        }

        val requestCode = notificationId.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(requestCode, notification)
    }
}
