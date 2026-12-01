package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.ai.GoogleAiHealthState
import com.example.ai.GoogleAiStatus
import com.example.ai.MomiAiAssistantRepository
import com.example.data.model.AccountPerkItem
import com.example.data.model.AdminCreditActionMode
import com.example.data.model.AdMonetizationConfig
import com.example.data.model.ArcadeEconomy
import com.example.data.model.ArcadeInviteCodec
import com.example.data.model.ArcadeLeaderboardEntry
import com.example.data.model.ChatMessage
import com.example.data.model.Comment
import com.example.data.model.ContentReport
import com.example.data.model.CreditPackageOption
import com.example.data.model.CreditTransaction
import com.example.data.model.FollowEdge
import com.example.data.model.GameRoom
import com.example.data.model.GameType
import com.example.data.model.LiveComment
import com.example.data.model.LiveFrame
import com.example.data.model.LiveGiftItem
import com.example.data.model.LiveStream
import com.example.data.model.MarketOrder
import com.example.data.model.MarketProduct
import com.example.data.model.MerchantAccount
import com.example.data.model.MessageThread
import com.example.data.model.ModerationScopes
import com.example.data.model.MomiCreditCatalog
import com.example.data.model.MomiGroup
import com.example.data.model.MomiPage
import com.example.data.model.MomiRoles
import com.example.data.model.NotificationItem
import com.example.data.model.PkrPaymentConfig
import com.example.data.model.Post
import com.example.data.model.PostBoostOption
import com.example.data.model.ShowcaseAccount
import com.example.data.model.ShowcaseCatalog
import com.example.data.model.Story
import com.example.data.model.UserProfile
import com.example.data.model.UserWallet
import com.example.data.model.sortFeedWithBoostPriority
import com.example.data.supabase.MomiSupabaseClient
import com.example.data.supabase.MomiSupabaseSchema
import com.example.data.supabase.SupabaseAuthSession
import com.example.data.supabase.SupabasePrimaryBackend
import com.example.data.supabase.SupabaseRealtimeClient
import com.example.data.supabase.SupabaseRealtimeConnectionState
import com.example.data.supabase.SupabaseRealtimeEvent
import com.example.data.supabase.SupabaseRealtimeStatus
import com.example.ui.components.AiAssistantTurn
import com.example.ui.components.AiAssistantUiState
import com.example.ui.theme.AppColorScheme
import com.example.ui.theme.AppearancePrefs
import com.example.ui.theme.ThemePreference
import com.example.util.AppUpdateChecker
import com.example.util.AvailableAppUpdate
import com.example.util.MediaAssets
import com.example.util.StudioMusicCatalog
import com.example.data.model.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

sealed interface StreamUiState<out T> {
    data object Loading : StreamUiState<Nothing>
    data class Success<T>(val data: T) : StreamUiState<T>
    data class Error(val message: String) : StreamUiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class MomiViewModel(
    val currentUserId: String,
    private val initialDisplayName: String?,
    private val initialEmail: String?,
    private val initialPhone: String? = null,
    private val initialAvatarUrl: String? = null,
    applicationContext: Context? = null,
    private val aiAssistantRepository: MomiAiAssistantRepository = MomiAiAssistantRepository()
) : ViewModel() {

    val isOwnerAccount: Boolean = initialEmail?.trim().equals("syali6511@gmail.com", ignoreCase = true)

    private val _adminViewEnabled = MutableStateFlow(isOwnerAccount)
    val adminViewEnabled: StateFlow<Boolean> = _adminViewEnabled.asStateFlow()

    val isAdminModeActive: StateFlow<Boolean> = _adminViewEnabled
        .map { isOwnerAccount && it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), isOwnerAccount)

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _statusNotice = MutableStateFlow<String?>(null)
    val statusNotice: StateFlow<String?> = _statusNotice.asStateFlow()

    private val _isSendingChatMedia = MutableStateFlow(false)
    val isSendingChatMedia: StateFlow<Boolean> = _isSendingChatMedia.asStateFlow()

    private val _isShowcaseActionBusy = MutableStateFlow(false)
    val isShowcaseActionBusy: StateFlow<Boolean> = _isShowcaseActionBusy.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AvailableAppUpdate?>(null)
    val availableUpdate: StateFlow<AvailableAppUpdate?> = _availableUpdate.asStateFlow()

    private val _aiMessages = MutableStateFlow(
        listOf(
            AiAssistantTurn(
                id = "welcome_ai",
                isUser = false,
                text = "Hi! I'm Momi Assistant. Ask me to write captions, explain Marketplace verification, troubleshoot clips, or guide you through Momi features."
            )
        )
    )
    val aiMessages: StateFlow<List<AiAssistantTurn>> = _aiMessages.asStateFlow()

    private val _aiUiState = MutableStateFlow<AiAssistantUiState>(AiAssistantUiState.Idle)
    val aiUiState: StateFlow<AiAssistantUiState> = _aiUiState.asStateFlow()

    private val _userGeminiApiKey = MutableStateFlow("")
    val userGeminiApiKey: StateFlow<String> = _userGeminiApiKey.asStateFlow()

    private val _aiStatus = MutableStateFlow(aiAssistantRepository.currentConfigStatus())
    val aiStatus: StateFlow<GoogleAiStatus> = _aiStatus.asStateFlow()

    private val _isCheckingAiStatus = MutableStateFlow(false)
    val isCheckingAiStatus: StateFlow<Boolean> = _isCheckingAiStatus.asStateFlow()

    // In-memory stream caches so quota/transient errors NEVER wipe visible posts, profiles, or orders
    private val cachedFollows = MutableStateFlow<List<FollowEdge>>(emptyList())
    private val cachedProfile = MutableStateFlow<UserProfile?>(null)
    private val cachedProfiles = MutableStateFlow<List<UserProfile>>(emptyList())
    private val cachedRawPosts = MutableStateFlow<List<Post>>(emptyList())
    private val lastKnownEnrichedPosts = MutableStateFlow<List<Post>>(emptyList())
    private val cachedStories = MutableStateFlow<List<Story>>(emptyList())
    private val cachedLiveStreams = MutableStateFlow<List<LiveStream>>(emptyList())
    private val cachedNotifications = MutableStateFlow<List<NotificationItem>>(emptyList())
    private val cachedThreads = MutableStateFlow<List<MessageThread>>(emptyList())
    private val cachedMerchants = MutableStateFlow<List<MerchantAccount>>(emptyList())
    private val cachedProducts = MutableStateFlow<List<MarketProduct>>(emptyList())
    private val cachedOrders = MutableStateFlow<List<MarketOrder>>(emptyList())
    private val cachedContentReports = MutableStateFlow<List<ContentReport>>(emptyList())
    private val cachedWallet = MutableStateFlow<UserWallet?>(null)
    private val cachedCreditTransactions = MutableStateFlow<List<CreditTransaction>>(emptyList())
    private val cachedMonetizationConfig = MutableStateFlow(AdMonetizationConfig())
    private val cachedLikedPostIds = MutableStateFlow<Set<String>>(emptySet())
    private val cachedBookmarkedPostIds = MutableStateFlow<Set<String>>(emptySet())
    private val cachedSeenStoryIds = MutableStateFlow<Set<String>>(emptySet())
    private val cachedLikedCommentIds = MutableStateFlow<Set<String>>(emptySet())

    private val _isProcessingWalletAction = MutableStateFlow(false)
    val isProcessingWalletAction: StateFlow<Boolean> = _isProcessingWalletAction.asStateFlow()

    private val supabaseClient = MomiSupabaseClient()
    private val supabaseBackend = SupabasePrimaryBackend(supabaseClient)
    private val realtimeClient = SupabaseRealtimeClient()

    private val supaHasLoadedFeed = MutableStateFlow(false)
    private val supaFollows = MutableStateFlow<List<FollowEdge>>(emptyList())
    private val supaProfiles = MutableStateFlow<List<UserProfile>>(emptyList())
    private val supaPosts = MutableStateFlow<List<Post>>(emptyList())
    private val supaStories = MutableStateFlow<List<Story>>(emptyList())
    private val supaLiveStreams = MutableStateFlow<List<LiveStream>>(emptyList())
    private val supaNotifications = MutableStateFlow<List<NotificationItem>>(emptyList())
    private val supaThreads = MutableStateFlow<List<MessageThread>>(emptyList())
    private val supaMerchants = MutableStateFlow<List<MerchantAccount>>(emptyList())
    private val supaProducts = MutableStateFlow<List<MarketProduct>>(emptyList())
    private val supaOrders = MutableStateFlow<List<MarketOrder>>(emptyList())
    private val supaContentReports = MutableStateFlow<List<ContentReport>>(emptyList())
    private val supaWallet = MutableStateFlow<UserWallet?>(null)
    private val supaCreditTransactions = MutableStateFlow<List<CreditTransaction>>(emptyList())
    private val supaMonetizationConfig = MutableStateFlow<AdMonetizationConfig?>(null)
    private val supaLikedPostIds = MutableStateFlow<Set<String>>(emptySet())
    private val supaBookmarkedPostIds = MutableStateFlow<Set<String>>(emptySet())
    private val supaSeenStoryIds = MutableStateFlow<Set<String>>(emptySet())
    private val supaLikedCommentIds = MutableStateFlow<Set<String>>(emptySet())
    private val supaPostLikersByPostId = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val postLikersByPostId: StateFlow<Map<String, List<String>>> = supaPostLikersByPostId.asStateFlow()
    private val supaPostViewersByPostId = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val postViewersByPostId: StateFlow<Map<String, List<String>>> = supaPostViewersByPostId.asStateFlow()
    private val supaCommentsByPost = MutableStateFlow<Map<String, List<Comment>>>(emptyMap())
    private val supaChatMessagesByThread = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    private val supaLiveFrameByStream = MutableStateFlow<Map<String, LiveFrame>>(emptyMap())
    private val supaLiveCommentsByStream = MutableStateFlow<Map<String, List<LiveComment>>>(emptyMap())
    private val supaPages = MutableStateFlow<List<MomiPage>>(emptyList())
    private val supaPageFollowedIds = MutableStateFlow<Set<String>>(emptySet())
    private val supaGroups = MutableStateFlow<List<MomiGroup>>(emptyList())
    private val supaGroupJoinedIds = MutableStateFlow<Set<String>>(emptySet())
    private val supaShowcaseAccounts = MutableStateFlow<List<ShowcaseAccount>>(emptyList())
    private val _dismissedAnnouncementId = MutableStateFlow<String?>(null)
    val dismissedAnnouncementId: StateFlow<String?> = _dismissedAnnouncementId.asStateFlow()

    private val _supabaseStatus = MutableStateFlow<String?>(
        if (supabaseClient.isConfigured()) {
            "Connecting Supabase Realtime WebSocket..."
        } else {
            "Waiting for SUPABASE_URL & SUPABASE_ANON_KEY in AI Studio Secrets."
        }
    )
    val supabaseStatus: StateFlow<String?> = _supabaseStatus.asStateFlow()

    private val _isSupabaseBusy = MutableStateFlow(false)
    val isSupabaseBusy: StateFlow<Boolean> = _isSupabaseBusy.asStateFlow()

    private val _mediaUploadStatus = MutableStateFlow<String?>(null)
    val mediaUploadStatus: StateFlow<String?> = _mediaUploadStatus.asStateFlow()

    val isSupabaseConfigured: Boolean
        get() = supabaseClient.isConfigured()

    @Volatile private var hasAutoCheckedUpdatesInSession = false
    @Volatile private var hasProbedAiStatusInSession = false
    @Volatile private var knownPlayStoreInstall = false
    @Volatile private var cachedAppContext: Context? = null
    @Volatile private var activeChatThreadId: String? = null
    @Volatile private var activeLiveRoomId: String? = null
    private var realtimeRefreshJob: Job? = null
    private var realtimeListenersJob: Job? = null
    private var gameRoomPollJob: Job? = null
    @Volatile private var registeredRealtimeUid: String? = null

    private val _activeGameRoom = MutableStateFlow<GameRoom?>(null)
    val activeGameRoom: StateFlow<GameRoom?> = _activeGameRoom.asStateFlow()

    private val _gameRoomError = MutableStateFlow<String?>(null)
    val gameRoomError: StateFlow<String?> = _gameRoomError.asStateFlow()

    private val _isGameRoomBusy = MutableStateFlow(false)
    val isGameRoomBusy: StateFlow<Boolean> = _isGameRoomBusy.asStateFlow()

    private val _arcadeLeaderboard = MutableStateFlow<List<ArcadeLeaderboardEntry>>(emptyList())
    val arcadeLeaderboard: StateFlow<List<ArcadeLeaderboardEntry>> = _arcadeLeaderboard.asStateFlow()

    private val _ludoLeaderboard = MutableStateFlow<List<ArcadeLeaderboardEntry>>(emptyList())
    val ludoLeaderboard: StateFlow<List<ArcadeLeaderboardEntry>> = _ludoLeaderboard.asStateFlow()

    private val _adminArcadeFeeTotal = MutableStateFlow(0L)
    val adminArcadeFeeTotal: StateFlow<Long> = _adminArcadeFeeTotal.asStateFlow()

    private val _adminAllWallets = MutableStateFlow<List<UserWallet>>(emptyList())
    val adminAllWallets: StateFlow<List<UserWallet>> = _adminAllWallets.asStateFlow()

    private val _adminAllCreditTransactions = MutableStateFlow<List<CreditTransaction>>(emptyList())
    val adminAllCreditTransactions: StateFlow<List<CreditTransaction>> = _adminAllCreditTransactions.asStateFlow()

    private val _pkrPaymentConfig = MutableStateFlow(PkrPaymentConfig())
    val pkrPaymentConfig: StateFlow<PkrPaymentConfig> = _pkrPaymentConfig.asStateFlow()

    private val _pendingRoomCodeToAutoJoin = MutableStateFlow<Pair<GameType, String>?>(null)
    val pendingRoomCodeToAutoJoin: StateFlow<Pair<GameType, String>?> = _pendingRoomCodeToAutoJoin.asStateFlow()

    private val settledArcadeCodes = mutableSetOf<String>()

    val gameRealtimeStatus: StateFlow<SupabaseRealtimeStatus> = realtimeClient.connectionState

    // Optimistic UI overlays + 12s pending mutation protection so background sync NEVER reverts recent edits
    private val optimisticPostLikes = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val optimisticBookmarks = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val optimisticFollows = MutableStateFlow<Map<String, Pair<Boolean, String>>>(emptyMap())
    private val optimisticCommentLikes = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val optimisticCommentsByPost = MutableStateFlow<Map<String, List<Comment>>>(emptyMap())
    private val pendingLikes = ConcurrentHashMap<String, Pair<Boolean, Long>>()
    private val pendingBookmarks = ConcurrentHashMap<String, Pair<Boolean, Long>>()
    private val pendingFollowStates = ConcurrentHashMap<String, Pair<FollowEdge?, Long>>()
    private val pendingMinViews = ConcurrentHashMap<String, Pair<Long, Long>>()
    private val pendingMinLikes = ConcurrentHashMap<String, Pair<Long, Long>>()
    private val pendingCreatedPosts = ConcurrentHashMap<String, Pair<Post, Long>>()
    private val pendingCreatedStories = ConcurrentHashMap<String, Pair<Story, Long>>()
    private val pendingDeletedPostIds = ConcurrentHashMap<String, Long>()
    private val pendingDeletedCommentIds = ConcurrentHashMap<String, Long>()
    private val pendingCommentCountOverrides = ConcurrentHashMap<String, Pair<Long, Long>>()
    @Volatile private var pendingProfileOverride: Pair<UserProfile, Long>? = null
    @Volatile private var avatarExplicitlyRemoved: Boolean = false
    @Volatile private var lastSavedProfileJson: String? = null
    @Volatile private var lastSavedFeedPostsSig: String? = null
    @Volatile private var hasRestoredLocalCaches: Boolean = false
    private val recordedPostViewIds = mutableSetOf<String>()

    init {
        if (applicationContext != null) {
            loadAppearance(applicationContext)
        }
        viewModelScope.launch {
            if (supabaseClient.isConfigured()) {
                // Ensure session JWT is fresh before opening Realtime WebSocket on cold start
                supabaseClient.ensureFreshAccessToken()
                // Register Realtime DB listeners immediately on login without waiting for HTTP seed/fetch
                registerDatabaseListenersOnLogin(MomiSupabaseClient.activeSession)

                launch {
                    refreshFromSupabase(forceEnsureProfile = true)
                    refreshArcadeLeaderboard()
                    refreshLudoLeaderboard()
                    refreshPkrPaymentConfig()
                    if (isOwnerAccount) {
                        supabaseClient.ensureOwnerUnlimitedReserve(currentUserId, 100_000L)?.let { ownerW ->
                            supaWallet.value = ownerW
                            cachedWallet.value = ownerW
                        }
                        refreshAdminCreditControlData()
                    }
                }

                launch {
                    realtimeClient.connectionState.collect { rtStatus ->
                        _supabaseStatus.value = when (rtStatus.state) {
                            SupabaseRealtimeConnectionState.CONNECTED ->
                                "Supabase Realtime Live (WebSocket) • Posts, Comments & Likes synced."
                            SupabaseRealtimeConnectionState.CONNECTING ->
                                "Connecting Supabase Realtime WebSocket..."
                            SupabaseRealtimeConnectionState.RECONNECTING ->
                                rtStatus.detail
                            SupabaseRealtimeConnectionState.DISCONNECTED ->
                                "Supabase Cloud Sync active — Postgres & Storage primary."
                        }
                    }
                }

                launch {
                    MomiSupabaseClient.sessionFlow.collect { updatedSession ->
                        if (updatedSession == null) {
                            registeredRealtimeUid = null
                            realtimeListenersJob?.cancel()
                            realtimeListenersJob = null
                            realtimeClient.disconnect()
                        } else {
                            registerDatabaseListenersOnLogin(updatedSession)
                        }
                    }
                }

                launch {
                    while (true) {
                        val intervalMs = if (
                            realtimeClient.connectionState.value.state == SupabaseRealtimeConnectionState.CONNECTED
                        ) {
                            15_000L
                        } else {
                            5_000L
                        }
                        delay(intervalMs)
                        refreshFromSupabase(forceEnsureProfile = false)
                    }
                }
            }
        }
    }

    /**
     * Registers Supabase Realtime WebSocket listeners for 'posts', 'comments', 'user_interactions'
     * ('likes'), and workspace tables as soon as the user logs in.
     */
    private fun registerDatabaseListenersOnLogin(session: SupabaseAuthSession?) {
        if (!supabaseClient.isConfigured()) return
        val uid = session?.userId ?: currentUserId
        val freshToken = session?.accessToken

        val needsListenerRegistration =
            realtimeListenersJob?.isActive != true || registeredRealtimeUid != uid

        if (needsListenerRegistration) {
            registeredRealtimeUid = uid
            realtimeListenersJob?.cancel()
            val watchedTables = (
                SupabaseRealtimeClient.SOCIAL_ENGAGEMENT_TABLES + MomiSupabaseSchema.TABLES
                ).distinct()
            realtimeListenersJob = realtimeClient.registerTableListeners(
                scope = viewModelScope,
                tables = watchedTables
            ) { event ->
                handleRealtimeEvent(event)
            }
            realtimeClient.connect(
                scope = viewModelScope,
                forceReconnect = true
            ) { MomiSupabaseClient.activeSession?.accessToken }
        } else {
            realtimeClient.connect(viewModelScope) { MomiSupabaseClient.activeSession?.accessToken }
            if (!freshToken.isNullOrBlank()) {
                realtimeClient.updateAccessToken(freshToken)
            }
        }
    }

    private fun handleRealtimeEvent(event: SupabaseRealtimeEvent) {
        val table = event.table.trim().lowercase()
        when (table) {
            "posts" -> applyRealtimePostEvent(event)
            "comments" -> applyRealtimeCommentEvent(event)
            "stories" -> applyRealtimeStoryEvent(event)
            "profiles" -> applyRealtimeProfileEvent(event)
            "user_interactions", "likes" -> applyRealtimeInteractionOrLikeEvent(event)
            "chat_messages" -> {
                val threadId = activeChatThreadId
                if (!threadId.isNullOrBlank()) {
                    viewModelScope.launch {
                        supabaseClient.fetchChatMessages(threadId).onSuccess { list ->
                            supaChatMessagesByThread.update { it + (threadId to list) }
                        }
                    }
                }
            }
            "live_frames", "live_comments", "live_streams" -> {
                val streamId = activeLiveRoomId
                if (!streamId.isNullOrBlank()) {
                    viewModelScope.launch {
                        refreshLiveRoomSnapshot(streamId)
                    }
                }
            }
            "game_rooms" -> applyRealtimeGameRoomEvent(event)
        }
        if (table != "live_frames" && table != "game_rooms") {
            triggerDebouncedSupabaseRefresh()
        }
    }

    private fun applyRealtimeGameRoomEvent(event: SupabaseRealtimeEvent) {
        val activeCode = _activeGameRoom.value?.code?.takeIf { it.isNotBlank() } ?: return
        val type = event.eventType.uppercase()
        if (type == "DELETE") {
            val deletedCode = event.oldRecordJson?.optString("code")?.takeIf { it.isNotBlank() }
                ?: event.oldRecordFields["code"]
            if (deletedCode == activeCode) {
                _activeGameRoom.value = null
                _gameRoomError.value = "The online room was closed."
            }
            return
        }
        val parsed = event.recordJson?.let { supabaseClient.parseGameRoomRecord(it) }
        if (parsed != null && parsed.code == activeCode) {
            val prevStatus = _activeGameRoom.value?.status
            val prevSettled = _activeGameRoom.value?.settled ?: false
            _activeGameRoom.value = parsed
            if (parsed.status == "FINISHED" && (prevStatus != "FINISHED" || (!prevSettled && parsed.settled))) {
                viewModelScope.launch {
                    supabaseClient.fetchUserWallet(currentUserId)?.let { supaWallet.value = it }
                    refreshArcadeLeaderboard()
                    refreshLudoLeaderboard()
                }
            }
        } else {
            val fallbackCode = event.recordFields["code"]
            if (fallbackCode == activeCode) {
                viewModelScope.launch {
                    supabaseClient.fetchGameRoomByCode(activeCode).onSuccess { room ->
                        if (room != null && _activeGameRoom.value?.code == activeCode) {
                            _activeGameRoom.value = room
                        }
                    }
                }
            }
        }
    }

    private fun resolveGamePlayerLabel(): String {
        val current = profile.value
        val display = current?.displayName?.trim().takeUnless { it.isNullOrBlank() }
            ?: initialDisplayName?.trim().takeUnless { it.isNullOrBlank() }
            ?: current?.username?.trim().takeUnless { it.isNullOrBlank() }
            ?: "Player"
        return display.take(24)
    }

    private fun ensureGameRealtimeAndPolling(roomCode: String) {
        if (supabaseClient.isConfigured()) {
            registerDatabaseListenersOnLogin(MomiSupabaseClient.activeSession)
        }
        gameRoomPollJob?.cancel()
        gameRoomPollJob = viewModelScope.launch {
            while (true) {
                val active = _activeGameRoom.value ?: break
                if (active.code != roomCode) break
                val intervalMs = if (
                    realtimeClient.connectionState.value.state == SupabaseRealtimeConnectionState.CONNECTED
                ) {
                    6_000L
                } else {
                    2_200L
                }
                delay(intervalMs)
                supabaseClient.fetchGameRoomByCode(roomCode).onSuccess { latest ->
                    if (latest != null && _activeGameRoom.value?.code == roomCode) {
                        _activeGameRoom.value = latest
                    }
                }
            }
        }
    }

    fun clearGameRoomError() {
        _gameRoomError.value = null
    }

    fun requestAutoJoinGameRoom(game: GameType, roomCode: String) {
        _pendingRoomCodeToAutoJoin.value = game to roomCode.trim()
    }

    fun consumeAutoJoinGameRoom(): Pair<GameType, String>? {
        val pending = _pendingRoomCodeToAutoJoin.value
        _pendingRoomCodeToAutoJoin.value = null
        return pending
    }

    fun refreshArcadeLeaderboard() {
        if (!supabaseClient.isConfigured()) return
        viewModelScope.launch {
            supabaseClient.fetchArcadeLeaderboard(12).onSuccess { list ->
                _arcadeLeaderboard.value = list
            }
            if (isOwnerAccount) {
                supabaseClient.fetchAdminArcadeFeesTotal().onSuccess { total ->
                    _adminArcadeFeeTotal.value = total
                }
            }
        }
    }

    fun refreshLudoLeaderboard() {
        if (!supabaseClient.isConfigured()) return
        viewModelScope.launch {
            supabaseClient.fetchLudoLeaderboard(25).onSuccess { remoteList ->
                val merged = com.example.data.model.LudoLeaderboardStore.merge(
                    local = _ludoLeaderboard.value,
                    remote = remoteList
                )
                _ludoLeaderboard.value = merged
                cachedAppContext?.let { ctx ->
                    withContext(Dispatchers.IO) {
                        AppearancePrefs.saveLudoLeaderboardJson(
                            ctx,
                            com.example.data.model.LudoLeaderboardStore.serialize(merged)
                        )
                    }
                }
            }
        }
    }

    fun recordLudoMatchCompleted(
        mode: com.example.data.model.GamePlayMode,
        winnerSlot: Int,
        p1Name: String,
        p2Name: String,
        payoutCredits: Long
    ) {
        if (winnerSlot !in 1..2) return
        val room = _activeGameRoom.value
        val p1Key = when (mode) {
            com.example.data.model.GamePlayMode.ONLINE ->
                room?.player1Uid?.takeIf { it.isNotBlank() } ?: p1Name.trim().lowercase()
            com.example.data.model.GamePlayMode.VS_COMPUTER ->
                currentUserId.ifBlank { p1Name.trim().lowercase() }
            com.example.data.model.GamePlayMode.SAME_DEVICE ->
                currentUserId.ifBlank { p1Name.trim().lowercase() }
        }
        val p2Key = when (mode) {
            com.example.data.model.GamePlayMode.ONLINE ->
                room?.player2Uid?.takeIf { it.isNotBlank() } ?: p2Name.trim().lowercase()
            com.example.data.model.GamePlayMode.VS_COMPUTER ->
                "momi_bot_ai"
            com.example.data.model.GamePlayMode.SAME_DEVICE ->
                "local_${p2Name.trim().lowercase().ifBlank { "blue" }}"
        }
        val winnerKey = if (winnerSlot == 1) p1Key else p2Key
        val winnerName = if (winnerSlot == 1) p1Name else p2Name
        val loserKey = if (winnerSlot == 1) p2Key else p1Key
        val loserName = if (winnerSlot == 1) p2Name else p1Name

        val updated = com.example.data.model.LudoLeaderboardStore.recordMatch(
            existing = _ludoLeaderboard.value,
            winnerKey = winnerKey,
            winnerName = winnerName,
            loserKey = loserKey,
            loserName = loserName,
            creditsWon = payoutCredits
        )
        _ludoLeaderboard.value = updated
        cachedAppContext?.let { ctx ->
            val serialized = com.example.data.model.LudoLeaderboardStore.serialize(updated)
            viewModelScope.launch(Dispatchers.IO) {
                AppearancePrefs.saveLudoLeaderboardJson(ctx, serialized)
            }
        }

        if (supabaseClient.isConfigured()) {
            viewModelScope.launch {
                supabaseClient.recordLudoMatchStats(
                    winnerKey = winnerKey,
                    winnerName = winnerName,
                    loserKey = loserKey,
                    loserName = loserName,
                    creditsWon = payoutCredits
                )
            }
        }
    }

    fun sendArcadeInviteToCreator(
        targetCreator: UserProfile,
        game: GameType,
        roomCode: String,
        stakeCredits: Long
    ) {
        val cleanCode = roomCode.trim()
        if (cleanCode.length != 6) return
        val inviteText = ArcadeInviteCodec.encodeInviteMessage(game, cleanCode, stakeCredits)
        startDirectChat(targetCreator) { thread ->
            sendMessage(thread, inviteText)
            _statusNotice.value = "Sent ${game.displayName} invite (#$cleanCode) to @${targetCreator.username}!"
        }
    }

