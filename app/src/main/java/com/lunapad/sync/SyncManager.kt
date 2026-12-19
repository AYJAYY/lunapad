package com.lunapad.sync

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.room.withTransaction
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.lunapad.BuildConfig
import com.lunapad.data.AppDatabase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class SyncStatus(
    val email: String? = null,
    val busy: Boolean = false,
    val lastSynced: Long = 0,
    val error: String? = null,
    val offline: Boolean = false,
) { val signedIn get() = email != null }

/**
 * Keeps this device's notes in step with the Lunapad server. Optional: nothing happens until the user
 * signs in from Synchronize… in the Start menu.
 */
class SyncManager(private val context: Context, private val db: AppDatabase, private val scope: CoroutineScope) {
    private val prefs = context.getSharedPreferences("lunapad_prefs", Context.MODE_PRIVATE)
    private val dao = db.notes()
    private val mutex = Mutex()
    private var pending: Job? = null

    private val _status = MutableStateFlow(SyncStatus(email = prefs.getString(K_EMAIL, null), lastSynced = prefs.getLong(K_LAST, 0)))
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    private val token get() = prefs.getString(K_TOKEN, null)

    /** One-off news for the user, e.g. that a conflicted copy was made. The list shows it and clears it. */
    val notice = MutableStateFlow<String?>(null)

    /** Sync soon: called after every local change, so a burst of edits is one request. */
    fun schedule(delayMs: Long = 2000) {
        if (token == null) return
        pending?.cancel()
        pending = scope.launch { delay(delayMs); sync() }
    }

    fun syncNow() { if (token != null) scope.launch { sync() } }

    /** One round trip. Returns the number of conflicted copies made, or null on failure. */
    suspend fun sync(): Int? = mutex.withLock {
        val tok = token ?: return null
        _status.value = _status.value.copy(busy = true)
        try {
            val dirty = dao.dirtyNotes()
            val sent = dirty.associate { it.uuid to it.updatedAt }
            val (code, body) = post("/api/sync", SyncProtocol.request(prefs.getLong(K_SINCE, 0), dirty), tok)
            if (code == 401) { forgetSession(); _status.value = SyncStatus(error = "Your sign-in has expired. Sign in again to keep syncing."); return null }
            if (code !in 200..299) throw IOException(errorOf(body) ?: "Server error $code")
            val res = SyncProtocol.response(body)
            db.withTransaction {
                for (r in res.notes) {
                    val local = dao.get(r.id)
                    when (SyncProtocol.decide(local, sent[r.id], r.id in res.accepted)) {
                        ApplyAction.Overwrite -> dao.upsert(SyncProtocol.toNote(r, local?.rowId ?: 0))
                        ApplyAction.Rebase -> dao.setSyncRev(r.id, r.rev)
                        ApplyAction.Keep -> Unit
                    }
                }
            }
            val now = System.currentTimeMillis()
            prefs.edit().putLong(K_SINCE, res.rev).putLong(K_LAST, now).apply()
            _status.value = _status.value.copy(busy = false, lastSynced = now, error = null, offline = false)
            if (res.conflicts > 0) notice.value =
                if (res.conflicts == 1) "A note was changed in two places. Both versions were kept."
                else "${res.conflicts} notes were changed in two places. Both versions were kept."
            res.conflicts
        } catch (e: IOException) {
            _status.value = _status.value.copy(busy = false, offline = e !is ServerException, error = if (e is ServerException) e.message else null)
            null
        } catch (e: Exception) {
            _status.value = _status.value.copy(busy = false, error = e.message ?: "Sync failed")
            null
        }
    }

    // ---------- Signing in and out

    /** Google sign-in with Credential Manager. Returns an error message, or null when signed in. */
    suspend fun signInWithGoogle(activity: Activity): String? {
        if (BuildConfig.GOOGLE_CLIENT_ID.isBlank()) return "This build of Lunapad has no Google client ID set up."
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_CLIENT_ID).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val idToken = try {
            val cred = CredentialManager.create(activity).getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
                GoogleIdTokenCredential.createFrom(cred.data).idToken
            else return "Google didn't return a sign-in."
        } catch (e: GetCredentialCancellationException) { return "" }
        catch (e: GetCredentialException) { return e.message ?: "Google sign-in failed." }
        return startSession("/api/auth/google", JSONObject().put("idToken", idToken).put("client", "android"))
    }

    /** Debug builds pointed at a local test server only. */
    suspend fun signInForTesting(): String? =
        startSession("/api/auth/dev", JSONObject().put("email", "dev@localhost").put("client", "android"))

    private suspend fun startSession(path: String, body: JSONObject): String? {
        val (code, text) = try { post(path, body.toString(), null) } catch (e: IOException) { return "Couldn't reach ${BuildConfig.SYNC_URL.removePrefix("https://")}. Check your connection." }
        if (code !in 200..299) return errorOf(text) ?: "Sign-in failed ($code)."
        val o = JSONObject(text)
        val email = o.getString("email")
        // A different account than last time: everything here is new to it.
        if (prefs.getString(K_LAST_EMAIL, null) != email) { dao.resetSync() }
        prefs.edit().putString(K_TOKEN, o.getString("token")).putString(K_EMAIL, email).putString(K_LAST_EMAIL, email)
            .putLong(K_SINCE, 0).apply()
        _status.value = SyncStatus(email = email, lastSynced = 0)
        sync()
        return null
    }

    /** Stops syncing. Notes stay on this device. */
    suspend fun signOut() {
        val tok = token
        forgetSession()
        _status.value = SyncStatus()
        if (tok != null) runCatching { post("/api/auth/logout", "{}", tok) }
    }

    private suspend fun forgetSession() {
        prefs.edit().remove(K_TOKEN).remove(K_EMAIL).remove(K_SINCE).remove(K_LAST).apply()
        // Next sign-in re-sends everything; the server merges identical notes, so nothing doubles up.
        dao.resetSync()
    }

    // ---------- HTTP

    private class ServerException(msg: String) : IOException(msg)

    private suspend fun post(path: String, body: String, token: String?): Pair<Int, String> = withContext(Dispatchers.IO) {
        val conn = URL(BuildConfig.SYNC_URL.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000; conn.readTimeout = 30_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("Accept", "application/json")
            if (token != null) conn.setRequestProperty("Authorization", "Bearer $token")
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val text = (if (code < 400) conn.inputStream else conn.errorStream)?.use { String(it.readBytes()) }.orEmpty()
            if (code >= 500) throw ServerException(errorOf(text) ?: "The sync server had a problem ($code).")
            code to text
        } finally { conn.disconnect() }
    }

    private fun errorOf(text: String) = runCatching { JSONObject(text).optString("error").ifBlank { null } }.getOrNull()

    companion object {
        private const val K_TOKEN = "sync_token"
        private const val K_EMAIL = "sync_email"
        private const val K_LAST_EMAIL = "sync_last_email"
        private const val K_SINCE = "sync_since"
        private const val K_LAST = "sync_last"
        /** Debug builds aimed at a local server show a test sign-in. */
        val testSignIn get() = BuildConfig.DEBUG && BuildConfig.SYNC_URL.startsWith("http://")
    }
}
