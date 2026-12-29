package com.allonapp.planner

import android.accounts.Account
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** Optional Google account for cloud backup. Prefs here are NOT study_-prefixed, so they never go into a backup file. */
object GoogleAccount {
    private val MOVED = listOf("google_email", "google_name", "google_auto", "google_last")

    /** The secrets file is excluded from Android cloud backup and device transfer (see backup_rules.xml). Old values move over once. */
    private fun prefs(c: Context): android.content.SharedPreferences {
        val app = c.applicationContext
        val secrets = app.getSharedPreferences("autopilot_secrets", Context.MODE_PRIVATE)
        val old = app.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)
        if (MOVED.any { old.contains(it) }) {
            val e = secrets.edit(); val o = old.edit()
            for (k in MOVED) {
                when (val v = old.all[k]) {
                    is String -> e.putString(k, v)
                    is Boolean -> e.putBoolean(k, v)
                    is Long -> e.putLong(k, v)
                }
                o.remove(k)
            }
            e.apply(); o.apply()
        }
        return secrets
    }

    fun configured(): Boolean = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()
    fun email(c: Context): String? = prefs(c).getString("google_email", null)
    fun isSignedIn(c: Context): Boolean = email(c) != null
    fun autoOn(c: Context): Boolean = prefs(c).getBoolean("google_auto", false)
    fun lastBackup(c: Context): Long = prefs(c).getLong("google_last", 0L)
    fun markBackup(c: Context) { prefs(c).edit().putLong("google_last", System.currentTimeMillis()).apply() }

    fun setAuto(c: Context, on: Boolean) {
        prefs(c).edit().putBoolean("google_auto", on).apply()
        if (on) AutoBackup.enable(c) else AutoBackup.cancelIfUnused(c)
    }

    fun signOut(c: Context) {
        prefs(c).edit().remove("google_email").remove("google_name").remove("google_auto").remove("google_last").apply()
        AutoBackup.cancelIfUnused(c)
    }

    suspend fun signIn(activity: Activity): Result<String> {
        if (!configured()) return Result.failure(IllegalStateException("Google sign-in is not set up in this build"))
        return try {
            val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val result = CredentialManager.create(activity).getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val g = GoogleIdTokenCredential.createFrom(cred.data)
                prefs(activity).edit().putString("google_email", g.id).putString("google_name", g.displayName ?: "").apply()
                UserProfile.fillNameIfBlank(activity, g.givenName ?: g.displayName ?: "")
                Result.success(g.id)
            } else Result.failure(IllegalStateException("Unexpected sign-in result"))
        } catch (e: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Sign-in cancelled"))
        } catch (e: NoCredentialException) {
            Result.failure(IllegalStateException("No Google account found on this phone"))
        } catch (e: GetCredentialException) {
            Result.failure(IllegalStateException(e.message ?: "Sign-in failed"))
        }
    }
}

sealed class DriveToken {
    data class Ok(val token: String) : DriveToken()
    data class NeedsConsent(val intent: PendingIntent) : DriveToken()
    data class Fail(val message: String) : DriveToken()
}

data class DriveFile(val id: String, val name: String)

/** Backups live in the app's hidden Drive folder (scope drive.appdata): only this app can see them, the user's other files are never touched. */
object GoogleDrive {
    private const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val FILES = "https://www.googleapis.com/drive/v3/files"
    private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"
    private const val PREFIX = "allonapp-backup-"
    private const val KEEP = 5

    suspend fun accessToken(context: Context): DriveToken = suspendCancellableCoroutine { cont ->
        val builder = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE)))
        GoogleAccount.email(context)?.let { builder.setAccount(Account(it, "com.google")) }
        Identity.getAuthorizationClient(context).authorize(builder.build())
            .addOnSuccessListener { r ->
                val pi = r.pendingIntent
                val token = r.accessToken
                if (r.hasResolution() && pi != null) cont.resume(DriveToken.NeedsConsent(pi))
                else if (token != null) cont.resume(DriveToken.Ok(token))
                else cont.resume(DriveToken.Fail("Google did not return an access token"))
            }
            .addOnFailureListener { e -> cont.resume(DriveToken.Fail(e.message ?: "Authorization failed")) }
    }

    private fun call(method: String, url: String, token: String, body: ByteArray? = null, type: String? = null): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 15000
            c.readTimeout = 30000
            c.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", type ?: "application/json")
                c.outputStream.use { it.write(body) }
            }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            return code to text
        } finally {
            c.disconnect()
        }
    }

    /** Newest first. */
    suspend fun list(token: String): Result<List<DriveFile>> = withContext(Dispatchers.IO) {
        runCatching {
            val q = URLEncoder.encode("name contains '$PREFIX'", "UTF-8")
            val (code, text) = call("GET", "$FILES?spaces=appDataFolder&pageSize=100&fields=files(id,name)&q=$q", token)
            if (code !in 200..299) error("Drive error $code")
            val arr: JSONArray = JSONObject(text).optJSONArray("files") ?: JSONArray()
            (0 until arr.length()).map { arr.getJSONObject(it) }
                .map { DriveFile(it.getString("id"), it.getString("name")) }
                .filter { it.name.startsWith(PREFIX) }
                .sortedByDescending { it.name }
        }
    }

    suspend fun backupNow(context: Context, token: String): String = withContext(Dispatchers.IO) {
        try {
            val name = PREFIX + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".json"
            val content = BackupCrypto.protect(context, Backup.export(context))
            val boundary = "allonapp" + System.nanoTime()
            val meta = JSONObject().put("name", name).put("parents", JSONArray().put("appDataFolder")).toString()
            val body = ("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
                "--$boundary\r\nContent-Type: application/json\r\n\r\n$content\r\n--$boundary--").toByteArray(Charsets.UTF_8)
            val (code, text) = call("POST", "$UPLOAD?uploadType=multipart", token, body, "multipart/related; boundary=$boundary")
            if (code !in 200..299) return@withContext "Backup failed (Drive error $code)"
            // keep only the newest few
            list(token).getOrNull()?.drop(KEEP)?.forEach { runCatching { call("DELETE", "$FILES/${it.id}", token) } }
            GoogleAccount.markBackup(context)
            "Backed up to Google Drive"
        } catch (e: Exception) {
            "Backup failed: ${e.message}"
        }
    }

    suspend fun restoreNewest(context: Context, token: String): String = withContext(Dispatchers.IO) {
        try {
            val newest = list(token).getOrThrow().firstOrNull() ?: return@withContext "No backup found in this Google account"
            val (code, text) = call("GET", "$FILES/${newest.id}?alt=media", token)
            if (code !in 200..299) return@withContext "Restore failed (Drive error $code)"
            Backup.import(context, BackupCrypto.unprotect(context, text)).fold({ "Restored from Google Drive" }, { "Restore failed: ${it.message}" })
        } catch (e: Exception) {
            "Restore failed: ${e.message}"
        }
    }

    /** Called by the daily worker. Silent: does nothing if the user is signed out, or consent is needed again. */
    suspend fun autoBackup(context: Context) {
        if (!GoogleAccount.isSignedIn(context) || !GoogleAccount.autoOn(context)) return
        val t = accessToken(context)
        if (t is DriveToken.Ok) backupNow(context, t.token)
    }
}
