package com.example.core

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = try {
        FirebaseAuth.getInstance()
    } catch (_: Exception) {
        null
    }
    val currentUser = auth?.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun Throwable.toUserFriendlyMessage(fallback: String = "একটি সমস্যা হয়েছে, আবার চেষ্টা করুন।"): String {
    val firestoreErr = generateSequence(this) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    return when (firestoreErr?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
            val detail = firestoreErr.message?.takeIf { it.isNotBlank() }?.take(100)
            if (detail != null) {
                "অনুমতি নেই (Permission denied: $detail)। অনুগ্রহ করে পুনরায় সাইন-ইন করুন।"
            } else {
                "অনুমতি নেই (Permission denied)। অনুগ্রহ করে পুনরায় সাইন-ইন করুন।"
            }
        }
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "ইন্টারনেট বা সার্ভার সাময়িকভাবে বন্ধ আছে।"
        FirebaseFirestoreException.Code.ALREADY_EXISTS ->
            "এই টাস্কটির রিওয়ার্ড আগেই সংগ্রহ করা হয়েছে।"
        else -> message?.takeIf { it.isNotBlank() } ?: fallback
    }
}
