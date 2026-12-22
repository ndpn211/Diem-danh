package com.example.data.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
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

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val providerInfo = JSONArray().apply {
        user?.providerData?.forEach { profile ->
            put(
                JSONObject().apply {
                    put("providerId", profile.providerId)
                    put("displayName", profile.displayName)
                    put("email", profile.email)
                    put("photoUrl", profile.photoUrl?.toString())
                }
            )
        }
    }
    val payload = JSONObject().apply {
        put("error", error.message ?: error.toString())
        put("operationType", operationType.value)
        put("path", path)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid)
                put("email", user?.email)
                put("emailVerified", user?.isEmailVerified)
                put("isAnonymous", user?.isAnonymous)
                put("tenantId", user?.tenantId)
                put("providerInfo", providerInfo)
            }
        )
    }
    val serialized = payload.toString()
    Log.e("FirestoreError", serialized, error)
    return serialized
}

fun userFriendlyFirestoreMessage(error: Throwable): String {
    val fse = error as? FirebaseFirestoreException
    return when (fse?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Tài khoản chưa được cấp quyền truy cập hoặc chỉnh sửa dữ liệu."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Đang mất kết nối mạng. Dữ liệu đã lưu trên máy và sẽ tự đồng bộ lại."
        FirebaseFirestoreException.Code.UNAUTHENTICATED ->
            "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."
        else -> error.message?.take(120) ?: "Không thể đồng bộ dữ liệu lúc này."
    }
}
