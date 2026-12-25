package com.habittracker.app.service

import com.habittracker.app.notifications.ReminderScheduler
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.ConcurrentHashMap
import java.io.IOException
import com.habittracker.app.domain.StreakCalculator
import com.habittracker.app.domain.HabitDayEvaluator
import com.habittracker.app.domain.CompletionTally
import android.content.Context
import android.content.SharedPreferences
import com.habittracker.app.config.AppConfig
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitDao
import com.habittracker.app.data.HabitLog
import com.habittracker.app.data.LocalJsonStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class ProGrantRow(
    val email: String,
    val expiresAt: String?,
    val grantAdmin: Boolean,
    val note: String?,
    val grantedAt: String?
)

data class FriendStats(
    val id: String,
    val displayName: String,
    val avatarInitials: String,
    val completionRate: Double,
    val totalCompletions: Int,
    val currentStreak: Int
)

class SupabaseSyncService(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE)

    val supabaseUrl: String
        get() = AppConfig.DEFAULT_SUPABASE_URL.trim().trimEnd('/')

    val supabaseAnonKey: String
        get() = AppConfig.DEFAULT_SUPABASE_ANON_KEY.trim()

    var displayName: String
        get() = prefs.getString("display_name", "Habit Tracker") ?: "Habit Tracker"
        set(value) = prefs.edit().putString("display_name", value).apply()

    var friendCode: String
        get() {
            var code = prefs.getString("friend_code", "") ?: ""
            if (code.isBlank()) {
                code = generateFriendCode()
                prefs.edit().putString("friend_code", code).apply()
            }
            return code
        }
        set(value) = prefs.edit().putString("friend_code", value).apply()

    var accessToken: String
        get() = prefs.getString("access_token", "") ?: ""
        set(value) = prefs.edit().putString("access_token", value).apply()

    var refreshToken: String
        get() = prefs.getString("refresh_token", "") ?: ""
        set(value) = prefs.edit().putString("refresh_token", value).apply()

    var tokenExpiresAt: Long
        get() = prefs.getLong("token_expires_at", 0L)
        set(value) = prefs.edit().putLong("token_expires_at", value).apply()

    var currentUserEmail: String
        get() = prefs.getString("current_user_email", "") ?: ""
        set(value) = prefs.edit().putString("current_user_email", value).apply()

    var currentUserId: String
        get() = prefs.getString("current_user_id", "") ?: ""
        set(value) = prefs.edit().putString("current_user_id", value).apply()

    private val _isAuthenticatedFlow = MutableStateFlow(
        prefs.getBoolean("is_authenticated", false) && accessToken.isNotBlank() && currentUserId.isNotBlank()
    )
    val isAuthenticatedFlow: StateFlow<Boolean> = _isAuthenticatedFlow.asStateFlow()

    var isAuthenticated: Boolean
        get() = prefs.getBoolean("is_authenticated", false) && accessToken.isNotBlank() && currentUserId.isNotBlank()
        set(value) {
            prefs.edit().putBoolean("is_authenticated", value).apply()
            _isAuthenticatedFlow.value = value && accessToken.isNotBlank() && currentUserId.isNotBlank()
        }

    var isProRemote: Boolean
        get() = prefs.getBoolean("is_pro_remote", false)
        set(value) = prefs.edit().putBoolean("is_pro_remote", value).apply()

    private val _isAdminFlow = MutableStateFlow(prefs.getBoolean("is_admin_remote", false))
    val isAdminFlow: StateFlow<Boolean> = _isAdminFlow.asStateFlow()

    var isAdmin: Boolean
        get() = prefs.getBoolean("is_admin_remote", false)
        set(value) {
            prefs.edit().putBoolean("is_admin_remote", value).apply()
            _isAdminFlow.value = value
        }

    private val _proGrantsFlow = MutableStateFlow<List<ProGrantRow>>(emptyList())
    val proGrantsFlow: StateFlow<List<ProGrantRow>> = _proGrantsFlow.asStateFlow()

    val hasCloudSession: Boolean
        get() = accessToken.isNotBlank() && currentUserId.isNotBlank()

    val isConfigured: Boolean
        get() = supabaseUrl.isNotBlank() && supabaseAnonKey.isNotBlank()

    private fun saveAuthTokens(json: JSONObject): Boolean {
        val token = json.optString("access_token", "")
        val uid = json.optJSONObject("user")?.optString("id", "") ?: ""
        if (token.isBlank() || uid.isBlank()) return false
        accessToken = token
        currentUserId = uid
        val ref = json.optString("refresh_token", "")
        if (ref.isNotBlank()) refreshToken = ref
        val expiresAt = json.optLong("expires_at", 0L)
        val expiresIn = json.optLong("expires_in", 3600L)
        tokenExpiresAt = if (expiresAt > 0L) expiresAt else (System.currentTimeMillis() / 1000L + expiresIn)
        return true
    }

    private fun refreshSessionSync(): Boolean {
        if (!isConfigured || refreshToken.isBlank()) return false
        return try {
            val endpoint = "$supabaseUrl/auth/v1/token?grant_type=refresh_token"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "POST"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
            }
            val payload = JSONObject().apply { put("refresh_token", refreshToken) }
            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val code = conn.responseCode
            if (code in 200..299) {
                val json = JSONObject(readBody(conn, code))
                saveAuthTokens(json)
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Ensures a valid email-authenticated Supabase session (refreshing token if needed).
     * Cloud sync only runs after the user signs up or signs in with their email account.
     */
    suspend fun ensureSession(): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured || !isAuthenticated) return@withContext false
        val nowSec = System.currentTimeMillis() / 1000L
        if (tokenExpiresAt == 0L || nowSec < tokenExpiresAt - 60L) {
            return@withContext true
        }
        refreshSessionSync()
    }

    suspend fun signUp(email: String, pass: String, name: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext Result.failure(Exception("Built-in cloud sync is not configured in AppConfig."))
        val trimmedEmail = email.trim()
        val trimmedName = name.trim()

        try {
            val redirectEncoded = URLEncoder.encode("com.legacy.HabitTracker://callback", "UTF-8")
            val endpoint = "$supabaseUrl/auth/v1/signup?redirect_to=$redirectEncoded"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "POST"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
            }

            val dataObj = JSONObject().apply { put("display_name", trimmedName) }
            val payload = JSONObject().apply {
                put("email", trimmedEmail)
                put("password", pass)
                put("data", dataObj)
            }

            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val code = conn.responseCode
            val responseText = readBody(conn, code)

            if (code in 200..299) {
                val json = JSONObject(responseText)
                if (!saveAuthTokens(json)) {
                    return@withContext Result.failure(
                        Exception("Account created. Please confirm your email before signing in.")
                    )
                }
                currentUserEmail = trimmedEmail
                if (trimmedName.isNotBlank()) displayName = trimmedName
                isAuthenticated = true
                ensureProfile()
                Result.success(Unit)
            } else {
                val errJson = try { JSONObject(responseText) } catch (_: Exception) { null }
                val msg = errJson?.optString("msg")
                    ?.takeIf { it.isNotBlank() }
                    ?: errJson?.optString("error_description")?.takeIf { it.isNotBlank() }
                    ?: "Sign up failed ($code)"
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signIn(email: String, pass: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext Result.failure(Exception("Built-in cloud sync is not configured in AppConfig."))
        try {
            val endpoint = "$supabaseUrl/auth/v1/token?grant_type=password"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "POST"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
            }

            val payload = JSONObject().apply {
                put("email", email.trim())
                put("password", pass)
            }

            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val code = conn.responseCode
            val responseText = readBody(conn, code)

            if (code in 200..299) {
                val json = JSONObject(responseText)
                val ok = saveAuthTokens(json)
                val user = json.optJSONObject("user")
                currentUserEmail = email.trim()
                val meta = user?.optJSONObject("user_metadata")
                val metaName = meta?.optString("display_name", "") ?: ""
                if (metaName.isNotBlank()) displayName = metaName
                isAuthenticated = ok
                if (isAuthenticated) {
                    ensureProfile()
                }
                Result.success(Unit)
            } else {
                val errJson = try { JSONObject(responseText) } catch (_: Exception) { null }
                val msg = errJson?.optString("error_description")?.takeIf { it.isNotBlank() }
                    ?: errJson?.optString("msg")?.takeIf { it.isNotBlank() }
                    ?: "Invalid email or password"
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getOAuthUrl(provider: String, redirectUrl: String = "com.legacy.HabitTracker://callback"): String {
        return "$supabaseUrl/auth/v1/authorize?provider=$provider&redirect_to=$redirectUrl"
    }

    suspend fun handleAuthCallback(uri: android.net.Uri?): Boolean = withContext(Dispatchers.IO) {
        if (uri == null || !isConfigured) return@withContext false
        if (!"com.legacy.HabitTracker".equals(uri.scheme, ignoreCase = true) ||
            !"callback".equals(uri.host, ignoreCase = true)
        ) {
            return@withContext false
        }

        val params = mutableMapOf<String, String>()
        listOfNotNull(uri.encodedFragment, uri.encodedQuery).forEach { part ->
            part.split("&").forEach { pair ->
                val idx = pair.indexOf("=")
                if (idx > 0) {
                    val key = java.net.URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                    val value = java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                    params[key] = value
                }
            }
        }

        val token = params["access_token"].orEmpty()
        if (token.isBlank()) return@withContext false
        val ref = params["refresh_token"].orEmpty()
        val expiresIn = params["expires_in"]?.toLongOrNull() ?: 3600L

        try {
            val userConn = (URL("$supabaseUrl/auth/v1/user").openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $token")
            }
            val code = userConn.responseCode
            if (code !in 200..299) return@withContext false
            val userJson = JSONObject(readBody(userConn, code))
            val uid = userJson.optString("id", "")
            val userEmail = userJson.optString("email", "")
            if (uid.isBlank() || userEmail.isBlank()) return@withContext false

            accessToken = token
            if (ref.isNotBlank()) refreshToken = ref
            tokenExpiresAt = System.currentTimeMillis() / 1000L + expiresIn
            currentUserId = uid
            currentUserEmail = userEmail
            val metaName = userJson.optJSONObject("user_metadata")?.optString("display_name", "").orEmpty()
            if (metaName.isNotBlank()) displayName = metaName
            isAuthenticated = true
            ensureProfile()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun signOut() {
        // The friend code and unsent changes belong to the account that is leaving
        prefs.edit().remove("friend_code").remove(KEY_PROFILE_OWNER).remove(KEY_PENDING).remove(KEY_DETAILS_OWNER).apply()
        accessToken = ""
        refreshToken = ""
        tokenExpiresAt = 0L
        currentUserId = ""
        currentUserEmail = ""
        isProRemote = false
        isAdmin = false
        _proGrantsFlow.value = emptyList()
        isAuthenticated = false
    }

    fun generateFriendCode(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..6).map { chars.random() }.joinToString("")
    }

    suspend fun updateDisplayName(name: String) = withContext(Dispatchers.IO) {
        displayName = name
        if (ensureSession()) {
            ensureProfile()
        }
    }

    suspend fun syncProStatus(isPro: Boolean) = withContext(Dispatchers.IO) {
        isProRemote = isPro
        if (!ensureSession()) return@withContext
        try {
            val endpoint = "$supabaseUrl/rest/v1/profiles?id=eq.$currentUserId"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "PATCH"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
            }
            val payload = JSONObject().apply {
                put("is_pro", isPro)
            }
            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            conn.responseCode
        } catch (_: Exception) {
        }
    }

    suspend fun fetchProStatus(): Boolean = withContext(Dispatchers.IO) {
        val isVipEmail = AppConfig.isComplimentaryProEmail(currentUserEmail)
        if (!isAuthenticated) {
            isProRemote = false
            isAdmin = false
            return@withContext false
        }
        if (!ensureSession()) {
            if (isVipEmail) {
                isProRemote = true
            }
            return@withContext isProRemote
        }

        var adminFlag = false
        var profilePro = false
        try {
            val endpoint = "$supabaseUrl/rest/v1/profiles?select=is_pro,is_admin,pro_expires_at&id=eq.$currentUserId&limit=1"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val arr = JSONArray(readBody(conn, code))
                if (arr.length() > 0) {
                    val obj = arr.getJSONObject(0)
                    adminFlag = obj.optBoolean("is_admin", false)
                    val isProFlag = obj.optBoolean("is_pro", false)
                    val expiresAt = obj.optString("pro_expires_at", "").takeIf { it != "null" && it.isNotBlank() }
                    profilePro = adminFlag || (isProFlag && !isExpiredTimestamp(expiresAt))
                }
            }
        } catch (_: Exception) {
        }

        var grantPro = false
        val normalizedEmail = currentUserEmail.trim().lowercase()
        if (normalizedEmail.isNotBlank()) {
            try {
                val encodedEmail = URLEncoder.encode(normalizedEmail, "UTF-8")
                val grantEndpoint = "$supabaseUrl/rest/v1/pro_grants?select=email,expires_at,grant_admin&email=eq.$encodedEmail&limit=1"
                val conn = (URL(grantEndpoint).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    requestMethod = "GET"
                    setRequestProperty("apikey", supabaseAnonKey)
                    setRequestProperty("Authorization", "Bearer $accessToken")
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    val arr = JSONArray(readBody(conn, code))
                    if (arr.length() > 0) {
                        val obj = arr.getJSONObject(0)
                        val grantAdmin = obj.optBoolean("grant_admin", false)
                        val expiresAt = obj.optString("expires_at", "").takeIf { it != "null" && it.isNotBlank() }
                        if (grantAdmin || !isExpiredTimestamp(expiresAt)) {
                            grantPro = true
                            if (grantAdmin) adminFlag = true
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        isAdmin = adminFlag
        val resolved = profilePro || grantPro || isVipEmail
        isProRemote = resolved
        resolved
    }

    /** Other admin accounts get Pro, but only the owner can give it away. */
    val canGivePro: Boolean
        get() = isAuthenticated && isAdmin && AppConfig.isOwnerEmail(currentUserEmail)

    suspend fun loadProGrants(): Result<List<ProGrantRow>> = withContext(Dispatchers.IO) {
        if (!ensureSession() || !canGivePro) {
            return@withContext Result.failure(Exception("Only the owner's account can give or remove Pro."))
        }
        try {
            val endpoint = "$supabaseUrl/rest/v1/pro_grants?select=email,expires_at,grant_admin,note,granted_at&order=granted_at.desc"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(Exception("Failed to load Pro grants ($code)"))
            }
            val arr = JSONArray(readBody(conn, code))
            val list = mutableListOf<ProGrantRow>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val email = obj.optString("email", "")
                if (email.isBlank()) continue
                list.add(
                    ProGrantRow(
                        email = email,
                        expiresAt = obj.optString("expires_at", "").takeIf { it != "null" && it.isNotBlank() },
                        grantAdmin = obj.optBoolean("grant_admin", false),
                        note = obj.optString("note", "").takeIf { it != "null" && it.isNotBlank() },
                        grantedAt = obj.optString("granted_at", "").takeIf { it != "null" && it.isNotBlank() }
                    )
                )
            }
            _proGrantsFlow.value = list
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun grantPro(email: String, note: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        if (!ensureSession() || !canGivePro) {
            return@withContext Result.failure(Exception("Only the owner's account can give or remove Pro."))
        }
        val normalized = email.trim().lowercase()
        if (normalized.isBlank() || !normalized.contains("@")) {
            return@withContext Result.failure(Exception("Please enter a valid email address."))
        }
        try {
            val endpoint = "$supabaseUrl/rest/v1/pro_grants?on_conflict=email"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "POST"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Prefer", "resolution=merge-duplicates")
                doOutput = true
            }
            val trimmedNote = note?.trim()?.takeIf { it.isNotBlank() } ?: "Complimentary Pro"
            val payload = JSONObject().apply {
                put("email", normalized)
                put("grant_admin", false)
                put("note", trimmedNote)
            }
            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(Exception("Failed to grant Pro ($code)"))
            }
            if (normalized == currentUserEmail.trim().lowercase()) {
                isProRemote = true
            }
            loadProGrants()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun revokePro(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!ensureSession() || !canGivePro) {
            return@withContext Result.failure(Exception("Only the owner's account can give or remove Pro."))
        }
        val normalized = email.trim().lowercase()
        if (normalized.isBlank()) return@withContext Result.success(Unit)
        try {
            val encodedEmail = URLEncoder.encode(normalized, "UTF-8")
            val endpoint = "$supabaseUrl/rest/v1/pro_grants?email=eq.$encodedEmail"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "DELETE"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(Exception("Failed to revoke Pro ($code)"))
            }
            loadProGrants()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isExpiredTimestamp(raw: String?): Boolean {
        val expiry = CloudMerge.parseTimestamp(raw) ?: return false
        return expiry <= Instant.now()
    }

    // MARK: - Unsent local changes
    // Changes that have not reached the cloud yet, so the next sync pushes them instead of
    // overwriting them with older cloud rows.

    private val pendingVersions = ConcurrentHashMap<String, Int>()

    private fun pendingKeys(): Set<String> = prefs.getStringSet(KEY_PENDING, emptySet()).orEmpty().toSet()

    @Synchronized
    private fun setPending(key: String, isPending: Boolean) {
        val keys = pendingKeys()
        prefs.edit().putStringSet(KEY_PENDING, if (isPending) keys + key else keys - key).apply()
        if (isPending) editedDuringSync.add(key)
    }

    /** Edits made while a sync is running; the rows it has already downloaded are older. */
    private val editedDuringSync = ConcurrentHashMap.newKeySet<String>()

    private val syncMutex = Mutex()
    @Volatile private var lastSyncAttempt = 0L

    /** Call before changing a log locally, so a running sync doesn't put the old value back. */
    fun markLogEdited(habitId: String, dateString: String) {
        if (isConfigured && isAuthenticated) setPending("log:$habitId:$dateString", true)
    }

    /** After an import the backup's habits win over the cloud's, also over earlier deletions. */
    suspend fun markAllHabitsEdited(habitDao: HabitDao) {
        if (isConfigured && isAuthenticated) habitDao.getAllHabits().forEach { setPending("habit:${it.id}", true) }
    }

    /**
     * Upserts one row. A database that hasn't had the latest schema.sql run yet rejects
     * [newColumns]; the row is then sent without them, so basic sync keeps working.
     */
    private fun upsertRow(table: String, conflict: String, payload: JSONObject, newColumns: List<String>) {
        fun send(): Pair<Int, String> {
            val conn = (URL("$supabaseUrl/rest/v1/$table?on_conflict=$conflict").openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "POST"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Prefer", "resolution=merge-duplicates")
                doOutput = true
            }
            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val code = conn.responseCode
            return code to readBody(conn, code)
        }
        var (code, body) = send()
        if (code == 400 && UNKNOWN_COLUMN in body) {
            newColumns.forEach { payload.remove(it) }
            code = send().first
        }
        if (code !in 200..299) throw IOException("Saving to $table failed ($code)")
    }

    private suspend fun trackPending(key: String, push: suspend () -> Result<Unit>): Result<Unit> {
        if (!isConfigured || !isAuthenticated) {
            return Result.failure(Exception("Cloud session unavailable"))
        }
        val version = pendingVersions.merge(key, 1, Int::plus)
        setPending(key, true)
        val result = push()
        // A newer edit of the same item may have started meanwhile; leave it to that one
        if (result.isSuccess && pendingVersions[key] == version) setPending(key, false)
        return result
    }

    /**
     * Uses the friend code already stored for this account, so signing in on a second device
     * does not replace the code friends already have. Returns false if the cloud can't be reached.
     */
    private fun adoptCloudProfile(): Boolean {
        if (prefs.getString(KEY_PROFILE_OWNER, "") == currentUserId) return true
        val conn = (URL("$supabaseUrl/rest/v1/profiles?select=display_name,friend_code&id=eq.$currentUserId&limit=1")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("apikey", supabaseAnonKey)
            setRequestProperty("Authorization", "Bearer $accessToken")
        }
        val code = conn.responseCode
        if (code !in 200..299) return false
        JSONArray(readBody(conn, code)).optJSONObject(0)?.let { row ->
            row.optString("friend_code", "").takeIf { it.isNotBlank() && it != "null" }?.let { friendCode = it }
            row.optString("display_name", "").takeIf { it.isNotBlank() && it != "null" }?.let { displayName = it }
        }
        prefs.edit().putString(KEY_PROFILE_OWNER, currentUserId).apply()
        return true
    }

    private fun ensureProfile() {
        if (!isConfigured || !hasCloudSession) return
        try {
            if (!adoptCloudProfile()) return
            val endpoint = "$supabaseUrl/rest/v1/profiles?on_conflict=id"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "POST"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Prefer", "resolution=merge-duplicates")
                doOutput = true
            }
            val payload = JSONObject().apply {
                put("id", currentUserId)
                put("display_name", displayName)
                if (currentUserEmail.isNotBlank()) {
                    put("email", currentUserEmail.trim().lowercase())
                }
                put("friend_code", friendCode)
            }
            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            conn.responseCode
        } catch (_: Exception) {
        }
    }

    // MARK: - Automatic Cloud Database Sync (Habits, Logs, Moods & Preferences)

    suspend fun syncHabit(habit: Habit): Result<Unit> =
        trackPending("habit:${habit.id}") { pushSyncHabit(habit) }

    private suspend fun pushSyncHabit(habit: Habit): Result<Unit> = withContext(Dispatchers.IO) {
        if (!ensureSession()) return@withContext Result.failure(Exception("Cloud session unavailable"))
        try {
            val scheduleStr = if (habit.scheduleDays.isBlank()) "0,1,2,3,4,5,6" else habit.scheduleDays
            val slots = habit.getReminderSlots()
            val payload = JSONObject().apply {
                put("id", habit.id)
                put("user_id", currentUserId)
                put("title", habit.title)
                put("type", habit.type)
                put("schedule_days", scheduleStr)
                if (slots.isNotEmpty()) {
                    put("reminder_hour", slots.first().hour)
                    put("reminder_minute", slots.first().minute)
                    put("reminder_times", Habit.serializeReminderSlots(slots))
                } else {
                    put("reminder_hour", JSONObject.NULL)
                    put("reminder_minute", JSONObject.NULL)
                    put("reminder_times", JSONObject.NULL)
                }
                put("sort_order", habit.sortOrder)
                put("is_archived", habit.isArchived)
                put("details", CloudMerge.habitDetails(habit))
                put("created_at", Instant.ofEpochMilli(habit.createdAt).toString())
                put("updated_at", Instant.now().toString())
            }
            upsertRow("habits", "id", payload, listOf("details"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteHabit(habitId: String): Result<Unit> =
        trackPending("delete:$habitId") { pushDeleteHabit(habitId) }

    private suspend fun pushDeleteHabit(habitId: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!ensureSession()) return@withContext Result.failure(Exception("Cloud session unavailable"))
        try {
            val encHabit = URLEncoder.encode(habitId, "UTF-8")
            val encUid = URLEncoder.encode(currentUserId, "UTF-8")
            val endpoint = "$supabaseUrl/rest/v1/habits?id=eq.$encHabit&user_id=eq.$encUid"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "DELETE"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            val code = conn.responseCode
            if (code in 200..299) Result.success(Unit)
            else Result.failure(Exception("Habit delete failed ($code)"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncHabitLog(log: HabitLog): Result<Unit> =
        trackPending("log:${log.habitId}:${log.dateString}") { pushSyncHabitLog(log) }

    private suspend fun pushSyncHabitLog(log: HabitLog): Result<Unit> = withContext(Dispatchers.IO) {
        if (!ensureSession()) return@withContext Result.failure(Exception("Cloud session unavailable"))
        try {
            val payload = JSONObject().apply {
                put("id", log.id)
                put("user_id", currentUserId)
                put("habit_id", log.habitId)
                put("date", log.dateString)
                put("is_completed", log.isCompleted)
                put("is_slip", log.isSlip)
                put("is_skipped", log.isSkipped)
                put("progress_value", log.progressValue)
                put("memo", log.memo)
                put("updated_at", Instant.now().toString())
            }
            upsertRow("habit_logs", "habit_id,date", payload, listOf("is_skipped", "progress_value", "memo"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncMood(dateString: String, mood: String?): Result<Unit> = withContext(Dispatchers.IO) {
        if (!ensureSession()) return@withContext Result.failure(Exception("Cloud session unavailable"))
        try {
            if (mood.isNullOrBlank()) {
                val encUid = URLEncoder.encode(currentUserId, "UTF-8")
                val encDate = URLEncoder.encode(dateString, "UTF-8")
                val endpoint = "$supabaseUrl/rest/v1/daily_moods?user_id=eq.$encUid&date=eq.$encDate"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    requestMethod = "DELETE"
                    setRequestProperty("apikey", supabaseAnonKey)
                    setRequestProperty("Authorization", "Bearer $accessToken")
                }
                val code = conn.responseCode
                return@withContext if (code in 200..299) Result.success(Unit) else Result.failure(Exception("Mood delete failed ($code)"))
            }
            val endpoint = "$supabaseUrl/rest/v1/daily_moods?on_conflict=user_id,date"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "POST"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Prefer", "resolution=merge-duplicates")
                doOutput = true
            }
            val payload = JSONObject().apply {
                put("user_id", currentUserId)
                put("date", dateString)
                put("mood", mood)
                put("updated_at", Instant.now().toString())
            }
            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val code = conn.responseCode
            if (code in 200..299) Result.success(Unit) else Result.failure(Exception("Mood sync failed ($code)"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncPreferences(): Result<Unit> = withContext(Dispatchers.IO) {
        if (!ensureSession()) return@withContext Result.failure(Exception("Cloud session unavailable"))
        try {
            val endpoint = "$supabaseUrl/rest/v1/user_preferences?on_conflict=user_id"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "POST"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Prefer", "resolution=merge-duplicates")
                doOutput = true
            }
            val payload = JSONObject().apply {
                put("user_id", currentUserId)
                put("week_start_day", prefs.getString("week_start_day", "Monday") ?: "Monday")
                put("default_habit_type", prefs.getString("default_habit_type", "build") ?: "build")
                put("haptics_enabled", prefs.getBoolean("haptics_enabled", true))
                put("daily_reminder_enabled", prefs.getBoolean("daily_reminder_enabled", false))
                put("daily_reminder_hour", prefs.getInt("daily_reminder_hour", 9))
                put("daily_reminder_minute", prefs.getInt("daily_reminder_minute", 0))
                put("updated_at", Instant.now().toString())
            }
            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val code = conn.responseCode
            if (code in 200..299) Result.success(Unit) else Result.failure(Exception("Preferences sync failed ($code)"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resetCloudData(): Result<Unit> = withContext(Dispatchers.IO) {
        if (!ensureSession()) return@withContext Result.failure(Exception("Cloud session unavailable"))
        try {
            prefs.edit().remove(KEY_PENDING).apply()
            listOf("habit_logs", "habits", "daily_stats", "daily_moods", "user_preferences").forEach { table ->
                val endpoint = "$supabaseUrl/rest/v1/$table?user_id=eq.$currentUserId"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    requestMethod = "DELETE"
                    setRequestProperty("apikey", supabaseAnonKey)
                    setRequestProperty("Authorization", "Bearer $accessToken")
                }
                conn.responseCode
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Reads every row of [table] owned by the user; the API caps each response at 1000 rows. */
    private fun fetchAllRows(table: String, order: String): List<JSONObject> {
        val rows = mutableListOf<JSONObject>()
        while (true) {
            val endpoint = "$supabaseUrl/rest/v1/$table?select=*&user_id=eq.$currentUserId" +
                "&order=$order&limit=$PAGE_SIZE&offset=${rows.size}"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            val code = conn.responseCode
            val body = readBody(conn, code)
            if (code !in 200..299) throw IOException("Loading $table failed ($code): $body")
            val page = JSONArray(body)
            for (i in 0 until page.length()) rows.add(page.getJSONObject(i))
            if (page.length() < PAGE_SIZE) return rows
        }
    }

    /** Ids of habits deleted on any device, or null when the database doesn't track them yet. */
    private fun fetchDeletedHabitIds(): Set<String>? = try {
        fetchAllRows("deleted_habits", "habit_id.asc").map { it.optString("habit_id") }.toSet()
    } catch (e: IOException) {
        // Any other failure must stop the sync: deleted habits would be uploaded again
        if (UNKNOWN_TABLE.any { it in e.message.orEmpty() }) null else throw e
    }

    /** Picks up other devices' changes when the app comes back to the front. */
    suspend fun syncOnReturn(habitDao: HabitDao) {
        val last = lastSyncAttempt
        // 0 = the launch sync hasn't run yet and will do the work
        if (last == 0L || System.currentTimeMillis() - last < RETURN_SYNC_INTERVAL_MS) return
        syncWithLocalDb(habitDao)
    }

    suspend fun syncWithLocalDb(habitDao: HabitDao) = syncMutex.withLock { runSync(habitDao) }

    /**
     * Two-way sync: cloud rows are merged into the local ones, then everything the cloud is
     * missing is uploaded. Ringtones stay on the device.
     */
    private suspend fun runSync(habitDao: HabitDao) = withContext(Dispatchers.IO) {
        lastSyncAttempt = System.currentTimeMillis()
        if (!ensureSession()) return@withContext
        try {
            editedDuringSync.clear()
            // Load everything first: a failed request must not look like an empty cloud
            val remoteHabits = fetchAllRows("habits", "id.asc")
            val remoteLogs = fetchAllRows("habit_logs", "id.asc")
            val deletedIds = fetchDeletedHabitIds()
            val pending = pendingKeys()
            fun hasLocalEdit(key: String) = key in pending || key in editedDuringSync

            val storesDetails = deletedIds != null
            val firstDetailSync = prefs.getString(KEY_DETAILS_OWNER, "") != currentUserId
            val incompleteInCloud = mutableSetOf<String>()

            for (id in deletedIds.orEmpty()) {
                if (hasLocalEdit("habit:$id")) continue
                val habit = habitDao.getHabitById(id) ?: continue
                ReminderScheduler.cancelHabitReminder(appContext, id)
                habitDao.deleteHabit(habit)
                pendingKeys().filter { it.startsWith("log:$id:") }.forEach { setPending(it, false) }
            }

            for (key in pending.filter { it.startsWith("delete:") }) {
                deleteHabit(key.removePrefix("delete:"))
            }

            val remoteHabitIds = mutableSetOf<String>()
            for (obj in remoteHabits) {
                val id = obj.optString("id")
                if (id.isBlank() || hasLocalEdit("delete:$id")) continue
                if (id in deletedIds.orEmpty() && !hasLocalEdit("habit:$id")) continue
                remoteHabitIds.add(id)
                val existing = habitDao.getHabitById(id)
                val merged = CloudMerge.mergeHabit(existing, id, obj, firstDetailSync)
                if (hasLocalEdit("habit:$id") && existing != null) continue
                if (existing == null) habitDao.insertHabit(merged.value)
                else if (merged.value != existing) habitDao.updateHabit(merged.value)
                if (merged.needsPush) incompleteInCloud.add("habit:$id")
            }

            val habitsById = habitDao.getAllHabits().associateBy { it.id }
            val remoteLogKeys = mutableSetOf<String>()
            for (obj in remoteLogs) {
                val habit = habitsById[obj.optString("habit_id")] ?: continue
                val logId = obj.optString("id")
                val dateStr = obj.optString("date").take(10)
                if (logId.isBlank() || dateStr.isBlank()) continue
                val key = "log:${habit.id}:$dateStr"
                remoteLogKeys.add(key)
                val existing = habitDao.getLog(habit.id, dateStr)
                val merged = CloudMerge.mergeLog(existing, habit, logId, dateStr, obj, firstDetailSync)
                if (hasLocalEdit(key)) continue
                if (merged.value != existing) habitDao.insertOrUpdateLog(merged.value)
                if (merged.needsPush) incompleteInCloud.add(key)
            }

            // Push local-only, unsent and incomplete rows
            if (!storesDetails) incompleteInCloud.clear()
            for (habit in habitDao.getAllHabits()) {
                val habitKey = "habit:${habit.id}"
                if (habit.id !in remoteHabitIds || habitKey in pending || habitKey in incompleteInCloud) {
                    syncHabit(habit)
                }
                for (log in habitDao.getLogsForHabit(habit.id)) {
                    val key = "log:${habit.id}:${log.dateString}"
                    if (key !in remoteLogKeys || key in pending || key in incompleteInCloud) {
                        syncHabitLog(log)
                    }
                }
            }

            // Rows that failed to upload above are pending, so the next sync won't replace them
            if (storesDetails) prefs.edit().putString(KEY_DETAILS_OWNER, currentUserId).apply()

            syncPreferences()
            LocalJsonStore.save(appContext, habitDao)
            syncTodayStats(habitDao)
        } catch (_: Exception) {
        }
    }

    /** Publishes today's totals for the friends leaderboard. Never includes habit names. */
    suspend fun syncTodayStats(habitDao: HabitDao): Result<Unit> {
        if (!isConfigured || !isAuthenticated) return Result.failure(Exception("Cloud session unavailable"))
        val today = LocalDate.now()
        val logsByHabit = habitDao.getAllHabits()
            .filter { !it.isArchived }
            .associateWith { habitDao.getLogsForHabit(it.id) }
        val tally = CompletionTally.of(logsByHabit.map { (habit, logs) -> HabitDayEvaluator(habit, logs) }, listOf(today))
        val streak = logsByHabit.maxOfOrNull { (habit, logs) -> StreakCalculator.calculateStreak(habit, today, logs) } ?: 0
        return syncDailyStats(tally.done, tally.scheduled, tally.rate, streak)
    }

    suspend fun syncDailyStats(
        completedCount: Int,
        scheduledCount: Int,
        completionRate: Double,
        activeStreak: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!ensureSession()) {
            return@withContext Result.failure(Exception("Cloud session unavailable"))
        }

        try {
            ensureProfile()
            val endpoint = "$supabaseUrl/rest/v1/daily_stats?on_conflict=user_id,date"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "POST"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Prefer", "resolution=merge-duplicates")
                doOutput = true
            }

            val payload = JSONObject().apply {
                put("user_id", currentUserId)
                put("date", LocalDate.now().toString())
                put("completed_count", completedCount)
                put("scheduled_count", scheduledCount)
                put("completion_rate", completionRate)
                put("active_streak", activeStreak)
            }

            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val code = conn.responseCode
            if (code in 200..299) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Sync failed with status code: $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchFriends(timeframe: String = "This Week"): Result<List<FriendStats>> = withContext(Dispatchers.IO) {
        if (!ensureSession()) {
            return@withContext Result.success(emptyList())
        }
        try {
            ensureProfile()
            val connUrl = "$supabaseUrl/rest/v1/friend_connections?select=user_id_a,user_id_b&or=(user_id_a.eq.$currentUserId,user_id_b.eq.$currentUserId)"
            val connReq = (URL(connUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            val connCode = connReq.responseCode
            if (connCode !in 200..299) {
                return@withContext Result.failure(Exception("Failed to load friends ($connCode)"))
            }
            val connections = JSONArray(readBody(connReq, connCode))
            val friendIds = mutableListOf<String>()
            for (i in 0 until connections.length()) {
                val obj = connections.getJSONObject(i)
                val a = obj.optString("user_id_a")
                val b = obj.optString("user_id_b")
                val other = if (a == currentUserId) b else a
                if (other.isNotBlank() && other !in friendIds) friendIds.add(other)
            }
            if (friendIds.isEmpty()) {
                return@withContext Result.success(emptyList())
            }

            val inFilter = friendIds.joinToString(",")
            val profilesUrl = "$supabaseUrl/rest/v1/profiles?select=id,display_name&id=in.($inFilter)"
            val profilesReq = (URL(profilesUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            val profilesArr = if (profilesReq.responseCode in 200..299) {
                JSONArray(readBody(profilesReq, profilesReq.responseCode))
            } else {
                JSONArray()
            }
            val profileMap = mutableMapOf<String, String>()
            for (i in 0 until profilesArr.length()) {
                val p = profilesArr.getJSONObject(i)
                profileMap[p.optString("id")] = p.optString("display_name", "Friend")
            }

            val today = LocalDate.now()
            val startDate = when (timeframe) {
                "Today" -> today
                "This Month" -> today.withDayOfMonth(1)
                else -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            }
            val statsUrl = "$supabaseUrl/rest/v1/daily_stats?select=user_id,completed_count,scheduled_count,active_streak&user_id=in.($inFilter)&date=gte.$startDate&date=lte.$today&order=date.asc"
            val statsReq = (URL(statsUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            val statsArr = if (statsReq.responseCode in 200..299) {
                JSONArray(readBody(statsReq, statsReq.responseCode))
            } else {
                JSONArray()
            }

            val totals = mutableMapOf<String, Triple<Int, Int, Int>>()
            for (i in 0 until statsArr.length()) {
                val s = statsArr.getJSONObject(i)
                val uid = s.optString("user_id")
                val prev = totals[uid] ?: Triple(0, 0, 0)
                totals[uid] = Triple(
                    prev.first + s.optInt("completed_count", 0),
                    prev.second + s.optInt("scheduled_count", 0),
                    s.optInt("active_streak", 0) // rows are oldest first, so the latest day wins
                )
            }

            val result = friendIds.map { fid ->
                val name = profileMap[fid] ?: "Friend"
                val (done, sched, streak) = totals[fid] ?: Triple(0, 0, 0)
                val rate = if (sched > 0) done.toDouble() / sched else 0.0
                FriendStats(
                    id = fid,
                    displayName = name,
                    avatarInitials = initialsFrom(name),
                    completionRate = rate,
                    totalCompletions = done,
                    currentStreak = streak
                )
            }.sortedByDescending { it.completionRate }

            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addFriend(code: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!ensureSession()) {
            return@withContext Result.failure(Exception("Built-in cloud sync is unavailable."))
        }
        try {
            ensureProfile()
            val normalized = code.trim().uppercase()
            if (!Regex("^[A-Z0-9]{6}$").matches(normalized)) {
                return@withContext Result.failure(Exception("Friend code must be 6 letters or numbers."))
            }

            var friendId = ""
            // Prefer SECURITY DEFINER RPC lookup (protects profiles from broad reads)
            try {
                val rpcUrl = "$supabaseUrl/rest/v1/rpc/lookup_friend_by_code"
                val rpcReq = (URL(rpcUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    requestMethod = "POST"
                    setRequestProperty("apikey", supabaseAnonKey)
                    setRequestProperty("Authorization", "Bearer $accessToken")
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                }
                val rpcBody = JSONObject().apply { put("target_code", normalized) }
                OutputStreamWriter(rpcReq.outputStream).use { it.write(rpcBody.toString()) }
                val rpcCode = rpcReq.responseCode
                if (rpcCode in 200..299) {
                    val raw = readBody(rpcReq, rpcCode).trim().trim('"')
                    if (raw.isNotBlank() && raw != "null") {
                        friendId = raw
                    }
                }
            } catch (_: Exception) {
            }

            if (friendId.isBlank()) {
                val encodedCode = URLEncoder.encode(normalized, "UTF-8")
                val lookupUrl = "$supabaseUrl/rest/v1/profiles?select=id&friend_code=eq.$encodedCode&limit=1"
                val lookupReq = (URL(lookupUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    requestMethod = "GET"
                    setRequestProperty("apikey", supabaseAnonKey)
                    setRequestProperty("Authorization", "Bearer $accessToken")
                }
                val lookupCode = lookupReq.responseCode
                if (lookupCode !in 200..299) {
                    return@withContext Result.failure(Exception("Friend lookup failed ($lookupCode)"))
                }
                val arr = JSONArray(readBody(lookupReq, lookupCode))
                if (arr.length() == 0) {
                    return@withContext Result.failure(Exception("No user found with friend code $normalized"))
                }
                friendId = arr.getJSONObject(0).optString("id")
            }
            if (friendId.isBlank()) {
                return@withContext Result.failure(Exception("No user found with friend code $normalized"))
            }
            if (friendId == currentUserId) {
                return@withContext Result.failure(Exception("You can't add yourself as a friend."))
            }

            val (a, b) = if (currentUserId < friendId) currentUserId to friendId else friendId to currentUserId
            val insertUrl = "$supabaseUrl/rest/v1/friend_connections?on_conflict=user_id_a,user_id_b"
            val insertReq = (URL(insertUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "POST"
                setRequestProperty("apikey", supabaseAnonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Prefer", "resolution=ignore-duplicates")
                doOutput = true
            }
            val payload = JSONObject().apply {
                put("user_id_a", a)
                put("user_id_b", b)
            }
            OutputStreamWriter(insertReq.outputStream).use { it.write(payload.toString()) }
            val insertCode = insertReq.responseCode
            if (insertCode in 200..299) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Failed to add friend ($insertCode)"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun readBody(conn: HttpURLConnection, code: Int): String {
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        return stream?.bufferedReader()?.use { it.readText() } ?: ""
    }

    private fun initialsFrom(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return if (parts.size >= 2) {
            "${parts[0].first()}${parts[1].first()}".uppercase()
        } else {
            name.take(2).uppercase().ifBlank { "FR" }
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 20_000
        const val PAGE_SIZE = 1000
        const val KEY_PENDING = "pending_sync_keys"
        const val KEY_DETAILS_OWNER = "details_synced_owner_id"
        const val RETURN_SYNC_INTERVAL_MS = 15_000L
        const val UNKNOWN_COLUMN = "PGRST204"
        // The code depends on the PostgREST version
        val UNKNOWN_TABLE = listOf("PGRST205", "42P01")
        const val KEY_PROFILE_OWNER = "profile_owner_id"
    }
}
