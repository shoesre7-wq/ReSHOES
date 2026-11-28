package com.example.data.remote

import android.util.Log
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
    WRITE("write")
}

typealias FirestoreOperationType = OperationType

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
    auth: FirebaseAuth = FirebaseAuth.getInstance()
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = auth.currentUser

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

fun friendlyFirestoreErrorMessage(
    exception: Throwable,
    fallback: String = "Terjadi kesalahan saat menyinkronkan ke database pusat."
): String {
    val causes = generateSequence(exception) { it.cause }
    val fsErr = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    return when (fsErr?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Akses ditolak server: akun Anda tidak memiliki izin atau sedang dinonaktifkan."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Koneksi ke database pusat terputus. Perubahan akan disinkronkan saat online."
        FirebaseFirestoreException.Code.ABORTED,
        FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
            "Data sedang diperbarui oleh pengguna lain. Silakan muat ulang dan coba lagi."
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "Kuota harian database tercapai. Silakan coba kembali besok atau tingkatkan paket Firebase."
        else -> fsErr?.localizedMessage ?: exception.localizedMessage ?: fallback
    }
}