    fun createOnlineGameRoom(
        game: GameType,
        initialState: Map<String, Any?>,
        stakeCredits: Long = 0L
    ) {
        if (!supabaseClient.isConfigured()) {
            _gameRoomError.value = "Supabase online sync requires SUPABASE_URL & SUPABASE_ANON_KEY. Same Device & vs Computer work offline!"
            return
        }
        val cleanStake = stakeCredits.coerceAtLeast(0L)
        if (cleanStake > 0L) {
            val localErr = ArcadeEconomy.validateBoughtCreditsForStake(
                wallet = supaWallet.value,
                stakeCredits = cleanStake,
                isOwnerAccount = isOwnerAccount
            )
            if (localErr != null) {
                _gameRoomError.value = localErr
                return
            }
        }
        if (_isGameRoomBusy.value) return
        viewModelScope.launch {
            _isGameRoomBusy.value = true
            _gameRoomError.value = null
            val code = (100_000..999_999).random().toString()
            val p1Name = resolveGamePlayerLabel()
            val result = supabaseClient.createGameRoom(
                game = game,
                code = code,
                player1Uid = currentUserId,
                player1Name = p1Name,
                stakeCredits = cleanStake,
                initialState = initialState
            )
            result.onSuccess { created ->
                settledArcadeCodes.remove(created.code)
                _activeGameRoom.value = created
                ensureGameRealtimeAndPolling(created.code)
                if (cleanStake > 0L) {
                    supabaseClient.fetchUserWallet(currentUserId)?.let { supaWallet.value = it }
                    refreshFromSupabase(forceEnsureProfile = false)
                    _statusNotice.value = "Room #${created.code} live ($cleanStake cr stake locked)!"
                } else {
                    _statusNotice.value = "Free Room #${created.code} created!"
                }
            }.onFailure { err ->
                _gameRoomError.value = err.localizedMessage
                    ?: "Could not create room. Run the game_rooms SQL in Supabase."
            }
            _isGameRoomBusy.value = false
        }
    }

    fun joinOnlineGameRoom(
        code: String,
        expectedGame: GameType
    ) {
        val cleanCode = code.trim()
        if (cleanCode.length != 6 || !cleanCode.all { it.isDigit() }) {
            _gameRoomError.value = "Enter a valid 6-digit room code."
            return
        }
        if (!supabaseClient.isConfigured()) {
            _gameRoomError.value = "Supabase online sync requires SUPABASE_URL & SUPABASE_ANON_KEY. Same Device & vs Computer work offline!"
            return
        }
        if (_isGameRoomBusy.value) return
        viewModelScope.launch {
            _isGameRoomBusy.value = true
            _gameRoomError.value = null
            val p2Name = resolveGamePlayerLabel()
            val result = supabaseClient.joinGameRoomByCode(
                code = cleanCode,
                expectedGame = expectedGame,
                player2Uid = currentUserId,
                player2Name = p2Name
            )
            result.onSuccess { joined ->
                _activeGameRoom.value = joined
                ensureGameRealtimeAndPolling(joined.code)
                if (joined.stakeCredits > 0L) {
                    supabaseClient.fetchUserWallet(currentUserId)?.let { supaWallet.value = it }
                    refreshFromSupabase(forceEnsureProfile = false)
                    _statusNotice.value = "Joined #${joined.code} (${joined.stakeCredits} cr stake locked)!"
                }
            }.onFailure { err ->
                _gameRoomError.value = err.localizedMessage ?: "Failed to join room $cleanCode."
            }
            _isGameRoomBusy.value = false
        }
    }

    fun pushOnlineGameRoomState(
        code: String,
        status: String,
        stateMap: Map<String, Any?>,
        turn: Int,
        winner: String
    ) {
        if (!supabaseClient.isConfigured()) return
        val current = _activeGameRoom.value
        val rawWinnerSlot = (stateMap["winner"] as? Number)?.toInt()
            ?: stateMap["winner"]?.toString()?.toIntOrNull()
            ?: 0
        val resolvedWinnerUid = when (rawWinnerSlot) {
            1 -> current?.player1Uid.orEmpty()
            2 -> current?.player2Uid.orEmpty()
            else -> ""
        }
        if (current != null && current.code == code) {
            _activeGameRoom.value = current.copy(
                status = status,
                stateMap = stateMap,
                turn = turn.coerceIn(1, 2),
                winner = winner,
                winnerUid = resolvedWinnerUid
            )
        }
        viewModelScope.launch {
            supabaseClient.updateGameRoomState(
                code = code,
                status = status,
                stateMap = stateMap,
                turn = turn,
                winner = winner,
                winnerUid = resolvedWinnerUid
            ).onFailure { err ->
                _gameRoomError.value = "Sync warning: ${err.localizedMessage ?: "retrying"}"
            }

            if (status == "FINISHED" && rawWinnerSlot in 1..2 && settledArcadeCodes.add(code)) {
                supabaseClient.settleArcadeMatch(code, rawWinnerSlot).onSuccess { breakdown ->
                    val latest = _activeGameRoom.value
                    if (latest != null && latest.code == code) {
                        _activeGameRoom.value = latest.copy(
                            status = "FINISHED",
                            winner = winner,
                            winnerUid = resolvedWinnerUid,
                            adminFeeCredits = breakdown.adminFee,
                            winnerPayoutCredits = breakdown.winnerPayout,
                            settled = true
                        )
                    }
                    if (breakdown.winnerPayout > 0L) {
                        _statusNotice.value =
                            "$winner won +${breakdown.winnerPayout} cr (${breakdown.adminFee} cr Admin fee transferred)!"
                    }
                    supabaseClient.fetchUserWallet(currentUserId)?.let { supaWallet.value = it }
                    refreshArcadeLeaderboard()
                    refreshFromSupabase(forceEnsureProfile = false)
                }.onFailure {
                    settledArcadeCodes.remove(code)
                }
            }
        }
    }

    fun leaveOnlineGameRoom() {
        val room = _activeGameRoom.value
        gameRoomPollJob?.cancel()
        gameRoomPollJob = null
        _activeGameRoom.value = null
        _gameRoomError.value = null
        _isGameRoomBusy.value = false

        if (room != null &&
            room.isStaked &&
            room.status == "WAITING" &&
            room.player2Name.isBlank() &&
            room.player1Uid == currentUserId &&
            supabaseClient.isConfigured()
        ) {
            viewModelScope.launch {
                supabaseClient.refundWaitingGameRoom(room.code, currentUserId).onSuccess { refunded ->
                    if (refunded > 0L) {
                        supabaseClient.fetchUserWallet(currentUserId)?.let { supaWallet.value = it }
                        refreshFromSupabase(forceEnsureProfile = false)
                        _statusNotice.value = "Refunded +$refunded cr from closed Room #${room.code}."
                    }
                }
            }
        }
    }

    private fun applyRealtimeStoryEvent(event: SupabaseRealtimeEvent) {
        val type = event.eventType.uppercase()
        if (type == "DELETE") {
            val deletedId = event.oldRecordJson?.optString("id")?.takeIf { it.isNotBlank() }
                ?: event.recordJson?.optString("id")?.takeIf { it.isNotBlank() }
                ?: event.oldRecordFields["id"]?.takeIf { it.isNotBlank() }
                ?: event.recordFields["id"]?.takeIf { it.isNotBlank() }
                ?: return
            supaStories.update { list -> list.filterNot { it.id == deletedId } }
            cachedStories.value = supaStories.value
            return
        }
        val parsed = event.recordJson?.let { supabaseClient.parseStoryRecord(it) } ?: return
        supaStories.update { current ->
            val idx = current.indexOfFirst { it.id == parsed.id }
            if (idx >= 0) {
                current.toMutableList().apply { set(idx, parsed) }
            } else {
                (listOf(parsed) + current).distinctBy { it.id }
            }
        }
        cachedStories.value = supaStories.value
    }

    private fun applyRealtimeProfileEvent(event: SupabaseRealtimeEvent) {
        val type = event.eventType.uppercase()
        if (type == "DELETE") return
        val parsed = event.recordJson?.let { supabaseClient.parseProfileRecord(it) } ?: return
        val overrideProf = pendingProfileOverride?.first
        if (overrideProf != null && overrideProf.userId == parsed.userId) return
        val existingKnown = supaProfiles.value.firstOrNull { it.userId == parsed.userId }
            ?: if (parsed.userId == currentUserId) cachedProfile.value else null
        val isOwn = parsed.userId == currentUserId
        val safeParsed = ProfileLocalCacheCodec.mergeRemoteProfilePreservingDp(
            remote = parsed,
            previousLocal = existingKnown,
            fallbackAvatarUrl = if (isOwn) initialAvatarUrl else null,
            cleanEmail = if (isOwn) initialEmail else null,
            cleanPhone = if (isOwn) initialPhone else null,
            avatarExplicitlyRemoved = if (isOwn) avatarExplicitlyRemoved else false
        )
        supaProfiles.update { current ->
            val idx = current.indexOfFirst { it.userId == safeParsed.userId }
            if (idx >= 0) {
                current.toMutableList().apply { set(idx, safeParsed) }
            } else {
                (listOf(safeParsed) + current).distinctBy { it.userId }
            }
        }
        cachedProfiles.value = supaProfiles.value
        if (isOwn) {
            cachedProfile.value = safeParsed
            cachedAppContext?.let { ctx ->
                val profJson = serializeProfileToJson(safeParsed)
                if (profJson != lastSavedProfileJson) {
                    AppearancePrefs.saveCachedProfileJson(ctx, currentUserId, profJson)
                    lastSavedProfileJson = profJson
                }
            }
        }
    }

    private fun applyRealtimePostEvent(event: SupabaseRealtimeEvent) {
        val type = event.eventType.uppercase()
        if (type == "DELETE") {
            val deletedId = event.oldRecordJson?.optString("id")?.takeIf { it.isNotBlank() }
                ?: event.recordJson?.optString("id")?.takeIf { it.isNotBlank() }
                ?: event.oldRecordFields["id"]?.takeIf { it.isNotBlank() }
                ?: event.recordFields["id"]?.takeIf { it.isNotBlank() }
                ?: return
            supaPosts.update { list -> list.filterNot { it.id == deletedId } }
            cachedRawPosts.value = supaPosts.value
            return
        }
        val parsed = event.recordJson?.let { supabaseClient.parsePostRecord(it) } ?: return
        if (pendingDeletedPostIds.containsKey(parsed.id)) return
        val minV = pendingMinViews[parsed.id]?.first ?: 0L
        val minL = pendingMinLikes[parsed.id]?.first ?: 0L
        val mergedPost = parsed.copy(
            viewsCount = maxOf(parsed.viewsCount, minV),
            likesCount = maxOf(parsed.likesCount, minL)
        )
        supaPosts.update { current ->
            val idx = current.indexOfFirst { it.id == mergedPost.id }
            if (idx >= 0) {
                current.toMutableList().apply { set(idx, mergedPost) }
            } else {
                (listOf(mergedPost) + current).distinctBy { it.id }
            }
        }
        cachedRawPosts.value = supaPosts.value
    }

