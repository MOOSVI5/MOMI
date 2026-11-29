package com.example.ui.screens.Games

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ArcadeLeaderboardEntry
import com.example.data.model.GamePlayMode
import com.example.data.model.GameRoom
import com.example.data.model.GameType
import com.example.data.model.LudoEngine
import com.example.data.model.LudoGameState
import com.example.data.model.UserProfile
import com.example.data.model.UserWallet
import com.example.data.supabase.SupabaseRealtimeStatus
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LudoGameScreen(
    playerName: String,
    activeRoom: GameRoom?,
    realtimeStatus: SupabaseRealtimeStatus,
    isRoomBusy: Boolean,
    roomError: String?,
    onCreateOnlineRoom: (Map<String, Any?>, Long) -> Unit,
    onJoinOnlineRoom: (String) -> Unit,
    onPushOnlineState: (code: String, status: String, stateMap: Map<String, Any?>, turn: Int, winner: String) -> Unit,
    onLeaveOnlineRoom: () -> Unit,
    onDismissRoomError: () -> Unit,
    onBack: () -> Unit,
    wallet: UserWallet? = null,
    inviteCreators: List<UserProfile> = emptyList(),
    initialAutoJoinCode: String? = null,
    onAutoJoinConsumed: () -> Unit = {},
    onOpenWallet: () -> Unit = {},
    onInviteCreator: (UserProfile, String, Long) -> Unit = { _, _, _ -> },
    currentUserKey: String = "",
    leaderboard: List<ArcadeLeaderboardEntry> = emptyList(),
    onRefreshLeaderboard: () -> Unit = {},
    onMatchCompleted: (mode: GamePlayMode, winnerSlot: Int, p1Name: String, p2Name: String, payoutCredits: Long) -> Unit = { _, _, _, _, _ -> },
    isOwnerAccount: Boolean = false,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(GamePlayMode.SAME_DEVICE) }
    var joinedAsCreator by remember { mutableStateOf<Boolean?>(null) }
    var selectedStakeCredits by remember { mutableLongStateOf(0L) }
    var gameState by remember { mutableStateOf(LudoGameState()) }
    var isDiceRolling by remember { mutableStateOf(false) }
    var displayDiceFace by remember { mutableIntStateOf(1) }
    var diceRollCycle by remember { mutableIntStateOf(0) }
    var turnSecondsLeft by remember { mutableIntStateOf(30) }

    // Visual animation state for realistic cell-by-cell pawn hopping & captures
    var lastAnimatedState by remember { mutableStateOf(gameState) }
    var isAnimatingMove by remember { mutableStateOf(false) }
    var visualP1Coords by remember {
        mutableStateOf(
            List(2) { idx -> LudoEngine.tokenBoardPosition(1, idx, -1) }
        )
    }
    var visualP2Coords by remember {
        mutableStateOf(
            List(2) { idx -> LudoEngine.tokenBoardPosition(2, idx, -1) }
        )
    }
    var visualP1Lift by remember { mutableStateOf(listOf(0f, 0f)) }
    var visualP2Lift by remember { mutableStateOf(listOf(0f, 0f)) }
    var trailCells by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var trailColor by remember { mutableStateOf(GamesColors.GoldLight) }
    var rippleSpot by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var rippleFraction by remember { mutableFloatStateOf(0f) }
    var captureBurstSpot by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var captureBurstFraction by remember { mutableFloatStateOf(0f) }
    var boardCallout by remember { mutableStateOf<String?>(null) }
    val particleEngine = remember { LudoParticleEngine() }
    var lastRollParticleSeq by remember { mutableIntStateOf(0) }
    var lastRecordedWinSeq by remember { mutableIntStateOf(0) }
    var showLeaderboardSheet by remember { mutableStateOf(false) }

    val localPlayerNumber = when (mode) {
        GamePlayMode.ONLINE -> if (joinedAsCreator == false) 2 else 1
        else -> 1
    }

    val p1Label = when (mode) {
        GamePlayMode.SAME_DEVICE -> "Red (P1)"
        GamePlayMode.VS_COMPUTER -> playerName.ifBlank { "You" }
        GamePlayMode.ONLINE -> activeRoom?.player1Name?.ifBlank { "Red (P1)" } ?: "Red (P1)"
    }
    val p2Label = when (mode) {
        GamePlayMode.SAME_DEVICE -> "Blue (P2)"
        GamePlayMode.VS_COMPUTER -> "Momi Bot"
        GamePlayMode.ONLINE -> activeRoom?.player2Name?.ifBlank { "Waiting P2" } ?: "Blue (P2)"
    }

    DisposableEffect(Unit) {
        onDispose {
            onLeaveOnlineRoom()
        }
    }

    BackHandler {
        onLeaveOnlineRoom()
        onBack()
    }

    LaunchedEffect(initialAutoJoinCode) {
        val code = initialAutoJoinCode?.trim()
        if (!code.isNullOrBlank()) {
            mode = GamePlayMode.ONLINE
            joinedAsCreator = false
            onJoinOnlineRoom(code)
            onAutoJoinConsumed()
        }
    }

    // Record finished Ludo match result once per victory for persistent Wins & Games Played tracking
    LaunchedEffect(gameState.winner, gameState.moveSeq) {
        if (gameState.winner in 1..2 && gameState.moveSeq != lastRecordedWinSeq) {
            lastRecordedWinSeq = gameState.moveSeq
            val payout = if (mode == GamePlayMode.ONLINE && activeRoom?.isStaked == true) {
                activeRoom.winnerPayoutCredits
            } else {
                0L
            }
            onMatchCompleted(mode, gameState.winner, p1Label, p2Label, payout)
        }
    }

    // Apply incoming Supabase room updates in Online mode
    LaunchedEffect(activeRoom, mode) {
        if (mode == GamePlayMode.ONLINE && activeRoom != null && activeRoom.game == GameType.LUDO) {
            val remote = LudoEngine.stateFromMap(activeRoom.stateMap, activeRoom.turn)
            if (remote.moveSeq > gameState.moveSeq || remote.reactionSeq > gameState.reactionSeq || gameState.moveSeq == 0) {
                gameState = remote
                if (!isDiceRolling) {
                    displayDiceFace = remote.diceValue
                }
            }
        }
    }

    // Animate every pawn step, capture, and dice callout smoothly whenever gameState transitions
    LaunchedEffect(gameState) {
        val prev = lastAnimatedState
        val curr = gameState
        lastAnimatedState = curr

        if (curr.moveSeq == 0 && curr.p1Tokens == listOf(-1, -1) && curr.p2Tokens == listOf(-1, -1)) {
            visualP1Coords = List(2) { idx -> LudoEngine.tokenBoardPosition(1, idx, curr.p1Tokens[idx]) }
            visualP2Coords = List(2) { idx -> LudoEngine.tokenBoardPosition(2, idx, curr.p2Tokens[idx]) }
            visualP1Lift = listOf(0f, 0f)
            visualP2Lift = listOf(0f, 0f)
            trailCells = emptyList()
            rippleSpot = null
            captureBurstSpot = null
            isAnimatingMove = false
            lastRollParticleSeq = 0
            particleEngine.clear()
            return@LaunchedEffect
        }

        // Detect dice roll callout & trigger roll result particles (works for local, AI, and remote online players)
        if (!prev.hasRolled && curr.moveSeq > prev.moveSeq && curr.p1Tokens == prev.p1Tokens && curr.p2Tokens == prev.p2Tokens) {
            displayDiceFace = curr.diceValue
            if (curr.moveSeq > lastRollParticleSeq) {
                lastRollParticleSeq = curr.moveSeq
                val rollerPlayer = if (curr.hasRolled) curr.currentTurn else if (curr.currentTurn == 1) 2 else 1
                particleEngine.emitDiceRollBurst(
                    player = rollerPlayer,
                    diceValue = curr.diceValue,
                    isInitialSpin = false
                )
            }
            if (curr.diceValue == 6) {
                boardCallout = "ROLLED 6! BONUS TURN"
            } else if (!curr.hasRolled) {
                boardCallout = "ROLLED ${curr.diceValue} • NO MOVES"
            }
            if (boardCallout != null) {
                delay(1100L)
                boardCallout = null
            }
            return@LaunchedEffect
        }

        // Detect moved forward token (P1 or P2)
        val p1MovedIdx = curr.p1Tokens.indices.firstOrNull { curr.p1Tokens[it] > prev.p1Tokens[it] }
        val p2MovedIdx = curr.p2Tokens.indices.firstOrNull { curr.p2Tokens[it] > prev.p2Tokens[it] }
        val movedPlayer = when {
            p1MovedIdx != null -> 1
            p2MovedIdx != null -> 2
            else -> 0
        }
        val movedIdx = p1MovedIdx ?: p2MovedIdx

        // Detect captured token
        val p1CapturedIdx = curr.p1Tokens.indices.firstOrNull { prev.p1Tokens[it] >= 0 && curr.p1Tokens[it] < 0 }
        val p2CapturedIdx = curr.p2Tokens.indices.firstOrNull { prev.p2Tokens[it] >= 0 && curr.p2Tokens[it] < 0 }

        if (movedPlayer != 0 && movedIdx != null) {
            isAnimatingMove = true
            val oldProg = if (movedPlayer == 1) prev.p1Tokens[movedIdx] else prev.p2Tokens[movedIdx]
            val newProg = if (movedPlayer == 1) curr.p1Tokens[movedIdx] else curr.p2Tokens[movedIdx]
            trailColor = if (movedPlayer == 1) GamesColors.PlayerRedGlow else GamesColors.PlayerBlueGlow

            val steps: List<Pair<Pair<Float, Float>, Pair<Float, Float>>> = if (oldProg < 0) {
                listOf(
                    LudoEngine.tokenBoardPosition(movedPlayer, movedIdx, -1) to
                        LudoEngine.tokenBoardPosition(movedPlayer, movedIdx, newProg)
                )
            } else {
                (oldProg until newProg).map { p ->
                    LudoEngine.tokenBoardPosition(movedPlayer, movedIdx, p) to
                        LudoEngine.tokenBoardPosition(movedPlayer, movedIdx, p + 1)
                }
            }

            val accumulatedTrail = mutableListOf<Pair<Float, Float>>()
            val stepMs = when {
                steps.size <= 1 -> 220L
                steps.size <= 3 -> 115L
                else -> 88L
            }

            steps.forEach { (fromPos, toPos) ->
                accumulatedTrail.add(fromPos)
                trailCells = accumulatedTrail.toList()
                val subFrames = 6
                val frameDelay = (stepMs / subFrames).coerceAtLeast(12L)
                for (f in 1..subFrames) {
                    val t = f / subFrames.toFloat()
                    val easeT = t * t * (3f - 2f * t)
                    val ix = fromPos.first + (toPos.first - fromPos.first) * easeT
                    val iy = fromPos.second + (toPos.second - fromPos.second) * easeT
                    val lift = sin(t * PI.toFloat()) * (if (oldProg < 0) 0.72f else 0.44f)
                    if (movedPlayer == 1) {
                        visualP1Coords = visualP1Coords.toMutableList().apply { this[movedIdx] = ix to iy }
                        visualP1Lift = visualP1Lift.toMutableList().apply { this[movedIdx] = lift }
                    } else {
                        visualP2Coords = visualP2Coords.toMutableList().apply { this[movedIdx] = ix to iy }
                        visualP2Lift = visualP2Lift.toMutableList().apply { this[movedIdx] = lift }
                    }
                    delay(frameDelay)
                }
            }
            if (movedPlayer == 1) {
                visualP1Lift = listOf(0f, 0f)
            } else {
                visualP2Lift = listOf(0f, 0f)
            }
            accumulatedTrail.add(LudoEngine.tokenBoardPosition(movedPlayer, movedIdx, newProg))
            trailCells = accumulatedTrail.toList()

            // Landing ripple pulse
            val landPos = LudoEngine.tokenBoardPosition(movedPlayer, movedIdx, newProg)
            rippleSpot = landPos
            for (rf in 1..8) {
                rippleFraction = rf / 8f
                delay(18L)
            }
            rippleSpot = null

            // Capture animation (if any opponent token sent back to base)
            val capPlayer = if (p1CapturedIdx != null) 1 else if (p2CapturedIdx != null) 2 else 0
            val capIdx = p1CapturedIdx ?: p2CapturedIdx
            if (capPlayer != 0 && capIdx != null) {
                val capOldProg = if (capPlayer == 1) prev.p1Tokens[capIdx] else prev.p2Tokens[capIdx]
                val capFrom = LudoEngine.tokenBoardPosition(capPlayer, capIdx, capOldProg)
                val capTo = LudoEngine.tokenBoardPosition(capPlayer, capIdx, -1)
                captureBurstSpot = capFrom
                boardCallout = "CAPTURED! BACK TO BASE"
                particleEngine.emitCaptureExplosion(
                    boardXNorm = capFrom.first / 15f,
                    boardYNorm = capFrom.second / 15f,
                    capturedPlayer = capPlayer,
                    capturingPlayer = movedPlayer
                )
                for (cf in 1..12) {
                    val t = cf / 12f
                    captureBurstFraction = t
                    val ix = capFrom.first + (capTo.first - capFrom.first) * t
                    val iy = capFrom.second + (capTo.second - capFrom.second) * t
                    val lift = sin(t * PI.toFloat()) * 0.95f
                    if (capPlayer == 1) {
                        visualP1Coords = visualP1Coords.toMutableList().apply { this[capIdx] = ix to iy }
                        visualP1Lift = visualP1Lift.toMutableList().apply { this[capIdx] = lift }
                    } else {
                        visualP2Coords = visualP2Coords.toMutableList().apply { this[capIdx] = ix to iy }
                        visualP2Lift = visualP2Lift.toMutableList().apply { this[capIdx] = lift }
                    }
                    delay(20L)
                }
                visualP1Lift = listOf(0f, 0f)
                visualP2Lift = listOf(0f, 0f)
                captureBurstSpot = null
            } else if (newProg >= LudoEngine.FINISH_PROGRESS) {
                boardCallout = if (curr.winner != 0) "CROWN VICTORY!" else "TOKEN HOME SAFE!"
                particleEngine.emitFinishCelebration(
                    boardXNorm = 0.50f,
                    boardYNorm = 0.50f,
                    player = movedPlayer,
                    isMatchVictory = curr.winner != 0
                )
            }

            // Ensure all coordinates match final authoritative state cleanly
            visualP1Coords = List(2) { idx -> LudoEngine.tokenBoardPosition(1, idx, curr.p1Tokens[idx]) }
            visualP2Coords = List(2) { idx -> LudoEngine.tokenBoardPosition(2, idx, curr.p2Tokens[idx]) }
            isAnimatingMove = false

            delay(480L)
            trailCells = emptyList()
            if (boardCallout != null) {
                delay(650L)
                boardCallout = null
            }
        } else {
            visualP1Coords = List(2) { idx -> LudoEngine.tokenBoardPosition(1, idx, curr.p1Tokens[idx]) }
            visualP2Coords = List(2) { idx -> LudoEngine.tokenBoardPosition(2, idx, curr.p2Tokens[idx]) }
        }
    }

    fun syncIfOnline(nextState: LudoGameState) {
        val room = activeRoom
        if (mode == GamePlayMode.ONLINE && room != null) {
            val nextStatus = if (nextState.winner != 0) "FINISHED" else "PLAYING"
            val winnerLabel = when (nextState.winner) {
                1 -> p1Label
                2 -> p2Label
                else -> ""
            }
            onPushOnlineState(
                room.code,
                nextStatus,
                LudoEngine.stateToMap(nextState),
                nextState.currentTurn,
                winnerLabel
            )
        }
    }

    fun resetMatch() {
        val fresh = LudoGameState(
            statusMessage = "$p1Label's turn — Roll the dice!"
        )
        gameState = fresh
        displayDiceFace = 1
        isDiceRolling = false
        boardCallout = null
        lastRollParticleSeq = 0
        lastRecordedWinSeq = 0
        particleEngine.clear()
        syncIfOnline(fresh)
    }

    fun performRoll() {
        if (isDiceRolling || isAnimatingMove || gameState.hasRolled || gameState.winner != 0) return
        if (mode == GamePlayMode.ONLINE) {
            val room = activeRoom ?: return
            if (room.player2Name.isBlank() || gameState.currentTurn != localPlayerNumber) return
        }
        if (mode == GamePlayMode.VS_COMPUTER && gameState.currentTurn != 1) return

        scope.launch {
            isDiceRolling = true
            diceRollCycle += 1
            particleEngine.emitDiceRollBurst(
                player = gameState.currentTurn,
                diceValue = 1,
                isInitialSpin = true
            )
            val finalRoll = Random.nextInt(1, 7)
            repeat(7) {
                displayDiceFace = Random.nextInt(1, 7)
                delay(55)
            }
            displayDiceFace = finalRoll
            isDiceRolling = false
            val next = LudoEngine.applyRoll(gameState, finalRoll, p1Label, p2Label)
            gameState = next
            syncIfOnline(next)
        }
    }

    fun performTokenMove(tokenIdx: Int) {
        if (isDiceRolling || isAnimatingMove || !gameState.hasRolled || gameState.winner != 0) return
        if (mode == GamePlayMode.ONLINE) {
            val room = activeRoom ?: return
            if (room.player2Name.isBlank() || gameState.currentTurn != localPlayerNumber) return
        }
        if (mode == GamePlayMode.VS_COMPUTER && gameState.currentTurn != 1) return

        val valid = LudoEngine.getValidTokenIndices(gameState)
        if (tokenIdx !in valid) return
        val next = LudoEngine.applyMove(gameState, tokenIdx, p1Label, p2Label)
        gameState = next
        syncIfOnline(next)
    }

    // Automated Computer Turn when mode == VS_COMPUTER and currentTurn == 2
    LaunchedEffect(mode, gameState.currentTurn, gameState.hasRolled, gameState.winner, gameState.moveSeq, isAnimatingMove) {
        if (mode == GamePlayMode.VS_COMPUTER && !isAnimatingMove && gameState.winner == 0 && gameState.currentTurn == 2) {
            if (!gameState.hasRolled) {
                delay(520)
                isDiceRolling = true
                diceRollCycle += 1
                particleEngine.emitDiceRollBurst(
                    player = 2,
                    diceValue = 1,
                    isInitialSpin = true
                )
                val aiRoll = Random.nextInt(1, 7)
                repeat(7) {
                    displayDiceFace = Random.nextInt(1, 7)
                    delay(55)
                }
                displayDiceFace = aiRoll
                isDiceRolling = false
                gameState = LudoEngine.applyRoll(gameState, aiRoll, p1Label, p2Label)
            } else {
                delay(580)
                val chosenIdx = LudoEngine.chooseAiTokenIndex(gameState)
                if (chosenIdx != null) {
                    gameState = LudoEngine.applyMove(gameState, chosenIdx, p1Label, p2Label)
                }
            }
        }
    }

    val validTokens = remember(gameState) { LudoEngine.getValidTokenIndices(gameState) }
    val onlineReady = mode != GamePlayMode.ONLINE || (activeRoom != null && activeRoom.player2Name.isNotBlank())
    val canHumanInteract = !isAnimatingMove && when (mode) {
        GamePlayMode.SAME_DEVICE -> gameState.winner == 0
        GamePlayMode.VS_COMPUTER -> gameState.winner == 0 && gameState.currentTurn == 1
        GamePlayMode.ONLINE -> gameState.winner == 0 && onlineReady && gameState.currentTurn == localPlayerNumber
    }

    // Compute move destination previews for valid tokens so players & spectators see exactly what moves do
    val movePreviews = remember(gameState, canHumanInteract, validTokens) {
        if (!canHumanInteract || !gameState.hasRolled || validTokens.isEmpty()) {
            emptyList()
        } else {
            val activePlayer = gameState.currentTurn
            val oppPlayer = if (activePlayer == 1) 2 else 1
            val myTokens = if (activePlayer == 1) gameState.p1Tokens else gameState.p2Tokens
            val oppTokens = if (activePlayer == 1) gameState.p2Tokens else gameState.p1Tokens
            validTokens.map { idx ->
                val curProg = myTokens[idx]
                val nextProg = if (curProg < 0) 0 else curProg + gameState.diceValue
                val startPos = LudoEngine.tokenBoardPosition(activePlayer, idx, curProg)
                val destPos = LudoEngine.tokenBoardPosition(activePlayer, idx, nextProg)
                val destGlobal = LudoEngine.toGlobalTrackIndex(activePlayer, nextProg)
                val willCapture = destGlobal != null &&
                    destGlobal !in LudoEngine.SAFE_GLOBAL_INDICES &&
                    oppTokens.any { LudoEngine.toGlobalTrackIndex(oppPlayer, it) == destGlobal }
                val willFinish = nextProg >= LudoEngine.FINISH_PROGRESS
                LudoMovePreview(
                    tokenIndex = idx,
                    startPos = startPos,
                    destPos = destPos,
                    willCapture = willCapture,
                    willFinish = willFinish
                )
            }
        }
    }

    // 30-second Turn Timer
    LaunchedEffect(mode, gameState.currentTurn, gameState.moveSeq, gameState.winner, onlineReady) {
        turnSecondsLeft = 30
        if (gameState.winner != 0) return@LaunchedEffect
        if (mode == GamePlayMode.ONLINE && !onlineReady) return@LaunchedEffect
        while (turnSecondsLeft > 0) {
            delay(1000L)
            turnSecondsLeft -= 1
        }
        val shouldAutoPass = when (mode) {
            GamePlayMode.SAME_DEVICE -> true
            GamePlayMode.VS_COMPUTER -> gameState.currentTurn == 1
            GamePlayMode.ONLINE -> gameState.currentTurn == localPlayerNumber
        }
        if (shouldAutoPass && gameState.winner == 0) {
            val nextTurn = if (gameState.currentTurn == 1) 2 else 1
            val nextLabel = if (nextTurn == 1) p1Label else p2Label
            val timedOut = gameState.copy(
                currentTurn = nextTurn,
                hasRolled = false,
                statusMessage = "Time's up! $nextLabel's turn",
                moveSeq = gameState.moveSeq + 1
            )
            gameState = timedOut
            syncIfOnline(timedOut)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "ludo_pulse")
    val glowPulse by pulseTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "token_glow"
    )
    val tokenBob by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(620, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "token_bob"
    )
    val diceTiltZ by animateFloatAsState(
        targetValue = if (isDiceRolling) 340f * (diceRollCycle.coerceAtLeast(1)) else 0f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 260f),
        label = "dice_tilt_z"
    )
    val diceTiltX by animateFloatAsState(
        targetValue = if (isDiceRolling) 24f else 0f,
        animationSpec = tween(140),
        label = "dice_tilt_x"
    )
    val diceScale by animateFloatAsState(
        targetValue = if (isDiceRolling) 1.18f else 1.0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 350f),
        label = "dice_scale"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GamesColors.BgDark)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        GamesTopBar(
            title = "Ludo 1v1",
            subtitle = when (mode) {
                GamePlayMode.SAME_DEVICE -> "Tournament Board • 2 Tokens Each"
                GamePlayMode.VS_COMPUTER -> "Offline AI Duel • Smart Bot"
                GamePlayMode.ONLINE -> activeRoom?.let { "Online Room #${it.code}" } ?: "Online 6-Digit Room"
            },
            onBack = {
                onLeaveOnlineRoom()
                onBack()
            },
            trailingAction = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LudoLeaderboardPillButton(
                        entries = leaderboard,
                        currentUserKey = currentUserKey,
                        onClick = { showLeaderboardSheet = true }
                    )
                    IconButton(
                        onClick = { resetMatch() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(GamesColors.CardDark)
                            .border(1.dp, GamesColors.Gold.copy(alpha = 0.35f), CircleShape)
                            .testTag("ludo_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Restart Ludo",
                            tint = GamesColors.GoldLight
                        )
                    }
                }
            }
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
        ) {
            val isWidePane = maxWidth >= 700.dp
            val availableWidth = maxWidth
            val availableHeight = maxHeight

            @Composable
            fun LudoBoardSection(boardSide: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
                Box(
                    modifier = modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(boardSide)
                            .shadow(18.dp, RoundedCornerShape(24.dp), ambientColor = GamesColors.Gold.copy(alpha = 0.28f))
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF3E261B), Color(0xFF23150F), Color(0xFF341E15))
                                )
                            )
                            .border(2.dp, GamesColors.GoldBorderBrush, RoundedCornerShape(24.dp))
                            .padding(8.dp)
                    ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .pointerInput(gameState, canHumanInteract, validTokens, isAnimatingMove) {
                                detectTapGestures { tapOffset ->
                                    if (!canHumanInteract || isAnimatingMove || !gameState.hasRolled || validTokens.isEmpty()) {
                                        return@detectTapGestures
                                    }
                                    val cell = size.width / 15f
                                    val myTokens = if (gameState.currentTurn == 1) {
                                        gameState.p1Tokens
                                    } else {
                                        gameState.p2Tokens
                                    }
                                    // Allow tapping either the valid pawn OR its glowing destination target square!
                                    val bestByPawn = validTokens.minByOrNull { idx ->
                                        val (bx, by) = LudoEngine.tokenBoardPosition(
                                            player = gameState.currentTurn,
                                            tokenIdx = idx,
                                            progress = myTokens[idx]
                                        )
                                        hypot(tapOffset.x - bx * cell, tapOffset.y - by * cell)
                                    }
                                    val bestByDest = movePreviews.minByOrNull { preview ->
                                        hypot(tapOffset.x - preview.destPos.first * cell, tapOffset.y - preview.destPos.second * cell)
                                    }
                                    val pawnDist = bestByPawn?.let { idx ->
                                        val (tx, ty) = LudoEngine.tokenBoardPosition(gameState.currentTurn, idx, myTokens[idx])
                                        hypot(tapOffset.x - tx * cell, tapOffset.y - ty * cell)
                                    } ?: Float.MAX_VALUE
                                    val destDist = bestByDest?.let { preview ->
                                        hypot(tapOffset.x - preview.destPos.first * cell, tapOffset.y - preview.destPos.second * cell)
                                    } ?: Float.MAX_VALUE

                                    when {
                                        pawnDist <= cell * 1.45f && bestByPawn != null -> performTokenMove(bestByPawn)
                                        destDist <= cell * 1.15f && bestByDest != null -> performTokenMove(bestByDest.tokenIndex)
                                    }
                                }
                            }
                            .testTag("ludo_board_canvas")
                    ) {
                        val cell = size.width / 15f

                        // Ivory & Walnut Luxury Board Backing
                        drawRect(color = Color(0xFF191A2B), size = size)

                        // Outer 52 track tiles (ivory parchment with 3D tile bevel & colored start tiles)
                        LudoEngine.OUTER_TRACK_COORDS.forEachIndexed { idx, (gx, gy) ->
                            val isP1Start = idx == LudoEngine.P1_START_OFFSET
                            val isP2Start = idx == LudoEngine.P2_START_OFFSET
                            val isSafe = idx in LudoEngine.SAFE_GLOBAL_INDICES
                            val tileFill = when {
                                isP1Start -> Color(0xFFD62839)
                                isP2Start -> Color(0xFF2563EB)
                                isSafe -> Color(0xFFF6E7B4)
                                else -> Color(0xFFF2ECE0)
                            }
                            val tx = gx * cell + 1f
                            val ty = gy * cell + 1f
                            val tw = cell - 2f
                            // Subtle dark tile bed
                            drawRoundRect(
                                color = Color(0xFF141422),
                                topLeft = Offset(tx, ty),
                                size = Size(tw, tw),
                                cornerRadius = CornerRadius(3f, 3f)
                            )
                            drawRoundRect(
                                color = tileFill,
                                topLeft = Offset(tx + 0.8f, ty + 0.8f),
                                size = Size(tw - 1.6f, tw - 1.6f),
                                cornerRadius = CornerRadius(3f, 3f)
                            )
                            // Top bevel highlight
                            drawLine(
                                color = Color.White.copy(alpha = 0.55f),
                                start = Offset(tx + 2f, ty + 2f),
                                end = Offset(tx + tw - 2f, ty + 2f),
                                strokeWidth = 1.2f
                            )
                            if (isSafe) {
                                drawStarGlyph(
                                    center = Offset((gx + 0.5f) * cell, (gy + 0.5f) * cell),
                                    radius = cell * 0.30f,
                                    color = if (isP1Start || isP2Start) Color.White else Color(0xFFB38114)
                                )
                            }
                            // Subtle travel direction arrow on P1 Start (right) and P2 Start (left)
                            if (isP1Start) {
                                drawDirectionArrow(
                                    center = Offset((gx + 0.5f) * cell, (gy + 0.5f) * cell),
                                    radius = cell * 0.25f,
                                    pointingRight = true,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            } else if (isP2Start) {
                                drawDirectionArrow(
                                    center = Offset((gx + 0.5f) * cell, (gy + 0.5f) * cell),
                                    radius = cell * 0.25f,
                                    pointingRight = false,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }

                        // P1 (Red) Home Stretch with subtle inlaid bevel
                        LudoEngine.P1_HOME_STRETCH_COORDS.forEach { (gx, gy) ->
                            val tx = gx * cell + 1f
                            val ty = gy * cell + 1f
                            val tw = cell - 2f
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(Color(0xFFE63946), Color(0xFFB51F2D))
                                ),
                                topLeft = Offset(tx, ty),
                                size = Size(tw, tw),
                                cornerRadius = CornerRadius(3f, 3f)
                            )
                            drawDirectionArrow(
                                center = Offset((gx + 0.5f) * cell, (gy + 0.5f) * cell),
                                radius = cell * 0.18f,
                                pointingRight = true,
                                color = Color.White.copy(alpha = 0.45f)
                            )
                        }

                        // P2 (Blue) Home Stretch with subtle inlaid bevel
                        LudoEngine.P2_HOME_STRETCH_COORDS.forEach { (gx, gy) ->
                            val tx = gx * cell + 1f
                            val ty = gy * cell + 1f
                            val tw = cell - 2f
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(Color(0xFF3A86FF), Color(0xFF1E56B8))
                                ),
                                topLeft = Offset(tx, ty),
                                size = Size(tw, tw),
                                cornerRadius = CornerRadius(3f, 3f)
                            )
                            drawDirectionArrow(
                                center = Offset((gx + 0.5f) * cell, (gy + 0.5f) * cell),
                                radius = cell * 0.18f,
                                pointingRight = false,
                                color = Color.White.copy(alpha = 0.45f)
                            )
                        }

                        // Decorative Top-Right & Bottom-Left VIP Corner Plaques (dark velvet & gold filigree)
                        listOf(
                            Offset(9f * cell + 2f, 2f),
                            Offset(2f, 9f * cell + 2f)
                        ).forEach { topLeft ->
                            val qSize = 6f * cell - 4f
                            drawRoundRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF20223A), Color(0xFF121322)),
                                    center = Offset(topLeft.x + qSize / 2f, topLeft.y + qSize / 2f),
                                    radius = qSize * 0.7f
                                ),
                                topLeft = topLeft,
                                size = Size(qSize, qSize),
                                cornerRadius = CornerRadius(14f, 14f)
                            )
                            drawRoundRect(
                                color = GamesColors.Gold.copy(alpha = 0.28f),
                                topLeft = topLeft,
                                size = Size(qSize, qSize),
                                cornerRadius = CornerRadius(14f, 14f),
                                style = Stroke(width = 1.6f)
                            )
                            // Ornamental center crest ring
                            val centerPt = Offset(topLeft.x + qSize / 2f, topLeft.y + qSize / 2f)
                            drawCircle(
                                color = GamesColors.Gold.copy(alpha = 0.18f),
                                radius = qSize * 0.24f,
                                center = centerPt,
                                style = Stroke(width = 2f)
                            )
                            drawStarGlyph(
                                center = centerPt,
                                radius = qSize * 0.12f,
                                color = GamesColors.Gold.copy(alpha = 0.25f)
                            )
                        }

                        // Player 1 Red Base (Top-Left 6x6)
                        drawLudoHomeBase(
                            topLeft = Offset(2f, 2f),
                            boxSize = 6f * cell - 4f,
                            cell = cell,
                            accentColor = Color(0xFFD62839),
                            deepColor = Color(0xFF931724),
                            spots = LudoEngine.P1_BASE_SPOTS
                        )

                        // Player 2 Blue Base (Bottom-Right 6x6)
                        drawLudoHomeBase(
                            topLeft = Offset(9f * cell + 2f, 9f * cell + 2f),
                            boxSize = 6f * cell - 4f,
                            cell = cell,
                            accentColor = Color(0xFF2563EB),
                            deepColor = Color(0xFF153D96),
                            spots = LudoEngine.P2_BASE_SPOTS
                        )

                        // Center 3x3 Faceted Origami Crown Finish Home
                        val cl = 6f * cell
                        val ct = 6f * cell
                        val cs = 3f * cell
                        val cxMid = 7.5f * cell
                        val cyMid = 7.5f * cell
                        // Left Red Finish Triangle
                        drawPath(
                            path = Path().apply {
                                moveTo(cl, ct)
                                lineTo(cxMid, cyMid)
                                lineTo(cl, ct + cs)
                                close()
                            },
                            color = Color(0xFFD62839)
                        )
                        // Right Blue Finish Triangle
                        drawPath(
                            path = Path().apply {
                                moveTo(cl + cs, ct)
                                lineTo(cxMid, cyMid)
                                lineTo(cl + cs, ct + cs)
                                close()
                            },
                            color = Color(0xFF2563EB)
                        )
                        // Top Gold-Slate Triangle
                        drawPath(
                            path = Path().apply {
                                moveTo(cl, ct)
                                lineTo(cl + cs, ct)
                                lineTo(cxMid, cyMid)
                                close()
                            },
                            color = Color(0xFFD4AF37)
                        )
                        // Bottom Gold-Slate Triangle
                        drawPath(
                            path = Path().apply {
                                moveTo(cl, ct + cs)
                                lineTo(cl + cs, ct + cs)
                                lineTo(cxMid, cyMid)
                                close()
                            },
                            color = Color(0xFF1C233B)
                        )
                        // Center Royal Gold Medallion
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.45f),
                            radius = cell * 0.72f,
                            center = Offset(cxMid, cyMid + 2f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(GamesColors.GoldLight, GamesColors.Gold, GamesColors.GoldDark),
                                center = Offset(cxMid - cell * 0.15f, cyMid - cell * 0.15f),
                                radius = cell * 0.9f
                            ),
                            radius = cell * 0.68f,
                            center = Offset(cxMid, cyMid)
                        )
                        drawStarGlyph(
                            center = Offset(cxMid, cyMid),
                            radius = cell * 0.42f,
                            color = Color(0xFF1B1408)
                        )

                        // Animated Hop Trail Glow Cells
                        trailCells.forEachIndexed { idx, (tx, ty) ->
                            val alpha = ((idx + 1).toFloat() / trailCells.size.coerceAtLeast(1)) * 0.36f
                            drawCircle(
                                color = trailColor.copy(alpha = alpha),
                                radius = cell * 0.34f,
                                center = Offset(tx * cell, ty * cell)
                            )
                        }

                        // Move Preview Trajectory Curves & Landing Targets for valid tokens
                        movePreviews.forEach { preview ->
                            val sx = preview.startPos.first * cell
                            val sy = preview.startPos.second * cell
                            val dx = preview.destPos.first * cell
                            val dy = preview.destPos.second * cell
                            val targetColor = when {
                                preview.willCapture -> GamesColors.Danger
                                preview.willFinish -> GamesColors.Success
                                else -> GamesColors.GoldLight
                            }
                            drawLine(
                                color = targetColor.copy(alpha = 0.75f),
                                start = Offset(sx, sy),
                                end = Offset(dx, dy),
                                strokeWidth = 2.6f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = targetColor.copy(alpha = 0.25f * glowPulse),
                                radius = cell * 0.46f * glowPulse,
                                center = Offset(dx, dy)
                            )
                            drawCircle(
                                color = targetColor,
                                radius = cell * 0.38f,
                                center = Offset(dx, dy),
                                style = Stroke(width = 2.8f)
                            )
                        }

                        // Landing Ripple Ring
                        rippleSpot?.let { (rx, ry) ->
                            val rAlpha = (1f - rippleFraction).coerceIn(0f, 1f)
                            drawCircle(
                                color = GamesColors.GoldLight.copy(alpha = rAlpha * 0.75f),
                                radius = cell * (0.35f + rippleFraction * 0.75f),
                                center = Offset(rx * cell, ry * cell),
                                style = Stroke(width = 3.5f * (1f - rippleFraction * 0.5f))
                            )
                        }

                        // Capture Shockwave Burst
                        captureBurstSpot?.let { (cx, cy) ->
                            val cAlpha = (1f - captureBurstFraction).coerceIn(0f, 1f)
                            drawCircle(
                                color = GamesColors.Danger.copy(alpha = cAlpha * 0.85f),
                                radius = cell * (0.4f + captureBurstFraction * 1.1f),
                                center = Offset(cx * cell, cy * cell),
                                style = Stroke(width = 4.5f)
                            )
                            drawStarGlyph(
                                center = Offset(cx * cell, cy * cell),
                                radius = cell * (0.3f + captureBurstFraction * 0.5f),
                                color = GamesColors.GoldLight.copy(alpha = cAlpha * 0.85f)
                            )
                        }

                        // Draw 3D Sculpted Pawns
                        fun drawPlayerPawns(
                            player: Int,
                            coords: List<Pair<Float, Float>>,
                            lifts: List<Float>,
                            tokensProgress: List<Int>,
                            mainColor: Color,
                            highlightColor: Color,
                            deepColor: Color
                        ) {
                            coords.forEachIndexed { idx, (rawX, rawY) ->
                                val progress = tokensProgress.getOrElse(idx) { -1 }
                                val sameCellOther = coords.indices.any { otherIdx ->
                                    otherIdx != idx &&
                                        tokensProgress.getOrElse(otherIdx) { -1 } == progress &&
                                        progress in 0 until LudoEngine.FINISH_PROGRESS
                                }
                                val shiftX = if (sameCellOther && !isAnimatingMove) {
                                    if (idx == 0) -0.18f else 0.18f
                                } else 0f

                                val isSelectable = canHumanInteract &&
                                    gameState.currentTurn == player &&
                                    gameState.hasRolled &&
                                    idx in validTokens

                                val hopLiftCells = lifts.getOrElse(idx) { 0f } + if (isSelectable) tokenBob else 0f
                                val baseCx = (rawX + shiftX) * cell
                                val baseCy = rawY * cell

                                draw3DLudoPawn(
                                    groundCenter = Offset(baseCx, baseCy),
                                    cell = cell,
                                    hopLiftCells = hopLiftCells,
                                    mainColor = mainColor,
                                    highlightColor = highlightColor,
                                    deepColor = deepColor,
                                    isSelectable = isSelectable,
                                    glowPulse = glowPulse
                                )
                            }
                        }

                        drawPlayerPawns(
                            player = 1,
                            coords = visualP1Coords,
                            lifts = visualP1Lift,
                            tokensProgress = gameState.p1Tokens,
                            mainColor = Color(0xFFE63946),
                            highlightColor = Color(0xFFFF858F),
                            deepColor = Color(0xFF8C1420)
                        )
                        drawPlayerPawns(
                            player = 2,
                            coords = visualP2Coords,
                            lifts = visualP2Lift,
                            tokensProgress = gameState.p2Tokens,
                            mainColor = Color(0xFF3A86FF),
                            highlightColor = Color(0xFF8CBAFF),
                            deepColor = Color(0xFF15459C)
                        )
                    }

                    // Dynamic Particle System Overlay (dice rolls, token captures, crown finishes)
                    LudoParticleOverlay(
                        engine = particleEngine,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("ludo_particle_overlay")
                    )

                    // Floating Spectator Callout Banner over board
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !boardCallout.isNullOrBlank(),
                        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.85f),
                        exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.9f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = GamesColors.BgDark.copy(alpha = 0.92f),
                            border = BorderStroke(1.4.dp, GamesColors.GoldLight),
                            shadowElevation = 10.dp
                        ) {
                            Text(
                                text = boardCallout.orEmpty(),
                                color = GamesColors.GoldLight,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
            }

            @Composable
            fun LudoMatchControlsAndHeader(
                boardModifier: Modifier = Modifier,
                boardSide: androidx.compose.ui.unit.Dp,
                showInlineLeaderboard: Boolean
            ) {
                GameModeSelectorRow(
                    selectedMode = mode,
                    onSelectMode = { nextMode ->
                        if (nextMode != mode) {
                            if (mode == GamePlayMode.ONLINE) onLeaveOnlineRoom()
                            joinedAsCreator = null
                            mode = nextMode
                            gameState = LudoGameState(statusMessage = "Red's turn — Roll the dice!")
                            displayDiceFace = 1
                            isDiceRolling = false
                            boardCallout = null
                            lastRecordedWinSeq = 0
                            lastRollParticleSeq = 0
                            particleEngine.clear()
                        }
                    }
                )

                // Online Lobby (collapsible once match is running)
                if (mode == GamePlayMode.ONLINE && (activeRoom == null || activeRoom.player2Name.isBlank())) {
                    OnlineRoomLobbyCard(
                        activeRoom = activeRoom,
                        localPlayerNumber = localPlayerNumber,
                        realtimeStatus = realtimeStatus,
                        isBusy = isRoomBusy,
                        errorMessage = roomError,
                        wallet = wallet,
                        selectedStakeCredits = selectedStakeCredits,
                        onSelectStakeCredits = { selectedStakeCredits = it },
                        inviteCreators = inviteCreators,
                        onOpenWallet = onOpenWallet,
                        onInviteCreator = onInviteCreator,
                        onCreateRoom = {
                            joinedAsCreator = true
                            val fresh = LudoGameState(statusMessage = "Match ready! Red rolls first")
                            gameState = fresh
                            onCreateOnlineRoom(LudoEngine.stateToMap(fresh), selectedStakeCredits)
                        },
                        onJoinRoom = { code ->
                            joinedAsCreator = false
                            onJoinOnlineRoom(code)
                        },
                        onLeaveRoom = {
                            joinedAsCreator = null
                            onLeaveOnlineRoom()
                        },
                        onDismissError = onDismissRoomError,
                        isOwnerAccount = isOwnerAccount
                    )
                }

                // Active Online Stake / Match Pot Banner
                if (mode == GamePlayMode.ONLINE && activeRoom != null && activeRoom.player2Name.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = (if (activeRoom.isStaked) GamesColors.Gold else GamesColors.Success).copy(alpha = 0.14f),
                        border = BorderStroke(
                            1.dp,
                            (if (activeRoom.isStaked) GamesColors.Gold else GamesColors.Success).copy(alpha = 0.42f)
                        )
                    ) {
                        Text(
                            text = if (activeRoom.isStaked) {
                                "Pot ${activeRoom.breakdown.totalPot} cr • Winner +${activeRoom.winnerPayoutCredits} cr • Fee ${activeRoom.adminFeeCredits} cr"
                            } else {
                                "FREE ONLINE MATCH • Room #${activeRoom.code}"
                            },
                            color = if (activeRoom.isStaked) GamesColors.GoldLight else GamesColors.Success,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Players & Score Pills + Live Dice Badge for spectators
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LudoPlayerPill(
                        name = p1Label,
                        tokenColor = GamesColors.PlayerRed,
                        finishedCount = gameState.p1Tokens.count { it >= LudoEngine.FINISH_PROGRESS },
                        isActive = gameState.currentTurn == 1 && gameState.winner == 0,
                        isWinner = gameState.winner == 1,
                        lastRolledDice = if (gameState.hasRolled && gameState.currentTurn == 1) gameState.diceValue else null,
                        modifier = Modifier.weight(1f)
                    )
                    LudoPlayerPill(
                        name = p2Label,
                        tokenColor = GamesColors.PlayerBlue,
                        finishedCount = gameState.p2Tokens.count { it >= LudoEngine.FINISH_PROGRESS },
                        isActive = gameState.currentTurn == 2 && gameState.winner == 0,
                        isWinner = gameState.winner == 2,
                        lastRolledDice = if (gameState.hasRolled && gameState.currentTurn == 2) gameState.diceValue else null,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (gameState.winner == 0 && onlineReady) {
                    TurnTimerBar(
                        secondsLeft = turnSecondsLeft,
                        maxSeconds = 30,
                        turnOwnerLabel = if (gameState.currentTurn == 1) p1Label else p2Label
                    )
                }

                LudoBoardSection(boardSide = boardSide, modifier = boardModifier)

                // Live Emoji Reactions Bar
                ArcadeReactionBar(
                    enabled = onlineReady,
                    latestReactionEmoji = gameState.reactionEmoji,
                    latestReactionBy = gameState.reactionBy,
                    onSendReaction = { emoji ->
                        val senderLabel = when (mode) {
                            GamePlayMode.ONLINE -> if (localPlayerNumber == 1) p1Label else p2Label
                            GamePlayMode.VS_COMPUTER -> playerName.ifBlank { "You" }
                            GamePlayMode.SAME_DEVICE -> if (gameState.currentTurn == 1) p1Label else p2Label
                        }
                        val updated = gameState.copy(
                            reactionEmoji = emoji,
                            reactionBy = senderLabel,
                            reactionSeq = gameState.reactionSeq + 1
                        )
                        gameState = updated
                        syncIfOnline(updated)
                    }
                )

                // Bottom Control Dock: 3D Tumbling Ivory-Gold Dice + Turn Status + Roll / Winner Card
                GamesGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                if (gameState.winner != 0) {
                    val winnerName = if (gameState.winner == 1) p1Label else p2Label
                    val stakedSummary = if (mode == GamePlayMode.ONLINE && activeRoom?.isStaked == true) {
                        "+${activeRoom.winnerPayoutCredits} cr to winner • ${activeRoom.adminFeeCredits} cr Admin fee"
                    } else {
                        "Both tokens reached the golden crown."
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = "Winner",
                                tint = GamesColors.GoldLight,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "$winnerName Wins!",
                                    color = GamesColors.GoldLight,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = stakedSummary,
                                    color = if (mode == GamePlayMode.ONLINE && activeRoom?.isStaked == true) GamesColors.Success else GamesColors.TextMuted,
                                    fontSize = 12.sp,
                                    fontWeight = if (mode == GamePlayMode.ONLINE && activeRoom?.isStaked == true) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        GoldGradientButton(
                            text = if (mode == GamePlayMode.ONLINE) "New Match" else "Rematch",
                            onClick = {
                                if (mode == GamePlayMode.ONLINE && activeRoom?.isStaked == true) {
                                    joinedAsCreator = null
                                    onLeaveOnlineRoom()
                                } else {
                                    resetMatch()
                                }
                            },
                            modifier = Modifier.width(136.dp),
                            testTag = "ludo_play_again_button"
                        )
                    }
                } else {
                    val rollEnabled = canHumanInteract && !gameState.hasRolled && !isDiceRolling
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 3D Sculpted Tumbling Dice
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .graphicsLayer {
                                    scaleX = diceScale
                                    scaleY = diceScale
                                    rotationZ = diceTiltZ
                                    rotationX = diceTiltX
                                    cameraDistance = 12f * density
                                }
                                .shadow(
                                    elevation = if (isDiceRolling) 16.dp else 8.dp,
                                    shape = RoundedCornerShape(16.dp),
                                    ambientColor = GamesColors.Gold.copy(alpha = 0.4f)
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFFFFFDF8), Color(0xFFF3E2B3), Color(0xFFD6B458))
                                    )
                                )
                                .border(1.6.dp, GamesColors.GoldLight, RoundedCornerShape(16.dp))
                                .clickable(enabled = rollEnabled) { performRoll() },
                            contentAlignment = Alignment.Center
                        ) {
                            DiceFaceCanvas(
                                value = displayDiceFace,
                                pipColor = if (displayDiceFace == 6) Color(0xFFB71C1C) else Color(0xFF18140C),
                                modifier = Modifier.size(48.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            val turnColor = if (gameState.currentTurn == 1) {
                                GamesColors.PlayerRedGlow
                            } else {
                                GamesColors.PlayerBlueGlow
                            }
                            Text(
                                text = if (!onlineReady) "Waiting for Opponent..." else gameState.statusMessage,
                                color = if (gameState.hasRolled && validTokens.isNotEmpty()) GamesColors.GoldLight else GamesColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val subHint = when {
                                !onlineReady && activeRoom != null -> "Share Room #${activeRoom.code} with a friend"
                                !onlineReady -> "Create or join a 6-digit room above"
                                isAnimatingMove -> "Moving token..."
                                mode == GamePlayMode.ONLINE && gameState.currentTurn != localPlayerNumber ->
                                    "Opponent's turn — syncing live..."
                                mode == GamePlayMode.VS_COMPUTER && gameState.currentTurn == 2 ->
                                    "Momi Bot is playing..."
                                gameState.hasRolled && validTokens.isNotEmpty() ->
                                    "Tap a glowing pawn or its dotted target"
                                else -> "Tap Roll or the dice (6 unlocks base)"
                            }
                            Text(
                                text = subHint,
                                color = turnColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        GoldGradientButton(
                            text = if (isDiceRolling) "..." else if (gameState.hasRolled) "Move" else "Roll",
                            onClick = { performRoll() },
                            enabled = rollEnabled,
                            icon = Icons.Filled.Casino,
                            modifier = Modifier.width(114.dp),
                            testTag = "ludo_roll_button"
                        )
                    }
                }
            }

                if (showInlineLeaderboard) {
                    LudoLeaderboardCard(
                        entries = leaderboard,
                        currentUserKey = currentUserKey,
                        onRefresh = onRefreshLeaderboard,
                        onOpenFullSheet = { showLeaderboardSheet = true },
                        maxVisibleRows = 5,
                        initiallyExpanded = true
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            if (isWidePane) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val leftSide = minOf(availableWidth * 0.56f, availableHeight * 0.62f).coerceAtLeast(280.dp)
                    Column(
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LudoMatchControlsAndHeader(
                            boardSide = leftSide,
                            showInlineLeaderboard = false
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LudoLeaderboardCard(
                            entries = leaderboard,
                            currentUserKey = currentUserKey,
                            onRefresh = onRefreshLeaderboard,
                            onOpenFullSheet = { showLeaderboardSheet = true },
                            maxVisibleRows = 12,
                            initiallyExpanded = true
                        )
                    }
                }
            } else {
                val mobileBoardSide = minOf(
                    availableWidth,
                    (availableHeight * 0.54f).coerceAtLeast(280.dp)
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LudoMatchControlsAndHeader(
                        boardSide = mobileBoardSide,
                        showInlineLeaderboard = true
                    )
                }
            }
        }
    }

    if (showLeaderboardSheet) {
        LudoLeaderboardSheet(
            entries = leaderboard,
            currentUserKey = currentUserKey,
            onRefresh = onRefreshLeaderboard,
            onDismiss = { showLeaderboardSheet = false }
        )
    }
}

private data class LudoMovePreview(
    val tokenIndex: Int,
    val startPos: Pair<Float, Float>,
    val destPos: Pair<Float, Float>,
    val willCapture: Boolean,
    val willFinish: Boolean
)

@Composable
private fun LudoPlayerPill(
    name: String,
    tokenColor: Color,
    finishedCount: Int,
    isActive: Boolean,
    isWinner: Boolean,
    lastRolledDice: Int? = null,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        isWinner || isActive -> GamesColors.Gold
        else -> Color.White.copy(alpha = 0.12f)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) GamesColors.CardGlassTop else GamesColors.CardDark,
        border = BorderStroke(if (isActive || isWinner) 1.4.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(tokenColor)
                    .border(1.5.dp, Color.White, CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = name,
                color = GamesColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (lastRolledDice != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    shape = CircleShape,
                    color = GamesColors.Gold.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, GamesColors.GoldLight)
                ) {
                    Text(
                        text = "$lastRolledDice",
                        color = GamesColors.GoldLight,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$finishedCount/2",
                color = GamesColors.GoldLight,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
private fun DiceFaceCanvas(
    value: Int,
    pipColor: Color = Color(0xFF14110A),
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val pipR = size.minDimension * 0.115f
        val left = size.width * 0.24f
        val midX = size.width * 0.50f
        val right = size.width * 0.76f
        val top = size.height * 0.24f
        val midY = size.height * 0.50f
        val bottom = size.height * 0.76f

        val pips = when (value.coerceIn(1, 6)) {
            1 -> listOf(midX to midY)
            2 -> listOf(left to top, right to bottom)
            3 -> listOf(left to top, midX to midY, right to bottom)
            4 -> listOf(left to top, right to top, left to bottom, right to bottom)
            5 -> listOf(left to top, right to top, midX to midY, left to bottom, right to bottom)
            else -> listOf(left to top, right to top, left to midY, right to midY, left to bottom, right to bottom)
        }
        pips.forEach { (px, py) ->
            // Recessed pip rim highlight
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = pipR * 1.08f,
                center = Offset(px, py + 1.4f)
            )
            drawCircle(
                color = pipColor,
                radius = pipR,
                center = Offset(px, py)
            )
        }
    }
}

private fun DrawScope.drawLudoHomeBase(
    topLeft: Offset,
    boxSize: Float,
    cell: Float,
    accentColor: Color,
    deepColor: Color,
    spots: List<Pair<Float, Float>>
) {
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(accentColor, deepColor),
            start = topLeft,
            end = Offset(topLeft.x + boxSize, topLeft.y + boxSize)
        ),
        topLeft = topLeft,
        size = Size(boxSize, boxSize),
        cornerRadius = CornerRadius(16f, 16f)
    )
    val innerMargin = cell * 0.72f
    val innerSize = boxSize - innerMargin * 2f
    drawRoundRect(
        color = Color(0xFFF6F1E6),
        topLeft = Offset(topLeft.x + innerMargin, topLeft.y + innerMargin),
        size = Size(innerSize, innerSize),
        cornerRadius = CornerRadius(14f, 14f)
    )
    drawRoundRect(
        color = deepColor.copy(alpha = 0.35f),
        topLeft = Offset(topLeft.x + innerMargin, topLeft.y + innerMargin),
        size = Size(innerSize, innerSize),
        cornerRadius = CornerRadius(14f, 14f),
        style = Stroke(width = 2.5f)
    )
    spots.forEach { (sx, sy) ->
        val center = Offset(sx * cell, sy * cell)
        drawCircle(
            color = deepColor.copy(alpha = 0.22f),
            radius = cell * 0.66f,
            center = Offset(center.x, center.y + 2f)
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.24f),
            radius = cell * 0.62f,
            center = center
        )
        drawCircle(
            color = accentColor,
            radius = cell * 0.62f,
            center = center,
            style = Stroke(width = 2.6f)
        )
    }
}

