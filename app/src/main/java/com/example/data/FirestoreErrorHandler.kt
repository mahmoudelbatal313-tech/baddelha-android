package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

private fun maskEmailForLog(email: String?): String? {
    val raw = email?.trim()?.lowercase() ?: return null
    val parts = raw.split("@")
    if (parts.size != 2 || parts[0].isEmpty()) return "***"
    val local = parts[0]
    val prefix = if (local.length <= 2) local.take(1) else local.take(2)
    return "$prefix***@${parts[1]}"
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val errorCode = (rootError as? FirebaseFirestoreException)?.code?.name ?: rootError.javaClass.simpleName
    BaddelhaCrashReporter.recordNonFatal(
        tag = "FirestoreError:$errorCode",
        throwable = rootError,
        operation = operationType.value,
        collectionPath = path?.substringBefore("/")
    )

    if (!BuildConfig.DEBUG) {
        val summary = JSONObject().apply {
            put("code", errorCode)
            put("operationType", operationType.value)
            put("path", path)
        }.toString()
        Log.e("FirestoreError", "Firestore Error: $summary")
        return summary
    }

    val auth = try {
        FirebaseAuth.getInstance()
    } catch (_: Exception) {
        null
    }
    val currentUser = auth?.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("emailMasked", maskEmailForLog(provider.email))
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("emailMasked", maskEmailForLog(currentUser?.email))
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("code", errorCode)
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}