    private fun applyRealtimeCommentEvent(event: SupabaseRealtimeEvent) {
        val type = event.eventType.uppercase()
        val postId = event.recordJson?.optString("post_id")?.takeIf { it.isNotBlank() }
            ?: event.oldRecordJson?.optString("post_id")?.takeIf { it.isNotBlank() }
            ?: event.recordFields["post_id"]?.takeIf { it.isNotBlank() }
            ?: event.oldRecordFields["post_id"]?.takeIf { it.isNotBlank() }
            ?: ""

        if (postId.isNotBlank()) {
            when (type) {
                "INSERT" -> {
                    val newComment = event.recordJson?.let { supabaseClient.parseCommentRecord(it) }
                    if (newComment != null && !pendingDeletedCommentIds.containsKey(newComment.id)) {
                        var insertedNew = false
                        supaCommentsByPost.update { map ->
                            val existing = map[postId].orEmpty()
                            if (existing.any { it.id == newComment.id }) {
                                map
                            } else {
                                insertedNew = true
                                map + (postId to (existing + newComment))
                            }
                        }
                        if (insertedNew) {
                            supaPosts.update { posts ->
                                posts.map { p ->
                                    if (p.id == postId) {
                                        p.copy(commentsCount = (p.commentsCount + 1L).coerceAtLeast(1L))
                                    } else {
                                        p
                                    }
                                }
                            }
                        }
                    }
                }
                "UPDATE" -> {
                    val updated = event.recordJson?.let { supabaseClient.parseCommentRecord(it) }
                    if (updated != null && !pendingDeletedCommentIds.containsKey(updated.id)) {
                        supaCommentsByPost.update { map ->
                            val existing = map[postId].orEmpty()
                            val idx = existing.indexOfFirst { it.id == updated.id }
                            if (idx >= 0) {
                                map + (postId to existing.toMutableList().apply { set(idx, updated) })
                            } else {
                                map
                            }
                        }
                    }
                }
                "DELETE" -> {
                    val deletedCommentId = event.oldRecordJson?.optString("id")?.takeIf { it.isNotBlank() }
                        ?: event.recordJson?.optString("id")?.takeIf { it.isNotBlank() }
                        ?: event.oldRecordFields["id"]?.takeIf { it.isNotBlank() }
                        ?: event.recordFields["id"]?.takeIf { it.isNotBlank() }
                    if (!deletedCommentId.isNullOrBlank()) {
                        var removed = false
                        supaCommentsByPost.update { map ->
                            val existing = map[postId].orEmpty()
                            if (existing.any { it.id == deletedCommentId }) {
                                removed = true
                                val remaining = existing.filterNot { it.id == deletedCommentId }
                                if (remaining.isEmpty()) map - postId else map + (postId to remaining)
                            } else {
                                map
                            }
                        }
                        if (removed) {
                            supaPosts.update { posts ->
                                posts.map { p ->
                                    if (p.id == postId) {
                                        p.copy(commentsCount = (p.commentsCount - 1L).coerceAtLeast(0L))
                                    } else {
                                        p
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val activePostId = _activeCommentPostId.value
        if (!activePostId.isNullOrBlank() && (postId.isBlank() || postId == activePostId)) {
            viewModelScope.launch {
                supabaseClient.fetchComments(activePostId).onSuccess { remote ->
                    supaCommentsByPost.update { it + (activePostId to remote) }
                }
            }
        }
    }

    private fun applyRealtimeInteractionOrLikeEvent(event: SupabaseRealtimeEvent) {
        val type = event.eventType.uppercase()
        val isDelete = type == "DELETE"
        val sourceFields = if (isDelete && event.oldRecordFields.isNotEmpty()) {
            event.oldRecordFields
        } else {
            event.recordFields.ifEmpty { event.oldRecordFields }
        }
        val sourceJson = if (isDelete) event.oldRecordJson ?: event.recordJson else event.recordJson

        val actorUid = sourceJson?.optString("user_id")?.takeIf { it.isNotBlank() }
            ?: sourceFields["user_id"].orEmpty().trim()
        val targetId = sourceJson?.optString("target_id")?.takeIf { it.isNotBlank() }
            ?: sourceJson?.optString("post_id")?.takeIf { it.isNotBlank() }
            ?: sourceFields["target_id"]?.takeIf { it.isNotBlank() }
            ?: sourceFields["post_id"].orEmpty().trim()
        val targetType = when (event.table.trim().lowercase()) {
            "likes" -> "LIKED_POST"
            else -> sourceJson?.optString("target_type")?.takeIf { it.isNotBlank() }
                ?: sourceFields["target_type"].orEmpty().trim().uppercase()
        }

        if (targetId.isBlank()) return

        when (targetType) {
            "LIKED_POST" -> {
                if (actorUid.isNotBlank()) {
                    var changed = false
                    supaPostLikersByPostId.update { map ->
                        val currentList = map[targetId].orEmpty()
                        val nextList = if (isDelete) {
                            if (actorUid in currentList) {
                                changed = true
                                currentList.filterNot { it == actorUid }
                            } else {
                                currentList
                            }
                        } else {
                            if (actorUid !in currentList) {
                                changed = true
                                currentList + actorUid
                            } else {
                                currentList
                            }
                        }
                        if (changed) map + (targetId to nextList) else map
                    }
                    if (actorUid == currentUserId && !pendingLikes.containsKey(targetId)) {
                        supaLikedPostIds.update { set ->
                            if (isDelete) set - targetId else set + targetId
                        }
                    }
                    if (changed) {
                        val delta = if (isDelete) -1L else 1L
                        supaPosts.update { posts ->
                            posts.map { p ->
                                if (p.id == targetId && !pendingMinLikes.containsKey(targetId)) {
                                    p.copy(likesCount = (p.likesCount + delta).coerceAtLeast(0L))
                                } else {
                                    p
                                }
                            }
                        }
                    }
                }
            }
            "VIEWED_POST" -> {
                if (actorUid.isNotBlank() && !isDelete) {
                    supaPostViewersByPostId.update { map ->
                        val currentList = map[targetId].orEmpty()
                        if (actorUid in currentList) map else map + (targetId to (currentList + actorUid))
                    }
                }
            }
            "LIKED_COMMENT" -> {
                if (actorUid == currentUserId) {
                    supaLikedCommentIds.update { set ->
                        if (isDelete) set - targetId else set + targetId
                    }
                }
            }
            "BOOKMARK" -> {
                if (actorUid == currentUserId && !pendingBookmarks.containsKey(targetId)) {
                    supaBookmarkedPostIds.update { set ->
                        if (isDelete) set - targetId else set + targetId
                    }
                }
            }
            "SEEN_STORY" -> {
                if (actorUid == currentUserId && !isDelete) {
                    supaSeenStoryIds.update { it + targetId }
                }
            }
        }
    }

    private fun triggerDebouncedSupabaseRefresh() {
        realtimeRefreshJob?.cancel()
        realtimeRefreshJob = viewModelScope.launch {
            delay(1200L)
            refreshFromSupabase(forceEnsureProfile = false)
        }
    }

    private suspend fun refreshLiveRoomSnapshot(streamId: String) {
        supabaseClient.fetchLiveRoomState(streamId).onSuccess { state ->
            state.second?.let { f -> supaLiveFrameByStream.update { it + (streamId to f) } }
            supaLiveCommentsByStream.update { it + (streamId to state.third) }
            state.first?.let { s ->
                supaLiveStreams.update { current ->
                    if (current.any { it.id == s.id }) {
                        current.map { if (it.id == s.id) s else it }
                    } else {
                        current + s
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        gameRoomPollJob?.cancel()
        realtimeRefreshJob?.cancel()
        realtimeListenersJob?.cancel()
        realtimeClient.disconnect()
    }

    val follows: StateFlow<List<FollowEdge>> = combine(
        supaFollows,
        optimisticFollows
    ) { remoteFollows, overrides ->
        if (overrides.isEmpty()) {
            remoteFollows
        } else {
            val baseList = remoteFollows.filterNot { edge ->
                edge.followerUid == currentUserId && overrides[edge.targetUid]?.first == false
            }.toMutableList()
            val myUsername = fallbackProfile().username
            overrides.forEach { (targetUid, pair) ->
                val (desiredFollowing, targetUsername) = pair
                if (desiredFollowing && baseList.none { it.followerUid == currentUserId && it.targetUid == targetUid }) {
                    baseList.add(
                        FollowEdge(
                            id = "${currentUserId}_$targetUid",
                            followerUid = currentUserId,
                            targetUid = targetUid,
                            followerUsername = myUsername,
                            targetUsername = targetUsername,
                            createdAt = Timestamp.now()
                        )
                    )
                }
            }
            baseList
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val followingUids: StateFlow<Set<String>> = follows
        .map { edges ->
            edges.filter { it.followerUid == currentUserId }.map { it.targetUid }.toSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val allProfiles: StateFlow<List<UserProfile>> = combine(
        supaProfiles,
        follows
    ) { profiles, allFollows ->
        val followersByTarget = allFollows.groupingBy { it.targetUid }.eachCount()
        val followingByFollower = allFollows.groupingBy { it.followerUid }.eachCount()
        profiles.distinctBy { it.userId }.map { p ->
            p.copy(
                followersCount = (followersByTarget[p.userId] ?: 0).toLong(),
                followingCount = (followingByFollower[p.userId] ?: 0).toLong()
            )
        }
    }
        .catch { error ->
            val root = unwrapOrRethrowCancellation(error)
            Log.w(TAG, "Error combining creators", root)
            emit(cachedProfiles.value)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val profileState: StateFlow<StreamUiState<UserProfile?>> = combine(
        supaProfiles,
        follows,
        cachedProfile
    ) { sProfiles, allFollows, localCached ->
        val cleanEmail = initialEmail?.trim()?.takeIf { it.isNotBlank() }
        val cleanPhone = MomiSupabaseSchema.normalizePhoneE164(initialPhone).takeIf { it.isNotBlank() }
        val matchedRemote = sProfiles.firstOrNull { it.userId == currentUserId }
            ?: if (cleanEmail != null) sProfiles.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) } else null
            ?: if (cleanPhone != null) sProfiles.firstOrNull { MomiSupabaseSchema.normalizePhoneE164(it.phone) == cleanPhone } else null
        val resolved = matchedRemote
            ?: localCached
            ?: fallbackProfileBase()
        val followersCount = allFollows.count { it.targetUid == resolved.userId }.toLong()
        val followingCount = allFollows.count { it.followerUid == resolved.userId }.toLong()
        val hydrated = resolved.copy(
            followersCount = followersCount,
            followingCount = followingCount
        )
        StreamUiState.Success(hydrated) as StreamUiState<UserProfile?>
    }
        .catch { error ->
            val root = unwrapOrRethrowCancellation(error)
            Log.w(TAG, "Error observing profile", root)
            val recovered = supaProfiles.value.firstOrNull { it.userId == currentUserId }
                ?: cachedProfile.value
                ?: fallbackProfileBase()
            emit(StreamUiState.Success(recovered))
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            StreamUiState.Success(fallbackProfileBase())
        )

    val profile: StateFlow<UserProfile?> = profileState
        .map { (it as? StreamUiState.Success)?.data ?: cachedProfile.value ?: fallbackProfileBase() }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            fallbackProfileBase()
        )

    val currentUserRole: StateFlow<String> = combine(profile, isAdminModeActive) { prof, adminActive ->
        when {
            adminActive -> MomiRoles.ADMIN
            isOwnerAccount -> MomiRoles.USER
            else -> prof?.role?.uppercase()?.takeIf {
                it in setOf(MomiRoles.MODERATOR, MomiRoles.EDITOR, MomiRoles.USER)
            } ?: MomiRoles.USER
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        if (isOwnerAccount) MomiRoles.ADMIN else MomiRoles.USER
    )

    val currentModerationScopes: StateFlow<Set<String>> = combine(profile, isAdminModeActive) { prof, adminActive ->
        when {
            adminActive -> ModerationScopes.ALL_SCOPES.toSet()
            isOwnerAccount -> emptySet()
            prof?.role?.uppercase() in setOf(MomiRoles.MODERATOR, MomiRoles.EDITOR) ->
                prof?.moderationScopes?.toSet().orEmpty()
            else -> emptySet()
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        if (isOwnerAccount) ModerationScopes.ALL_SCOPES.toSet() else emptySet()
    )

    val canAccessModerationQueue: StateFlow<Boolean> = combine(
        isAdminModeActive,
        currentUserRole,
        currentModerationScopes
    ) { adminActive, role, scopes ->
        adminActive || (role in setOf(MomiRoles.MODERATOR, MomiRoles.EDITOR) &&
            scopes.any { it in ModerationScopes.SURVEILLANCE_SCOPES })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), isOwnerAccount)

    val canCurateMarketplace: StateFlow<Boolean> = combine(
        isAdminModeActive,
        currentUserRole,
        currentModerationScopes
    ) { adminActive, role, scopes ->
        adminActive || (role == MomiRoles.EDITOR && scopes.contains(ModerationScopes.EDITORIAL_CURATION))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), isOwnerAccount)

    val contentReports: StateFlow<List<ContentReport>> = canAccessModerationQueue
        .flatMapLatest { canView ->
            if (!canView) flowOf(emptyList()) else supaContentReports
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val openReportsCount: StateFlow<Int> = combine(
        contentReports,
        currentModerationScopes,
        isAdminModeActive
    ) { reports, scopes, adminActive ->
        reports.count { report ->
            report.status == "OPEN" && (adminActive || scopes.contains(report.category))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    private val likedPostIds: StateFlow<Set<String>> = supaLikedPostIds
    private val bookmarkedPostIds: StateFlow<Set<String>> = supaBookmarkedPostIds
    private val seenStoryIds: StateFlow<Set<String>> = supaSeenStoryIds
    private val likedCommentIds: StateFlow<Set<String>> = supaLikedCommentIds

    val showcaseAccounts: StateFlow<List<ShowcaseAccount>> = supaShowcaseAccounts
        .map { remote ->
            val remoteByUsername = remote.associateBy { it.username.lowercase() }
            val presetUsernames = ShowcaseCatalog.PERSONAS.map { it.username.lowercase() }.toSet()
            val mergedPresets = ShowcaseCatalog.PERSONAS.map { persona ->
                val saved = remoteByUsername[persona.username.lowercase()]
                ShowcaseAccount(
                    username = persona.username,
                    displayName = saved?.displayName?.takeIf { it.isNotBlank() } ?: persona.displayName,
                    avatarKey = saved?.avatarKey?.takeIf { it.isNotBlank() } ?: persona.avatarKey,
                    avatarUrl = saved?.avatarUrl,
                    bio = saved?.bio?.takeIf { it.isNotBlank() } ?: "Featured Momi creator in ${persona.location}",
                    category = saved?.category?.takeIf { it.isNotBlank() } ?: persona.category,
                    location = saved?.location?.takeIf { it.isNotBlank() } ?: persona.location,
                    isVerified = saved?.isVerified ?: true,
                    isAuthorized = saved?.isAuthorized ?: false,
                    updatedByEmail = saved?.updatedByEmail.orEmpty()
                )
            }
            val customAccounts = remote.filter { it.username.lowercase() !in presetUsernames }
            mergedPresets + customAccounts
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            ShowcaseCatalog.PERSONAS.map {
                ShowcaseAccount(
                    username = it.username,
                    displayName = it.displayName,
                    avatarKey = it.avatarKey,
                    bio = "Featured Momi creator in ${it.location}",
                    category = it.category,
                    location = it.location,
                    isVerified = true,
                    isAuthorized = false
                )
            }
        )

    private val postBaseStreams = combine(
        supaPosts,
        allProfiles,
        likedPostIds,
        bookmarkedPostIds,
        followingUids
    ) { posts, profiles, liked, bookmarked, following ->
        PostHydrationInputs(posts, profiles, liked, bookmarked, following)
    }

    private val optimisticPostInputs = combine(
        optimisticPostLikes,
        optimisticBookmarks,
        optimisticCommentsByPost,
        showcaseAccounts
    ) { likeOverrides, bookmarkOverrides, pendingComments, starters ->
        OptimisticPostInputs(likeOverrides, bookmarkOverrides, pendingComments, starters)
    }

    val allPostsState: StateFlow<StreamUiState<List<Post>>> = combine(
        postBaseStreams,
        optimisticPostInputs,
        supaHasLoadedFeed
    ) { base, opt, hasLoaded ->
        val (likeOverrides, bookmarkOverrides, pendingComments, starters) = opt
        val sourcePosts = base.posts.ifEmpty { cachedRawPosts.value }.distinctBy { it.id }
        if (!hasLoaded && sourcePosts.isEmpty()) {
            return@combine StreamUiState.Loading
        }
        val profilesByUid = base.profiles.associateBy { it.userId }
        val startersByUsername = starters.associateBy { it.username.lowercase() }
        val enriched = sourcePosts.map { post ->
            val authorProfile = profilesByUid[post.userId]
            val isShowcase = post.id.startsWith("showcase_") || post.userId.startsWith("showcase_")
            val starter = if (isShowcase) startersByUsername[post.authorUsername.lowercase()] else null
            val serverLiked = base.liked.contains(post.id)
            val desiredLiked = likeOverrides[post.id] ?: serverLiked
            val likeDelta = when {
                desiredLiked && !serverLiked -> 1L
                !desiredLiked && serverLiked -> -1L
                else -> 0L
            }
            val serverBookmarked = base.bookmarked.contains(post.id)
            val desiredBookmarked = bookmarkOverrides[post.id] ?: serverBookmarked
            val pendingCount = pendingComments[post.id]?.size?.toLong() ?: 0L
            val overrideCommentCount = pendingCommentCountOverrides[post.id]?.first
            val loadedCommentCount = supaCommentsByPost.value[post.id]?.size?.toLong() ?: 0L
            val baseCommentsCount = overrideCommentCount ?: maxOf(post.commentsCount, loadedCommentCount)

            post.copy(
                authorUsername = if (isShowcase) (starter?.username ?: post.authorUsername) else (authorProfile?.username?.ifBlank { post.authorUsername } ?: post.authorUsername),
                authorDisplayName = if (isShowcase) (starter?.displayName?.ifBlank { post.authorDisplayName } ?: post.authorDisplayName) else (authorProfile?.displayName?.ifBlank { post.authorDisplayName } ?: post.authorDisplayName),
                authorAvatarKey = if (isShowcase) (starter?.avatarKey?.ifBlank { post.authorAvatarKey } ?: post.authorAvatarKey) else (authorProfile?.avatarKey?.ifBlank { post.authorAvatarKey } ?: post.authorAvatarKey),
                authorAvatarUrl = if (isShowcase) (starter?.avatarUrl ?: post.authorAvatarUrl) else if (authorProfile != null) authorProfile.avatarUrl else post.authorAvatarUrl,
                authorAvatarData = if (isShowcase) null else authorProfile?.avatarData,
                authorVerified = if (isShowcase) (starter?.isVerified ?: post.authorVerified) else (authorProfile?.isVerified ?: post.authorVerified),
                isLiked = desiredLiked,
                likesCount = (post.likesCount + likeDelta).coerceAtLeast(0L),
                commentsCount = (baseCommentsCount + pendingCount).coerceAtLeast(0L),
                isBookmarked = desiredBookmarked,
                isFollowingAuthor = !isShowcase && (post.userId == currentUserId || base.following.contains(post.userId))
            )
        }
        val prioritized = sortFeedWithBoostPriority(enriched).distinctBy { it.id }
        lastKnownEnrichedPosts.value = prioritized
        StreamUiState.Success(prioritized) as StreamUiState<List<Post>>
    }
        .catch { error ->
            val root = unwrapOrRethrowCancellation(error)
            Log.w(TAG, "Error observing posts", root)
            val cached = lastKnownEnrichedPosts.value
            if (cached.isNotEmpty()) {
                emit(StreamUiState.Success(cached))
            } else {
                emit(StreamUiState.Error(unwrapErrorMessage(root, "Failed to sync Supabase feed")))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), StreamUiState.Loading)

    val isFeedLoading: StateFlow<Boolean> = allPostsState
        .map { it is StreamUiState.Loading }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), true)

    val allPosts: StateFlow<List<Post>> = allPostsState
        .map { state ->
            when (state) {
                is StreamUiState.Success -> state.data
                is StreamUiState.Loading, is StreamUiState.Error -> lastKnownEnrichedPosts.value
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val reels: StateFlow<List<Post>> = allPosts
        .map { list -> list.filter { it.isReel } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val stories: StateFlow<List<Story>> = combine(
        supaStories,
        allProfiles,
        seenStoryIds,
        showcaseAccounts
    ) { rawStories, profiles, seen, starters ->
        val profilesByUid = profiles.associateBy { it.userId }
        val startersByUsername = starters.associateBy { it.username.lowercase() }
        val cutoffMs = System.currentTimeMillis() - MomiSupabaseSchema.STORY_TTL_MS
        rawStories
            .distinctBy { it.id }
            .filter { story ->
                val createdMs = story.createdAt?.toDate()?.time
                createdMs == null || createdMs >= cutoffMs
            }
            .map { story ->
                val isShowcase = story.id.startsWith("showcase_") || story.userId.startsWith("showcase_")
                val starter = if (isShowcase) startersByUsername[story.username.lowercase()] else null
                val p = if (isShowcase) null else profilesByUid[story.userId]
                story.copy(
                    avatarKey = starter?.avatarKey?.ifBlank { story.avatarKey } ?: story.avatarKey,
                    avatarUrl = if (isShowcase) (starter?.avatarUrl ?: story.avatarUrl) else if (p != null) p.avatarUrl else story.avatarUrl,
                    avatarData = if (isShowcase) null else p?.avatarData,
                    isOwnStory = story.userId == currentUserId && !isShowcase,
                    isSeen = seen.contains(story.id)
                )
            }
            .sortedWith(
                compareByDescending<Story> { it.isOwnStory }
                    .thenBy { it.isSeen }
                    .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    .thenBy { it.id }
            )
    }
        .catch { error ->
            val root = unwrapOrRethrowCancellation(error)
            Log.w(TAG, "Error combining stories", root)
            emit(cachedStories.value)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val showcasePostsCount: StateFlow<Int> = allPosts
        .map { list -> list.count { it.id.startsWith("showcase_") } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    val showcaseStoriesCount: StateFlow<Int> = stories
        .map { list -> list.count { it.id.startsWith("showcase_") } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    val activeLiveStreams: StateFlow<List<LiveStream>> = combine(
        supaLiveStreams,
        allProfiles
    ) { streams, profiles ->
        val profilesByUid = profiles.associateBy { it.userId }
        streams.distinctBy { it.id }.map { stream ->
            val p = profilesByUid[stream.userId]
            stream.copy(
                avatarUrl = p?.avatarUrl ?: stream.avatarUrl,
                avatarData = p?.avatarData,
                authorVerified = p?.isVerified ?: stream.authorVerified
            )
        }
    }
        .catch { error ->
            val root = unwrapOrRethrowCancellation(error)
            Log.w(TAG, "Error combining live streams", root)
            emit(cachedLiveStreams.value)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val notifications: StateFlow<List<NotificationItem>> = combine(
        supaNotifications,
        followingUids,
        supaMonetizationConfig,
        cachedMonetizationConfig
    ) { items, following, supaCfg, cachedCfg ->
        val baseItems = items.distinctBy { it.id }.map { item ->
            if (item.isFollowAction && item.actorUid.isNotBlank()) {
                item.copy(isFollowingBack = following.contains(item.actorUid))
            } else {
                item
            }
        }
        val cfg = supaCfg ?: cachedCfg
        val annTitle = cfg.announcementTitle.trim()
        val annBody = cfg.announcementBody.trim()
        val annId = cfg.announcementId.ifBlank { "ann_${annTitle.hashCode()}" }
        if ((annTitle.isNotBlank() || annBody.isNotBlank()) && baseItems.none { it.id == annId }) {
            val annItem = NotificationItem(
                id = annId,
                userId = currentUserId,
                actorUid = "momi_official",
                actorUsername = "momi",
                actorAvatarKey = "avatar_aria",
                message = buildString {
                    if (annTitle.isNotBlank()) append(annTitle)
                    if (annTitle.isNotBlank() && annBody.isNotBlank()) append(" — ")
                    if (annBody.isNotBlank()) append(annBody)
                    if (cfg.latestVersionName.isNotBlank()) append(" (v${cfg.latestVersionName})")
                },
                timeLabel = "Pinned",
                section = "Updates & Announcements",
                isFollowAction = false,
                isUnread = _dismissedAnnouncementId.value != annId,
                createdAt = Timestamp.now()
            )
            (listOf(annItem) + baseItems).distinctBy { it.id }
        } else {
            baseItems
        }
    }
        .catch { error ->
            val root = unwrapOrRethrowCancellation(error)
            Log.w(TAG, "Error combining notifications", root)
            emit(cachedNotifications.value)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val unreadNotificationCount: StateFlow<Int> = notifications
        .map { list -> list.count { it.isUnread } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    val pages: StateFlow<List<MomiPage>> = combine(
        supaPages,
        supaPageFollowedIds
    ) { pageList, followed ->
        pageList.distinctBy { it.id }.map { it.copy(isFollowing = it.id in followed) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val groups: StateFlow<List<MomiGroup>> = combine(
        supaGroups,
        supaGroupJoinedIds
    ) { groupList, joined ->
        groupList.distinctBy { it.id }.map { it.copy(isMember = it.id in joined) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val messageThreads: StateFlow<List<MessageThread>> = supaThreads

    val unreadMessageCount: StateFlow<Int> = messageThreads
        .map { list ->
            list.filter { it.isUnreadFor(currentUserId) }.sumOf { it.unreadCount.toInt() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    val merchants: StateFlow<List<MerchantAccount>> = supaMerchants

    val marketProducts: StateFlow<List<MarketProduct>> = combine(
        supaProducts,
        merchants
    ) { products, merchantList ->
        val merchantByUid = merchantList.associateBy { it.userId }
        products.distinctBy { it.id }.map { product ->
            val seller = merchantByUid[product.sellerUid]
            product.copy(sellerVerified = seller?.isVerified ?: false)
        }
    }
        .catch { error ->
            val root = unwrapOrRethrowCancellation(error)
            Log.w(TAG, "Error combining marketplace products", root)
            emit(cachedProducts.value)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val marketOrders: StateFlow<List<MarketOrder>> = supaOrders

    val wallet: StateFlow<UserWallet?> = supaWallet

    val creditTransactions: StateFlow<List<CreditTransaction>> = supaCreditTransactions

    val monetizationConfig: StateFlow<AdMonetizationConfig> = supaMonetizationConfig
        .map { it ?: cachedMonetizationConfig.value }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AdMonetizationConfig())

    private val _themePreference = MutableStateFlow(ThemePreference.SYSTEM)
    val themePreference: StateFlow<ThemePreference> = _themePreference.asStateFlow()

    private val _colorScheme = MutableStateFlow(AppColorScheme.EMERALD_MAROON)
    val colorScheme: StateFlow<AppColorScheme> = _colorScheme.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedExploreCategory = MutableStateFlow("For You")
    val selectedExploreCategory: StateFlow<String> = _selectedExploreCategory.asStateFlow()

    val explorePosts: StateFlow<List<Post>> = combine(
        allPosts,
        _searchQuery,
        _selectedExploreCategory
    ) { posts, query, category ->
        posts.filter { post ->
            val matchesCategory = when (category) {
                "For You" -> true
                "Clips" -> post.isReel || post.isVideoPost
                else -> post.category.equals(category, ignoreCase = true)
            }
            val q = query.trim()
            val cleanHash = q.removePrefix("#")
            val cleanAt = q.removePrefix("@")
            val matchesQuery = q.isEmpty() ||
                post.authorUsername.contains(cleanAt, ignoreCase = true) ||
                post.authorDisplayName.contains(q, ignoreCase = true) ||
                post.caption.contains(q, ignoreCase = true) ||
                post.location.contains(q, ignoreCase = true) ||
                post.category.contains(q, ignoreCase = true) ||
                post.allHashtags.any { it.contains(cleanHash, ignoreCase = true) } ||
                post.allTaggedUsernames.any { it.contains(cleanAt, ignoreCase = true) }
            matchesCategory && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    private val _activeCommentPostId = MutableStateFlow<String?>(null)
    val activeCommentPostId: StateFlow<String?> = _activeCommentPostId.asStateFlow()

    val activePostForComments: StateFlow<Post?> = combine(
        _activeCommentPostId,
        allPosts
    ) { postId, posts ->
        if (postId == null) null else posts.firstOrNull { it.id == postId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    private fun observeSupabaseCommentsFlow(postId: String): Flow<List<Comment>> = kotlinx.coroutines.flow.flow {
        if (!supabaseClient.isConfigured()) {
            emit(emptyList())
            return@flow
        }
        while (true) {
            supabaseClient.fetchComments(postId).onSuccess { remote ->
                val filtered = remote.filterNot { pendingDeletedCommentIds.containsKey(it.id) }
                supaCommentsByPost.update { map ->
                    if (filtered.isEmpty()) map - postId else map + (postId to filtered)
                }
            }
            emit(supaCommentsByPost.value[postId].orEmpty())
            val waitMs = if (realtimeClient.connectionState.value.state == SupabaseRealtimeConnectionState.CONNECTED) {
                8_000L
            } else {
                2_000L
            }
            delay(waitMs)
        }
    }

    val commentsByPost: StateFlow<Map<String, List<Comment>>> = combine(
        supaCommentsByPost,
        allProfiles,
        likedCommentIds,
        optimisticCommentLikes,
        optimisticCommentsByPost,
        showcaseAccounts
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val rawMap = values[0] as Map<String, List<Comment>>
        @Suppress("UNCHECKED_CAST")
        val profiles = values[1] as List<UserProfile>
        @Suppress("UNCHECKED_CAST")
        val liked = values[2] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val likeOverrides = values[3] as Map<String, Boolean>
        @Suppress("UNCHECKED_CAST")
        val pendingMap = values[4] as Map<String, List<Comment>>
        @Suppress("UNCHECKED_CAST")
        val starters = values[5] as List<ShowcaseAccount>

        val profilesByUid = profiles.associateBy { it.userId }
        val startersByUsername = starters.associateBy { it.username.lowercase() }
        val allPostIds = (rawMap.keys + pendingMap.keys).toSet()

        buildMap {
            allPostIds.forEach { postId ->
                val comments = rawMap[postId].orEmpty()
                val pending = pendingMap[postId].orEmpty()
                val filteredPending = pending.filter { opt ->
                    comments.none { remote ->
                        remote.userId == opt.userId && remote.text == opt.text
                    }
                }
                val enriched = (comments + filteredPending)
                    .distinctBy { it.id }
                    .map { comment ->
                        val serverLiked = liked.contains(comment.id)
                        val desiredLiked = likeOverrides[comment.id] ?: serverLiked
                        val likeDelta = when {
                            desiredLiked && !serverLiked -> 1L
                            !desiredLiked && serverLiked -> -1L
                            else -> 0L
                        }
                        val isShowcaseCmt = comment.id.startsWith("showcase_") || comment.userId.startsWith("showcase_")
                        val starter = if (isShowcaseCmt) startersByUsername[comment.authorUsername.lowercase()] else null
                        val prof = if (isShowcaseCmt) null else profilesByUid[comment.userId]
                        comment.copy(
                            postId = comment.postId.ifBlank { postId },
                            authorAvatarUrl = starter?.avatarUrl ?: prof?.avatarUrl ?: comment.authorAvatarUrl,
                            authorAvatarData = if (isShowcaseCmt) null else prof?.avatarData,
                            isLiked = desiredLiked,
                            likesCount = (comment.likesCount + likeDelta).coerceAtLeast(0L)
                        )
                    }
                if (enriched.isNotEmpty()) {
                    put(postId, enriched)
                }
            }
        }
    }.catch { error ->
        val root = unwrapOrRethrowCancellation(error)
        Log.w(TAG, "Error combining feed comments", root)
        emit(emptyMap())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyMap())

    val activeComments: StateFlow<List<Comment>> = _activeCommentPostId
        .flatMapLatest { postId ->
            if (postId == null) {
                flowOf(emptyList())
            } else {
                combine(
                    observeSupabaseCommentsFlow(postId),
                    commentsByPost
                ) { _, byPost ->
                    byPost[postId].orEmpty()
                }.catch { error ->
                    val root = unwrapOrRethrowCancellation(error)
                    Log.w(TAG, "Error observing comments", root)
                    emit(commentsByPost.value[postId].orEmpty())
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    fun observePost(postId: String): Flow<Post?> = allPosts.map { list ->
        list.firstOrNull { it.id == postId }
    }

    fun observeChatMessages(threadId: String): Flow<List<ChatMessage>> {
        activeChatThreadId = threadId
        val supaPoller = kotlinx.coroutines.flow.flow {
            if (!supabaseClient.isConfigured()) {
                emit(emptyList())
                return@flow
            }
            while (true) {
                supabaseClient.fetchChatMessages(threadId).onSuccess { list ->
                    supaChatMessagesByThread.update { it + (threadId to list) }
                }
                emit(supaChatMessagesByThread.value[threadId].orEmpty())
                val waitMs = if (realtimeClient.connectionState.value.state == SupabaseRealtimeConnectionState.CONNECTED) {
                    8_000L
                } else {
                    2_000L
                }
                delay(waitMs)
            }
        }
        return combine(
            supaPoller,
            supaChatMessagesByThread.map { it[threadId].orEmpty() }
        ) { _, supaMessages ->
            supaMessages
        }.catch { error ->
            val root = unwrapOrRethrowCancellation(error)
            Log.w(TAG, "Error observing chat messages for $threadId", root)
            emit(supaChatMessagesByThread.value[threadId].orEmpty())
        }
    }

    private val activeLivePollStreams = mutableMapOf<String, StateFlow<Triple<LiveStream?, LiveFrame?, List<LiveComment>>>>()

    private fun liveRoomStateFlow(streamId: String): StateFlow<Triple<LiveStream?, LiveFrame?, List<LiveComment>>> {
        activeLiveRoomId = streamId
        return activeLivePollStreams.getOrPut(streamId) {
            kotlinx.coroutines.flow.flow {
                if (!supabaseClient.isConfigured()) {
                    emit(Triple(null, null, emptyList()))
                    return@flow
                }
                while (true) {
                    refreshLiveRoomSnapshot(streamId)
                    val curStream = supaLiveStreams.value.firstOrNull { it.id == streamId }
                    val curFrame = supaLiveFrameByStream.value[streamId]
                    val curComments = supaLiveCommentsByStream.value[streamId].orEmpty()
                    emit(Triple(curStream, curFrame, curComments))
                    val waitMs = if (realtimeClient.connectionState.value.state == SupabaseRealtimeConnectionState.CONNECTED) {
                        1_800L
                    } else {
                        1_200L
                    }
                    delay(waitMs)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), Triple(null, null, emptyList()))
        }
    }

    fun observeLiveStream(streamId: String): Flow<LiveStream?> = combine(
        liveRoomStateFlow(streamId),
        supaLiveStreams,
        allProfiles
    ) { roomTriple, sStreams, profiles ->
        val raw = roomTriple.first ?: sStreams.firstOrNull { it.id == streamId }
        raw?.let { s ->
            val p = profiles.firstOrNull { it.userId == s.userId }
            s.copy(
                avatarUrl = p?.avatarUrl ?: s.avatarUrl,
                avatarData = p?.avatarData,
                authorVerified = p?.isVerified ?: s.authorVerified
            )
        }
    }.catch { error ->
        val root = unwrapOrRethrowCancellation(error)
        Log.w(TAG, "Error observing live stream $streamId", root)
        emit(supaLiveStreams.value.firstOrNull { it.id == streamId })
    }

    fun observeLiveComments(streamId: String): Flow<List<LiveComment>> = combine(
        liveRoomStateFlow(streamId),
        supaLiveCommentsByStream.map { it[streamId].orEmpty() }
    ) { roomTriple, cachedSupa ->
        (roomTriple.third + cachedSupa).distinctBy { it.id }
    }.catch { error ->
        val root = unwrapOrRethrowCancellation(error)
        Log.w(TAG, "Error observing live comments for $streamId", root)
        emit(supaLiveCommentsByStream.value[streamId].orEmpty())
    }

    fun observeLiveFrame(streamId: String): Flow<LiveFrame?> = combine(
        liveRoomStateFlow(streamId),
        supaLiveFrameByStream.map { it[streamId] }
    ) { roomTriple, cachedFrame ->
        val roomFrame = roomTriple.second
        if (roomFrame != null && (cachedFrame == null || roomFrame.seq >= cachedFrame.seq)) {
            roomFrame
        } else {
            cachedFrame ?: roomFrame
        }
    }.catch { error ->
        val root = unwrapOrRethrowCancellation(error)
        Log.w(TAG, "Error observing live frame for $streamId", root)
        emit(supaLiveFrameByStream.value[streamId])
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun clearStatusNotice() {
        _statusNotice.value = null
    }

    fun dismissAvailableUpdate(context: Context? = null) {
        val current = _availableUpdate.value
        val ctx = context ?: cachedAppContext
        if (ctx != null && current != null) {
            AppUpdateChecker.dismissVersion(ctx, current.latestVersionName, current.remoteBuildNumber)
        }
        _availableUpdate.value = null
    }

    fun checkForUpdates(
        context: Context? = null,
        manual: Boolean = false,
        isPlayStoreInstall: Boolean = false
    ) {
        if (context != null) {
            cachedAppContext = context.applicationContext
        }
        knownPlayStoreInstall = isPlayStoreInstall
        val effectiveContext = context ?: cachedAppContext

        if (!manual) {
            if (hasAutoCheckedUpdatesInSession) return
            if (effectiveContext != null && !AppUpdateChecker.shouldRunAutoCheck(effectiveContext)) return
            hasAutoCheckedUpdatesInSession = true
            if (effectiveContext != null) {
                AppUpdateChecker.recordAutoCheck(effectiveContext)
            }
        } else if (effectiveContext != null) {
            AppUpdateChecker.clearDismissedVersion(effectiveContext)
        }

        viewModelScope.launch {
            AppUpdateChecker.checkForUpdate(
                isPlayStoreInstall = isPlayStoreInstall,
                supabaseConfig = monetizationConfig.value
            )
                .onSuccess { result ->
                    val candidate = result.availableUpdate
                    if (candidate != null) {
                        val isDismissed = effectiveContext != null &&
                            AppUpdateChecker.isVersionDismissed(
                                effectiveContext,
                                candidate.latestVersionName,
                                candidate.remoteBuildNumber
                            )
                        if (manual || !isDismissed) {
                            _availableUpdate.value = candidate
                        }
                    } else if (manual) {
                        _statusNotice.value = if (isPlayStoreInstall) {
                            "Momi v${result.currentVersionName} is managed and updated automatically through Google Play."
                        } else {
                            "You are on the latest Momi version (v${result.currentVersionName})."
                        }
                    }
                }
                .onFailure { error ->
                    if (manual) {
                        _errorMessage.value = error.localizedMessage ?: "Could not check releases."
                    }
                }
        }
    }

    fun checkGoogleAiStatus(force: Boolean = false) {
        if (_isCheckingAiStatus.value) return
        if (!force && hasProbedAiStatusInSession && _aiStatus.value.state == GoogleAiHealthState.READY) {
            return
        }
        hasProbedAiStatusInSession = true
        viewModelScope.launch {
            _isCheckingAiStatus.value = true
            _aiStatus.value = _aiStatus.value.copy(
                state = GoogleAiHealthState.CHECKING,
                label = "Checking Momi AI..."
            )
            val result = aiAssistantRepository.probeGoogleAiStatus(_userGeminiApiKey.value)
            _aiStatus.value = result
            _isCheckingAiStatus.value = false
        }
    }

    fun saveUserGeminiApiKey(context: Context, apiKey: String) {
        val clean = apiKey.trim()
        _userGeminiApiKey.value = clean
        AppearancePrefs.saveUserGeminiApiKey(context, clean)
        _aiStatus.value = aiAssistantRepository.currentConfigStatus(clean)
        checkGoogleAiStatus(force = true)
    }

    fun sendAiPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _aiUiState.value is AiAssistantUiState.Generating) return

        val isImageGen = listOf(
            "generate image", "generate a image", "draw", "create image", "imagen",
            "picture of", "photo of", "ai art", "🎨"
        ).any { clean.lowercase().contains(it) }

        val userTurnId = "user_${UUID.randomUUID()}"
        val botTurnId = "ai_${UUID.randomUUID()}"
        _aiMessages.update {
            it + AiAssistantTurn(id = userTurnId, isUser = true, text = clean)
        }
        _aiUiState.value = AiAssistantUiState.Generating

        viewModelScope.launch {
            if (isImageGen) {
                try {
                    val (replyText, bitmap) = withTimeout(60_000L) {
                        aiAssistantRepository.generateImage(
                            userPrompt = clean,
                            userOverrideKey = _userGeminiApiKey.value
                        )
                    }
                    _aiMessages.update { turns ->
                        turns + AiAssistantTurn(
                            id = botTurnId,
                            isUser = false,
                            text = replyText,
                            isError = false,
                            imageBitmap = bitmap
                        )
                    }
                } catch (e: Exception) {
                    val fallbackText = "Failed to generate image: ${e.localizedMessage ?: "Unknown error"}"
                    _aiMessages.update { turns ->
                        turns + AiAssistantTurn(
                            id = botTurnId,
                            isUser = false,
                            text = fallbackText,
                            isError = true
                        )
                    }
                } finally {
                    _aiUiState.value = AiAssistantUiState.Idle
                }
            } else {
                val historyPairs = _aiMessages.value
                    .filter { it.id != "welcome_ai" && !it.isError && it.text.isNotBlank() }
                    .map { it.isUser to it.text }

                aiAssistantRepository.streamReply(
                    userPrompt = clean,
                    history = historyPairs,
                    userOverrideKey = _userGeminiApiKey.value
                ).collect { chunkResult ->
                    chunkResult.onSuccess { replyText ->
                        _aiMessages.update { turns ->
                            val existing = turns.any { it.id == botTurnId }
                            if (existing) {
                                turns.map { turn ->
                                    if (turn.id == botTurnId) turn.copy(text = replyText, isError = false) else turn
                                }
                            } else {
                                turns + AiAssistantTurn(id = botTurnId, isUser = false, text = replyText, isError = false)
                            }
                        }
                        _aiStatus.value = aiAssistantRepository.currentConfigStatus(_userGeminiApiKey.value)
                    }.onFailure { err ->
                        val fallback = aiAssistantRepository.generateBuiltInMomiReply(clean)
                        _aiMessages.update { turns ->
                            turns + AiAssistantTurn(id = botTurnId, isUser = false, text = fallback, isError = false)
                        }
                        _aiUiState.value = AiAssistantUiState.Idle
                        Log.w(TAG, "AI fallback used", err)
                    }
                }
                if (_aiUiState.value is AiAssistantUiState.Generating) {
                    _aiUiState.value = AiAssistantUiState.Idle
                }
            }
        }
    }

    fun loadAppearance(context: android.content.Context) {
        val appCtx = context.applicationContext
        cachedAppContext = appCtx
        _themePreference.value = AppearancePrefs.loadThemePreference(appCtx)
        _colorScheme.value = AppearancePrefs.loadColorScheme(appCtx)
        val savedGeminiKey = AppearancePrefs.loadUserGeminiApiKey(appCtx)
        _userGeminiApiKey.value = savedGeminiKey
        _aiStatus.value = aiAssistantRepository.currentConfigStatus(savedGeminiKey)
        if (isOwnerAccount) {
            _adminViewEnabled.value = AppearancePrefs.loadAdminViewMode(appCtx)
        }
        avatarExplicitlyRemoved = AppearancePrefs.isAvatarExplicitlyRemoved(appCtx, currentUserId)
        if (!hasRestoredLocalCaches) {
            hasRestoredLocalCaches = true
            viewModelScope.launch(Dispatchers.IO) {
                restoreLocalCaches(appCtx)
            }
        }
    }

    fun syncFeedNow() {
        viewModelScope.launch {
            refreshFromSupabase(forceEnsureProfile = true)
        }
    }

    fun setThemePreference(context: android.content.Context, preference: ThemePreference) {
        _themePreference.value = preference
        AppearancePrefs.saveThemePreference(context, preference)
    }

    fun setColorScheme(context: android.content.Context, scheme: AppColorScheme) {
        _colorScheme.value = scheme
        AppearancePrefs.saveColorScheme(context, scheme)
    }

    fun setAdminViewEnabled(context: Context, enabled: Boolean) {
        if (!isOwnerAccount) return
        _adminViewEnabled.value = enabled
        AppearancePrefs.saveAdminViewMode(context, enabled)
        _statusNotice.value = if (enabled) {
            "Switched to Admin View"
        } else {
            "Switched to User View"
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setExploreCategory(category: String) {
        _selectedExploreCategory.value = category
    }

    fun toggleLike(post: Post) {
        val currentProfile = fallbackProfile()
        val nextLiked = !post.isLiked
        val targetCount = (post.likesCount + if (nextLiked) 1L else -1L).coerceAtLeast(0L)
        val expiresAt = System.currentTimeMillis() + MUTATION_PROTECTION_MS
        pendingLikes[post.id] = nextLiked to expiresAt
        pendingMinLikes[post.id] = targetCount to expiresAt
        optimisticPostLikes.update { it + (post.id to nextLiked) }
        viewModelScope.launch {
            supaLikedPostIds.update { if (nextLiked) it + post.id else it - post.id }
            supaPostLikersByPostId.update { map ->
                val cur = map[post.id].orEmpty().toMutableList()
                if (nextLiked) {
                    if (currentUserId !in cur) cur.add(0, currentUserId)
                } else {
                    cur.remove(currentUserId)
                }
                map + (post.id to cur)
            }
            supaPosts.update { list -> list.map { if (it.id == post.id) it.copy(likesCount = targetCount) else it } }
            val res = supabaseBackend.setInteraction(currentUserId, "LIKED_POST", post.id, nextLiked)
                .mapCatching { supabaseBackend.updatePostCounts(post.id, likesCount = targetCount).getOrThrow() }
            res.onSuccess {
                if (nextLiked && post.userId != currentUserId && !post.id.startsWith("showcase_")) {
                    val notif = NotificationItem(
                        id = "like_${post.id}_$currentUserId",
                        userId = post.userId,
                        actorUid = currentUserId,
                        actorUsername = currentProfile.username,
                        actorAvatarKey = currentProfile.avatarKey,
                        message = "liked your post",
                        timeLabel = "Just now",
                        section = "Today",
                        previewImageKey = post.imageKey,
                        isUnread = true,
                        createdAt = Timestamp.now()
                    )
                    supabaseBackend.sendNotification(notif)
                }
                optimisticPostLikes.update { it - post.id }
            }.onFailure { err ->
                pendingLikes.remove(post.id)
                pendingMinLikes.remove(post.id)
                optimisticPostLikes.update { it - post.id }
                _errorMessage.value = unwrapErrorMessage(err, "Could not update like")
            }
        }
    }

    fun doubleTapLike(post: Post) {
        if (post.isLiked) return
        val targetCount = post.likesCount + 1L
        val expiresAt = System.currentTimeMillis() + MUTATION_PROTECTION_MS
        pendingLikes[post.id] = true to expiresAt
        pendingMinLikes[post.id] = targetCount to expiresAt
        optimisticPostLikes.update { it + (post.id to true) }
        viewModelScope.launch {
            supaLikedPostIds.update { it + post.id }
            supaPostLikersByPostId.update { map ->
                val cur = map[post.id].orEmpty().toMutableList()
                if (currentUserId !in cur) cur.add(0, currentUserId)
                map + (post.id to cur)
            }
            supaPosts.update { list -> list.map { if (it.id == post.id) it.copy(likesCount = targetCount) else it } }
            val res = supabaseBackend.setInteraction(currentUserId, "LIKED_POST", post.id, true)
                .mapCatching { supabaseBackend.updatePostCounts(post.id, likesCount = targetCount).getOrThrow() }
            res.onSuccess {
                optimisticPostLikes.update { it - post.id }
            }.onFailure { err ->
                pendingLikes.remove(post.id)
                pendingMinLikes.remove(post.id)
                optimisticPostLikes.update { it - post.id }
                _errorMessage.value = unwrapErrorMessage(err, "Could not like post")
            }
        }
    }

    fun toggleBookmark(post: Post) {
        val nextBookmarked = !post.isBookmarked
        pendingBookmarks[post.id] = nextBookmarked to (System.currentTimeMillis() + MUTATION_PROTECTION_MS)
        optimisticBookmarks.update { it + (post.id to nextBookmarked) }
        viewModelScope.launch {
            supaBookmarkedPostIds.update { if (nextBookmarked) it + post.id else it - post.id }
            supabaseBackend.setInteraction(currentUserId, "BOOKMARK", post.id, nextBookmarked)
                .onSuccess {
                    optimisticBookmarks.update { it - post.id }
                }
                .onFailure { err ->
                    pendingBookmarks.remove(post.id)
                    optimisticBookmarks.update { it - post.id }
                    _errorMessage.value = unwrapErrorMessage(err, "Could not update bookmark")
                }
        }
    }

    fun toggleFollow(targetUid: String, targetUsername: String, currentlyFollowing: Boolean) {
        if (targetUid.isBlank() || targetUid == currentUserId) return
        val currentProfile = fallbackProfile()
        val nextFollowing = !currentlyFollowing
        val edgeId = "${currentProfile.userId}_$targetUid"
        val pendingEdge = if (nextFollowing) {
            FollowEdge(
                id = edgeId,
                followerUid = currentUserId,
                targetUid = targetUid,
                followerUsername = currentProfile.username,
                targetUsername = targetUsername,
                createdAt = Timestamp.now()
            )
        } else {
            null
        }
        pendingFollowStates[edgeId] = pendingEdge to (System.currentTimeMillis() + MUTATION_PROTECTION_MS)
        optimisticFollows.update { it + (targetUid to (nextFollowing to targetUsername)) }
        viewModelScope.launch {
            supaFollows.update { current ->
                if (currentlyFollowing || pendingEdge == null) {
                    current.filterNot { it.id == edgeId || (it.followerUid == currentUserId && it.targetUid == targetUid) }
                } else {
                    current.filterNot { it.id == edgeId } + pendingEdge
                }
            }
            supabaseBackend.toggleFollow(currentProfile, targetUid, targetUsername, currentlyFollowing)
                .onSuccess {
                    if (!currentlyFollowing && !targetUid.startsWith("showcase_")) {
                        supabaseBackend.sendNotification(
                            NotificationItem(
                                id = "follow_${currentUserId}_$targetUid",
                                userId = targetUid,
                                actorUid = currentUserId,
                                actorUsername = currentProfile.username,
                                actorAvatarKey = currentProfile.avatarKey,
                                message = "started following you",
                                timeLabel = "Just now",
                                section = "Today",
                                isFollowAction = true,
                                isUnread = true,
                                createdAt = Timestamp.now()
                            )
                        )
                    }
                    optimisticFollows.update { it - targetUid }
                }
                .onFailure { err ->
                    pendingFollowStates.remove(edgeId)
                    optimisticFollows.update { it - targetUid }
                    _errorMessage.value = unwrapErrorMessage(err, "Could not update follow state")
                }
        }
    }

    fun openComments(postId: String) {
        _activeCommentPostId.value = postId
    }

    fun closeComments() {
        _activeCommentPostId.value = null
    }

    fun loadCommentsForPost(postId: String) {
        if (postId.isBlank() || !supabaseClient.isConfigured()) return
        viewModelScope.launch {
            supabaseClient.fetchComments(postId).onSuccess { remote ->
                val filtered = remote.filterNot { pendingDeletedCommentIds.containsKey(it.id) }
                supaCommentsByPost.update { map ->
                    if (filtered.isEmpty()) map - postId else map + (postId to filtered)
                }
            }
        }
    }

    fun submitComment(text: String) {
        val postId = _activeCommentPostId.value ?: return
        submitComment(postId, text)
    }

    fun submitComment(postId: String, text: String) {
        if (postId.isBlank()) return
        val post = allPosts.value.firstOrNull { it.id == postId }
            ?: activePostForComments.value?.takeIf { it.id == postId }
            ?: Post(id = postId)
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val currentProfile = fallbackProfile()

        val tempComment = Comment(
            id = "pending_${UUID.randomUUID()}",
            userId = currentUserId,
            authorUsername = currentProfile.username,
            authorAvatarKey = currentProfile.avatarKey,
            authorAvatarUrl = currentProfile.avatarUrl,
            authorAvatarData = currentProfile.avatarData,
            text = trimmed.take(500),
            likesCount = 0L,
            isLiked = false,
            createdAt = Timestamp.now(),
            postId = postId
        )
        optimisticCommentsByPost.update { map ->
            map + (postId to (map[postId].orEmpty() + tempComment))
        }

        viewModelScope.launch {
            val comment = Comment(
                id = "cmt_${UUID.randomUUID()}",
                userId = currentUserId,
                authorUsername = currentProfile.username,
                authorAvatarKey = currentProfile.avatarKey,
                authorAvatarUrl = currentProfile.avatarUrl,
                text = trimmed.take(500),
                likesCount = 0L,
                isLiked = false,
                createdAt = Timestamp.now(),
                postId = postId
            )
            val existingCount = supaCommentsByPost.value[postId]?.size?.toLong() ?: 0L
            val nextCount = maxOf(post.commentsCount, existingCount) + 1L
            pendingCommentCountOverrides[postId] = nextCount to (System.currentTimeMillis() + MUTATION_PROTECTION_MS)
            supabaseBackend.addComment(postId, currentProfile, comment, nextCount)
                .onSuccess {
                    supaCommentsByPost.update { map -> map + (postId to (map[postId].orEmpty() + comment)) }
                    supaPosts.update { list -> list.map { if (it.id == postId) it.copy(commentsCount = nextCount) else it } }
                    if (post.userId != currentUserId && post.userId.isNotBlank() && !post.id.startsWith("showcase_")) {
                        supabaseBackend.sendNotification(
                            NotificationItem(
                                id = "cmt_${comment.id}",
                                userId = post.userId,
                                actorUid = currentUserId,
                                actorUsername = currentProfile.username,
                                actorAvatarKey = currentProfile.avatarKey,
                                message = "commented: ${trimmed.take(80)}",
                                timeLabel = "Just now",
                                section = "Today",
                                previewImageKey = post.imageKey,
                                isUnread = true,
                                createdAt = Timestamp.now()
                            )
                        )
                    }
                    optimisticCommentsByPost.update { map ->
                        val remaining = map[postId].orEmpty().filterNot { it.id == tempComment.id }
                        if (remaining.isEmpty()) map - postId else map + (postId to remaining)
                    }
                }
                .onFailure { err ->
                    pendingCommentCountOverrides.remove(postId)
                    optimisticCommentsByPost.update { map ->
                        val remaining = map[postId].orEmpty().filterNot { it.id == tempComment.id }
                        if (remaining.isEmpty()) map - postId else map + (postId to remaining)
                    }
                    _errorMessage.value = unwrapErrorMessage(err, "Could not post comment")
                }
        }
    }

    fun deleteComment(comment: Comment) {
        val postId = comment.postId.ifBlank { _activeCommentPostId.value.orEmpty() }
        if (postId.isBlank()) return
        deleteComment(postId, comment)
    }

    fun deleteComment(postId: String, comment: Comment) {
        if (postId.isBlank() || comment.id.isBlank() || comment.id.startsWith("pending_")) return
        if (comment.userId != currentUserId) return

        val post = allPosts.value.firstOrNull { it.id == postId }
            ?: activePostForComments.value?.takeIf { it.id == postId }
        val previousForPost = supaCommentsByPost.value[postId].orEmpty()
        val previousCount = post?.commentsCount ?: previousForPost.size.toLong()
        val remainingList = previousForPost.filterNot { it.id == comment.id }
        val nextCount = maxOf((previousCount - 1L).coerceAtLeast(0L), remainingList.size.toLong())

        pendingDeletedCommentIds[comment.id] = System.currentTimeMillis() + MUTATION_PROTECTION_MS
        pendingCommentCountOverrides[postId] = nextCount to (System.currentTimeMillis() + MUTATION_PROTECTION_MS)

        supaCommentsByPost.update { map ->
            if (remainingList.isEmpty()) map - postId else map + (postId to remainingList)
        }
        supaPosts.update { list ->
            list.map { if (it.id == postId) it.copy(commentsCount = nextCount) else it }
        }

        viewModelScope.launch {
            supabaseBackend.deleteComment(postId, comment.id, nextCount)
                .onSuccess {
                    _statusNotice.value = "Comment deleted"
                }
                .onFailure { err ->
                    pendingDeletedCommentIds.remove(comment.id)
                    pendingCommentCountOverrides.remove(postId)
                    supaCommentsByPost.update { map ->
                        if (previousForPost.isEmpty()) map else map + (postId to previousForPost)
                    }
                    supaPosts.update { list ->
                        list.map { if (it.id == postId) it.copy(commentsCount = previousCount) else it }
                    }
                    _errorMessage.value = unwrapErrorMessage(err, "Could not delete comment")
                }
        }
    }

    fun toggleCommentLike(comment: Comment) {
        val postId = comment.postId.ifBlank { _activeCommentPostId.value.orEmpty() }
        if (postId.isBlank()) return
        toggleCommentLike(postId, comment)
    }

    fun toggleCommentLike(postId: String, comment: Comment) {
        if (postId.isBlank() || comment.id.startsWith("pending_")) return
        val nextLiked = !comment.isLiked
        optimisticCommentLikes.update { it + (comment.id to nextLiked) }
        viewModelScope.launch {
            val targetCount = (comment.likesCount + if (nextLiked) 1L else -1L).coerceAtLeast(0L)
            supabaseBackend.setInteraction(currentUserId, "LIKED_COMMENT", comment.id, nextLiked)
                .mapCatching { supabaseBackend.setCommentLikes(comment.id, targetCount).getOrThrow() }
                .onSuccess {
                    supaLikedCommentIds.update { if (nextLiked) it + comment.id else it - comment.id }
                    supaCommentsByPost.update { map ->
                        val list = map[postId].orEmpty().map {
                            if (it.id == comment.id) it.copy(likesCount = targetCount) else it
                        }
                        map + (postId to list)
                    }
                    optimisticCommentLikes.update { it - comment.id }
                }
                .onFailure { err ->
                    optimisticCommentLikes.update { it - comment.id }
                    _errorMessage.value = unwrapErrorMessage(err, "Could not update comment like")
                }
        }
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun resolveRemoteVideoUri(
        context: android.content.Context,
        collectionName: String,
        mediaId: String,
        expectedChunksCount: Long
    ): Uri? {
        if (mediaId.isBlank() || mediaId.startsWith("showcase_")) return null
        return MediaAssets.resolveCachedVideoUri(context.applicationContext, mediaId)
    }

    fun createPost(
        context: Context,
        imageKey: String,
        localImagePath: String?,
        localExtraImagePaths: List<String> = emptyList(),
        mediaType: String,
        localVideoPath: String?,
        videoDurationMs: Long,
        audioTitle: String,
        localAudioPath: String?,
        filterTag: String,
        aspectRatio: String = "1:1",
        taggedUsernames: List<String> = emptyList(),
        hashtags: List<String> = emptyList(),
        caption: String,
        location: String,
        category: String,
        isReel: Boolean,
        pageId: String? = null,
        groupId: String? = null,
        communityName: String = "",
        onComplete: (Boolean) -> Unit
    ) {
        if (mediaType == "VIDEO" && videoDurationMs > MediaAssets.MAX_POST_VIDEO_DURATION_MS) {
            _errorMessage.value = "Videos can be up to 80 minutes (80:00). Please select or trim a shorter video."
            onComplete(false)
            return
        }
        val currentProfile = fallbackProfile()
        val extraPaths = localExtraImagePaths.filter { it.isNotBlank() }.take(4)
        val mergedHashtags = MediaAssets.extractHashtags(caption, hashtags)
        val mergedTags = MediaAssets.extractMentions(caption, taggedUsernames)
        val clampedDurationMs = if (mediaType == "VIDEO") {
            videoDurationMs.coerceIn(0L, MediaAssets.MAX_POST_VIDEO_DURATION_MS)
        } else {
            0L
        }
        viewModelScope.launch {
            try {
                _mediaUploadStatus.value = if (mediaType == "VIDEO") "Normalizing video..." else "Uploading..."
                val postId = "post_${UUID.randomUUID()}"
                val uploaded = supabaseBackend.prepareAndUploadPostMedia(
                    context = context.applicationContext,
                    mediaId = postId,
                    localImagePath = localImagePath,
                    localExtraImagePaths = extraPaths,
                    mediaType = mediaType,
                    localVideoPath = localVideoPath,
                    localAudioPath = localAudioPath,
                    filterTag = filterTag,
                    ownerUid = currentUserId,
                    onProgressStatus = { status -> _mediaUploadStatus.value = status }
                )
                if (uploaded.failureReason != null ||
                    (mediaType == "VIDEO" && uploaded.videoUrl == null && uploaded.videoDataFallback == null && uploaded.videoChunksFallback.isEmpty())
                ) {
                    _errorMessage.value = uploaded.failureReason ?: "Could not upload video clip. Please try a shorter clip."
                    onComplete(false)
                    return@launch
                }
                _mediaUploadStatus.value = "Publishing..."
                val resolvedDurationMs = if (mediaType == "VIDEO") {
                    (uploaded.normalizedDurationMs ?: clampedDurationMs).coerceIn(0L, MediaAssets.MAX_POST_VIDEO_DURATION_MS)
                } else {
                    0L
                }
                val newPost = Post(
                    id = postId,
                    userId = currentUserId,
                    authorUsername = currentProfile.username,
                    authorDisplayName = currentProfile.displayName,
                    authorAvatarKey = currentProfile.avatarKey,
                    authorAvatarUrl = currentProfile.avatarUrl,
                    authorVerified = currentProfile.isVerified,
                    location = location.trim().take(80),
                    imageKey = imageKey,
                    imageUrl = uploaded.imageUrl,
                    imageData = uploaded.imageDataFallback,
                    extraImageUrls = uploaded.extraImageUrls,
                    extraImageDatas = uploaded.extraImageDatasFallback,
                    mediaType = mediaType,
                    videoUrl = uploaded.videoUrl,
                    videoData = uploaded.videoDataFallback,
                    videoChunksCount = uploaded.videoChunksFallback.size.toLong(),
                    videoDurationMs = resolvedDurationMs,
                    filterTag = filterTag,
                    aspectRatio = aspectRatio,
                    taggedUsernames = mergedTags,
                    hashtags = mergedHashtags,
                    caption = caption.trim().take(2000),
                    likesCount = 0L,
                    viewsCount = 0L,
                    commentsCount = 0L,
                    category = category,
                    isReel = isReel,
                    audioTitle = audioTitle.trim().take(80),
                    audioUrl = uploaded.audioUrl,
                    audioData = uploaded.audioDataFallback,
                    pageId = pageId,
                    groupId = groupId,
                    communityName = communityName.trim().take(80),
                    createdAt = Timestamp.now()
                )
                pendingCreatedPosts[postId] = newPost to (System.currentTimeMillis() + MUTATION_PROTECTION_MS)
                supaPosts.update { current -> listOf(newPost) + current.filterNot { it.id == newPost.id } }
                supabaseBackend.createPost(currentProfile, newPost)
                    .onSuccess {
                        onComplete(true)
                    }
                    .onFailure { err ->
                        pendingCreatedPosts.remove(postId)
                        supaPosts.update { current -> current.filterNot { it.id == newPost.id } }
                        _errorMessage.value = unwrapErrorMessage(err, "Could not publish post")
                        onComplete(false)
                    }
            } finally {
                _mediaUploadStatus.value = null
            }
        }
    }

    fun createStory(
        context: Context,
        imageKey: String,
        localImagePath: String?,
        mediaType: String,
        localVideoPath: String?,
        videoDurationMs: Long,
        audioTitle: String,
        localAudioPath: String?,
        caption: String,
        backgroundColorKey: String = "",
        textOverlay: String = "",
        textOverlayStyle: String = "D",
        textOverlayPositionY: Float = 0.5f,
        onComplete: (Boolean) -> Unit
    ) {
        val currentProfile = fallbackProfile()
        val cleanBgKey = backgroundColorKey.trim().lowercase()
        val isColorCanvas = cleanBgKey.isNotBlank()
        val effectiveMediaType = if (isColorCanvas) "IMAGE" else mediaType
        val effectiveLocalImagePath = if (isColorCanvas) null else localImagePath
        val effectiveLocalVideoPath = if (isColorCanvas) null else localVideoPath
        val effectiveVideoDurationMs = if (isColorCanvas) 0L else videoDurationMs
        viewModelScope.launch {
            try {
                _mediaUploadStatus.value = if (effectiveMediaType == "VIDEO" && !effectiveLocalVideoPath.isNullOrBlank()) {
                    "Normalizing video..."
                } else {
                    "Saving..."
                }
                val storyId = "story_${UUID.randomUUID()}"
                val needsMediaUpload = !effectiveLocalImagePath.isNullOrBlank() ||
                    (effectiveMediaType == "VIDEO" && !effectiveLocalVideoPath.isNullOrBlank()) ||
                    !localAudioPath.isNullOrBlank()
                val uploaded = if (needsMediaUpload) {
                    supabaseBackend.prepareAndUploadPostMedia(
                        context = context.applicationContext,
                        mediaId = storyId,
                        localImagePath = effectiveLocalImagePath,
                        localExtraImagePaths = emptyList(),
                        mediaType = effectiveMediaType,
                        localVideoPath = effectiveLocalVideoPath,
                        localAudioPath = localAudioPath,
                        ownerUid = currentUserId,
                        onProgressStatus = { status -> _mediaUploadStatus.value = status }
                    )
                } else {
                    com.example.data.supabase.UploadedMediaUrls()
                }
                if (uploaded.failureReason != null ||
                    (effectiveMediaType == "VIDEO" && uploaded.videoUrl == null && uploaded.videoDataFallback == null)
                ) {
                    _errorMessage.value = uploaded.failureReason ?: "Could not upload story clip."
                    onComplete(false)
                    return@launch
                }
                _mediaUploadStatus.value = "Saving..."
                val resolvedStoryDurationMs = if (effectiveMediaType == "VIDEO") {
                    (uploaded.normalizedDurationMs ?: effectiveVideoDurationMs).coerceIn(0L, MediaAssets.MAX_POST_VIDEO_DURATION_MS)
                } else {
                    0L
                }
                val newStory = Story(
                    id = storyId,
                    userId = currentUserId,
                    username = currentProfile.username,
                    avatarKey = currentProfile.avatarKey,
                    avatarUrl = currentProfile.avatarUrl,
                    imageKey = com.example.util.StoryOverlayCodec.encodeImageKey(imageKey, cleanBgKey),
                    imageUrl = uploaded.imageUrl,
                    imageData = uploaded.imageDataFallback,
                    mediaType = effectiveMediaType,
                    videoUrl = uploaded.videoUrl,
                    videoData = uploaded.videoDataFallback,
                    videoDurationMs = resolvedStoryDurationMs,
                    audioTitle = audioTitle.trim().take(80),
                    audioUrl = uploaded.audioUrl,
                    audioData = uploaded.audioDataFallback,
                    caption = caption.trim().take(240),
                    backgroundColorKey = cleanBgKey,
                    textOverlay = textOverlay.trim().take(160),
                    textOverlayStyle = textOverlayStyle,
                    textOverlayPositionY = textOverlayPositionY.coerceIn(0.18f, 0.82f),
                    createdAt = Timestamp.now(),
                    isOwnStory = true,
                    isSeen = false
                )
                pendingCreatedStories[newStory.id] = newStory to (System.currentTimeMillis() + MUTATION_PROTECTION_MS)
                supaStories.update { current -> listOf(newStory) + current.filterNot { it.id == newStory.id } }
                supabaseBackend.createStory(currentProfile, newStory)
                    .onSuccess {
                        _statusNotice.value = "24-hour story published!"
                        onComplete(true)
                    }
                    .onFailure { err ->
                        pendingCreatedStories.remove(newStory.id)
                        supaStories.update { current -> current.filterNot { it.id == newStory.id } }
                        _errorMessage.value = unwrapErrorMessage(err, "Could not share story")
                        onComplete(false)
                    }
            } finally {
                _mediaUploadStatus.value = null
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            pendingDeletedPostIds[postId] = System.currentTimeMillis() + MUTATION_PROTECTION_MS
            pendingCreatedPosts.remove(postId)
            supaPosts.update { list -> list.filterNot { it.id == postId } }
            cachedRawPosts.update { list -> list.filterNot { it.id == postId } }
            cachedAppContext?.let { ctx ->
                withContext(Dispatchers.IO) {
                    val top25 = cachedRawPosts.value.take(25)
                    AppearancePrefs.saveCachedFeedPostsJson(ctx, serializePostsToJson(top25))
                    lastSavedFeedPostsSig = null
                }
            }
            supabaseBackend.deletePost(postId)
                .onFailure {
                    pendingDeletedPostIds.remove(postId)
                    _errorMessage.value = unwrapErrorMessage(it, "Could not delete post")
                }
        }
    }

    fun markStorySeen(storyId: String) {
        viewModelScope.launch {
            supaSeenStoryIds.update { it + storyId }
            supabaseBackend.setInteraction(currentUserId, "SEEN_STORY", storyId, true)
        }
    }

    private fun applyLocalProfileSnapshot(snapshot: UserProfile) {
        supaProfiles.update { list ->
            if (list.any { it.userId == snapshot.userId }) {
                list.map { if (it.userId == snapshot.userId) snapshot else it }
            } else {
                listOf(snapshot) + list
            }
        }
        cachedProfiles.update { list ->
            if (list.any { it.userId == snapshot.userId }) {
                list.map { if (it.userId == snapshot.userId) snapshot else it }
            } else {
                listOf(snapshot) + list
            }
        }
        if (snapshot.userId == currentUserId) {
            cachedProfile.value = snapshot
            cachedAppContext?.let { ctx ->
                AppearancePrefs.saveCachedProfileJson(ctx, snapshot.userId, serializeProfileToJson(snapshot))
            }
        }
    }

    fun updateProfile(
        displayName: String,
        username: String,
        category: String,
        bio: String,
        website: String,
        pickedAvatarLocalPath: String? = null,
        removeAvatar: Boolean = false
    ) {
        val previousProfile = profile.value ?: fallbackProfile()
        viewModelScope.launch {
            val cleanDisplayName = displayName.trim().take(80).ifBlank { previousProfile.displayName }
            val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9._]"), "")
                .take(50)
                .ifBlank { previousProfile.username }
            val cleanCategory = category.trim().take(60)
            val cleanBio = bio.trim().take(240)
            val cleanWebsite = website.trim().take(120)

            val hasPickedAvatar = !removeAvatar && !pickedAvatarLocalPath.isNullOrBlank()
            val encodedPreview = if (hasPickedAvatar) {
                withContext(Dispatchers.IO) {
                    MediaAssets.encodeAvatarFileToBase64(pickedAvatarLocalPath)
                }
            } else {
                null
            }

            val optimistic = previousProfile.copy(
                displayName = cleanDisplayName,
                username = cleanUsername,
                category = cleanCategory,
                bio = cleanBio,
                website = cleanWebsite,
                avatarUrl = when {
                    removeAvatar -> null
                    hasPickedAvatar -> null
                    else -> previousProfile.avatarUrl
                },
                avatarData = when {
                    removeAvatar -> null
                    hasPickedAvatar -> encodedPreview ?: previousProfile.avatarData
                    else -> previousProfile.avatarData
                }
            )
            pendingProfileOverride = optimistic to (System.currentTimeMillis() + MUTATION_PROTECTION_MS)
            applyLocalProfileSnapshot(optimistic)

            val uploadedAvatar = if (hasPickedAvatar) {
                supabaseBackend.uploadImageToStorage(
                    bucket = "momi-avatars",
                    objectPath = "${currentUserId}/avatars/${currentUserId}_${System.currentTimeMillis()}.jpg",
                    localImagePath = pickedAvatarLocalPath
                )
            } else {
                null
            }

            avatarExplicitlyRemoved = removeAvatar
            cachedAppContext?.let { ctx ->
                AppearancePrefs.setAvatarExplicitlyRemoved(ctx, currentUserId, removeAvatar)
            }

            val finalProfile = optimistic.copy(
                avatarUrl = when {
                    removeAvatar -> null
                    hasPickedAvatar -> uploadedAvatar
                    else -> previousProfile.avatarUrl
                },
                avatarData = when {
                    removeAvatar -> null
                    hasPickedAvatar -> encodedPreview ?: previousProfile.avatarData
                    else -> previousProfile.avatarData
                }
            )
            pendingProfileOverride = finalProfile to (System.currentTimeMillis() + MUTATION_PROTECTION_MS)
            applyLocalProfileSnapshot(finalProfile)

            if (hasPickedAvatar && !uploadedAvatar.isNullOrBlank()) {
                MomiSupabaseClient.activeSession?.let { activeSess ->
                    MomiSupabaseClient.setActiveSessionAndPersist(activeSess.copy(avatarUrl = uploadedAvatar))
                }
            }

            supabaseBackend.upsertProfile(finalProfile)
                .onSuccess {
                    val remoteConfirmed = withContext(Dispatchers.IO) {
                        supabaseClient.fetchProfileByUserId(finalProfile.userId)
                    }
                    val confirmed = if (remoteConfirmed != null) {
                        ProfileLocalCacheCodec.mergeRemoteProfilePreservingDp(
                            remote = remoteConfirmed,
                            previousLocal = finalProfile,
                            fallbackAvatarUrl = if (removeAvatar) null else initialAvatarUrl,
                            cleanEmail = finalProfile.email,
                            cleanPhone = finalProfile.phone,
                            avatarExplicitlyRemoved = removeAvatar
                        )
                    } else {
                        finalProfile
                    }
                    pendingProfileOverride = confirmed to (System.currentTimeMillis() + 3_000L)
                    applyLocalProfileSnapshot(confirmed)
                    launch { refreshFromSupabase(forceEnsureProfile = false) }
                    _statusNotice.value = if (hasPickedAvatar && uploadedAvatar == null) {
                        "Profile saved (avatar backed up in database)."
                    } else {
                        "Profile saved!"
                    }
                }
                .onFailure {
                    pendingProfileOverride = null
                    avatarExplicitlyRemoved = previousProfile.avatarUrl.isNullOrBlank() && previousProfile.avatarData.isNullOrBlank() &&
                        (cachedAppContext?.let { ctx -> AppearancePrefs.isAvatarExplicitlyRemoved(ctx, currentUserId) } ?: false)
                    applyLocalProfileSnapshot(previousProfile)
                    _errorMessage.value = unwrapErrorMessage(it, "Could not update profile")
                }
        }
    }

    fun setUserVerified(targetUid: String, verified: Boolean) {
        if (!isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to manage verified checkmarks."
            return
        }
        viewModelScope.launch {
            supabaseClient.patchRows("profiles", "user_id=eq.${java.net.URLEncoder.encode(targetUid, "UTF-8")}", mapOf("is_verified" to verified))
                .onSuccess {
                    supaProfiles.update { list -> list.map { if (it.userId == targetUid) it.copy(isVerified = verified) else it } }
                }
                .onFailure {
                    _errorMessage.value = unwrapErrorMessage(it, "Could not update verified badge")
                }
        }
    }

    fun assignTeamMemberRole(
        targetUid: String,
        role: String,
        scopes: List<String>
    ) {
        if (!isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to appoint team roles."
            return
        }
        if (targetUid == currentUserId) {
            _errorMessage.value = "Your owner account always retains Admin authority."
            return
        }
        viewModelScope.launch {
            val adminEmail = initialEmail ?: "syali6511@gmail.com"
            supabaseClient.patchRows(
                "profiles",
                "user_id=eq.${java.net.URLEncoder.encode(targetUid, "UTF-8")}",
                mapOf("role" to role, "moderation_scopes" to scopes, "assigned_by_email" to adminEmail)
            ).onSuccess {
                supaProfiles.update { list ->
                    list.map { if (it.userId == targetUid) it.copy(role = role, moderationScopes = scopes, assignedByEmail = adminEmail) else it }
                }
                _statusNotice.value = if (role == MomiRoles.USER) {
                    "Team role removed — user restored to regular member."
                } else {
                    "Updated team member to ${MomiRoles.labelOf(role)} (${scopes.size} duties)."
                }
            }.onFailure { err ->
                _errorMessage.value = unwrapErrorMessage(err, "Could not update team member role")
            }
        }
    }

    fun submitContentReport(
        targetType: String,
        targetId: String,
        targetAuthorUid: String,
        targetAuthorUsername: String,
        targetPreviewText: String,
        category: String,
        reasonDetail: String
    ) {
        val currentProfile = fallbackProfile()
        viewModelScope.launch {
            val report = ContentReport(
                id = "rep_${UUID.randomUUID()}",
                targetType = targetType,
                targetId = targetId,
                targetAuthorUid = targetAuthorUid,
                targetAuthorUsername = targetAuthorUsername,
                targetPreviewText = targetPreviewText.take(200),
                category = category,
                reasonDetail = reasonDetail.trim().take(500),
                reporterUid = currentUserId,
                reporterUsername = currentProfile.username,
                status = "OPEN",
                createdAt = Timestamp.now()
            )
            supabaseBackend.upsertReport(report)
                .onSuccess {
                    supaContentReports.update { listOf(report) + it }
                    _statusNotice.value = "Report submitted to Momi Safety Team."
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not submit report")
                }
        }
    }

    fun resolveContentReport(
        report: ContentReport,
        removeContent: Boolean,
        resolutionNote: String
    ) {
        val allowed = isAdminModeActive.value || currentModerationScopes.value.contains(report.category)
        if (!allowed) {
            _errorMessage.value = "You are not enrolled in ${ModerationScopes.labelOf(report.category)} moderation."
            return
        }
        val reviewer = fallbackProfile()
        val role = currentUserRole.value
        val nextStatus = if (removeContent) "REMOVED" else "DISMISSED"
        val note = resolutionNote.ifBlank {
            if (removeContent) "Removed violating content" else "Reviewed and cleared"
        }
        viewModelScope.launch {
            if (removeContent) {
                when (report.targetType.uppercase()) {
                    "POST" -> if (!report.targetId.startsWith("showcase_")) {
                        supabaseBackend.deletePost(report.targetId)
                        supaPosts.update { list -> list.filterNot { it.id == report.targetId } }
                    }
                    "PRODUCT" -> {
                        supabaseBackend.deleteProduct(report.targetId)
                        supaProducts.update { list -> list.filterNot { it.id == report.targetId } }
                    }
                }
            }
            val updated = report.copy(
                status = nextStatus,
                reviewedByUid = reviewer.userId,
                reviewedByUsername = reviewer.username,
                reviewedByRole = role,
                resolutionNote = note
            )
            supabaseBackend.upsertReport(updated)
                .onSuccess {
                    supaContentReports.update { list -> list.map { if (it.id == updated.id) updated else it } }
                    _statusNotice.value = if (removeContent) "Content removed & report closed." else "Report dismissed."
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not update report status")
                }
        }
    }

    fun toggleNotificationFollow(notification: NotificationItem) {
        toggleFollow(notification.actorUid, notification.actorUsername, notification.isFollowingBack)
    }

    fun markNotificationsRead() {
        viewModelScope.launch {
            supaNotifications.update { list -> list.map { it.copy(isUnread = false) } }
            supabaseBackend.markNotificationsRead(currentUserId)
        }
    }

    fun startDirectChat(peerProfile: UserProfile, onOpened: (MessageThread) -> Unit) {
        val currentProfile = fallbackProfile()
        viewModelScope.launch {
            val sorted = listOf(currentUserId, peerProfile.userId).sorted()
            val threadId = "${sorted[0]}__${sorted[1]}"
            val existing = supaThreads.value.firstOrNull { it.id == threadId }
            if (existing != null) {
                onOpened(existing)
                return@launch
            }
            val newThread = MessageThread(
                id = threadId,
                participantUids = sorted,
                userAId = currentUserId,
                userAUsername = currentProfile.username,
                userADisplayName = currentProfile.displayName,
                userAAvatarKey = currentProfile.avatarKey,
                userBId = peerProfile.userId,
                userBUsername = peerProfile.username,
                userBDisplayName = peerProfile.displayName,
                userBAvatarKey = peerProfile.avatarKey,
                lastMessage = "",
                lastSenderUid = "",
                unreadCount = 0L,
                updatedAt = Timestamp.now()
            )
            supabaseBackend.upsertThread(newThread)
                .onSuccess {
                    supaThreads.update { list -> listOf(newThread) + list.filterNot { it.id == threadId } }
                    onOpened(newThread)
                }
                .onFailure {
                    _errorMessage.value = unwrapErrorMessage(it, "Could not open chat")
                }
        }
    }

    fun startDirectChatWithUid(targetUid: String, onOpened: (MessageThread) -> Unit) {
        if (targetUid.isBlank() || targetUid == currentUserId) return
        val existingProfile = allProfiles.value.firstOrNull { it.userId == targetUid }
            ?: merchants.value.firstOrNull { it.userId == targetUid }?.let { m ->
                UserProfile(
                    id = m.userId,
                    userId = m.userId,
                    username = m.ownerUsername.ifBlank { "merchant" },
                    displayName = m.storeName.ifBlank { m.ownerUsername },
                    avatarKey = m.avatarKey,
                    avatarUrl = m.avatarUrl,
                    avatarData = m.avatarData,
                    isVerified = m.isVerified
                )
            }
            ?: UserProfile(
                id = targetUid,
                userId = targetUid,
                username = "seller",
                displayName = "Momi Seller",
                avatarKey = MediaAssets.avatarKeyForUid(targetUid)
            )
        startDirectChat(existingProfile, onOpened)
    }

    fun sendMessage(thread: MessageThread, text: String) {
        val currentProfile = fallbackProfile()
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val msg = ChatMessage(
                id = "msg_${UUID.randomUUID()}",
                participantUids = thread.participantUids.ifEmpty { listOf(thread.userAId, thread.userBId).filter { it.isNotBlank() } },
                senderUid = currentUserId,
                senderUsername = currentProfile.username,
                messageType = "TEXT",
                text = trimmed.take(1000),
                createdAt = Timestamp.now()
            )
            val updatedThread = thread.copy(
                lastMessage = msg.text.take(80),
                lastSenderUid = currentUserId,
                unreadUid = thread.peerUidFor(currentUserId),
                unreadCount = thread.unreadCount + 1L,
                updatedAt = Timestamp.now()
            )
            supabaseBackend.sendChatMessage(updatedThread, msg)
                .onSuccess {
                    supaChatMessagesByThread.update { map -> map + (thread.id to (map[thread.id].orEmpty() + msg)) }
                    supaThreads.update { list -> listOf(updatedThread) + list.filterNot { it.id == thread.id } }
                }
                .onFailure {
                    _errorMessage.value = unwrapErrorMessage(it, "Could not send message")
                }
        }
    }

    fun sendPhotoMessage(thread: MessageThread, localImagePath: String) {
        val currentProfile = fallbackProfile()
        _isSendingChatMedia.value = true
        viewModelScope.launch {
            val msgId = "msg_${UUID.randomUUID()}"
            val imageUrl = supabaseBackend.uploadImageToStorage("momi-media", "chat/${thread.id}_$msgId.jpg", localImagePath)
            val imageData = if (imageUrl == null) {
                withContext(Dispatchers.IO) { MediaAssets.encodeImageFileToBase64(localImagePath) }
            } else null
            if (imageUrl == null && imageData.isNullOrBlank()) {
                _isSendingChatMedia.value = false
                _errorMessage.value = "Could not upload photo for chat."
                return@launch
            }
            val msg = ChatMessage(
                id = msgId,
                participantUids = thread.participantUids.ifEmpty { listOf(thread.userAId, thread.userBId).filter { it.isNotBlank() } },
                senderUid = currentUserId,
                senderUsername = currentProfile.username,
                messageType = "IMAGE",
                text = "Photo",
                mediaUrl = imageUrl,
                imageData = imageData,
                createdAt = Timestamp.now()
            )
            val updatedThread = thread.copy(
                lastMessage = "Sent a photo",
                lastSenderUid = currentUserId,
                unreadUid = thread.peerUidFor(currentUserId),
                unreadCount = thread.unreadCount + 1L,
                updatedAt = Timestamp.now()
            )
            supabaseBackend.sendChatMessage(updatedThread, msg)
                .onSuccess {
                    supaChatMessagesByThread.update { map -> map + (thread.id to (map[thread.id].orEmpty() + msg)) }
                    supaThreads.update { list -> listOf(updatedThread) + list.filterNot { it.id == thread.id } }
                }
                .onFailure { _errorMessage.value = unwrapErrorMessage(it, "Could not send photo") }
            _isSendingChatMedia.value = false
        }
    }

    fun sendVideoMessage(context: Context, thread: MessageThread, localVideoPath: String, durationMs: Long) {
        val currentProfile = fallbackProfile()
        _isSendingChatMedia.value = true
        viewModelScope.launch {
            val msgId = "msg_${UUID.randomUUID()}"
            val rawVideo = MediaAssets.readUploadBytesUpToLimit(localVideoPath, 16_000_000L)
            val videoUrl = if (rawVideo != null) {
                supabaseClient.uploadStorageBytes("momi-videos", "chat/${thread.id}_$msgId.mp4", rawVideo, "video/mp4").getOrNull()
            } else null
            val videoData = if (videoUrl == null) {
                MediaAssets.prepareCompactVideoForChat(context.applicationContext, localVideoPath).getOrNull()
            } else null
            if (videoUrl == null && videoData.isNullOrBlank()) {
                _isSendingChatMedia.value = false
                _errorMessage.value = "Video clip is too large for chat."
                return@launch
            }
            val msg = ChatMessage(
                id = msgId,
                participantUids = thread.participantUids.ifEmpty { listOf(thread.userAId, thread.userBId).filter { it.isNotBlank() } },
                senderUid = currentUserId,
                senderUsername = currentProfile.username,
                messageType = "VIDEO",
                text = "Video clip",
                mediaUrl = videoUrl,
                videoData = videoData,
                videoDurationMs = durationMs,
                createdAt = Timestamp.now()
            )
            val updatedThread = thread.copy(
                lastMessage = "Sent a video",
                lastSenderUid = currentUserId,
                unreadUid = thread.peerUidFor(currentUserId),
                unreadCount = thread.unreadCount + 1L,
                updatedAt = Timestamp.now()
            )
            supabaseBackend.sendChatMessage(updatedThread, msg)
                .onSuccess {
                    supaChatMessagesByThread.update { map -> map + (thread.id to (map[thread.id].orEmpty() + msg)) }
                    supaThreads.update { list -> listOf(updatedThread) + list.filterNot { it.id == thread.id } }
                }
                .onFailure { _errorMessage.value = unwrapErrorMessage(it, "Could not send video") }
            _isSendingChatMedia.value = false
        }
    }

    fun sendVoiceMessage(context: Context, thread: MessageThread, localAudioPath: String, durationMs: Long) {
        val currentProfile = fallbackProfile()
        _isSendingChatMedia.value = true
        viewModelScope.launch {
            val msgId = "msg_${UUID.randomUUID()}"
            val rawAudio = StudioMusicCatalog.readAudioUploadBytes(localAudioPath)
            val audioUrl = if (rawAudio != null) {
                supabaseClient.uploadStorageBytes("momi-media", "chat/${thread.id}_$msgId.m4a", rawAudio, "audio/mp4").getOrNull()
            } else null
            val audioData = if (audioUrl == null) {
                StudioMusicCatalog.encodeAudioForFirestore(context.applicationContext, localAudioPath)
            } else null
            runCatching { File(localAudioPath).delete() }
            if (audioUrl == null && audioData.isNullOrBlank()) {
                _isSendingChatMedia.value = false
                _errorMessage.value = "Voice clip could not be encoded."
                return@launch
            }
            val msg = ChatMessage(
                id = msgId,
                participantUids = thread.participantUids.ifEmpty { listOf(thread.userAId, thread.userBId).filter { it.isNotBlank() } },
                senderUid = currentUserId,
                senderUsername = currentProfile.username,
                messageType = "AUDIO",
                text = "Voice message",
                mediaUrl = audioUrl,
                audioData = audioData,
                audioDurationMs = durationMs,
                createdAt = Timestamp.now()
            )
            val updatedThread = thread.copy(
                lastMessage = "Voice message",
                lastSenderUid = currentUserId,
                unreadUid = thread.peerUidFor(currentUserId),
                unreadCount = thread.unreadCount + 1L,
                updatedAt = Timestamp.now()
            )
            supabaseBackend.sendChatMessage(updatedThread, msg)
                .onSuccess {
                    supaChatMessagesByThread.update { map -> map + (thread.id to (map[thread.id].orEmpty() + msg)) }
                    supaThreads.update { list -> listOf(updatedThread) + list.filterNot { it.id == thread.id } }
                }
                .onFailure { _errorMessage.value = unwrapErrorMessage(it, "Could not send voice note") }
            _isSendingChatMedia.value = false
        }
    }

    fun createOrUpdateMerchant(
        storeName: String,
        tagline: String,
        category: String,
        location: String,
        onComplete: (Boolean) -> Unit
    ) {
        val currentProfile = fallbackProfile()
        viewModelScope.launch {
            val existing = supaMerchants.value.firstOrNull { it.userId == currentUserId }
            val merchant = MerchantAccount(
                id = currentUserId,
                userId = currentUserId,
                ownerUsername = currentProfile.username,
                storeName = storeName.trim().take(80),
                tagline = tagline.trim().take(160),
                category = category.trim().take(60),
                location = location.trim().take(80),
                avatarKey = currentProfile.avatarKey,
                avatarUrl = currentProfile.avatarUrl,
                avatarData = currentProfile.avatarData,
                isVerified = existing?.isVerified ?: false,
                createdAt = existing?.createdAt ?: Timestamp.now()
            )
            supabaseBackend.upsertMerchant(merchant)
                .onSuccess {
                    supaMerchants.update { list -> listOf(merchant) + list.filterNot { it.userId == merchant.userId } }
                    _statusNotice.value = "Merchant storefront saved!"
                    onComplete(true)
                }
                .onFailure {
                    _errorMessage.value = unwrapErrorMessage(it, "Could not save merchant account")
                    onComplete(false)
                }
        }
    }

    fun setMerchantVerified(merchantUid: String, verified: Boolean) {
        if (!isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to verify merchant storefronts."
            return
        }
        viewModelScope.launch {
            val adminEmail = initialEmail ?: "syali6511@gmail.com"
            supabaseClient.patchRows(
                "merchants",
                "user_id=eq.${java.net.URLEncoder.encode(merchantUid, "UTF-8")}",
                mapOf("is_verified" to verified, "verified_by_email" to adminEmail)
            ).onSuccess {
                supaMerchants.update { list -> list.map { if (it.userId == merchantUid) it.copy(isVerified = verified) else it } }
            }.onFailure {
                _errorMessage.value = unwrapErrorMessage(it, "Could not update merchant verification")
            }
        }
    }

    fun setProductFeatured(productId: String, featured: Boolean) {
        if (!canCurateMarketplace.value) {
            _errorMessage.value = "Only Admin or enrolled Editors can feature deals."
            return
        }
        viewModelScope.launch {
            supabaseClient.patchRows(
                "market_products",
                "id=eq.${java.net.URLEncoder.encode(productId, "UTF-8")}",
                mapOf("is_featured" to featured)
            ).onSuccess {
                supaProducts.update { list -> list.map { if (it.id == productId) it.copy(isFeatured = featured) else it } }
                _statusNotice.value = if (featured) "Added to Editor's Picks!" else "Removed from Editor's Picks."
            }.onFailure {
                _errorMessage.value = unwrapErrorMessage(it, "Could not update featured status")
            }
        }
    }

    fun publishMarketProduct(
        context: Context,
        merchant: MerchantAccount,
        title: String,
        description: String,
        category: String,
        priceUsd: Double,
        originalPriceUsd: Double,
        freeShipping: Boolean,
        imagePaths: List<String>,
        localVideoPath: String?,
        videoDurationMs: Long,
        stockCount: Long,
        onComplete: (Boolean) -> Unit
    ) {
        val currentProfile = fallbackProfile()
        val cleanPaths = imagePaths.filter { it.isNotBlank() }.take(5)
        viewModelScope.launch {
            try {
                val productId = "prod_${UUID.randomUUID()}"
                val uploaded = supabaseBackend.prepareAndUploadPostMedia(
                    context = context.applicationContext,
                    mediaId = productId,
                    localImagePath = cleanPaths.firstOrNull(),
                    localExtraImagePaths = cleanPaths.drop(1),
                    mediaType = if (!localVideoPath.isNullOrBlank()) "VIDEO" else "IMAGE",
                    localVideoPath = localVideoPath,
                    localAudioPath = null,
                    ownerUid = currentUserId,
                    onProgressStatus = { status -> _mediaUploadStatus.value = status }
                )
                if (uploaded.failureReason != null ||
                    (!localVideoPath.isNullOrBlank() && uploaded.videoUrl == null && uploaded.videoDataFallback == null)
                ) {
                    _errorMessage.value = uploaded.failureReason ?: "Could not prepare product video."
                    onComplete(false)
                    return@launch
                }
                val product = MarketProduct(
                    id = productId,
                    sellerUid = currentUserId,
                    sellerUsername = currentProfile.username,
                    storeName = merchant.storeName,
                    sellerVerified = merchant.isVerified,
                    title = title.trim().take(100),
                    description = description.trim().take(1000),
                    category = category,
                    priceUsd = priceUsd,
                    originalPriceUsd = originalPriceUsd,
                    freeShipping = freeShipping,
                    imageUrl = uploaded.imageUrl,
                    imageData = uploaded.imageDataFallback,
                    extraImageUrls = uploaded.extraImageUrls,
                    extraImageDatas = uploaded.extraImageDatasFallback,
                    videoUrl = uploaded.videoUrl,
                    videoData = uploaded.videoDataFallback,
                    videoChunksCount = uploaded.videoChunksFallback.size.toLong(),
                    videoDurationMs = uploaded.normalizedDurationMs ?: videoDurationMs,
                    stockCount = stockCount.coerceAtLeast(1L),
                    isFeatured = false,
                    createdAt = Timestamp.now()
                )
                supabaseBackend.upsertProduct(product)
                    .onSuccess {
                        supaProducts.update { list -> listOf(product) + list.filterNot { it.id == product.id } }
                        _statusNotice.value = "Listing published to Momi Marketplace!"
                        onComplete(true)
                    }
                    .onFailure {
                        _errorMessage.value = unwrapErrorMessage(it, "Could not publish product listing")
                        onComplete(false)
                    }
            } finally {
                _mediaUploadStatus.value = null
            }
        }
    }

    fun deleteMarketProduct(productId: String) {
        viewModelScope.launch {
            supabaseBackend.deleteProduct(productId)
                .onSuccess { supaProducts.update { list -> list.filterNot { it.id == productId } } }
                .onFailure { _errorMessage.value = unwrapErrorMessage(it, "Could not delete listing") }
        }
    }

    fun placeMarketOrder(product: MarketProduct, shippingAddress: String, onComplete: (Boolean) -> Unit) {
        val currentProfile = fallbackProfile()
        viewModelScope.launch {
            val order = MarketOrder(
                id = "ord_${UUID.randomUUID()}",
                productId = product.id,
                productTitle = product.title,
                productImageKey = product.imageKey,
                productImageUrl = product.imageUrl,
                productImageData = product.imageData,
                priceUsd = product.priceUsd,
                buyerUid = currentUserId,
                buyerUsername = currentProfile.username,
                sellerUid = product.sellerUid,
                sellerStoreName = product.storeName,
                shippingAddress = shippingAddress.trim().take(240),
                status = "PLACED",
                createdAt = Timestamp.now()
            )
            supabaseBackend.upsertOrder(order)
                .onSuccess {
                    supaOrders.update { list -> listOf(order) + list }
                    supabaseBackend.sendNotification(
                        NotificationItem(
                            id = "ord_${order.id}",
                            userId = product.sellerUid,
                            actorUid = currentUserId,
                            actorUsername = currentProfile.username,
                            actorAvatarKey = currentProfile.avatarKey,
                            message = "ordered ${product.title}",
                            timeLabel = "Just now",
                            section = "Today",
                            previewImageKey = product.imageKey,
                            isUnread = true,
                            createdAt = Timestamp.now()
                        )
                    )
                    _statusNotice.value = "Order placed with ${product.storeName}!"
                    onComplete(true)
                }
                .onFailure {
                    _errorMessage.value = unwrapErrorMessage(it, "Could not place order")
                    onComplete(false)
                }
        }
    }

    fun updateMarketOrderStatus(orderId: String, nextStatus: String) {
        viewModelScope.launch {
            supabaseClient.patchRows(
                "market_orders",
                "id=eq.${java.net.URLEncoder.encode(orderId, "UTF-8")}",
                mapOf("status" to nextStatus)
            ).onSuccess {
                supaOrders.update { list -> list.map { if (it.id == orderId) it.copy(status = nextStatus) else it } }
            }.onFailure {
                _errorMessage.value = unwrapErrorMessage(it, "Could not update order status")
            }
        }
    }

    fun clearThreadUnread(thread: MessageThread) {
        viewModelScope.launch {
            supabaseClient.patchRows(
                "threads",
                "id=eq.${java.net.URLEncoder.encode(thread.id, "UTF-8")}",
                mapOf("unread_count" to 0L)
            )
            supaThreads.update { list -> list.map { if (it.id == thread.id) it.copy(unreadCount = 0L) else it } }
        }
    }

    fun recordPostView(postId: String) {
        if (postId.isBlank()) return
        val post = allPosts.value.firstOrNull { it.id == postId }
        val shouldRecord = synchronized(recordedPostViewIds) {
            recordedPostViewIds.add(postId)
        }
        if (!shouldRecord) return
        val nextViews = (post?.viewsCount ?: 0L) + 1L
        pendingMinViews[postId] = nextViews to (System.currentTimeMillis() + MUTATION_PROTECTION_MS)
        viewModelScope.launch {
            supaPosts.update { list -> list.map { if (it.id == postId) it.copy(viewsCount = maxOf(it.viewsCount, nextViews)) else it } }
            supaPostViewersByPostId.update { map ->
                val cur = map[postId].orEmpty().toMutableList()
                if (currentUserId !in cur) cur.add(0, currentUserId)
                map + (postId to cur)
            }
            supabaseBackend.setInteraction(currentUserId, "VIEWED_POST", postId, true)
            supabaseBackend.updatePostCounts(postId, viewsCount = nextViews)
        }
    }

    fun startLiveStream(title: String, category: String = "Live", onStarted: (Result<String>) -> Unit) {
        val currentProfile = fallbackProfile()
        viewModelScope.launch {
            val now = Timestamp.now()
            val streamId = currentUserId
            val stream = LiveStream(
                id = streamId,
                userId = streamId,
                username = currentProfile.username,
                displayName = currentProfile.displayName,
                avatarKey = currentProfile.avatarKey,
                avatarUrl = currentProfile.avatarUrl,
                authorVerified = currentProfile.isVerified,
                title = title.trim().ifBlank { "@${currentProfile.username} is live" },
                category = category,
                viewerCount = 0L,
                likesCount = 0L,
                giftsCredits = 0L,
                isLive = true,
                createdAt = now,
                updatedAt = now
            )
            val initialFrame = LiveFrame(
                id = streamId,
                userId = streamId,
                seq = 1L,
                frameData = "",
                cameraEnabled = true,
                micMuted = false,
                updatedAt = now
            )
            val res = supabaseBackend.startLiveStream(stream, initialFrame).map { streamId }
            res.onSuccess {
                supaLiveStreams.update { list -> listOf(stream) + list.filterNot { it.id == streamId } }
                supaLiveFrameByStream.update { map -> map + (streamId to initialFrame) }
                supaLiveCommentsByStream.update { map -> map + (streamId to emptyList()) }
            }.onFailure { error ->
                _errorMessage.value = unwrapErrorMessage(error, "Could not start live broadcast")
            }
            onStarted(res)
        }
    }

    fun endLiveStream(streamId: String = currentUserId, onEnded: () -> Unit = {}) {
        viewModelScope.launch {
            supabaseBackend.endLiveStream(streamId)
            supaLiveStreams.update { list -> list.filterNot { it.id == streamId } }
            supaLiveFrameByStream.update { map -> map - streamId }
            onEnded()
        }
    }

    fun publishLiveFrame(
        streamId: String,
        seq: Long,
        frameData: String,
        cameraEnabled: Boolean,
        micMuted: Boolean
    ) {
        viewModelScope.launch {
            val frame = LiveFrame(
                id = streamId,
                userId = streamId,
                seq = seq,
                frameData = frameData,
                cameraEnabled = cameraEnabled,
                micMuted = micMuted,
                updatedAt = Timestamp.now()
            )
            supaLiveFrameByStream.update { map -> map + (streamId to frame) }
            supabaseBackend.publishLiveFrame(frame).onFailure { err ->
                Log.w(TAG, "Supabase live frame publish skipped", err)
            }
        }
    }

    fun joinLiveStream(streamId: String, onJoined: (Boolean) -> Unit = {}) {
        if (streamId.isBlank() || streamId == currentUserId) {
            onJoined(false)
            return
        }
        viewModelScope.launch {
            val current = supaLiveStreams.value.firstOrNull { it.id == streamId }
            val nextCount = (current?.viewerCount ?: 0L) + 1L
            supabaseBackend.updateLiveCounters(streamId, viewerCount = nextCount)
            supaLiveStreams.update { list -> list.map { if (it.id == streamId) it.copy(viewerCount = nextCount) else it } }
            onJoined(true)
        }
    }

    fun leaveLiveStream(streamId: String) {
        if (streamId.isBlank() || streamId == currentUserId) return
        viewModelScope.launch {
            val current = supaLiveStreams.value.firstOrNull { it.id == streamId }
            val nextCount = ((current?.viewerCount ?: 1L) - 1L).coerceAtLeast(0L)
            supabaseBackend.updateLiveCounters(streamId, viewerCount = nextCount)
            supaLiveStreams.update { list -> list.map { if (it.id == streamId) it.copy(viewerCount = nextCount) else it } }
        }
    }

    fun sendLiveHeart(streamId: String) {
        viewModelScope.launch {
            val current = supaLiveStreams.value.firstOrNull { it.id == streamId }
            val nextLikes = (current?.likesCount ?: 0L) + 1L
            supaLiveStreams.update { list -> list.map { if (it.id == streamId) it.copy(likesCount = nextLikes) else it } }
            supabaseBackend.updateLiveCounters(streamId, likesCount = nextLikes)
        }
    }

    fun sendLiveComment(streamId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val currentProfile = fallbackProfile()
        viewModelScope.launch {
            val cmt = LiveComment(
                id = "lcmt_${UUID.randomUUID()}",
                userId = currentUserId,
                username = currentProfile.username,
                avatarKey = currentProfile.avatarKey,
                text = trimmed.take(200),
                createdAt = Timestamp.now()
            )
            supaLiveCommentsByStream.update { map -> map + (streamId to (map[streamId].orEmpty() + cmt)) }
            supabaseBackend.sendLiveComment(streamId, cmt).onFailure { err ->
                _errorMessage.value = unwrapErrorMessage(err, "Could not send live comment")
            }
        }
    }

    fun completeCreditPurchase(
        pkg: CreditPackageOption,
        paymentMethod: String,
        paymentRef: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val currentProfile = fallbackProfile()
        viewModelScope.launch {
            _isProcessingWalletAction.value = true
            val currentW = supaWallet.value ?: UserWallet(id = currentUserId, userId = currentUserId)
            val nextPurchased = currentW.totalPurchased + pkg.credits
            val txId = "tx_${UUID.randomUUID()}"
            val updatedW = currentW.copy(
                balance = currentW.balance + pkg.credits,
                totalPurchased = nextPurchased,
                accountTier = MomiCreditCatalog.tierForTotalPurchased(nextPurchased, currentW.unlockedPerks),
                lastTxId = txId,
                updatedAt = Timestamp.now()
            )
            val tx = CreditTransaction(
                id = txId,
                txId = txId,
                type = CreditTransaction.TYPE_TOP_UP,
                paymentMethod = paymentMethod,
                paymentRef = paymentRef,
                senderUid = currentUserId,
                senderUsername = currentProfile.username,
                recipientUid = currentUserId,
                recipientUsername = currentProfile.username,
                creditsAmount = pkg.credits,
                priceUsd = pkg.fallbackPriceUsd,
                status = "COMPLETED",
                recipientClaimed = true,
                createdAt = Timestamp.now()
            )
            supabaseBackend.upsertWalletAndTx(updatedW, tx)
                .onSuccess {
                    supaWallet.value = updatedW
                    supaCreditTransactions.update { listOf(tx) + it }
                    _statusNotice.value = "Added +${pkg.credits} Momi credits to your account!"
                    onComplete(true)
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not add credits to wallet")
                    onComplete(false)
                }
            _isProcessingWalletAction.value = false
        }
    }

    fun handlePlayPurchaseCredited(
        productId: String,
        orderId: String,
        purchaseToken: String
    ) {
        val pkg = MomiCreditCatalog.packageByProductId(productId) ?: return
        completeCreditPurchase(
            pkg = pkg,
            paymentMethod = CreditTransaction.METHOD_GOOGLE_PLAY,
            paymentRef = orderId.ifBlank { purchaseToken }
        )
    }

    fun sendGift(
        recipientUid: String,
        recipientUsername: String,
        gift: LiveGiftItem,
        streamId: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val currentProfile = fallbackProfile()
        viewModelScope.launch {
            _isProcessingWalletAction.value = true
            val baseW = supaWallet.value ?: UserWallet(id = currentUserId, userId = currentUserId)
            val currentW = if (baseW.balance < gift.creditsCost && isOwnerAccount) {
                val floor = maxOf(gift.creditsCost + 100_000L, 100_000L)
                baseW.copy(
                    balance = floor,
                    totalPurchased = maxOf(baseW.totalPurchased, floor),
                    accountTier = MomiCreditCatalog.TIER_VIP
                )
            } else {
                baseW
            }
            if (currentW.balance < gift.creditsCost) {
                _isProcessingWalletAction.value = false
                _errorMessage.value = "Not enough credits (need ${gift.creditsCost} cr). Top up in Wallet."
                onComplete(false)
                return@launch
            }
            val txId = "gift_${UUID.randomUUID()}"
            val updatedSenderW = currentW.copy(
                balance = (currentW.balance - gift.creditsCost).coerceAtLeast(0L),
                totalSpent = currentW.totalSpent + gift.creditsCost,
                lastTxId = txId,
                updatedAt = Timestamp.now()
            )
            val tx = CreditTransaction(
                id = txId,
                txId = txId,
                type = CreditTransaction.TYPE_GIFT,
                paymentMethod = CreditTransaction.METHOD_WALLET_CREDITS,
                paymentRef = streamId ?: "",
                senderUid = currentUserId,
                senderUsername = currentProfile.username,
                recipientUid = recipientUid,
                recipientUsername = recipientUsername,
                creditsAmount = gift.creditsCost,
                giftKey = gift.key,
                giftName = "${gift.emojiLabel} ${gift.name}",
                streamId = streamId,
                status = "COMPLETED",
                recipientClaimed = true,
                createdAt = Timestamp.now()
            )
            supabaseBackend.upsertWalletAndTx(updatedSenderW, tx)
                .onSuccess {
                    supaWallet.value = updatedSenderW
                    supaCreditTransactions.update { listOf(tx) + it }
                    if (!streamId.isNullOrBlank()) {
                        val stream = supaLiveStreams.value.firstOrNull { it.id == streamId }
                        val nextCredits = (stream?.giftsCredits ?: 0L) + gift.creditsCost
                        supabaseBackend.updateLiveCounters(streamId, giftsCredits = nextCredits)
                        supaLiveStreams.update { list ->
                            list.map { if (it.id == streamId) it.copy(giftsCredits = nextCredits) else it }
                        }
                        val giftCmt = LiveComment(
                            id = "lcmt_gift_${UUID.randomUUID()}",
                            userId = currentUserId,
                            username = currentProfile.username,
                            avatarKey = currentProfile.avatarKey,
                            text = "[GIFT] sent ${gift.emojiLabel} ${gift.name} (+${gift.creditsCost} cr)",
                            createdAt = Timestamp.now()
                        )
                        supaLiveCommentsByStream.update { map -> map + (streamId to (map[streamId].orEmpty() + giftCmt)) }
                        supabaseBackend.sendLiveComment(streamId, giftCmt)
                    }
                    _statusNotice.value =
                        "Sent ${gift.emojiLabel} ${gift.name} (-${gift.creditsCost} cr) to @$recipientUsername!"
                    onComplete(true)
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not send gift")
                    onComplete(false)
                }
            _isProcessingWalletAction.value = false
        }
    }

    fun unlockAccountPerk(
        perk: AccountPerkItem,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val currentProfile = fallbackProfile()
        viewModelScope.launch {
            _isProcessingWalletAction.value = true
            val baseW = supaWallet.value ?: UserWallet(id = currentUserId, userId = currentUserId)
            val currentW = if (baseW.balance < perk.creditsCost && isOwnerAccount) {
                val floor = maxOf(perk.creditsCost + 100_000L, 100_000L)
                baseW.copy(
                    balance = floor,
                    totalPurchased = maxOf(baseW.totalPurchased, floor),
                    accountTier = MomiCreditCatalog.TIER_VIP
                )
            } else {
                baseW
            }
            if (currentW.balance < perk.creditsCost) {
                _isProcessingWalletAction.value = false
                _errorMessage.value = "Need ${perk.creditsCost} credits to unlock ${perk.title}."
                onComplete(false)
                return@launch
            }
            val nextPerks = (currentW.unlockedPerks + perk.key).distinct()
            val txId = "perk_${UUID.randomUUID()}"
            val updatedW = currentW.copy(
                balance = currentW.balance - perk.creditsCost,
                totalSpent = currentW.totalSpent + perk.creditsCost,
                accountTier = MomiCreditCatalog.tierForTotalPurchased(currentW.totalPurchased, nextPerks),
                verificationTier = MomiCreditCatalog.verificationTierForPerks(currentW.verificationTier, nextPerks),
                unlockedPerks = nextPerks,
                lastTxId = txId,
                updatedAt = Timestamp.now()
            )
            val tx = CreditTransaction(
                id = txId,
                txId = txId,
                type = CreditTransaction.TYPE_PERK_UNLOCK,
                paymentMethod = CreditTransaction.METHOD_WALLET_CREDITS,
                senderUid = currentUserId,
                senderUsername = currentProfile.username,
                recipientUid = currentUserId,
                recipientUsername = currentProfile.username,
                creditsAmount = perk.creditsCost,
                perkKey = perk.key,
                status = "COMPLETED",
                recipientClaimed = true,
                createdAt = Timestamp.now()
            )
            supabaseBackend.upsertWalletAndTx(updatedW, tx)
                .onSuccess {
                    supaWallet.value = updatedW
                    supaCreditTransactions.update { listOf(tx) + it }
                    _statusNotice.value = "Unlocked ${perk.title}!"
                    onComplete(true)
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not unlock perk")
                    onComplete(false)
                }
            _isProcessingWalletAction.value = false
        }
    }

    fun showInfoNotice(message: String) {
        _statusNotice.value = message
    }

    fun saveAdMonetizationConfig(
        config: AdMonetizationConfig,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to update monetizer settings."
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isProcessingWalletAction.value = true
            val adminEmail = initialEmail ?: "syali6511@gmail.com"
            val finalCfg = config.copy(updatedByEmail = adminEmail, updatedAt = Timestamp.now())
            supabaseBackend.saveAppConfig(finalCfg)
                .onSuccess {
                    supaMonetizationConfig.value = finalCfg
                    cachedMonetizationConfig.value = finalCfg
                    _statusNotice.value = "Updated AdMob & Start.io config for Android & Web!"
                    onComplete(true)
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not save monetizer settings")
                    onComplete(false)
                }
            _isProcessingWalletAction.value = false
        }
    }

    fun updatePartnerConsent(
        consented: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            supabaseClient.patchRows(
                "profiles",
                "user_id=eq.${java.net.URLEncoder.encode(currentUserId, "UTF-8")}",
                mapOf("partner_consent" to consented)
            ).onSuccess {
                supaProfiles.update { list -> list.map { if (it.userId == currentUserId) it.copy(partnerConsent = consented) else it } }
                _statusNotice.value = if (consented) {
                    "Partner Boost & Perks Consent enabled — you're eligible for owner grants & featured perks!"
                } else {
                    "Partner Boost & Perks Consent turned off."
                }
                onComplete(true)
            }.onFailure { err ->
                _errorMessage.value = unwrapErrorMessage(err, "Could not update consent preference")
                onComplete(false)
            }
        }
    }

    fun boostPostWithCredits(
        post: Post,
        option: PostBoostOption,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val currentProfile = fallbackProfile()
        viewModelScope.launch {
            _isProcessingWalletAction.value = true
            val baseW = supaWallet.value ?: UserWallet(id = currentUserId, userId = currentUserId)
            val currentW = if (baseW.balance < option.creditsCost && isOwnerAccount) {
                val floor = maxOf(option.creditsCost + 100_000L, 100_000L)
                baseW.copy(
                    balance = floor,
                    totalPurchased = maxOf(baseW.totalPurchased, floor),
                    accountTier = MomiCreditCatalog.TIER_VIP
                )
            } else {
                baseW
            }
            if (currentW.balance < option.creditsCost) {
                _isProcessingWalletAction.value = false
                _errorMessage.value = "Need ${option.creditsCost} credits to boost post."
                onComplete(false)
                return@launch
            }
            val txId = "boost_${UUID.randomUUID()}"
            val updatedW = currentW.copy(
                balance = (currentW.balance - option.creditsCost).coerceAtLeast(0L),
                totalSpent = currentW.totalSpent + option.creditsCost,
                lastTxId = txId,
                updatedAt = Timestamp.now()
            )
            val tx = CreditTransaction(
                id = txId,
                txId = txId,
                type = CreditTransaction.TYPE_POST_BOOST,
                paymentMethod = CreditTransaction.METHOD_WALLET_CREDITS,
                paymentRef = post.id,
                postId = post.id,
                senderUid = currentUserId,
                senderUsername = currentProfile.username,
                recipientUid = currentUserId,
                recipientUsername = currentProfile.username,
                creditsAmount = option.creditsCost,
                status = "COMPLETED",
                recipientClaimed = true,
                createdAt = Timestamp.now()
            )
            supabaseBackend.upsertWalletAndTx(updatedW, tx)
                .mapCatching {
                    supabaseClient.patchRows(
                        "posts",
                        "id=eq.${java.net.URLEncoder.encode(post.id, "UTF-8")}",
                        mapOf("is_boosted" to true, "boost_tier" to option.tier)
                    ).getOrThrow()
                }
                .onSuccess {
                    supaWallet.value = updatedW
                    supaCreditTransactions.update { listOf(tx) + it }
                    supaPosts.update { list -> list.map { if (it.id == post.id) it.copy(isBoosted = true, boostTier = option.tier) else it } }
                    _statusNotice.value = "${option.title} activated (-${option.creditsCost} cr)! Your post is now promoted."
                    onComplete(true)
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not boost post")
                    onComplete(false)
                }
            _isProcessingWalletAction.value = false
        }
    }

    fun adminSetPostRecommended(
        post: Post,
        recommended: Boolean,
        label: String = "Recommended by Momi",
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to recommend posts."
            onComplete(false)
            return
        }
        viewModelScope.launch {
            val finalLabel = if (recommended) label else ""
            supabaseClient.patchRows(
                "posts",
                "id=eq.${java.net.URLEncoder.encode(post.id, "UTF-8")}",
                mapOf("recommended_label" to finalLabel)
            ).onSuccess {
                supaPosts.update { list -> list.map { if (it.id == post.id) it.copy(recommendedLabel = finalLabel) else it } }
                _statusNotice.value = if (recommended) {
                    "Post by @${post.authorUsername} marked \"$label\"!"
                } else {
                    "Removed recommendation badge from @${post.authorUsername}'s post."
                }
                onComplete(true)
            }.onFailure { err ->
                _errorMessage.value = unwrapErrorMessage(err, "Could not update post recommendation")
                onComplete(false)
            }
        }
    }

    fun refreshPkrPaymentConfig() {
        if (!supabaseClient.isConfigured()) return
        viewModelScope.launch {
            supabaseClient.fetchPkrPaymentConfig()?.let { remoteCfg ->
                _pkrPaymentConfig.value = remoteCfg
                cachedAppContext?.let { ctx ->
                    AppearancePrefs.savePkrPaymentConfig(ctx, remoteCfg)
                }
            }
        }
    }

    fun refreshAdminCreditControlData() {
        if (!isOwnerAccount || !supabaseClient.isConfigured()) return
        viewModelScope.launch {
            supabaseClient.fetchAllWalletsForAdmin(250).onSuccess { list ->
                _adminAllWallets.value = list
            }
            supabaseClient.fetchAllCreditTransactionsForAdmin(150).onSuccess { txs ->
                _adminAllCreditTransactions.value = txs
                val adminFeeSum = txs.filter { it.type == CreditTransaction.TYPE_ARCADE_FEE }
                    .sumOf { it.creditsAmount.coerceAtLeast(0L) }
                if (adminFeeSum > _adminArcadeFeeTotal.value) {
                    _adminArcadeFeeTotal.value = adminFeeSum
                }
            }
        }
    }

    fun submitPkrTopUpRequest(
        creditsAmount: Long,
        amountPkr: Long,
        channel: String,
        tid: String,
        senderAccount: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val cleanCredits = creditsAmount.coerceAtLeast(1L)
        val cleanPkr = amountPkr.coerceAtLeast(1L)
        val cleanTid = tid.trim()
        val cleanSender = senderAccount.trim()
        if (cleanTid.isBlank() || cleanSender.isBlank()) {
            _errorMessage.value = "Enter your sender number/name and Transaction ID (TID)."
            onComplete(false)
            return
        }
        val currentProfile = fallbackProfile()
        viewModelScope.launch {
            _isProcessingWalletAction.value = true
            val txId = "pkr_${UUID.randomUUID()}"
            val encodedRef = CreditTransaction.encodePkrPaymentRef(
                amountPkr = cleanPkr,
                channel = channel,
                tid = cleanTid,
                senderAccount = cleanSender,
                rejected = false
            )
            val tx = CreditTransaction(
                id = txId,
                txId = txId,
                type = CreditTransaction.TYPE_TOP_UP,
                senderUid = currentUserId,
                senderUsername = currentProfile.username,
                recipientUid = currentUserId,
                recipientUsername = currentProfile.username,
                creditsAmount = cleanCredits,
                priceUsd = 0.0,
                pricePkr = cleanPkr,
                paymentMethod = CreditTransaction.METHOD_PKR_TRANSFER,
                paymentRef = encodedRef,
                recipientClaimed = false,
                status = CreditTransaction.STATUS_PENDING,
                createdAt = Timestamp.now()
            )
            supabaseClient.upsertCreditTransactionCompat(tx)
                .onSuccess {
                    supaCreditTransactions.update { listOf(tx) + it }
                    _adminAllCreditTransactions.update { listOf(tx) + it }
                    _statusNotice.value =
                        "PKR payment request (${MomiCreditCatalog.formatPkr(cleanPkr)} for +$cleanCredits cr) submitted! Admin will approve & credit your wallet."
                    onComplete(true)
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not submit PKR payment request")
                    onComplete(false)
                }
            _isProcessingWalletAction.value = false
        }
    }

    fun savePkrPaymentConfig(
        config: PkrPaymentConfig,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount) {
            _errorMessage.value = "Only the Momi owner can change PKR receiving settings."
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isProcessingWalletAction.value = true
            val cleanCfg = config.copy(
                accountTitle = config.accountTitle.trim().ifBlank { "Syed Ali" },
                methodLabel = config.methodLabel.trim().ifBlank { "JazzCash / EasyPaisa / Bank IBAN" },
                accountNumber = config.accountNumber.trim().ifBlank { "0300-0000000" },
                pkrPerCredit = config.pkrPerCredit.coerceAtLeast(0L)
            )
            _pkrPaymentConfig.value = cleanCfg
            cachedAppContext?.let { ctx ->
                AppearancePrefs.savePkrPaymentConfig(ctx, cleanCfg)
            }
            val adminEmail = initialEmail ?: ArcadeEconomy.ADMIN_EMAIL
            supabaseClient.savePkrPaymentConfig(cleanCfg, adminEmail)
                .onSuccess {
                    _statusNotice.value = "Saved PKR payment details (${cleanCfg.methodLabel})!"
                    onComplete(true)
                }
                .onFailure { err ->
                    _statusNotice.value = "Saved PKR settings locally (sync warning: ${err.localizedMessage ?: "retry later"})"
                    onComplete(true)
                }
            _isProcessingWalletAction.value = false
        }
    }

    fun adminAdjustUserCredits(
        targetUid: String,
        targetUsername: String,
        mode: AdminCreditActionMode,
        amount: Long,
        markAsPurchased: Boolean = true,
        note: String = "",
        perk: AccountPerkItem? = null,
        grantVerified: Boolean = false,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount) {
            _errorMessage.value = "Owner privileges required for credit control."
            onComplete(false)
            return
        }
        val cleanUid = targetUid.trim()
        if (cleanUid.isBlank()) {
            _errorMessage.value = "Select a valid user first."
            onComplete(false)
            return
        }
        val cleanAmt = amount.coerceAtLeast(0L)
        viewModelScope.launch {
            _isProcessingWalletAction.value = true
            val adminProfile = fallbackProfile()
            val liveWallet = runCatching { supabaseClient.fetchUserWallet(cleanUid) }.getOrNull()
                ?: _adminAllWallets.value.firstOrNull { it.userId == cleanUid }
                ?: (if (cleanUid == currentUserId) supaWallet.value else null)
                ?: UserWallet(id = cleanUid, userId = cleanUid)

            val newBalance = when (mode) {
                AdminCreditActionMode.ADD -> liveWallet.balance + cleanAmt
                AdminCreditActionMode.DEDUCT -> (liveWallet.balance - cleanAmt).coerceAtLeast(0L)
                AdminCreditActionMode.SET -> cleanAmt
            }
            val nextPurchased = when (mode) {
                AdminCreditActionMode.ADD -> if (markAsPurchased) liveWallet.totalPurchased + cleanAmt else liveWallet.totalPurchased
                AdminCreditActionMode.SET -> if (markAsPurchased) maxOf(liveWallet.totalPurchased, cleanAmt) else liveWallet.totalPurchased
                AdminCreditActionMode.DEDUCT -> liveWallet.totalPurchased
            }
            val nextEarned = when {
                mode == AdminCreditActionMode.ADD && !markAsPurchased -> liveWallet.totalEarned + cleanAmt
                else -> liveWallet.totalEarned
            }
            val nextPerks = if (perk != null) (liveWallet.unlockedPerks + perk.key).distinct() else liveWallet.unlockedPerks
            val txId = "admin_${UUID.randomUUID()}"
            val updatedW = liveWallet.copy(
                balance = newBalance,
                totalPurchased = nextPurchased,
                totalEarned = nextEarned,
                accountTier = MomiCreditCatalog.tierForTotalPurchased(nextPurchased, nextPerks),
                verificationTier = if (grantVerified) MomiCreditCatalog.VERIFICATION_VERIFIED else MomiCreditCatalog.verificationTierForPerks(liveWallet.verificationTier, nextPerks),
                unlockedPerks = nextPerks,
                lastTxId = txId,
                updatedAt = Timestamp.now()
            )
            val tx = CreditTransaction(
                id = txId,
                txId = txId,
                type = CreditTransaction.TYPE_OWNER_GRANT,
                paymentMethod = CreditTransaction.METHOD_OWNER_ADMIN,
                paymentRef = CreditTransaction.encodeAdminAdjustmentRef(
                    action = mode,
                    amount = cleanAmt,
                    newBalance = newBalance,
                    note = note
                ),
                senderUid = currentUserId,
                senderUsername = adminProfile.username,
                recipientUid = cleanUid,
                recipientUsername = targetUsername.ifBlank { "momi.user" },
                creditsAmount = cleanAmt,
                perkKey = perk?.key,
                status = CreditTransaction.STATUS_COMPLETED,
                recipientClaimed = true,
                createdAt = Timestamp.now()
            )
            supabaseBackend.upsertWalletAndTx(updatedW, tx)
                .onSuccess {
                    if (grantVerified) {
                        supabaseClient.patchRows(
                            "profiles",
                            "user_id=eq.${java.net.URLEncoder.encode(cleanUid, "UTF-8")}",
                            mapOf("is_verified" to true)
                        )
                        supaProfiles.update { list -> list.map { if (it.userId == cleanUid) it.copy(isVerified = true) else it } }
                    }
                    if (cleanUid == currentUserId) {
                        supaWallet.value = updatedW
                        cachedWallet.value = updatedW
                        supaCreditTransactions.update { listOf(tx) + it }
                    }
                    _adminAllWallets.update { list ->
                        listOf(updatedW) + list.filterNot { it.userId == cleanUid }
                    }
                    _adminAllCreditTransactions.update { listOf(tx) + it }
                    val actionDesc = when (mode) {
                        AdminCreditActionMode.ADD -> "Added +$cleanAmt cr"
                        AdminCreditActionMode.DEDUCT -> "Deducted -$cleanAmt cr"
                        AdminCreditActionMode.SET -> "Set balance to $newBalance cr"
                    }
                    _statusNotice.value = "$actionDesc for @$targetUsername (Balance: $newBalance cr)!"
                    refreshAdminCreditControlData()
                    onComplete(true)
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not update user credits")
                    onComplete(false)
                }
            _isProcessingWalletAction.value = false
        }
    }

    fun adminApprovePkrTopUp(
        tx: CreditTransaction,
        approve: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount) {
            _errorMessage.value = "Owner privileges required to process PKR payments."
            onComplete(false)
            return
        }
        val targetUid = tx.recipientUid.ifBlank { tx.senderUid }
        val targetUsername = tx.recipientUsername.ifBlank { tx.senderUsername }
        val creditsToCredit = tx.creditsAmount.coerceAtLeast(0L)
        viewModelScope.launch {
            _isProcessingWalletAction.value = true
            val pkrMeta = tx.parsedPkrMeta
            val pkrAmt = tx.effectivePricePkr
            val channel = pkrMeta?.channel ?: "PKR Transfer"
            val tid = pkrMeta?.transactionId ?: tx.txId
            val senderAcc = pkrMeta?.senderAccount ?: targetUsername
            val nextRef = CreditTransaction.encodePkrPaymentRef(
                amountPkr = pkrAmt,
                channel = channel,
                tid = tid,
                senderAccount = senderAcc,
                rejected = !approve
            )
            val updatedTx = tx.copy(
                paymentMethod = CreditTransaction.METHOD_PKR_TRANSFER,
                paymentRef = nextRef,
                status = if (approve) CreditTransaction.STATUS_COMPLETED else CreditTransaction.STATUS_REJECTED,
                recipientClaimed = approve,
                updatedAt = Timestamp.now()
            )
            val res = if (approve) {
                val liveWallet = runCatching { supabaseClient.fetchUserWallet(targetUid) }.getOrNull()
                    ?: _adminAllWallets.value.firstOrNull { it.userId == targetUid }
                    ?: (if (targetUid == currentUserId) supaWallet.value else null)
                    ?: UserWallet(id = targetUid, userId = targetUid)
                val nextPurchased = liveWallet.totalPurchased + creditsToCredit
                val updatedW = liveWallet.copy(
                    balance = liveWallet.balance + creditsToCredit,
                    totalPurchased = nextPurchased,
                    accountTier = MomiCreditCatalog.tierForTotalPurchased(nextPurchased, liveWallet.unlockedPerks),
                    lastTxId = updatedTx.txId,
                    updatedAt = Timestamp.now()
                )
                supabaseBackend.upsertWalletAndTx(updatedW, updatedTx).map { updatedW }
            } else {
                supabaseClient.upsertCreditTransactionCompat(updatedTx).map { null }
            }

            res.onSuccess { updatedW ->
                if (updatedW != null) {
                    if (targetUid == currentUserId) {
                        supaWallet.value = updatedW
                        cachedWallet.value = updatedW
                    }
                    _adminAllWallets.update { list ->
                        listOf(updatedW) + list.filterNot { it.userId == targetUid }
                    }
                }
                _adminAllCreditTransactions.update { list ->
                    list.map { if (it.txId == updatedTx.txId) updatedTx else it }
                }
                supaCreditTransactions.update { list ->
                    list.map { if (it.txId == updatedTx.txId) updatedTx else it }
                }
                _statusNotice.value = if (approve) {
                    "Approved ${MomiCreditCatalog.formatPkr(pkrAmt)} & credited +$creditsToCredit cr to @$targetUsername!"
                } else {
                    "Rejected PKR payment request from @$targetUsername."
                }
                refreshAdminCreditControlData()
                onComplete(true)
            }.onFailure { err ->
                _errorMessage.value = unwrapErrorMessage(err, "Could not process PKR payment")
                onComplete(false)
            }
            _isProcessingWalletAction.value = false
        }
    }

    fun adminGrantConsentingUser(
        targetUser: UserProfile,
        creditsAmount: Long,
        perk: AccountPerkItem? = null,
        grantVerified: Boolean = false,
        onComplete: (Boolean) -> Unit = {}
    ) {
        adminAdjustUserCredits(
            targetUid = targetUser.userId,
            targetUsername = targetUser.username,
            mode = AdminCreditActionMode.ADD,
            amount = creditsAmount,
            markAsPurchased = true,
            note = perk?.title ?: "Owner grant",
            perk = perk,
            grantVerified = grantVerified,
            onComplete = onComplete
        )
    }

    fun publishShowcaseActivityBurst() {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to manage starter showcase accounts."
            return
        }
        if (_isShowcaseActionBusy.value) return
        viewModelScope.launch {
            _isShowcaseActionBusy.value = true
            supabaseBackend.publishShowcaseBurst(
                adminUid = currentUserId,
                accounts = showcaseAccounts.value
            )
                .onSuccess { count ->
                    refreshFromSupabase(forceEnsureProfile = false)
                    _statusNotice.value = "Published $count starter showcase posts, comments & stories!"
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not publish starter showcase activity")
                }
            _isShowcaseActionBusy.value = false
        }
    }

    fun engageRecentPostsWithShowcase() {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to trigger starter engagement."
            return
        }
        if (_isShowcaseActionBusy.value) return
        viewModelScope.launch {
            _isShowcaseActionBusy.value = true
            val recentPosts = allPosts.value.take(6)
            if (recentPosts.isEmpty()) {
                _statusNotice.value = "No posts available yet — publish a showcase burst first."
                _isShowcaseActionBusy.value = false
                return@launch
            }
            val starters = showcaseAccounts.value.filter { it.isAuthorized }
                .ifEmpty { showcaseAccounts.value }
            val adminProf = fallbackProfile()
            recentPosts.forEachIndexed { idx, p ->
                val nextLikes = p.likesCount + 2L
                supabaseBackend.updatePostCounts(p.id, likesCount = nextLikes)
                val acct = starters.getOrNull(idx % starters.size.coerceAtLeast(1))
                val persona = ShowcaseCatalog.PERSONAS[idx % ShowcaseCatalog.PERSONAS.size]
                val comment = Comment(
                    id = "showcase_eng_${System.currentTimeMillis()}_$idx",
                    userId = currentUserId,
                    authorUsername = acct?.username ?: persona.username,
                    authorAvatarKey = acct?.avatarKey ?: persona.avatarKey,
                    authorAvatarUrl = acct?.avatarUrl,
                    text = ShowcaseCatalog.COMMENTS[idx % ShowcaseCatalog.COMMENTS.size],
                    likesCount = 1L,
                    createdAt = Timestamp.now()
                )
                supabaseBackend.addComment(
                    p.id,
                    adminProf,
                    comment,
                    p.commentsCount + 1L
                )
            }
            refreshFromSupabase(forceEnsureProfile = false)
            _statusNotice.value = "Added starter likes & comments across ${recentPosts.size} recent posts!"
            _isShowcaseActionBusy.value = false
        }
    }

    fun removeAllShowcaseContent() {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to remove starter showcase accounts."
            return
        }
        if (_isShowcaseActionBusy.value) return
        viewModelScope.launch {
            _isShowcaseActionBusy.value = true
            supabaseBackend.removeAllShowcase()
                .onSuccess {
                    supaPosts.update { list -> list.filterNot { it.id.startsWith("showcase_") } }
                    supaStories.update { list -> list.filterNot { it.id.startsWith("showcase_") } }
                    _statusNotice.value = "Removed starter showcase posts & stories."
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not remove starter showcase accounts")
                }
            _isShowcaseActionBusy.value = false
        }
    }

    fun testSupabaseConnection() {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to run Supabase diagnostics."
            return
        }
        if (_isSupabaseBusy.value) return
        viewModelScope.launch {
            _isSupabaseBusy.value = true
            val result = supabaseClient.checkConnection()
            _supabaseStatus.value = result.message
            if (result.connected) {
                refreshFromSupabase(forceEnsureProfile = false)
                _statusNotice.value = result.message
            } else if (result.configured) {
                _errorMessage.value = result.message
            } else {
                _statusNotice.value = result.message
            }
            _isSupabaseBusy.value = false
        }
    }

    fun buildSupabaseMigrationSnapshotJson(): String =
        MomiSupabaseSchema.buildMigrationBundleJson(
            profiles = allProfiles.value.ifEmpty { cachedProfiles.value },
            posts = allPosts.value.ifEmpty { cachedRawPosts.value },
            stories = stories.value.ifEmpty { cachedStories.value },
            merchants = merchants.value.ifEmpty { cachedMerchants.value },
            products = marketProducts.value.ifEmpty { cachedProducts.value },
            wallet = wallet.value ?: cachedWallet.value,
            monetizationConfig = monetizationConfig.value
        )

    fun dismissInAppAnnouncement(announcementId: String) {
        _dismissedAnnouncementId.value = announcementId
    }

    fun publishInAppAnnouncement(
        title: String,
        body: String,
        latestVersionName: String,
        releaseNotes: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to publish announcements."
            onComplete(false)
            return
        }
        val cleanTitle = title.trim().take(120)
        val cleanBody = body.trim().take(500)
        if (cleanTitle.isBlank() && cleanBody.isBlank()) {
            _errorMessage.value = "Enter an announcement title or message."
            onComplete(false)
            return
        }
        val annId = "ann_${System.currentTimeMillis()}"
        val updatedCfg = monetizationConfig.value.copy(
            announcementId = annId,
            announcementTitle = cleanTitle,
            announcementBody = cleanBody,
            latestVersionName = latestVersionName.trim().ifBlank { BuildConfig.VERSION_NAME }.take(24),
            releaseNotes = releaseNotes.trim().take(400),
            updatedByEmail = initialEmail ?: "syali6511@gmail.com",
            updatedAt = Timestamp.now()
        )
        saveAdMonetizationConfig(updatedCfg) { ok ->
            if (ok) {
                _statusNotice.value = "In-app announcement & release notice broadcast to Android + Web!"
            }
            onComplete(ok)
        }
    }

    fun mergeLegacyProfileIntoMine(
        sourceProfile: UserProfile,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isOwnerAccount) {
            onComplete(false, "Only the owner account can merge legacy profiles.")
            return
        }
        val target = (profile.value ?: fallbackProfileBase()).copy(
            id = currentUserId,
            userId = currentUserId
        )
        if (sourceProfile.userId.isBlank() || sourceProfile.userId == currentUserId) {
            onComplete(false, "Select a different legacy profile to merge.")
            return
        }
        viewModelScope.launch {
            _isSupabaseBusy.value = true
            supabaseClient.mergeLegacyProfileIntoUser(sourceProfile.userId, target)
                .onSuccess { movedPosts ->
                    supaPosts.update { list ->
                        list.map { p ->
                            if (p.userId == sourceProfile.userId) {
                                p.copy(
                                    userId = target.userId,
                                    authorUsername = target.username,
                                    authorDisplayName = target.displayName,
                                    authorAvatarKey = target.avatarKey,
                                    authorAvatarUrl = target.avatarUrl,
                                    authorVerified = target.isVerified
                                )
                            } else p
                        }
                    }
                    supaStories.update { list ->
                        list.map { s ->
                            if (s.userId == sourceProfile.userId) {
                                s.copy(
                                    userId = target.userId,
                                    username = target.username,
                                    avatarKey = target.avatarKey,
                                    avatarUrl = target.avatarUrl
                                )
                            } else s
                        }
                    }
                    supaProfiles.update { list -> list.filterNot { it.userId == sourceProfile.userId } }
                    refreshFromSupabase(forceEnsureProfile = false)
                    val msg = "Merged @$sourceProfile.username ($movedPosts posts) into @${target.username}!"
                        .replace("@$sourceProfile.username", "@${sourceProfile.username}")
                    _statusNotice.value = msg
                    onComplete(true, msg)
                }
                .onFailure { err ->
                    val msg = unwrapErrorMessage(err, "Could not merge legacy profile")
                    _errorMessage.value = msg
                    onComplete(false, msg)
                }
            _isSupabaseBusy.value = false
        }
    }

    fun createPage(
        name: String,
        handle: String,
        category: String,
        bio: String,
        coverKey: String = "img_post_coastal",
        onComplete: (Boolean) -> Unit = {}
    ) {
        val cleanName = name.trim().take(80)
        if (cleanName.isBlank()) {
            _errorMessage.value = "Please enter a Page name."
            onComplete(false)
            return
        }
        val currentProfile = fallbackProfile()
        val page = MomiPage(
            id = "page_${UUID.randomUUID()}",
            ownerUid = currentUserId,
            ownerUsername = currentProfile.username,
            name = cleanName,
            handle = handle.trim().lowercase().replace(Regex("[^a-z0-9._]"), "").ifBlank { cleanName.lowercase().replace(Regex("[^a-z0-9]"), "") }.take(40),
            category = category.trim().ifBlank { "Creator" }.take(40),
            bio = bio.trim().take(300),
            coverKey = coverKey,
            isVerified = currentProfile.isVerified,
            followersCount = 1L,
            isFollowing = true,
            createdAt = Timestamp.now()
        )
        viewModelScope.launch {
            supaPages.update { listOf(page) + it }
            supaPageFollowedIds.update { it + page.id }
            supabaseBackend.upsertPage(page)
                .onSuccess {
                    _statusNotice.value = "Created Page \"${page.name}\"!"
                    onComplete(true)
                }
                .onFailure { err ->
                    supaPages.update { list -> list.filterNot { it.id == page.id } }
                    _errorMessage.value = unwrapErrorMessage(err, "Could not create Page")
                    onComplete(false)
                }
        }
    }

    fun toggleFollowPage(page: MomiPage) {
        val currentProfile = fallbackProfile()
        val currentlyFollowing = page.id in supaPageFollowedIds.value || page.isFollowing
        val optimisticCount = (page.followersCount + if (currentlyFollowing) -1L else 1L).coerceAtLeast(0L)
        supaPageFollowedIds.update { if (currentlyFollowing) it - page.id else it + page.id }
        supaPages.update { list -> list.map { if (it.id == page.id) it.copy(followersCount = optimisticCount) else it } }
        viewModelScope.launch {
            supabaseBackend.toggleFollowPage(page, currentUserId, currentProfile.username, currentlyFollowing)
                .onSuccess { confirmedCount ->
                    supaPages.update { list -> list.map { if (it.id == page.id) it.copy(followersCount = confirmedCount) else it } }
                }
                .onFailure { err ->
                    supaPageFollowedIds.update { if (currentlyFollowing) it + page.id else it - page.id }
                    _errorMessage.value = unwrapErrorMessage(err, "Could not update Page follow")
                }
        }
    }

    fun createGroup(
        name: String,
        category: String,
        description: String,
        privacy: String = "PUBLIC",
        coverKey: String = "img_post_architecture",
        onComplete: (Boolean) -> Unit = {}
    ) {
        val cleanName = name.trim().take(80)
        if (cleanName.isBlank()) {
            _errorMessage.value = "Please enter a Group name."
            onComplete(false)
            return
        }
        val currentProfile = fallbackProfile()
        val group = MomiGroup(
            id = "grp_${UUID.randomUUID()}",
            ownerUid = currentUserId,
            ownerUsername = currentProfile.username,
            name = cleanName,
            category = category.trim().ifBlank { "Community" }.take(40),
            description = description.trim().take(300),
            privacy = if (privacy.equals("PRIVATE", ignoreCase = true)) "PRIVATE" else "PUBLIC",
            coverKey = coverKey,
            membersCount = 1L,
            isMember = true,
            createdAt = Timestamp.now()
        )
        viewModelScope.launch {
            supaGroups.update { listOf(group) + it }
            supaGroupJoinedIds.update { it + group.id }
            supabaseBackend.upsertGroup(group, currentProfile.username)
                .onSuccess {
                    _statusNotice.value = "Created Group \"${group.name}\"!"
                    onComplete(true)
                }
                .onFailure { err ->
                    supaGroups.update { list -> list.filterNot { it.id == group.id } }
                    _errorMessage.value = unwrapErrorMessage(err, "Could not create Group")
                    onComplete(false)
                }
        }
    }

    fun toggleJoinGroup(group: MomiGroup) {
        val currentProfile = fallbackProfile()
        val currentlyMember = group.id in supaGroupJoinedIds.value || group.isMember
        val optimisticCount = (group.membersCount + if (currentlyMember) -1L else 1L).coerceAtLeast(0L)
        supaGroupJoinedIds.update { if (currentlyMember) it - group.id else it + group.id }
        supaGroups.update { list -> list.map { if (it.id == group.id) it.copy(membersCount = optimisticCount) else it } }
        viewModelScope.launch {
            supabaseBackend.toggleJoinGroup(group, currentUserId, currentProfile.username, currentlyMember)
                .onSuccess { confirmedCount ->
                    supaGroups.update { list -> list.map { if (it.id == group.id) it.copy(membersCount = confirmedCount) else it } }
                }
                .onFailure { err ->
                    supaGroupJoinedIds.update { if (currentlyMember) it + group.id else it - group.id }
                    _errorMessage.value = unwrapErrorMessage(err, "Could not update Group membership")
                }
        }
    }

    fun authorizeShowcaseAccount(account: ShowcaseAccount, authorized: Boolean) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to authorize showcase starters."
            return
        }
        val updated = account.copy(
            isAuthorized = authorized,
            updatedByEmail = initialEmail ?: "syali6511@gmail.com"
        )
        supaShowcaseAccounts.update { list ->
            list.filterNot { it.username == updated.username } + updated
        }
        viewModelScope.launch {
            supabaseBackend.upsertShowcaseAccount(updated)
                .onSuccess {
                    _statusNotice.value = if (authorized) {
                        "Authorized @${updated.username} for posting & engagement!"
                    } else {
                        "Paused authorization for @${updated.username}."
                    }
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not update starter authorization")
                }
        }
    }

    fun createShowcaseAccount(
        context: Context,
        username: String,
        displayName: String,
        bio: String,
        category: String,
        location: String,
        isVerified: Boolean = true,
        pickedAvatarPath: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to create starter accounts."
            onComplete(false)
            return
        }
        val cleanHandle = username.trim().lowercase().removePrefix("@").replace(Regex("[^a-z0-9._]"), "").take(40)
        if (cleanHandle.length < 3) {
            _errorMessage.value = "Enter a starter handle of at least 3 characters."
            onComplete(false)
            return
        }
        if (showcaseAccounts.value.any { it.username.equals(cleanHandle, ignoreCase = true) }) {
            _errorMessage.value = "Starter @$cleanHandle already exists."
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isShowcaseActionBusy.value = true
            val avatarUrl = if (!pickedAvatarPath.isNullOrBlank()) {
                supabaseBackend.uploadImageToStorage(
                    bucket = "momi-avatars",
                    objectPath = "showcase/${cleanHandle}_avatar_${System.currentTimeMillis()}.jpg",
                    localImagePath = pickedAvatarPath
                )
            } else null
            val account = ShowcaseAccount(
                username = cleanHandle,
                displayName = displayName.trim().ifBlank { cleanHandle }.take(80),
                avatarKey = MediaAssets.avatarKeyForUid("showcase_$cleanHandle"),
                avatarUrl = avatarUrl,
                bio = bio.trim().take(240),
                category = category.trim().ifBlank { "Creator" }.take(40),
                location = location.trim().take(120),
                isVerified = isVerified,
                isAuthorized = true,
                updatedByEmail = initialEmail ?: "syali6511@gmail.com"
            )
            supaShowcaseAccounts.update { list -> list.filterNot { it.username.equals(cleanHandle, true) } + account }
            supabaseBackend.upsertShowcaseAccount(account)
                .onSuccess {
                    _statusNotice.value = "Created & authorized starter @${account.username}!"
                    onComplete(true)
                }
                .onFailure { err ->
                    supaShowcaseAccounts.update { list -> list.filterNot { it.username.equals(cleanHandle, true) } }
                    _errorMessage.value = unwrapErrorMessage(err, "Could not create starter account")
                    onComplete(false)
                }
            _isShowcaseActionBusy.value = false
        }
    }

    fun updateShowcasePersonaProfile(
        context: Context,
        account: ShowcaseAccount,
        displayName: String,
        bio: String,
        category: String,
        location: String,
        isVerified: Boolean = account.isVerified,
        pickedAvatarPath: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to edit showcase profiles."
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isShowcaseActionBusy.value = true
            val uploadedAvatarUrl = if (!pickedAvatarPath.isNullOrBlank()) {
                supabaseBackend.uploadImageToStorage(
                    bucket = "momi-avatars",
                    objectPath = "showcase/${account.username}_avatar_${System.currentTimeMillis()}.jpg",
                    localImagePath = pickedAvatarPath
                )
            } else null
            val updated = account.copy(
                displayName = displayName.trim().ifBlank { account.displayName }.take(80),
                bio = bio.trim().take(240),
                category = category.trim().ifBlank { account.category }.take(40),
                location = location.trim().take(120),
                isVerified = isVerified,
                avatarUrl = uploadedAvatarUrl ?: account.avatarUrl,
                updatedByEmail = initialEmail ?: "syali6511@gmail.com"
            )
            supaShowcaseAccounts.update { list ->
                list.filterNot { it.username.equals(updated.username, ignoreCase = true) } + updated
            }
            supabaseBackend.upsertShowcaseAccount(updated)
                .onSuccess {
                    _statusNotice.value = "Updated profile for @${updated.username}!"
                    onComplete(true)
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not update showcase profile")
                    onComplete(false)
                }
            _isShowcaseActionBusy.value = false
        }
    }

    fun deleteShowcaseAccount(
        username: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to delete showcase starters."
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isShowcaseActionBusy.value = true
            supabaseBackend.deleteShowcaseAccount(username)
                .onSuccess {
                    supaShowcaseAccounts.update { list -> list.filterNot { it.username.equals(username, ignoreCase = true) } }
                    _statusNotice.value = "Removed starter @$username."
                    onComplete(true)
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not delete starter account")
                    onComplete(false)
                }
            _isShowcaseActionBusy.value = false
        }
    }

    fun publishCustomShowcasePost(
        context: Context,
        account: ShowcaseAccount,
        caption: String,
        mediaType: String,
        imageKey: String,
        localImagePath: String?,
        localVideoPath: String?,
        videoDurationMs: Long = 0L,
        isReel: Boolean,
        pageId: String? = null,
        groupId: String? = null,
        communityName: String = "",
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to post as a showcase starter."
            onComplete(false)
            return
        }
        if (!account.isAuthorized) {
            _errorMessage.value = "Authorize @${account.username} first before posting."
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isShowcaseActionBusy.value = true
            val postId = "showcase_post_${UUID.randomUUID()}"
            val uploaded = supabaseBackend.prepareAndUploadPostMedia(
                context = context.applicationContext,
                mediaId = postId,
                localImagePath = localImagePath,
                localExtraImagePaths = emptyList(),
                mediaType = mediaType,
                localVideoPath = localVideoPath,
                localAudioPath = null,
                ownerUid = currentUserId,
                onProgressStatus = { status -> _mediaUploadStatus.value = status }
            )
            _mediaUploadStatus.value = null
            if (uploaded.failureReason != null || (mediaType == "VIDEO" && uploaded.videoUrl == null && uploaded.videoDataFallback == null)) {
                _isShowcaseActionBusy.value = false
                _errorMessage.value = uploaded.failureReason ?: "Could not upload starter video."
                onComplete(false)
                return@launch
            }
            val cleanCaption = caption.trim().ifBlank { "New moment from @${account.username} on Momi" }.take(1000)
            val newPost = Post(
                id = postId,
                userId = currentUserId,
                authorUsername = account.username,
                authorDisplayName = account.displayName,
                authorAvatarKey = account.avatarKey,
                authorAvatarUrl = account.avatarUrl,
                authorVerified = account.isVerified,
                location = account.location,
                imageKey = imageKey.ifBlank { "img_post_coastal" },
                imageUrl = uploaded.imageUrl,
                imageData = uploaded.imageDataFallback,
                mediaType = mediaType,
                videoUrl = uploaded.videoUrl,
                videoData = uploaded.videoDataFallback,
                videoDurationMs = if (mediaType == "VIDEO") {
                    (uploaded.normalizedDurationMs ?: videoDurationMs).coerceIn(0L, MediaAssets.MAX_POST_VIDEO_DURATION_MS)
                } else 0L,
                hashtags = MediaAssets.extractHashtags(cleanCaption),
                taggedUsernames = MediaAssets.extractMentions(cleanCaption),
                caption = cleanCaption,
                likesCount = 12L,
                viewsCount = 85L,
                commentsCount = 0L,
                category = account.category.ifBlank { "For You" },
                isReel = isReel || mediaType == "VIDEO",
                pageId = pageId,
                groupId = groupId,
                communityName = communityName,
                createdAt = Timestamp.now()
            )
            pendingCreatedPosts[postId] = newPost to (System.currentTimeMillis() + MUTATION_PROTECTION_MS)
            supaPosts.update { listOf(newPost) + it }
            supabaseBackend.publishCustomShowcasePost(account, newPost)
                .onSuccess {
                    _statusNotice.value = "Published ${if (mediaType == "VIDEO") "video" else "post"} as @${account.username}!"
                    onComplete(true)
                }
                .onFailure { err ->
                    pendingCreatedPosts.remove(postId)
                    supaPosts.update { list -> list.filterNot { it.id == postId } }
                    _errorMessage.value = unwrapErrorMessage(err, "Could not publish starter post")
                    onComplete(false)
                }
            _isShowcaseActionBusy.value = false
        }
    }

    fun publishCustomShowcaseStory(
        context: Context,
        account: ShowcaseAccount,
        caption: String,
        mediaType: String = "IMAGE",
        imageKey: String = "img_post_coastal",
        localImagePath: String? = null,
        localVideoPath: String? = null,
        videoDurationMs: Long = 0L,
        backgroundColorKey: String = "",
        textOverlay: String = "",
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to publish starter stories."
            onComplete(false)
            return
        }
        if (!account.isAuthorized) {
            _errorMessage.value = "Authorize @${account.username} first before posting."
            onComplete(false)
            return
        }
        val cleanBgKey = backgroundColorKey.trim().lowercase()
        val isColorCanvas = cleanBgKey.isNotBlank() && localImagePath.isNullOrBlank() && localVideoPath.isNullOrBlank()
        val effectiveMediaType = if (isColorCanvas) "IMAGE" else mediaType
        viewModelScope.launch {
            _isShowcaseActionBusy.value = true
            val storyId = "showcase_story_${UUID.randomUUID()}"
            val needsUpload = !localImagePath.isNullOrBlank() || (effectiveMediaType == "VIDEO" && !localVideoPath.isNullOrBlank())
            val uploaded = if (needsUpload) {
                supabaseBackend.prepareAndUploadPostMedia(
                    context = context.applicationContext,
                    mediaId = storyId,
                    localImagePath = localImagePath,
                    localExtraImagePaths = emptyList(),
                    mediaType = effectiveMediaType,
                    localVideoPath = localVideoPath,
                    localAudioPath = null,
                    ownerUid = currentUserId,
                    onProgressStatus = { status -> _mediaUploadStatus.value = status }
                )
            } else {
                com.example.data.supabase.UploadedMediaUrls()
            }
            _mediaUploadStatus.value = null
            if (uploaded.failureReason != null || (effectiveMediaType == "VIDEO" && uploaded.videoUrl == null && uploaded.videoDataFallback == null)) {
                _isShowcaseActionBusy.value = false
                _errorMessage.value = uploaded.failureReason ?: "Could not upload starter story media."
                onComplete(false)
                return@launch
            }
            val newStory = Story(
                id = storyId,
                userId = currentUserId,
                username = account.username,
                avatarKey = account.avatarKey,
                avatarUrl = account.avatarUrl,
                imageKey = com.example.util.StoryOverlayCodec.encodeImageKey(imageKey.ifBlank { "img_post_coastal" }, cleanBgKey),
                imageUrl = uploaded.imageUrl,
                imageData = uploaded.imageDataFallback,
                mediaType = effectiveMediaType,
                videoUrl = uploaded.videoUrl,
                videoData = uploaded.videoDataFallback,
                videoDurationMs = if (effectiveMediaType == "VIDEO") (uploaded.normalizedDurationMs ?: videoDurationMs) else 0L,
                caption = caption.trim().take(240),
                backgroundColorKey = cleanBgKey,
                textOverlay = textOverlay.trim().take(160),
                textOverlayStyle = "D",
                textOverlayPositionY = 0.5f,
                createdAt = Timestamp.now(),
                isOwnStory = false,
                isSeen = false
            )
            pendingCreatedStories[storyId] = newStory to (System.currentTimeMillis() + MUTATION_PROTECTION_MS)
            supaStories.update { listOf(newStory) + it }
            supabaseBackend.publishCustomShowcaseStory(account, newStory)
                .onSuccess {
                    _statusNotice.value = "Published 24h story as @${account.username}!"
                    onComplete(true)
                }
                .onFailure { err ->
                    pendingCreatedStories.remove(storyId)
                    supaStories.update { list -> list.filterNot { it.id == storyId } }
                    _errorMessage.value = unwrapErrorMessage(err, "Could not publish starter story")
                    onComplete(false)
                }
            _isShowcaseActionBusy.value = false
        }
    }

    fun updateShowcasePostCaption(
        postId: String,
        newCaption: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to edit starter posts."
            onComplete(false)
            return
        }
        val cleanCaption = newCaption.trim().take(1000)
        val hashtags = MediaAssets.extractHashtags(cleanCaption)
        val mentions = MediaAssets.extractMentions(cleanCaption)
        viewModelScope.launch {
            _isShowcaseActionBusy.value = true
            supabaseBackend.updatePostCaption(postId, cleanCaption, hashtags, mentions)
                .onSuccess {
                    supaPosts.update { list ->
                        list.map {
                            if (it.id == postId) it.copy(caption = cleanCaption, hashtags = hashtags, taggedUsernames = mentions)
                            else it
                        }
                    }
                    _statusNotice.value = "Updated starter post caption!"
                    onComplete(true)
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not update post caption")
                    onComplete(false)
                }
            _isShowcaseActionBusy.value = false
        }
    }

    fun deleteShowcaseStory(
        storyId: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to delete starter stories."
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isShowcaseActionBusy.value = true
            supabaseBackend.deleteStory(storyId)
                .onSuccess {
                    pendingCreatedStories.remove(storyId)
                    supaStories.update { list -> list.filterNot { it.id == storyId } }
                    _statusNotice.value = "Removed starter story."
                    onComplete(true)
                }
                .onFailure { err ->
                    _errorMessage.value = unwrapErrorMessage(err, "Could not remove starter story")
                    onComplete(false)
                }
            _isShowcaseActionBusy.value = false
        }
    }

    fun purgeNonWhitelistAccounts(
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            val msg = "Switch to Admin View to run account & post cleanup."
            _errorMessage.value = msg
            onComplete(false, msg)
            return
        }
        if (_isSupabaseBusy.value) return
        viewModelScope.launch {
            _isSupabaseBusy.value = true
            supabaseBackend.purgeNonWhitelistAccountsAndData(currentUserId)
                .onSuccess { summary ->
                    supaProfiles.update { list ->
                        list.filter { MomiSupabaseClient.isWhitelistedAccountEmail(it.email) || it.userId == currentUserId }
                    }
                    cachedProfiles.value = supaProfiles.value
                    val keptUids = supaProfiles.value.map { it.userId }.toSet()
                    supaPosts.update { list ->
                        list.filter { !it.id.startsWith("seed_post_") && (it.id.startsWith("showcase_") || it.userId in keptUids) }
                    }
                    supaStories.update { list ->
                        list.filter { !it.id.startsWith("seed_story_") && (it.id.startsWith("showcase_") || it.userId in keptUids) }
                    }
                    refreshFromSupabase(forceEnsureProfile = false)
                    val msg = "Cleanup complete: removed ${summary.removedProfilesCount} non-keep accounts (kept ${summary.keptProfilesCount} whitelisted accounts)."
                    _statusNotice.value = msg
                    onComplete(true, msg)
                }
                .onFailure { err ->
                    val msg = unwrapErrorMessage(err, "Could not purge non-whitelist accounts")
                    _errorMessage.value = msg
                    onComplete(false, msg)
                }
            _isSupabaseBusy.value = false
        }
    }

    fun boostPostMetricsWithShowcase(
        post: Post,
        account: ShowcaseAccount,
        extraLikes: Long,
        extraViews: Long,
        commentText: String = "",
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to manage starter engagement."
            onComplete(false)
            return
        }
        val nextLikes = (post.likesCount + extraLikes.coerceAtLeast(0L)).coerceAtLeast(0L)
        val nextViews = (post.viewsCount + extraViews.coerceAtLeast(0L)).coerceAtLeast(0L)
        val expiresAt = System.currentTimeMillis() + MUTATION_PROTECTION_MS
        pendingMinLikes[post.id] = nextLikes to expiresAt
        pendingMinViews[post.id] = nextViews to expiresAt
        viewModelScope.launch {
            _isShowcaseActionBusy.value = true
            val cleanComment = commentText.trim().take(400)
            val nextCommentsCount = post.commentsCount + if (cleanComment.isNotBlank()) 1L else 0L
            supaPosts.update { list ->
                list.map {
                    if (it.id == post.id) it.copy(
                        likesCount = nextLikes,
                        viewsCount = nextViews,
                        commentsCount = nextCommentsCount
                    ) else it
                }
            }
            val countRes = supabaseBackend.updatePostCounts(
                postId = post.id,
                likesCount = nextLikes,
                commentsCount = nextCommentsCount,
                viewsCount = nextViews
            )
            if (cleanComment.isNotBlank()) {
                val cmt = Comment(
                    id = "showcase_cmt_${UUID.randomUUID()}",
                    userId = currentUserId,
                    authorUsername = account.username,
                    authorAvatarKey = account.avatarKey,
                    authorAvatarUrl = account.avatarUrl,
                    text = cleanComment,
                    likesCount = 1L,
                    createdAt = Timestamp.now()
                )
                supabaseBackend.addComment(
                    post.id,
                    fallbackProfile(),
                    cmt,
                    nextCommentsCount
                )
            }
            countRes.onSuccess {
                _statusNotice.value = "Updated +$extraLikes likes & +$extraViews views as @${account.username}!"
                onComplete(true)
            }.onFailure { err ->
                _errorMessage.value = unwrapErrorMessage(err, "Could not boost post metrics")
                onComplete(false)
            }
            _isShowcaseActionBusy.value = false
        }
    }

    @Volatile private var isSupabaseSyncInFlight = false
    @Volatile private var pendingResyncRequested = false

    private suspend fun refreshFromSupabase(forceEnsureProfile: Boolean = false) {
        if (!supabaseClient.isConfigured()) return
        if (isSupabaseSyncInFlight) {
            pendingResyncRequested = true
            return
        }
        isSupabaseSyncInFlight = true
        try {
            if (forceEnsureProfile) {
                val base = fallbackProfileBase()
                supabaseClient.ensureProfileExists(
                    userId = base.userId,
                    username = base.username,
                    displayName = base.displayName,
                    avatarKey = base.avatarKey,
                    avatarUrl = base.avatarUrl,
                    email = base.email,
                    phone = base.phone
                )
            }
            supabaseClient.fetchFeedBundle(currentUserId).onSuccess { bundle ->
                val failed = bundle.failedTables
                val nowMs = System.currentTimeMillis()
                pendingLikes.entries.removeIf { it.value.second <= nowMs }
                pendingBookmarks.entries.removeIf { it.value.second <= nowMs }
                pendingFollowStates.entries.removeIf { it.value.second <= nowMs }
                pendingMinViews.entries.removeIf { it.value.second <= nowMs }
                pendingMinLikes.entries.removeIf { it.value.second <= nowMs }
                pendingCreatedPosts.entries.removeIf { it.value.second <= nowMs }
                pendingCreatedStories.entries.removeIf { it.value.second <= nowMs }
                pendingDeletedPostIds.entries.removeIf { it.value <= nowMs }
                pendingDeletedCommentIds.entries.removeIf { it.value <= nowMs }
                pendingCommentCountOverrides.entries.removeIf { it.value.second <= nowMs }
                if ((pendingProfileOverride?.second ?: 0L) <= nowMs) {
                    pendingProfileOverride = null
                }

                if (bundle.profiles.isNotEmpty()) {
                    val prevLocalOwn = cachedProfile.value ?: supaProfiles.value.firstOrNull { it.userId == currentUserId }
                    val overrideProf = pendingProfileOverride?.first
                    val cleanEmail = initialEmail?.trim()?.takeIf { it.isNotBlank() }
                    val cleanPhone = MomiSupabaseSchema.normalizePhoneE164(initialPhone).takeIf { it.isNotBlank() }
                    val mergedProfiles = if (overrideProf != null) {
                        listOf(overrideProf) + bundle.profiles.filterNot { it.userId == overrideProf.userId }
                    } else {
                        bundle.profiles.map { prof ->
                            val isOwn = prof.userId == currentUserId ||
                                (cleanEmail != null && prof.email.equals(cleanEmail, ignoreCase = true)) ||
                                (cleanPhone != null && MomiSupabaseSchema.normalizePhoneE164(prof.phone) == cleanPhone)
                            if (isOwn) {
                                ProfileLocalCacheCodec.mergeRemoteProfilePreservingDp(
                                    remote = prof,
                                    previousLocal = prevLocalOwn,
                                    fallbackAvatarUrl = initialAvatarUrl,
                                    cleanEmail = cleanEmail,
                                    cleanPhone = cleanPhone,
                                    avatarExplicitlyRemoved = avatarExplicitlyRemoved
                                )
                            } else {
                                val prevOther = supaProfiles.value.firstOrNull { it.userId == prof.userId }
                                ProfileLocalCacheCodec.mergeRemoteProfilePreservingDp(
                                    remote = prof,
                                    previousLocal = prevOther,
                                    fallbackAvatarUrl = null,
                                    cleanEmail = null,
                                    cleanPhone = null,
                                    avatarExplicitlyRemoved = false
                                )
                            }
                        }
                    }
                    val distinctProfiles = mergedProfiles.distinctBy { it.userId }
                    supaProfiles.value = distinctProfiles
                    cachedProfiles.value = distinctProfiles
                    val ownRemote = distinctProfiles.firstOrNull { it.userId == currentUserId }
                        ?: if (cleanEmail != null) distinctProfiles.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) } else null
                        ?: if (cleanPhone != null) distinctProfiles.firstOrNull { MomiSupabaseSchema.normalizePhoneE164(it.phone) == cleanPhone } else null
                    if (ownRemote != null) {
                        val hydratedOwn = ProfileLocalCacheCodec.mergeRemoteProfilePreservingDp(
                            remote = ownRemote,
                            previousLocal = prevLocalOwn,
                            fallbackAvatarUrl = initialAvatarUrl,
                            cleanEmail = cleanEmail,
                            cleanPhone = cleanPhone,
                            avatarExplicitlyRemoved = avatarExplicitlyRemoved
                        )
                        cachedProfile.value = hydratedOwn
                        cachedAppContext?.let { ctx ->
                            withContext(Dispatchers.IO) {
                                val profJson = serializeProfileToJson(hydratedOwn)
                                if (profJson != lastSavedProfileJson) {
                                    AppearancePrefs.saveCachedProfileJson(ctx, currentUserId, profJson)
                                    lastSavedProfileJson = profJson
                                }
                            }
                        }
                    }
                }

                val existingFeedPosts = supaPosts.value.ifEmpty { cachedRawPosts.value }
                val preserveExistingPosts = ProfileLocalCacheCodec.shouldPreserveCachedPostsOnSync(
                    incomingPosts = bundle.posts,
                    incomingProfiles = bundle.profiles,
                    failedTables = failed,
                    existingPosts = existingFeedPosts
                )
                if (!preserveExistingPosts) {
                    val mergedPosts = buildList {
                        val serverIds = bundle.posts.map { it.id }.toSet()
                        pendingCreatedPosts.values.forEach { (pendingPost, _) ->
                            if (pendingPost.id !in serverIds && !pendingDeletedPostIds.containsKey(pendingPost.id)) {
                                add(pendingPost)
                            }
                        }
                        bundle.posts.forEach { post ->
                            if (!pendingDeletedPostIds.containsKey(post.id)) {
                                val minV = pendingMinViews[post.id]?.first ?: 0L
                                val minL = pendingMinLikes[post.id]?.first ?: 0L
                                val overrideC = pendingCommentCountOverrides[post.id]?.first
                                add(
                                    post.copy(
                                        viewsCount = maxOf(post.viewsCount, minV),
                                        likesCount = maxOf(post.likesCount, minL),
                                        commentsCount = overrideC ?: post.commentsCount
                                    )
                                )
                            }
                        }
                    }.distinctBy { it.id }
                    supaPosts.value = mergedPosts
                    cachedRawPosts.value = mergedPosts
                    cachedAppContext?.let { ctx ->
                        if (mergedPosts.isNotEmpty()) {
                            val top25 = mergedPosts.take(25)
                            val sig = top25.joinToString("|") {
                                "${it.id}:${it.likesCount}:${it.commentsCount}:${it.viewsCount}:${it.caption.hashCode()}"
                            }
                            if (sig != lastSavedFeedPostsSig) {
                                withContext(Dispatchers.IO) {
                                    AppearancePrefs.saveCachedFeedPostsJson(ctx, serializePostsToJson(top25))
                                }
                                lastSavedFeedPostsSig = sig
                            }
                        }
                    }
                }

                if ("stories" !in failed) {
                    val cutoffStoryMs = nowMs - MomiSupabaseSchema.STORY_TTL_MS
                    val validServerStories = bundle.stories.filter { story ->
                        val createdMs = story.createdAt?.toDate()?.time
                        createdMs == null || createdMs >= cutoffStoryMs
                    }
                    val serverStoryIds = validServerStories.map { it.id }.toSet()
                    val validStories = buildList {
                        pendingCreatedStories.values.forEach { (pendingStory, _) ->
                            if (pendingStory.id !in serverStoryIds) {
                                add(pendingStory)
                            }
                        }
                        addAll(validServerStories)
                    }.distinctBy { it.id }
                    supaStories.value = validStories
                    cachedStories.value = validStories
                }
                if ("market_products" !in failed) {
                    val distinctProducts = bundle.products.distinctBy { it.id }
                    supaProducts.value = distinctProducts
                    cachedProducts.value = distinctProducts
                }
                if ("merchants" !in failed) {
                    val distinctMerchants = bundle.merchants.distinctBy { it.userId }
                    supaMerchants.value = distinctMerchants
                    cachedMerchants.value = distinctMerchants
                }
                if ("live_streams" !in failed) {
                    val distinctStreams = bundle.liveStreams.distinctBy { it.id }
                    supaLiveStreams.value = distinctStreams
                    cachedLiveStreams.value = distinctStreams
                }

                if ("follows" !in failed) {
                    val mergedFollows = bundle.follows.filterNot { edge ->
                        pendingFollowStates.containsKey(edge.id) && pendingFollowStates[edge.id]?.first == null
                    }.toMutableList()
                    pendingFollowStates.values.forEach { (edge, _) ->
                        if (edge != null && mergedFollows.none { it.id == edge.id }) {
                            mergedFollows.add(edge)
                        }
                    }
                    supaFollows.value = mergedFollows
                    cachedFollows.value = mergedFollows
                }

                if ("public_engagements" !in failed && "user_interactions" !in failed) {
                    val nextLikes = bundle.likedPostIds.toMutableSet()
                    pendingLikes.forEach { (postId, pair) ->
                        if (pair.first) nextLikes.add(postId) else nextLikes.remove(postId)
                    }
                    supaLikedPostIds.value = nextLikes
                    supaPostLikersByPostId.value = bundle.postLikersByPostId
                    supaPostViewersByPostId.value = bundle.postViewersByPostId
                }

                if ("user_interactions" !in failed) {
                    val nextBookmarks = bundle.bookmarkedPostIds.toMutableSet()
                    pendingBookmarks.forEach { (postId, pair) ->
                        if (pair.first) nextBookmarks.add(postId) else nextBookmarks.remove(postId)
                    }
                    supaBookmarkedPostIds.value = nextBookmarks
                    supaSeenStoryIds.value = bundle.seenStoryIds
                    supaLikedCommentIds.value = bundle.likedCommentIds
                }

                if ("notifications" !in failed) {
                    val distinctNotifs = bundle.notifications.distinctBy { it.id }
                    supaNotifications.value = distinctNotifs
                    cachedNotifications.value = distinctNotifs
                }
                if ("threads" !in failed) {
                    val distinctThreads = bundle.threads.distinctBy { it.id }
                    supaThreads.value = distinctThreads
                    cachedThreads.value = distinctThreads
                }
                if ("market_orders" !in failed) {
                    val distinctOrders = bundle.orders.distinctBy { it.id }
                    supaOrders.value = distinctOrders
                    cachedOrders.value = distinctOrders
                }
                if ("pages" !in failed) supaPages.value = bundle.pages.distinctBy { it.id }
                if ("page_follows" !in failed) supaPageFollowedIds.value = bundle.pageFollowedIds
                if ("groups" !in failed) supaGroups.value = bundle.groups.distinctBy { it.id }
                if ("group_members" !in failed) supaGroupJoinedIds.value = bundle.groupJoinedIds
                if ("showcase_accounts" !in failed) supaShowcaseAccounts.value = bundle.showcaseAccounts
                if ("comments" !in failed) {
                    val serverMap = bundle.commentsByPost
                    val currentMap = supaCommentsByPost.value
                    val fullHistoryLoaded = bundle.commentsFetchedCount < 400
                    val nextMap = linkedMapOf<String, List<Comment>>()
                    val candidatePostIds = (currentMap.keys + serverMap.keys).toSet()
                    candidatePostIds.forEach { pid ->
                        val serverForPost = serverMap[pid]?.filterNot { pendingDeletedCommentIds.containsKey(it.id) }
                        val existingForPost = currentMap[pid].orEmpty().filterNot { pendingDeletedCommentIds.containsKey(it.id) }
                        val mergedForPost = when {
                            serverForPost != null && fullHistoryLoaded -> serverForPost
                            serverForPost != null -> (existingForPost + serverForPost)
                                .distinctBy { it.id }
                                .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                            fullHistoryLoaded -> emptyList()
                            else -> existingForPost
                        }
                        if (mergedForPost.isNotEmpty()) {
                            nextMap[pid] = mergedForPost
                        }
                    }
                    supaCommentsByPost.value = nextMap
                }
                if ("content_reports" !in failed && (bundle.reports.isNotEmpty() || isOwnerAccount)) {
                    val distinctReports = bundle.reports.distinctBy { it.id }
                    supaContentReports.value = distinctReports
                    cachedContentReports.value = distinctReports
                }
                bundle.wallet?.let { remoteW ->
                    val resolvedW = if (isOwnerAccount && (remoteW.balance <= 0L || remoteW.totalPurchased <= 0L)) {
                        supabaseClient.ensureOwnerUnlimitedReserve(currentUserId, 100_000L) ?: remoteW
                    } else {
                        remoteW
                    }
                    supaWallet.value = resolvedW
                    cachedWallet.value = resolvedW
                } ?: run {
                    if (isOwnerAccount) {
                        supabaseClient.ensureOwnerUnlimitedReserve(currentUserId, 100_000L)?.let { ownerW ->
                            supaWallet.value = ownerW
                            cachedWallet.value = ownerW
                        }
                    }
                }
                if (bundle.transactions.isNotEmpty()) {
                    supaCreditTransactions.value = bundle.transactions
                    cachedCreditTransactions.value = bundle.transactions
                }
                supabaseClient.fetchPkrPaymentConfig()?.let { remoteCfg ->
                    _pkrPaymentConfig.value = remoteCfg
                    cachedAppContext?.let { ctx ->
                        withContext(Dispatchers.IO) {
                            AppearancePrefs.savePkrPaymentConfig(ctx, remoteCfg)
                        }
                    }
                }
                if (isOwnerAccount) {
                    refreshAdminCreditControlData()
                }
                bundle.monetizationConfig?.let {
                    supaMonetizationConfig.value = it
                    cachedMonetizationConfig.value = it
                    val supabaseUpdate = AppUpdateChecker.evaluateSupabaseConfigUpdate(
                        config = it,
                        isPlayStoreInstall = knownPlayStoreInstall
                    )
                    if (supabaseUpdate != null && _availableUpdate.value == null) {
                        val ctx = cachedAppContext
                        val dismissed = ctx != null && AppUpdateChecker.isVersionDismissed(
                            ctx,
                            supabaseUpdate.latestVersionName,
                            supabaseUpdate.remoteBuildNumber
                        )
                        if (!dismissed) {
                            _availableUpdate.value = supabaseUpdate
                        }
                    }
                }
                supaHasLoadedFeed.value = true
            }
        } finally {
            isSupabaseSyncInFlight = false
            if (pendingResyncRequested) {
                pendingResyncRequested = false
                refreshFromSupabase(forceEnsureProfile = false)
            }
        }
    }

    fun syncLiveSnapshotToSupabase() {
        if (!isOwnerAccount || !isAdminModeActive.value) {
            _errorMessage.value = "Switch to Admin View to manage Supabase migration."
            return
        }
        if (_isSupabaseBusy.value) return
        viewModelScope.launch {
            _isSupabaseBusy.value = true
            supabaseClient.syncLiveSnapshot(
                profiles = (cachedProfiles.value + supaProfiles.value).distinctBy { it.userId },
                posts = (cachedRawPosts.value + supaPosts.value).distinctBy { it.id },
                stories = (cachedStories.value + supaStories.value).distinctBy { it.id },
                merchants = (cachedMerchants.value + supaMerchants.value).distinctBy { it.userId },
                products = (cachedProducts.value + supaProducts.value).distinctBy { it.id },
                monetizationConfig = cachedMonetizationConfig.value,
                accessToken = MomiSupabaseClient.activeSession?.accessToken
            ).onSuccess { msg ->
                refreshFromSupabase(forceEnsureProfile = false)
                _supabaseStatus.value = msg
                _statusNotice.value = msg
            }.onFailure { err ->
                val msg = unwrapErrorMessage(err, "Supabase sync check failed")
                _supabaseStatus.value = msg
                _errorMessage.value = msg
            }
            _isSupabaseBusy.value = false
        }
    }

    private fun fallbackProfile(): UserProfile {
        profile.value?.let { return it }
        cachedProfile.value?.let { return it }
        return fallbackProfileBase()
    }

    private fun fallbackProfileBase(): UserProfile {
        val cleanEmail = initialEmail?.trim()?.lowercase().orEmpty()
        val cleanPhone = MomiSupabaseSchema.normalizePhoneE164(initialPhone)
        val fallbackName = initialDisplayName?.trim()?.takeIf { it.isNotBlank() } ?: "Momi Creator"
        val fallbackUsername = cleanEmail.substringBefore("@")
            .lowercase()
            .replace(Regex("[^a-z0-9._]"), "")
            .takeIf { it.isNotBlank() }
            ?: if (cleanPhone.isNotBlank()) "wa_${cleanPhone.takeLast(6)}" else "momi.creator"
        return UserProfile(
            id = currentUserId,
            userId = currentUserId,
            username = fallbackUsername.take(50),
            email = cleanEmail,
            phone = cleanPhone,
            displayName = fallbackName.take(80),
            avatarKey = MediaAssets.avatarKeyForUid(currentUserId),
            avatarUrl = if (avatarExplicitlyRemoved) null else initialAvatarUrl?.takeIf { it.isNotBlank() }
        )
    }

    private fun restoreLocalCaches(context: Context) {
        AppearancePrefs.loadCachedProfileJson(context, currentUserId)?.let { jsonStr ->
            parseProfileFromJson(jsonStr)?.let { cachedProf ->
                val safeProf = ProfileLocalCacheCodec.mergeRemoteProfilePreservingDp(
                    remote = cachedProf,
                    previousLocal = cachedProfile.value,
                    fallbackAvatarUrl = initialAvatarUrl,
                    cleanEmail = initialEmail,
                    cleanPhone = initialPhone,
                    avatarExplicitlyRemoved = avatarExplicitlyRemoved
                )
                if (cachedProfile.value == null) {
                    cachedProfile.value = safeProf
                }
                supaProfiles.update { existing ->
                    if (existing.none { it.userId == safeProf.userId }) {
                        (listOf(safeProf) + existing).distinctBy { it.userId }
                    } else {
                        existing
                    }
                }
            }
        }
        AppearancePrefs.loadCachedFeedPostsJson(context)?.let { jsonStr ->
            val restoredPosts = parsePostsFromJson(jsonStr).distinctBy { it.id }
            if (restoredPosts.isNotEmpty() && cachedRawPosts.value.isEmpty()) {
                cachedRawPosts.value = restoredPosts
                supaPosts.update { current ->
                    if (current.isEmpty()) restoredPosts else current
                }
            }
        }
        AppearancePrefs.loadLudoLeaderboardJson(context)?.let { jsonStr ->
            val restoredLudo = com.example.data.model.LudoLeaderboardStore.parse(jsonStr)
            if (restoredLudo.isNotEmpty()) {
                _ludoLeaderboard.update { current ->
                    com.example.data.model.LudoLeaderboardStore.merge(
                        local = current,
                        remote = restoredLudo
                    )
                }
            }
        }
        AppearancePrefs.loadPkrPaymentConfig(context).let { savedPkr ->
            _pkrPaymentConfig.value = savedPkr
        }
    }

    private fun serializeProfileToJson(p: UserProfile): String =
        ProfileLocalCacheCodec.serializeProfileToJson(p)

    private fun parseProfileFromJson(raw: String): UserProfile? =
        ProfileLocalCacheCodec.parseProfileFromJson(raw)

    private fun serializePostsToJson(posts: List<Post>): String {
        val arr = JSONArray()
        posts.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("userId", p.userId)
                    put("authorUsername", p.authorUsername)
                    put("authorDisplayName", p.authorDisplayName)
                    put("authorAvatarKey", p.authorAvatarKey)
                    put("authorAvatarUrl", p.authorAvatarUrl ?: "")
                    put("authorVerified", p.authorVerified)
                    put("location", p.location)
                    put("imageKey", p.imageKey)
                    put("imageUrl", p.imageUrl ?: "")
                    put("mediaType", p.mediaType)
                    put("videoUrl", p.videoUrl ?: "")
                    put("videoDurationMs", p.videoDurationMs)
                    put("filterTag", p.filterTag)
                    put("aspectRatio", p.aspectRatio)
                    put("caption", p.caption)
                    put("likesCount", p.likesCount)
                    put("viewsCount", p.viewsCount)
                    put("commentsCount", p.commentsCount)
                    put("category", p.category)
                    put("isReel", p.isReel)
                    put("audioTitle", p.audioTitle)
                    put("audioUrl", p.audioUrl ?: "")
                    put("communityName", p.communityName)
                    put("createdAtMs", p.createdAt?.toDate()?.time ?: 0L)
                }
            )
        }
        return arr.toString()
    }

    private fun parsePostsFromJson(raw: String): List<Post> = runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                val createdMs = o.optLong("createdAtMs", 0L)
                add(
                    Post(
                        id = id,
                        userId = o.optString("userId"),
                        authorUsername = o.optString("authorUsername", "momi.creator"),
                        authorDisplayName = o.optString("authorDisplayName", "Momi Creator"),
                        authorAvatarKey = o.optString("authorAvatarKey", "avatar_aria"),
                        authorAvatarUrl = o.optString("authorAvatarUrl").takeIf { it.isNotBlank() },
                        authorVerified = o.optBoolean("authorVerified", false),
                        location = o.optString("location"),
                        imageKey = o.optString("imageKey", "img_post_coastal"),
                        imageUrl = o.optString("imageUrl").takeIf { it.isNotBlank() },
                        mediaType = o.optString("mediaType", "IMAGE"),
                        videoUrl = o.optString("videoUrl").takeIf { it.isNotBlank() },
                        videoDurationMs = o.optLong("videoDurationMs", 0L),
                        filterTag = o.optString("filterTag", "NONE"),
                        aspectRatio = o.optString("aspectRatio", "1:1"),
                        caption = o.optString("caption"),
                        likesCount = o.optLong("likesCount", 0L),
                        viewsCount = o.optLong("viewsCount", 0L),
                        commentsCount = o.optLong("commentsCount", 0L),
                        category = o.optString("category", "For You"),
                        isReel = o.optBoolean("isReel", false),
                        audioTitle = o.optString("audioTitle"),
                        audioUrl = o.optString("audioUrl").takeIf { it.isNotBlank() },
                        communityName = o.optString("communityName"),
                        createdAt = if (createdMs > 0L) Timestamp(java.util.Date(createdMs)) else null
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun isQuotaExceeded(error: Throwable?): Boolean {
        if (error == null) return false
        return generateSequence(error) { it.cause }.any { cause ->
            cause.message?.contains("quota", ignoreCase = true) == true ||
                cause.message?.contains("rate limit", ignoreCase = true) == true
        }
    }

    private fun unwrapOrRethrowCancellation(error: Throwable): Throwable {
        if (error is CancellationException) throw error
        return error
    }

    private fun unwrapErrorMessage(error: Throwable, fallback: String): String {
        if (isQuotaExceeded(error)) {
            return RATE_LIMIT_FRIENDLY_MESSAGE
        }
        return error.localizedMessage ?: fallback
    }

    private data class PostHydrationInputs(
        val posts: List<Post>,
        val profiles: List<UserProfile>,
        val liked: Set<String>,
        val bookmarked: Set<String>,
        val following: Set<String>
    )

    private data class OptimisticPostInputs(
        val likeOverrides: Map<String, Boolean>,
        val bookmarkOverrides: Map<String, Boolean>,
        val pendingComments: Map<String, List<Comment>>,
        val showcaseAccounts: List<ShowcaseAccount>
    )

    private companion object {
        const val TAG = "MomiVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val MUTATION_PROTECTION_MS = 12_000L
        const val RATE_LIMIT_FRIENDLY_MESSAGE =
            "Supabase rate limit reached briefly — cached content remains visible. Retrying shortly."
    }
}

internal object ProfileLocalCacheCodec {
    fun serializeProfileToJson(p: UserProfile): String = MomiSupabaseSchema.toJsonString(
        linkedMapOf(
            "userId" to p.userId,
            "username" to p.username,
            "email" to p.email,
            "phone" to p.phone,
            "displayName" to p.displayName,
            "category" to p.category,
            "bio" to p.bio,
            "website" to p.website,
            "avatarKey" to p.avatarKey,
            "avatarUrl" to (p.avatarUrl ?: ""),
            "avatarData" to (p.avatarData ?: ""),
            "followersCount" to p.followersCount,
            "followingCount" to p.followingCount,
            "isVerified" to p.isVerified,
            "role" to p.role,
            "moderationScopes" to p.moderationScopes,
            "assignedByEmail" to (p.assignedByEmail ?: ""),
            "partnerConsent" to p.partnerConsent
        )
    )

    fun parseProfileFromJson(raw: String): UserProfile? = runCatching {
        val o = JSONObject(raw)
        val uid = o.optString("userId").takeIf { it.isNotBlank() } ?: return@runCatching null
        val scopesArr = o.optJSONArray("moderationScopes")
        val scopes = if (scopesArr != null) {
            buildList(scopesArr.length()) {
                for (i in 0 until scopesArr.length()) {
                    val s = scopesArr.optString(i)
                    if (s.isNotBlank() && s != "null") add(s)
                }
            }
        } else {
            emptyList()
        }
        UserProfile(
            id = uid,
            userId = uid,
            username = o.optString("username", "momi.creator"),
            email = o.optString("email"),
            phone = o.optString("phone"),
            displayName = o.optString("displayName", "Momi Creator"),
            category = o.optString("category"),
            bio = o.optString("bio"),
            website = o.optString("website"),
            avatarKey = o.optString("avatarKey", "avatar_aria"),
            avatarUrl = o.optString("avatarUrl").takeIf { it.isNotBlank() },
            avatarData = o.optString("avatarData").takeIf { it.isNotBlank() },
            followersCount = o.optLong("followersCount", 0L),
            followingCount = o.optLong("followingCount", 0L),
            isVerified = o.optBoolean("isVerified", false),
            role = o.optString("role", MomiRoles.USER),
            moderationScopes = scopes,
            assignedByEmail = o.optString("assignedByEmail").takeIf { it.isNotBlank() },
            partnerConsent = o.optBoolean("partnerConsent", false)
        )
    }.getOrNull()

    fun mergeRemoteProfilePreservingDp(
        remote: UserProfile,
        previousLocal: UserProfile?,
        fallbackAvatarUrl: String?,
        cleanEmail: String?,
        cleanPhone: String?,
        avatarExplicitlyRemoved: Boolean
    ): UserProfile {
        val emailResolved = remote.email.ifBlank {
            previousLocal?.email.orEmpty().ifBlank { cleanEmail.orEmpty() }
        }
        val phoneResolved = remote.phone.ifBlank {
            previousLocal?.phone.orEmpty().ifBlank { cleanPhone.orEmpty() }
        }
        if (avatarExplicitlyRemoved) {
            return remote.copy(
                email = emailResolved,
                phone = phoneResolved,
                avatarUrl = null,
                avatarData = null
            )
        }
        val remoteUrl = remote.avatarUrl?.takeIf { it.isNotBlank() }
        val remoteData = remote.avatarData?.takeIf { it.isNotBlank() }
        val prevUrl = previousLocal?.avatarUrl?.takeIf { it.isNotBlank() }
        val prevData = previousLocal?.avatarData?.takeIf { it.isNotBlank() }
        val resolvedUrl = remoteUrl ?: prevUrl
        val resolvedData = remoteData ?: prevData
        val finalUrl = if (resolvedUrl == null && resolvedData == null) {
            fallbackAvatarUrl?.takeIf { it.isNotBlank() }
        } else {
            resolvedUrl
        }
        return remote.copy(
            email = emailResolved,
            phone = phoneResolved,
            avatarUrl = finalUrl,
            avatarData = resolvedData
        )
    }

    fun shouldPreserveCachedPostsOnSync(
        incomingPosts: List<Post>,
        incomingProfiles: List<UserProfile>,
        failedTables: Set<String>,
        existingPosts: List<Post>
    ): Boolean {
        if ("posts" in failedTables) return true
        // PostgREST returns 200 [] under RLS if auth downgraded silently: both posts & profiles come back empty
        if (incomingPosts.isEmpty() && incomingProfiles.isEmpty() && existingPosts.isNotEmpty()) {
            return true
        }
        return false
    }
}
