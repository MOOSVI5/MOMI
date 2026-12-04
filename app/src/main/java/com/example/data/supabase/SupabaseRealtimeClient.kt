package com.example.data.supabase

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

enum class SupabaseRealtimeConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING
}

data class SupabaseRealtimeStatus(
    val state: SupabaseRealtimeConnectionState = SupabaseRealtimeConnectionState.DISCONNECTED,
    val detail: String = "Realtime idle"
)

data class SupabaseRealtimeEvent(
    val table: String,
    val eventType: String,
    val recordJson: JSONObject? = null,
    val recordFields: Map<String, String> = emptyMap(),
    val oldRecordJson: JSONObject? = null,
    val oldRecordFields: Map<String, String> = emptyMap()
)

class SupabaseRealtimeClient(
    private val rawBaseUrl: String = BuildConfig.SUPABASE_URL,
    private val rawAnonKey: String = BuildConfig.SUPABASE_ANON_KEY,
    private val httpClient: OkHttpClient = defaultWebSocketClient
) {
    private val _connectionState = MutableStateFlow(SupabaseRealtimeStatus())
    val connectionState: StateFlow<SupabaseRealtimeStatus> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<SupabaseRealtimeEvent>(extraBufferCapacity = 128)
    val events: SharedFlow<SupabaseRealtimeEvent> = _events.asSharedFlow()

    private val stateLock = Any()
    private val refCounter = AtomicInteger(1)
    @Volatile private var activeScope: CoroutineScope? = null
    @Volatile private var tokenProvider: () -> String? = { MomiSupabaseClient.activeSession?.accessToken }
    @Volatile private var tokenRefresher: (suspend (Boolean) -> String?)? = null
    @Volatile private var activeSocket: WebSocket? = null
    @Volatile private var heartbeatJob: Job? = null
    @Volatile private var reconnectJob: Job? = null
    @Volatile private var stopped = true
    @Volatile private var reconnectAttempts = 0
    @Volatile private var usedWildcardFallback = false

    fun isConfigured(): Boolean = MomiSupabaseSchema.isConfigured(rawBaseUrl, rawAnonKey)

    fun connect(
        scope: CoroutineScope,
        forceReconnect: Boolean = false,
        tokenRefresher: (suspend (Boolean) -> String?)? = null,
        accessTokenProvider: () -> String? = { MomiSupabaseClient.activeSession?.accessToken }
    ) {
        if (!isConfigured()) {
            _connectionState.value = SupabaseRealtimeStatus(
                state = SupabaseRealtimeConnectionState.DISCONNECTED,
                detail = "Supabase credentials not configured"
            )
            return
        }
        var shouldUpdateTokenOnly = false
        synchronized(stateLock) {
            val alreadyRunning = !stopped && activeSocket != null &&
                _connectionState.value.state != SupabaseRealtimeConnectionState.DISCONNECTED
            activeScope = scope
            tokenProvider = accessTokenProvider
            this.tokenRefresher = tokenRefresher
            if (alreadyRunning && !forceReconnect) {
                shouldUpdateTokenOnly = true
            } else {
                stopped = false
                reconnectAttempts = 0
                usedWildcardFallback = false
            }
        }
        if (shouldUpdateTokenOnly) {
            val refresher = this.tokenRefresher
            if (refresher != null) {
                scope.launch(Dispatchers.IO) {
                    val fresh = runCatching { refresher(false) }.getOrNull() ?: accessTokenProvider()
                    updateAccessToken(fresh)
                }
            } else {
                updateAccessToken(accessTokenProvider())
            }
            return
        }
        openSocket()
    }

    fun ensureConnected(scope: CoroutineScope) {
        if (!isConfigured()) return
        val needsOpen = synchronized(stateLock) {
            activeScope = scope
            stopped || activeSocket == null || _connectionState.value.state == SupabaseRealtimeConnectionState.DISCONNECTED
        }
        if (needsOpen) {
            synchronized(stateLock) {
                stopped = false
                reconnectAttempts = 0
                usedWildcardFallback = false
            }
            openSocket()
        } else {
            val refresher = tokenRefresher
            if (refresher != null) {
                scope.launch(Dispatchers.IO) {
                    val fresh = runCatching { refresher(false) }.getOrNull() ?: tokenProvider()
                    updateAccessToken(fresh)
                }
            } else {
                updateAccessToken(tokenProvider())
            }
        }
    }

    /**
     * Registers a coroutine collector for specific Postgres tables (e.g. posts, comments,
     * user_interactions / likes) upon user login, ensuring instant UI synchronization.
     */
    fun registerTableListeners(
        scope: CoroutineScope,
        tables: Collection<String>,
        onEvent: (SupabaseRealtimeEvent) -> Unit
    ): Job {
        val watched = tables.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        return scope.launch {
            events.collect { event ->
                if (watched.isEmpty() || event.table.trim().lowercase() in watched) {
                    onEvent(event)
                }
            }
        }
    }

    fun updateAccessToken(accessToken: String?) {
        val clean = accessToken?.trim().orEmpty()
        val socket = synchronized(stateLock) { activeSocket } ?: return
        if (clean.isEmpty()) return
        val frame = JSONObject().apply {
            put("topic", REALTIME_TOPIC)
            put("event", "access_token")
            put("payload", JSONObject().put("access_token", clean))
            put("ref", refCounter.getAndIncrement().toString())
        }
        runCatching { socket.send(frame.toString()) }
    }

    fun disconnect() {
        val oldSocket: WebSocket?
        val oldReconnect: Job?
        val oldHeartbeat: Job?
        synchronized(stateLock) {
            stopped = true
            oldReconnect = reconnectJob
            reconnectJob = null
            oldHeartbeat = heartbeatJob
            heartbeatJob = null
            oldSocket = activeSocket
            activeSocket = null
        }
        oldReconnect?.cancel()
        oldHeartbeat?.cancel()
        runCatching { oldSocket?.close(1000, "Client closing") }
        _connectionState.value = SupabaseRealtimeStatus(
            state = SupabaseRealtimeConnectionState.DISCONNECTED,
            detail = "Realtime disconnected"
        )
    }

    internal fun attachSocketForTesting(webSocket: WebSocket, scope: CoroutineScope) {
        synchronized(stateLock) {
            stopped = false
            usedWildcardFallback = false
            activeScope = scope
            activeSocket = webSocket
        }
    }

    private fun openSocket() {
        val wsUrl = buildRealtimeWebSocketUrl(rawBaseUrl, rawAnonKey)
        if (wsUrl.isEmpty()) return

        val oldReconnect: Job?
        val oldHeartbeat: Job?
        val oldSocket: WebSocket?
        val attemptsSnapshot: Int
        synchronized(stateLock) {
            if (stopped) return
            oldReconnect = reconnectJob
            reconnectJob = null
            oldHeartbeat = heartbeatJob
            heartbeatJob = null
            oldSocket = activeSocket
            activeSocket = null
            attemptsSnapshot = reconnectAttempts
        }
        oldReconnect?.cancel()
        oldHeartbeat?.cancel()
        runCatching { oldSocket?.cancel() }

        _connectionState.value = SupabaseRealtimeStatus(
            state = if (attemptsSnapshot > 0) {
                SupabaseRealtimeConnectionState.RECONNECTING
            } else {
                SupabaseRealtimeConnectionState.CONNECTING
            },
            detail = if (attemptsSnapshot > 0) {
                "Reconnecting Realtime WebSocket..."
            } else {
                "Connecting Supabase Realtime..."
            }
        )

        val request = Request.Builder().url(wsUrl).build()
        val created = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val isCurrent = synchronized(stateLock) {
                    if (stopped || webSocket !== activeSocket) {
                        false
                    } else {
                        reconnectAttempts = 0
                        usedWildcardFallback = false
                        true
                    }
                }
                if (!isCurrent) {
                    runCatching { webSocket.close(1000, "Superseded") }
                    return
                }
                val refresher = tokenRefresher
                val scope = activeScope
                if (refresher != null && scope != null) {
                    scope.launch(Dispatchers.IO) {
                        val refreshedToken = runCatching { refresher(false) }.getOrNull()
                        val stillCurrent = synchronized(stateLock) { !stopped && webSocket === activeSocket }
                        if (!stillCurrent) return@launch
                        val token = refreshedToken?.trim()?.takeUnless { it.isEmpty() }
                            ?: tokenProvider()?.trim()?.takeUnless { it.isEmpty() }
                            ?: rawAnonKey.trim().takeIf { MomiSupabaseSchema.isLegacyJwtKey(it) }
                        val joinMsg = buildJoinPayload(
                            topic = REALTIME_TOPIC,
                            ref = refCounter.getAndIncrement().toString(),
                            accessToken = token,
                            tables = MomiSupabaseSchema.TABLES.toList()
                        )
                        val sent = runCatching { webSocket.send(joinMsg) }.getOrDefault(false)
                        if (sent) {
                            startHeartbeat(webSocket)
                        } else {
                            scheduleReconnect("Initial join send failed", expectedSocket = webSocket)
                        }
                    }
                } else {
                    val token = tokenProvider()?.trim().takeUnless { it.isNullOrEmpty() }
                        ?: rawAnonKey.trim().takeIf { MomiSupabaseSchema.isLegacyJwtKey(it) }
                    val joinMsg = buildJoinPayload(
                        topic = REALTIME_TOPIC,
                        ref = refCounter.getAndIncrement().toString(),
                        accessToken = token,
                        tables = MomiSupabaseSchema.TABLES.toList()
                    )
                    val sent = runCatching { webSocket.send(joinMsg) }.getOrDefault(false)
                    if (sent) {
                        startHeartbeat(webSocket)
                    } else {
                        scheduleReconnect("Initial join send failed", expectedSocket = webSocket)
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val isCurrent = synchronized(stateLock) { !stopped && webSocket === activeSocket }
                if (!isCurrent) return
                handleIncomingMessage(webSocket, text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                runCatching { webSocket.close(code, reason) }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scheduleReconnect("Socket closed ($code)", expectedSocket = webSocket)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "Supabase Realtime WebSocket error: ${t.message}")
                scheduleReconnect(t.message ?: "WebSocket connection interrupted", expectedSocket = webSocket)
            }
        })
        val keepNew = synchronized(stateLock) {
            if (stopped) {
                false
            } else {
                activeSocket = created
                true
            }
        }
        if (!keepNew) {
            runCatching { created.cancel() }
        }
    }

    private fun startHeartbeat(webSocket: WebSocket) {
        val prevHeartbeat: Job?
        val scope: CoroutineScope?
        synchronized(stateLock) {
            if (stopped || activeSocket !== webSocket) return
            prevHeartbeat = heartbeatJob
            scope = activeScope
        }
        prevHeartbeat?.cancel()
        val safeScope = scope ?: return
        val nextJob = safeScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(HEARTBEAT_INTERVAL_MS)
                val stillActive = synchronized(stateLock) { !stopped && activeSocket === webSocket }
                if (!stillActive) break
                val hb = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", refCounter.getAndIncrement().toString())
                }
                val sent = runCatching { webSocket.send(hb.toString()) }.getOrDefault(false)
                if (!sent) {
                    scheduleReconnect("Heartbeat send failed", expectedSocket = webSocket)
                    break
                }
            }
        }
        synchronized(stateLock) {
            if (stopped || activeSocket !== webSocket) {
                nextJob.cancel()
            } else {
                heartbeatJob = nextJob
            }
        }
    }

    private fun scheduleReconnect(reason: String, expectedSocket: WebSocket? = null) {
        val prevHeartbeat: Job?
        val prevReconnect: Job?
        val scope: CoroutineScope?
        val backoffMs: Long
        synchronized(stateLock) {
            if (stopped) return
            if (expectedSocket != null && activeSocket !== expectedSocket) return
            prevHeartbeat = heartbeatJob
            heartbeatJob = null
            prevReconnect = reconnectJob
            reconnectJob = null
            activeSocket = null
            scope = activeScope
            reconnectAttempts += 1
            backoffMs = minOf(20_000L, 1_500L * (1L shl minOf(4, reconnectAttempts - 1)))
        }
        prevHeartbeat?.cancel()
        prevReconnect?.cancel()
        val safeScope = scope ?: return
        _connectionState.value = SupabaseRealtimeStatus(
            state = SupabaseRealtimeConnectionState.RECONNECTING,
            detail = "Reconnecting Realtime ($reason)..."
        )
        val job = safeScope.launch(Dispatchers.IO) {
            delay(backoffMs)
            val shouldOpen = synchronized(stateLock) { !stopped }
            if (shouldOpen) {
                openSocket()
            }
        }
        synchronized(stateLock) {
            if (stopped) {
                job.cancel()
            } else {
                reconnectJob = job
            }
        }
    }

    internal fun handleIncomingMessage(webSocket: WebSocket, rawText: String) {
        val json = runCatching { JSONObject(rawText) }.getOrNull()
        val parsedControl = runCatching {
            if (json == null) null
            else Triple(
                json.optString("event"),
                json.optString("topic"),
                json.optJSONObject("payload")?.optString("status").orEmpty()
            )
        }.getOrNull()
        val eventName = parsedControl?.first
            ?: Regex(""""event"\s*:\s*"([^"]+)"""").find(rawText)?.groupValues?.getOrNull(1).orEmpty()
        when (eventName) {
            "phx_reply" -> {
                val topic = parsedControl?.second
                    ?: Regex(""""topic"\s*:\s*"([^"]+)"""").find(rawText)?.groupValues?.getOrNull(1).orEmpty()
                val status = parsedControl?.third
                    ?: Regex(""""status"\s*:\s*"([^"]+)"""").find(rawText)?.groupValues?.getOrNull(1).orEmpty()
                if (topic == REALTIME_TOPIC) {
                    if (status == "ok") {
                        _connectionState.value = SupabaseRealtimeStatus(
                            state = SupabaseRealtimeConnectionState.CONNECTED,
                            detail = "Realtime WebSocket Live (Posts, Comments & Likes)"
                        )
                    } else {
                        val shouldFallback = synchronized(stateLock) {
                            if (!usedWildcardFallback && !stopped && webSocket === activeSocket) {
                                usedWildcardFallback = true
                                true
                            } else {
                                false
                            }
                        }
                        if (shouldFallback) {
                            val refresher = tokenRefresher
                            val scope = activeScope
                            if (refresher != null && scope != null) {
                                scope.launch(Dispatchers.IO) {
                                    val refreshedToken = runCatching { refresher(true) }.getOrNull()
                                    val stillCurrent = synchronized(stateLock) { !stopped && webSocket === activeSocket }
                                    if (!stillCurrent) return@launch
                                    val token = refreshedToken?.trim()?.takeUnless { it.isEmpty() }
                                        ?: tokenProvider()?.trim()?.takeUnless { it.isEmpty() }
                                        ?: rawAnonKey.trim().takeIf { MomiSupabaseSchema.isLegacyJwtKey(it) }
                                    val sent = runCatching {
                                        webSocket.send(
                                            buildJoinPayload(
                                                topic = REALTIME_TOPIC,
                                                ref = refCounter.getAndIncrement().toString(),
                                                accessToken = token,
                                                tables = emptyList()
                                            )
                                        )
                                    }.getOrDefault(false)
                                    if (!sent) {
                                        scheduleReconnect("Fallback join send failed", expectedSocket = webSocket)
                                    }
                                }
                            } else {
                                val token = tokenProvider()?.trim().takeUnless { it.isNullOrEmpty() }
                                    ?: rawAnonKey.trim().takeIf { MomiSupabaseSchema.isLegacyJwtKey(it) }
                                val sent = runCatching {
                                    webSocket.send(
                                        buildJoinPayload(
                                            topic = REALTIME_TOPIC,
                                            ref = refCounter.getAndIncrement().toString(),
                                            accessToken = token,
                                            tables = emptyList()
                                        )
                                    )
                                }.getOrDefault(false)
                                if (!sent) {
                                    scheduleReconnect("Fallback join send failed", expectedSocket = webSocket)
                                }
                            }
                        } else {
                            scheduleReconnect("Channel join rejected (${status.ifBlank { "error" }})", expectedSocket = webSocket)
                        }
                    }
                }
            }
            "postgres_changes" -> {
                val ev = if (json != null && parsedControl != null) {
                    parseRealtimeChangeEvent(json)
                } else {
                    parseRealtimeChangeMessage(rawText)
                }
                ev?.let { _events.tryEmit(it) }
            }
            "phx_close" -> {
                scheduleReconnect("Channel closed", expectedSocket = webSocket)
            }
            "phx_error" -> {
                scheduleReconnect("Channel error", expectedSocket = webSocket)
            }
        }
    }

    companion object {
        private const val TAG = "SupabaseRealtime"
        const val REALTIME_TOPIC = "realtime:public"
        private const val HEARTBEAT_INTERVAL_MS = 30_000L

        val SOCIAL_ENGAGEMENT_TABLES: List<String> = listOf(
            "posts",
            "comments",
            "user_interactions",
            "likes"
        )

        private val defaultWebSocketClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .pingInterval(25, TimeUnit.SECONDS)
                .build()
        }

        fun buildRealtimeWebSocketUrl(rawBaseUrl: String?, rawAnonKey: String?): String {
            val base = MomiSupabaseSchema.normalizeSupabaseBaseUrl(rawBaseUrl)
            val key = rawAnonKey?.trim().orEmpty()
            if (base.isEmpty() || !MomiSupabaseSchema.isSafeClientAnonKey(key)) return ""
            val wssBase = base.replaceFirst("https://", "wss://")
            val encodedKey = URLEncoder.encode(key, "UTF-8")
            return "$wssBase/realtime/v1/websocket?apikey=$encodedKey&vsn=1.0.0"
        }

        private fun escapeJsonString(raw: String): String {
            val sb = StringBuilder(raw.length + 8)
            for (ch in raw) {
                when (ch) {
                    '\\' -> sb.append("\\\\")
                    '"' -> sb.append("\\\"")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        fun buildJoinPayload(
            topic: String = REALTIME_TOPIC,
            ref: String = "1",
            accessToken: String? = null,
            tables: List<String> = MomiSupabaseSchema.TABLES.toList()
        ): String {
            val cleanToken = accessToken?.trim()?.takeIf { it.isNotEmpty() }
            val tokenPart = if (cleanToken != null) {
                ""","access_token":"${escapeJsonString(cleanToken)}""""
            } else {
                ""
            }
            val cleanTables = tables.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val postgresChangesJson = if (cleanTables.isEmpty()) {
                """[{"event":"*","schema":"public"}]"""
            } else {
                cleanTables.joinToString(prefix = "[", postfix = "]", separator = ",") { tbl ->
                    """{"event":"*","schema":"public","table":"${escapeJsonString(tbl)}"}"""
                }
            }
            return """{"topic":"${escapeJsonString(topic)}","event":"phx_join","payload":{"config":{"broadcast":{"self":false},"presence":{"key":""},"postgres_changes":$postgresChangesJson}$tokenPart},"ref":"${escapeJsonString(ref)}"}"""
        }

        private fun extractRecordFields(obj: JSONObject?): Map<String, String> = buildMap {
            if (obj != null) {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.opt(k)
                    if (v != null && v != JSONObject.NULL) {
                        put(k, v.toString())
                    }
                }
            }
        }

        fun parseRealtimeChangeEvent(json: JSONObject): SupabaseRealtimeEvent? {
            if (json.optString("event") != "postgres_changes") return null
            val payload = json.optJSONObject("payload") ?: return null
            val data = payload.optJSONObject("data") ?: payload
            val table = data.optString("table").trim()
            if (table.isEmpty()) return null
            val type = data.optString("type")
                .ifBlank { data.optString("eventType") }
                .ifBlank { "UPDATE" }
                .uppercase()
            val record = data.optJSONObject("record") ?: data.optJSONObject("new")
            val oldRecord = data.optJSONObject("old_record") ?: data.optJSONObject("old")
            return SupabaseRealtimeEvent(
                table = table,
                eventType = type,
                recordJson = record,
                recordFields = extractRecordFields(record),
                oldRecordJson = oldRecord,
                oldRecordFields = extractRecordFields(oldRecord)
            )
        }

        fun parseRealtimeChangeMessage(rawText: String): SupabaseRealtimeEvent? {
            val jsonAttempt = runCatching {
                val obj = JSONObject(rawText)
                parseRealtimeChangeEvent(obj)
            }
            if (jsonAttempt.isSuccess) return jsonAttempt.getOrNull()

            // Fallback parser for local JVM unit tests where android.jar's org.json throws Stub!
            if (!Regex(""""event"\s*:\s*"postgres_changes"""").containsMatchIn(rawText)) return null
            val table = Regex(""""table"\s*:\s*"([^"]+)"""").find(rawText)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (table.isEmpty()) return null
            val type = (
                Regex(""""type"\s*:\s*"([^"]+)"""").find(rawText)?.groupValues?.getOrNull(1)
                    ?: Regex(""""eventType"\s*:\s*"([^"]+)"""").find(rawText)?.groupValues?.getOrNull(1)
                    ?: "UPDATE"
                ).trim().uppercase()
            fun parseFieldsFor(pattern: String): Map<String, String> = buildMap {
                val match = Regex(pattern).find(rawText)
                val body = match?.groupValues?.getOrNull(1).orEmpty()
                Regex(""""([^"]+)"\s*:\s*"([^"]*)"""").findAll(body).forEach { m ->
                    put(m.groupValues[1], m.groupValues[2])
                }
            }
            return SupabaseRealtimeEvent(
                table = table,
                eventType = type,
                recordJson = null,
                recordFields = parseFieldsFor(""""(?:record|new)"\s*:\s*\{([^}]*)\}"""),
                oldRecordJson = null,
                oldRecordFields = parseFieldsFor(""""(?:old_record|old)"\s*:\s*\{([^}]*)\}""")
            )
        }
    }
}
