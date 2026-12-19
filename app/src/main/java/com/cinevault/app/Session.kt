package com.cinevault.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ApiError(message: String) : Exception(message)

private class RawAnswer(val code: Int, val text: String)

/** Who is signed in and which PC the app talks to. */
class Session(private val ctx: Context) {
    private val prefs: SharedPreferences = ctx.getSharedPreferences("cinevault", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** The password is kept encrypted so the app can sign in again by itself. */
    private val secret: SharedPreferences by lazy {
        try {
            val key = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
            EncryptedSharedPreferences.create(
                ctx, "cinevault_secret", key,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            ctx.getSharedPreferences("cinevault_secret_plain", Context.MODE_PRIVATE)
        }
    }

    var baseURL by mutableStateOf(prefs.getString("cv.base", "") ?: "")
    var token by mutableStateOf(prefs.getString("cv.token", "") ?: "")
    var name by mutableStateOf(prefs.getString("cv.name", "") ?: "")
    var username by mutableStateOf(prefs.getString("cv.user", "") ?: "")
    var isAdmin by mutableStateOf(prefs.getBoolean("cv.admin", false))

    /** The PC no longer accepts the saved sign-in and the saved password did not work. */
    var sessionExpired by mutableStateOf(false)

    val signedIn: Boolean get() = token.isNotEmpty() && baseURL.isNotEmpty()

    private fun savePassword(value: String) {
        try {
            secret.edit().putString("pw", value).apply()
        } catch (e: Exception) {
            // the app still works; it just cannot sign in again by itself
        }
    }

    private fun loadPassword(): String {
        return try {
            secret.getString("pw", "") ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    /** Only when the person presses "Sign out". The app never signs out by itself. */
    fun signOut() {
        token = ""
        sessionExpired = false
        prefs.edit().putString("cv.token", "").apply()
        savePassword("")
    }

    private fun accept(r: LoginResult) {
        token = r.token
        name = r.name
        username = r.username
        isAdmin = r.admin
        prefs.edit()
            .putString("cv.base", baseURL)
            .putString("cv.token", r.token)
            .putString("cv.name", r.name)
            .putString("cv.user", r.username)
            .putBoolean("cv.admin", r.admin)
            .apply()
    }

    private suspend fun relogin(): Boolean {
        val pw = loadPassword()
        if (pw.isEmpty() || username.isEmpty() || baseURL.isEmpty()) return false
        return try {
            val text = send("/api/login", "POST", JSONObject().put("username", username).put("password", pw), false)
            accept(LoginResult.from(JSONObject(text)))
            sessionExpired = false
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    suspend fun login(address: String, user: String, password: String) {
        val base = normalize(address)
        if (base.isEmpty()) throw ApiError("Type the address shown in Vyrel Movie Store on your PC (the iPhone button).")
        baseURL = base
        token = ""
        val text = send("/api/login", "POST", JSONObject().put("username", user).put("password", password), false)
        accept(parseLogin(text))
        savePassword(password)
        sessionExpired = false
    }

    suspend fun register(address: String, fullName: String, user: String, password: String, phone: String) {
        val base = normalize(address)
        if (base.isEmpty()) throw ApiError("Type the address shown in Vyrel Movie Store on your PC (the iPhone button).")
        baseURL = base
        token = ""
        val body = JSONObject()
            .put("name", fullName)
            .put("username", user)
            .put("password", password)
            .put("phone", phone)
        val text = send("/api/register", "POST", body, false)
        accept(parseLogin(text))
        savePassword(password)
        sessionExpired = false
    }

    private fun parseLogin(text: String): LoginResult {
        try {
            return LoginResult.from(JSONObject(text))
        } catch (e: Exception) {
            throw ApiError("The PC answered in a way the app does not understand. Update Vyrel Movie Store on the PC to the newest version.")
        }
    }

    // ---------- requests ----------

    private fun rawRequest(path: String, method: String, body: JSONObject?): RawAnswer {
        val url: URL
        try {
            url = URL(baseURL + path)
        } catch (e: Exception) {
            throw ApiError("The PC address is not valid.")
        }
        var conn: HttpURLConnection? = null
        try {
            conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 25000
            conn.requestMethod = method
            if (token.isNotEmpty()) conn.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            return RawAnswer(code, text)
        } catch (e: IOException) {
            throw ApiError("Cannot reach the PC. Check that Vyrel Movie Store is open on the PC, that the phone is on the same Wi-Fi, and that the address is right.")
        } catch (e: IllegalArgumentException) {
            throw ApiError("The PC address is not valid.")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun send(path: String, method: String, body: JSONObject?, expireOn401: Boolean, retried: Boolean = false): String {
        val answer = withContext(Dispatchers.IO) { rawRequest(path, method, body) }
        if (answer.code in 200..299) return answer.text
        var msg = "The PC answered with error ${answer.code}."
        try {
            val o = JSONObject(answer.text)
            if (o.has("error")) msg = o.getString("error")
        } catch (e: Exception) {
            // keep the default text
        }
        if (answer.code == 401 && expireOn401 && token.isNotEmpty()) {
            if (!retried && relogin()) {
                return send(path, method, body, expireOn401, true)
            }
            sessionExpired = true      // stay signed in: saved movies keep playing; Account offers "Sign in again"
        }
        throw ApiError(msg)
    }

    suspend fun getJson(path: String): JSONObject {
        val text = send(path, "GET", null, true)
        try {
            return JSONObject(text)
        } catch (e: Exception) {
            throw ApiError("The PC answered in a way the app does not understand. Update Vyrel Movie Store on the PC to the newest version.")
        }
    }

    suspend fun postJson(path: String, body: JSONObject): JSONObject {
        val text = send(path, "POST", body, true)
        try {
            return JSONObject(text)
        } catch (e: Exception) {
            throw ApiError("The PC answered in a way the app does not understand. Update Vyrel Movie Store on the PC to the newest version.")
        }
    }

    /** A request whose answer does not matter (progress, My List, view counter). */
    fun postQuiet(path: String, body: JSONObject) {
        scope.launch {
            try {
                send(path, "POST", body, false)
            } catch (e: Exception) {
                // not important
            }
        }
    }

    // ---------- addresses of pictures and videos ----------

    fun imageUrl(id: Int, wide: Boolean): String {
        val kind = if (wide) "wide" else "poster"
        return "$baseURL/api/img/$id/$kind?t=$token"
    }

    fun streamUrl(id: Int): String {
        return "$baseURL/api/stream/$id?t=$token"
    }

    companion object {
        /** "192.168.1.20" -> "http://192.168.1.20:8750" */
        fun normalize(raw: String): String {
            var t = raw.trim()
            while (t.endsWith("/")) t = t.dropLast(1)
            if (t.isEmpty()) return ""
            if (!t.contains("://")) {
                t = "http://$t"
                val host = t.substring(7)
                if (!host.contains(":")) t += ":8750"
            }
            return t
        }
    }
}