private fun DrawScope.draw3DLudoPawn(
    groundCenter: Offset,
    cell: Float,
    hopLiftCells: Float,
    mainColor: Color,
    highlightColor: Color,
    deepColor: Color,
    isSelectable: Boolean,
    glowPulse: Float
) {
    val liftPx = hopLiftCells * cell
    val pawnCenter = Offset(groundCenter.x, groundCenter.y - liftPx)
    val shadowScale = (1f - hopLiftCells * 0.28f).coerceIn(0.45f, 1f)
    val baseR = cell * 0.43f

    // 1. Ground selection aura ring
    if (isSelectable) {
        drawCircle(
            color = GamesColors.GoldLight.copy(alpha = 0.32f * glowPulse),
            radius = cell * 0.65f * glowPulse,
            center = groundCenter
        )
        drawCircle(
            color = GamesColors.GoldLight,
            radius = cell * 0.56f * glowPulse,
            center = groundCenter,
            style = Stroke(width = 3f)
        )
    }

    // 2. Ground cast shadow (detached during hop!)
    drawOval(
        color = Color.Black.copy(alpha = 0.38f * shadowScale),
        topLeft = Offset(groundCenter.x - baseR * 0.95f * shadowScale, groundCenter.y + baseR * 0.05f),
        size = Size(baseR * 1.9f * shadowScale, baseR * 0.85f * shadowScale)
    )

    // 3. Sculpted beveled pedestal base
    drawCircle(
        color = Color(0xFF14110C),
        radius = baseR,
        center = Offset(pawnCenter.x, pawnCenter.y + cell * 0.06f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFFFFF), Color(0xFFE7DFCF), deepColor),
            center = Offset(pawnCenter.x - baseR * 0.28f, pawnCenter.y - baseR * 0.2f),
            radius = baseR * 1.3f
        ),
        radius = baseR * 0.94f,
        center = pawnCenter
    )

    // 4. Tapered conical pawn body rising above base
    val coneTopY = pawnCenter.y - cell * 0.34f
    val conePath = Path().apply {
        moveTo(pawnCenter.x - baseR * 0.66f, pawnCenter.y + baseR * 0.14f)
        lineTo(pawnCenter.x - baseR * 0.28f, coneTopY)
        lineTo(pawnCenter.x + baseR * 0.28f, coneTopY)
        lineTo(pawnCenter.x + baseR * 0.66f, pawnCenter.y + baseR * 0.14f)
        close()
    }
    drawPath(
        path = conePath,
        brush = Brush.horizontalGradient(
            colors = listOf(deepColor, mainColor, highlightColor, deepColor),
            startX = pawnCenter.x - baseR * 0.66f,
            endX = pawnCenter.x + baseR * 0.66f
        )
    )

    // 5. Spherical pawn head crown + crisp specular dot
    val headCenter = Offset(pawnCenter.x, coneTopY - cell * 0.03f)
    val headR = baseR * 0.56f
    drawCircle(
        color = Color.White.copy(alpha = 0.9f),
        radius = headR + 1.5f,
        center = headCenter
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(highlightColor, mainColor, deepColor),
            center = Offset(headCenter.x - headR * 0.32f, headCenter.y - headR * 0.32f),
            radius = headR * 1.45f
        ),
        radius = headR,
        center = headCenter
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.75f),
        radius = headR * 0.26f,
        center = Offset(headCenter.x - headR * 0.3f, headCenter.y - headR * 0.3f)
    )
}

private fun DrawScope.drawStarGlyph(
    center: Offset,
    radius: Float,
    color: Color
) {
    val path = Path()
    val points = 5
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) radius else radius * 0.45f
        val angle = Math.toRadians((-90 + i * (180.0 / points)))
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}

private fun DrawScope.drawDirectionArrow(
    center: Offset,
    radius: Float,
    pointingRight: Boolean,
    color: Color
) {
    val dir = if (pointingRight) 1f else -1f
    val path = Path().apply {
        moveTo(center.x - dir * radius, center.y - radius * 0.45f)
        lineTo(center.x + dir * radius, center.y)
        lineTo(center.x - dir * radius, center.y + radius * 0.45f)
        lineTo(center.x - dir * radius * 0.45f, center.y)
        close()
    }
    drawPath(path = path, color = color)
}
