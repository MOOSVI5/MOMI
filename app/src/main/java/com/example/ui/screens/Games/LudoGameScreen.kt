package com.example.ui.screens.Games

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GamePlayMode
import com.example.data.model.GameRoom
import com.example.data.model.GameType
import com.example.data.model.LudoEngine
import com.example.data.model.LudoGameState
import com.example.data.model.UserProfile
import com.example.data.model.UserWallet
import com.example.data.supabase.SupabaseRealtimeStatus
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
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(GamePlayMode.SAME_DEVICE) }
    var joinedAsCreator by remember { mutableStateOf<Boolean?>(null) }
    var selectedStakeCredits by remember { mutableLongStateOf(0L) }
    var gameState by remember { mutableStateOf(LudoGameState()) }
    var isDiceRolling by remember { mutableStateOf(false) }
    var displayDiceFace by remember { mutableIntStateOf(1) }
    var turnSecondsLeft by remember { mutableIntStateOf(30) }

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
        syncIfOnline(fresh)
    }

    fun performRoll() {
        if (isDiceRolling || gameState.hasRolled || gameState.winner != 0) return
        if (mode == GamePlayMode.ONLINE) {
            val room = activeRoom ?: return
            if (room.player2Name.isBlank() || gameState.currentTurn != localPlayerNumber) return
        }
        if (mode == GamePlayMode.VS_COMPUTER && gameState.currentTurn != 1) return

        scope.launch {
            isDiceRolling = true
            val finalRoll = Random.nextInt(1, 7)
            repeat(6) {
                displayDiceFace = Random.nextInt(1, 7)
                delay(52)
            }
            displayDiceFace = finalRoll
            isDiceRolling = false
            val next = LudoEngine.applyRoll(gameState, finalRoll, p1Label, p2Label)
            gameState = next
            syncIfOnline(next)
        }
    }

    fun performTokenMove(tokenIdx: Int) {
        if (isDiceRolling || !gameState.hasRolled || gameState.winner != 0) return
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
    LaunchedEffect(mode, gameState.currentTurn, gameState.hasRolled, gameState.winner, gameState.moveSeq) {
        if (mode == GamePlayMode.VS_COMPUTER && gameState.winner == 0 && gameState.currentTurn == 2) {
            if (!gameState.hasRolled) {
                delay(550)
                isDiceRolling = true
                val aiRoll = Random.nextInt(1, 7)
                repeat(6) {
                    displayDiceFace = Random.nextInt(1, 7)
                    delay(52)
                }
                displayDiceFace = aiRoll
                isDiceRolling = false
                gameState = LudoEngine.applyRoll(gameState, aiRoll, p1Label, p2Label)
            } else {
                delay(620)
                val chosenIdx = LudoEngine.chooseAiTokenIndex(gameState)
                if (chosenIdx != null) {
                    gameState = LudoEngine.applyMove(gameState, chosenIdx, p1Label, p2Label)
                }
            }
        }
    }

    val validTokens = remember(gameState) { LudoEngine.getValidTokenIndices(gameState) }
    val onlineReady = mode != GamePlayMode.ONLINE || (activeRoom != null && activeRoom.player2Name.isNotBlank())
    val canHumanInteract = when (mode) {
        GamePlayMode.SAME_DEVICE -> gameState.winner == 0
        GamePlayMode.VS_COMPUTER -> gameState.winner == 0 && gameState.currentTurn == 1
        GamePlayMode.ONLINE -> gameState.winner == 0 && onlineReady && gameState.currentTurn == localPlayerNumber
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
        initialValue = 0.72f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "token_glow"
    )
    val diceTilt by animateFloatAsState(
        targetValue = if (isDiceRolling) 22f else 0f,
        animationSpec = tween(160),
        label = "dice_tilt"
    )
    val diceScale by animateFloatAsState(
        targetValue = if (isDiceRolling) 1.14f else 1.0f,
        animationSpec = tween(160),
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
                GamePlayMode.SAME_DEVICE -> "Same Device Duel • 2 Tokens Each"
                GamePlayMode.VS_COMPUTER -> "Offline AI Duel • Smart Bot"
                GamePlayMode.ONLINE -> activeRoom?.let { "Online Room #${it.code}" } ?: "Online 6-Digit Room"
            },
            onBack = {
                onLeaveOnlineRoom()
                onBack()
            },
            trailingAction = {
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
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    onDismissError = onDismissRoomError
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

            // Players & Score Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LudoPlayerPill(
                    name = p1Label,
                    tokenColor = GamesColors.PlayerRed,
                    finishedCount = gameState.p1Tokens.count { it >= LudoEngine.FINISH_PROGRESS },
                    isActive = gameState.currentTurn == 1 && gameState.winner == 0,
                    isWinner = gameState.winner == 1,
                    modifier = Modifier.weight(1f)
                )
                LudoPlayerPill(
                    name = p2Label,
                    tokenColor = GamesColors.PlayerBlue,
                    finishedCount = gameState.p2Tokens.count { it >= LudoEngine.FINISH_PROGRESS },
                    isActive = gameState.currentTurn == 2 && gameState.winner == 0,
                    isWinner = gameState.winner == 2,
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

            // Interactive 15x15 Ludo Board
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val boardSide = minOf(maxWidth, maxHeight)
                Box(
                    modifier = Modifier
                        .size(boardSide)
                        .clip(RoundedCornerShape(22.dp))
                        .background(GamesColors.CardDark)
                        .border(1.5.dp, GamesColors.GoldBorderBrush, RoundedCornerShape(22.dp))
                        .padding(6.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .pointerInput(gameState, canHumanInteract, validTokens) {
                                detectTapGestures { tapOffset ->
                                    if (!canHumanInteract || !gameState.hasRolled || validTokens.isEmpty()) {
                                        return@detectTapGestures
                                    }
                                    val cell = size.width / 15f
                                    val myTokens = if (gameState.currentTurn == 1) {
                                        gameState.p1Tokens
                                    } else {
                                        gameState.p2Tokens
                                    }
                                    val bestIdx = validTokens.minByOrNull { idx ->
                                        val (bx, by) = LudoEngine.tokenBoardPosition(
                                            player = gameState.currentTurn,
                                            tokenIdx = idx,
                                            progress = myTokens[idx]
                                        )
                                        hypot(tapOffset.x - bx * cell, tapOffset.y - by * cell)
                                    } ?: return@detectTapGestures

                                    val (tx, ty) = LudoEngine.tokenBoardPosition(
                                        player = gameState.currentTurn,
                                        tokenIdx = bestIdx,
                                        progress = myTokens[bestIdx]
                                    )
                                    val hitDist = hypot(tapOffset.x - tx * cell, tapOffset.y - ty * cell)
                                    if (hitDist <= cell * 1.45f) {
                                        performTokenMove(bestIdx)
                                    }
                                }
                            }
                            .testTag("ludo_board_canvas")
                    ) {
                        val cell = size.width / 15f

                        // Background dark board
                        drawRect(color = Color(0xFF161628), size = size)

                        // Outer 52 track cells
                        LudoEngine.OUTER_TRACK_COORDS.forEachIndexed { idx, (gx, gy) ->
                            val fillColor = when (idx) {
                                LudoEngine.P1_START_OFFSET -> GamesColors.PlayerRed.copy(alpha = 0.85f)
                                LudoEngine.P2_START_OFFSET -> GamesColors.PlayerBlue.copy(alpha = 0.85f)
                                in LudoEngine.SAFE_GLOBAL_INDICES -> GamesColors.Gold.copy(alpha = 0.25f)
                                else -> Color(0xFF23233B)
                            }
                            drawRect(
                                color = fillColor,
                                topLeft = Offset(gx * cell + 1f, gy * cell + 1f),
                                size = Size(cell - 2f, cell - 2f)
                            )
                            if (idx in LudoEngine.SAFE_GLOBAL_INDICES) {
                                drawStarGlyph(
                                    center = Offset((gx + 0.5f) * cell, (gy + 0.5f) * cell),
                                    radius = cell * 0.28f,
                                    color = GamesColors.GoldLight
                                )
                            }
                        }

                        // P1 (Red) Home Stretch
                        LudoEngine.P1_HOME_STRETCH_COORDS.forEach { (gx, gy) ->
                            drawRect(
                                color = GamesColors.PlayerRed.copy(alpha = 0.65f),
                                topLeft = Offset(gx * cell + 1f, gy * cell + 1f),
                                size = Size(cell - 2f, cell - 2f)
                            )
                        }

                        // P2 (Blue) Home Stretch
                        LudoEngine.P2_HOME_STRETCH_COORDS.forEach { (gx, gy) ->
                            drawRect(
                                color = GamesColors.PlayerBlue.copy(alpha = 0.65f),
                                topLeft = Offset(gx * cell + 1f, gy * cell + 1f),
                                size = Size(cell - 2f, cell - 2f)
                            )
                        }

                        // Inactive Top-Right & Bottom-Left VIP corner lounges (decorative)
                        drawRoundRect(
                            color = Color(0xFF121222),
                            topLeft = Offset(9f * cell + 3f, 3f),
                            size = Size(6f * cell - 6f, 6f * cell - 6f),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                        drawRoundRect(
                            color = GamesColors.Gold.copy(alpha = 0.16f),
                            topLeft = Offset(9f * cell + 3f, 3f),
                            size = Size(6f * cell - 6f, 6f * cell - 6f),
                            cornerRadius = CornerRadius(14f, 14f),
                            style = Stroke(width = 1.5f)
                        )
                        drawRoundRect(
                            color = Color(0xFF121222),
                            topLeft = Offset(3f, 9f * cell + 3f),
                            size = Size(6f * cell - 6f, 6f * cell - 6f),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                        drawRoundRect(
                            color = GamesColors.Gold.copy(alpha = 0.16f),
                            topLeft = Offset(3f, 9f * cell + 3f),
                            size = Size(6f * cell - 6f, 6f * cell - 6f),
                            cornerRadius = CornerRadius(14f, 14f),
                            style = Stroke(width = 1.5f)
                        )

                        // Player 1 Red Base (Top-Left 6x6)
                        drawRoundRect(
                            color = GamesColors.PlayerRed.copy(alpha = 0.85f),
                            topLeft = Offset(2f, 2f),
                            size = Size(6f * cell - 4f, 6f * cell - 4f),
                            cornerRadius = CornerRadius(16f, 16f)
                        )
                        drawRoundRect(
                            color = GamesColors.BgDark.copy(alpha = 0.90f),
                            topLeft = Offset(0.75f * cell, 0.75f * cell),
                            size = Size(4.5f * cell, 4.5f * cell),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                        LudoEngine.P1_BASE_SPOTS.forEach { (sx, sy) ->
                            drawCircle(
                                color = GamesColors.PlayerRed.copy(alpha = 0.35f),
                                radius = cell * 0.62f,
                                center = Offset(sx * cell, sy * cell)
                            )
                            drawCircle(
                                color = GamesColors.PlayerRed,
                                radius = cell * 0.62f,
                                center = Offset(sx * cell, sy * cell),
                                style = Stroke(width = 2.5f)
                            )
                        }

                        // Player 2 Blue Base (Bottom-Right 6x6)
                        drawRoundRect(
                            color = GamesColors.PlayerBlue.copy(alpha = 0.85f),
                            topLeft = Offset(9f * cell + 2f, 9f * cell + 2f),
                            size = Size(6f * cell - 4f, 6f * cell - 4f),
                            cornerRadius = CornerRadius(16f, 16f)
                        )
                        drawRoundRect(
                            color = GamesColors.BgDark.copy(alpha = 0.90f),
                            topLeft = Offset(9.75f * cell, 9.75f * cell),
                            size = Size(4.5f * cell, 4.5f * cell),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                        LudoEngine.P2_BASE_SPOTS.forEach { (sx, sy) ->
                            drawCircle(
                                color = GamesColors.PlayerBlue.copy(alpha = 0.35f),
                                radius = cell * 0.62f,
                                center = Offset(sx * cell, sy * cell)
                            )
                            drawCircle(
                                color = GamesColors.PlayerBlue,
                                radius = cell * 0.62f,
                                center = Offset(sx * cell, sy * cell),
                                style = Stroke(width = 2.5f)
                            )
                        }

                        // Center 3x3 Golden Finish Home
                        val centerLeft = 6f * cell
                        val centerTop = 6f * cell
                        val centerSize = 3f * cell
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(GamesColors.GoldLight, GamesColors.Gold, GamesColors.GoldDark),
                                center = Offset(7.5f * cell, 7.5f * cell),
                                radius = cell * 2.2f
                            ),
                            topLeft = Offset(centerLeft + 2f, centerTop + 2f),
                            size = Size(centerSize - 4f, centerSize - 4f),
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                        drawStarGlyph(
                            center = Offset(7.5f * cell, 7.5f * cell),
                            radius = cell * 0.62f,
                            color = Color(0xFF14110A)
                        )

                        // Draw Tokens (handle slight offset if two friendly tokens share same cell)
                        fun drawPlayerTokens(
                            player: Int,
                            tokens: List<Int>,
                            mainColor: Color,
                            glowColor: Color
                        ) {
                            tokens.forEachIndexed { idx, progress ->
                                val (rawX, rawY) = LudoEngine.tokenBoardPosition(player, idx, progress)
                                val sameCellOther = tokens.indices.any { otherIdx ->
                                    otherIdx != idx && tokens[otherIdx] == progress && progress in 0 until LudoEngine.FINISH_PROGRESS
                                }
                                val shiftX = if (sameCellOther) (if (idx == 0) -0.18f else 0.18f) else 0f
                                val cx = (rawX + shiftX) * cell
                                val cy = rawY * cell
                                val isSelectable = canHumanInteract &&
                                    gameState.currentTurn == player &&
                                    gameState.hasRolled &&
                                    idx in validTokens

                                if (isSelectable) {
                                    drawCircle(
                                        color = GamesColors.GoldLight.copy(alpha = 0.45f),
                                        radius = cell * 0.60f * glowPulse,
                                        center = Offset(cx, cy)
                                    )
                                    drawCircle(
                                        color = GamesColors.GoldLight,
                                        radius = cell * 0.56f * glowPulse,
                                        center = Offset(cx, cy),
                                        style = Stroke(width = 3f)
                                    )
                                }

                                val tokenR = cell * 0.42f
                                drawCircle(
                                    color = Color.Black.copy(alpha = 0.45f),
                                    radius = tokenR,
                                    center = Offset(cx + 2f, cy + 3f)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = tokenR,
                                    center = Offset(cx, cy)
                                )
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(glowColor, mainColor),
                                        center = Offset(cx - tokenR * 0.25f, cy - tokenR * 0.25f),
                                        radius = tokenR * 1.1f
                                    ),
                                    radius = tokenR * 0.80f,
                                    center = Offset(cx, cy)
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.45f),
                                    radius = tokenR * 0.22f,
                                    center = Offset(cx - tokenR * 0.25f, cy - tokenR * 0.25f)
                                )
                            }
                        }

                        drawPlayerTokens(1, gameState.p1Tokens, GamesColors.PlayerRed, GamesColors.PlayerRedGlow)
                        drawPlayerTokens(2, gameState.p2Tokens, GamesColors.PlayerBlue, GamesColors.PlayerBlueGlow)
                    }
                }
            }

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

            // Bottom Control Dock: Status + Animated Dice + Gold Roll / Winner Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Animated Dice Canvas
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .scale(diceScale)
                                .rotate(diceTilt)
                                .clip(RoundedCornerShape(16.dp))
                                .background(GamesColors.GoldGradientBrush)
                                .border(1.5.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            DiceFaceCanvas(
                                value = displayDiceFace,
                                modifier = Modifier.size(46.dp)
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
                                mode == GamePlayMode.ONLINE && gameState.currentTurn != localPlayerNumber ->
                                    "Opponent's turn — syncing live..."
                                mode == GamePlayMode.VS_COMPUTER && gameState.currentTurn == 2 ->
                                    "Momi Bot is thinking..."
                                gameState.hasRolled && validTokens.isNotEmpty() ->
                                    "Tap a glowing token on the board"
                                else -> "Roll 6 to exit base & earn a bonus turn"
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

                        val rollEnabled = canHumanInteract && !gameState.hasRolled && !isDiceRolling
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
        }
    }
}

@Composable
private fun LudoPlayerPill(
    name: String,
    tokenColor: Color,
    finishedCount: Int,
    isActive: Boolean,
    isWinner: Boolean,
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
private fun DiceFaceCanvas(value: Int, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val pipR = size.minDimension * 0.11f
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
            drawCircle(
                color = Color(0xFF14110A),
                radius = pipR,
                center = Offset(px, py)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStarGlyph(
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
