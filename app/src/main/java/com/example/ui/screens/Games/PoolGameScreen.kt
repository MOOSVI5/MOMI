package com.example.ui.screens.Games

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GamePlayMode
import com.example.data.model.GameRoom
import com.example.data.model.GameType
import com.example.data.model.PoolBall
import com.example.data.model.PoolEngine
import com.example.data.model.PoolGameState
import com.example.data.model.PoolGroup
import com.example.data.model.UserProfile
import com.example.data.model.UserWallet
import com.example.data.supabase.SupabaseRealtimeStatus
import kotlin.math.hypot
import kotlin.math.sqrt
import kotlinx.coroutines.delay

@Composable
fun PoolGameScreen(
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
    isOwnerAccount: Boolean = false,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(GamePlayMode.SAME_DEVICE) }
    var joinedAsCreator by remember { mutableStateOf<Boolean?>(null) }
    var selectedStakeCredits by remember { mutableLongStateOf(0L) }

    var gameState by remember { mutableStateOf(PoolGameState()) }
    var simBalls by remember { mutableStateOf(gameState.balls) }
    var isSimulating by remember { mutableStateOf(false) }
    var turnSecondsLeft by remember { mutableIntStateOf(30) }

    // Aim gesture state in logical table coordinates (0..TABLE_W, 0..TABLE_H)
    var isAiming by remember { mutableStateOf(false) }
    var aimDirX by remember { mutableFloatStateOf(0f) }
    var aimDirY by remember { mutableFloatStateOf(-1f) }
    var aimPower by remember { mutableFloatStateOf(0f) }

    // Animated visual effects during shots (cue strike flash, pocket sink burst, spectator banner)
    var strikeCueProgress by remember { mutableFloatStateOf(0f) }
    var activeStrikeCueBall by remember { mutableStateOf<Offset?>(null) }
    var strikeDir by remember { mutableStateOf(Offset(0f, -1f)) }
    var pocketFlashSpots by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var tableCallout by remember { mutableStateOf<String?>(null) }

    val textMeasurer = rememberTextMeasurer()
    val ballNumberLayouts = remember(textMeasurer) {
        (1..15).associateWith { num ->
            textMeasurer.measure(
                text = num.toString(),
                style = TextStyle(
                    color = Color(0xFF14110A),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            )
        }
    }

    val localPlayerNumber = when (mode) {
        GamePlayMode.ONLINE -> if (joinedAsCreator == false) 2 else 1
        else -> 1
    }

    val p1Label = when (mode) {
        GamePlayMode.SAME_DEVICE -> "Player 1"
        GamePlayMode.VS_COMPUTER -> playerName.ifBlank { "You" }
        GamePlayMode.ONLINE -> activeRoom?.player1Name?.ifBlank { "Player 1" } ?: "Player 1"
    }
    val p2Label = when (mode) {
        GamePlayMode.SAME_DEVICE -> "Player 2"
        GamePlayMode.VS_COMPUTER -> "Momi Bot"
        GamePlayMode.ONLINE -> activeRoom?.player2Name?.ifBlank { "Waiting P2" } ?: "Player 2"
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

    // Apply incoming Supabase updates in Online mode when not mid-simulation
    LaunchedEffect(activeRoom, mode, isSimulating) {
        if (mode == GamePlayMode.ONLINE && activeRoom != null && activeRoom.game == GameType.POOL && !isSimulating) {
            val remote = PoolEngine.stateFromMap(activeRoom.stateMap, activeRoom.turn)
            if (remote.shotSeq > gameState.shotSeq || remote.reactionSeq > gameState.reactionSeq || gameState.shotSeq == 0) {
                gameState = remote
                simBalls = remote.balls
            }
        }
    }

    fun syncIfOnline(nextState: PoolGameState) {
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
                PoolEngine.stateToMap(nextState),
                nextState.currentTurn,
                winnerLabel
            )
        }
    }

    fun resetRack() {
        isSimulating = false
        isAiming = false
        aimPower = 0f
        pocketFlashSpots = emptyList()
        tableCallout = null
        val fresh = PoolGameState(statusMessage = "Break shot! Drag from cue ball to aim")
        gameState = fresh
        simBalls = fresh.balls
        syncIfOnline(fresh)
    }

    fun launchCueShot(vx: Float, vy: Float) {
        if (isSimulating || gameState.winner != 0) return
        val cue = simBalls.firstOrNull { it.isCue && !it.potted }
        val mag = hypot(vx, vy).coerceAtLeast(0.01f)
        if (cue != null) {
            activeStrikeCueBall = Offset(cue.x, cue.y)
            strikeDir = Offset(vx / mag, vy / mag)
            strikeCueProgress = 1f
        }
        val shotBalls = simBalls.map { b ->
            if (b.isCue && !b.potted) b.copy(vx = vx, vy = vy) else b
        }
        simBalls = shotBalls
        isSimulating = true
    }

    // 60fps physics simulation loop while balls are in motion
    LaunchedEffect(isSimulating) {
        if (!isSimulating) return@LaunchedEffect
        val beforeSnapshot = gameState.copy(balls = simBalls)
        val pottedThisShot = mutableListOf<Int>()
        var firstHit: Int? = null
        var safetyFrames = 0

        // Quick cue forward strike glow decay
        while (safetyFrames < 900) {
            if (strikeCueProgress > 0f) {
                strikeCueProgress = (strikeCueProgress - 0.14f).coerceAtLeast(0f)
                if (strikeCueProgress == 0f) activeStrikeCueBall = null
            }
            simBalls = PoolEngine.stepPhysics(
                balls = simBalls,
                onFirstCueHit = { num ->
                    if (firstHit == null) firstHit = num
                },
                onPocketed = { num ->
                    if (num !in pottedThisShot) {
                        pottedThisShot.add(num)
                        val pocketedBall = simBalls.firstOrNull { it.number == num }
                        if (pocketedBall != null) {
                            pocketFlashSpots = (pocketFlashSpots + (pocketedBall.x to pocketedBall.y)).takeLast(4)
                        }
                    }
                }
            )
            safetyFrames++
            if (!PoolEngine.anyBallMoving(simBalls)) break
            delay(16L)
        }

        activeStrikeCueBall = null
        strikeCueProgress = 0f

        val settled = simBalls.map { it.copy(vx = 0f, vy = 0f) }
        val resolution = PoolEngine.evaluateShotOutcome(
            beforeState = beforeSnapshot,
            settledBalls = settled,
            pottedNumbers = pottedThisShot,
            firstHitBallNumber = firstHit,
            p1Label = p1Label,
            p2Label = p2Label
        )
        gameState = resolution.nextState
        simBalls = resolution.nextState.balls
        isSimulating = false
        syncIfOnline(resolution.nextState)

        tableCallout = when {
            resolution.nextState.winner != 0 -> "8-BALL VICTORY!"
            0 in pottedThisShot -> "SCRATCH FOUL! BALL IN HAND"
            resolution.nextState.ballInHand -> "FOUL! BALL IN HAND"
            beforeSnapshot.p1Group == PoolGroup.OPEN && resolution.nextState.p1Group != PoolGroup.OPEN ->
                "GROUPS CLAIMED!"
            pottedThisShot.any { it in 1..15 } -> "NICE POT! SHOOT AGAIN"
            else -> null
        }
        delay(550L)
        pocketFlashSpots = emptyList()
        if (tableCallout != null) {
            delay(750L)
            tableCallout = null
        }
    }

    // AI Bot shot when mode == VS_COMPUTER and currentTurn == 2
    LaunchedEffect(mode, gameState.currentTurn, gameState.winner, gameState.shotSeq, isSimulating) {
        if (mode == GamePlayMode.VS_COMPUTER &&
            !isSimulating &&
            gameState.winner == 0 &&
            gameState.currentTurn == 2
        ) {
            delay(750)
            if (gameState.ballInHand) {
                val respawned = PoolEngine.respawnCueBall(simBalls)
                simBalls = respawned
                gameState = gameState.copy(balls = respawned, ballInHand = false)
                delay(320)
            }
            val (aiVx, aiVy) = PoolEngine.computeBestAiShot(gameState.copy(balls = simBalls))
            launchCueShot(aiVx, aiVy)
        }
    }

    val onlineReady = mode != GamePlayMode.ONLINE || (activeRoom != null && activeRoom.player2Name.isNotBlank())
    val canHumanShoot = !isSimulating && gameState.winner == 0 && when (mode) {
        GamePlayMode.SAME_DEVICE -> true
        GamePlayMode.VS_COMPUTER -> gameState.currentTurn == 1
        GamePlayMode.ONLINE -> onlineReady && gameState.currentTurn == localPlayerNumber
    }

    // 30-second Turn Timer
    LaunchedEffect(mode, gameState.currentTurn, gameState.shotSeq, gameState.winner, onlineReady, isSimulating) {
        turnSecondsLeft = 30
        if (gameState.winner != 0 || isSimulating) return@LaunchedEffect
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
        if (shouldAutoPass && gameState.winner == 0 && !isSimulating) {
            val nextTurn = if (gameState.currentTurn == 1) 2 else 1
            val nextLabel = if (nextTurn == 1) p1Label else p2Label
            val timedOut = gameState.copy(
                currentTurn = nextTurn,
                ballInHand = false,
                statusMessage = "Time's up! $nextLabel's turn",
                shotSeq = gameState.shotSeq + 1
            )
            gameState = timedOut
            syncIfOnline(timedOut)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GamesColors.BgDark)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        GamesTopBar(
            title = "8 Ball Pool 1v1",
            subtitle = when (mode) {
                GamePlayMode.SAME_DEVICE -> "Pro Table • Solids vs Stripes"
                GamePlayMode.VS_COMPUTER -> "Offline vs Momi Bot"
                GamePlayMode.ONLINE -> activeRoom?.let { "Online Room #${it.code}" } ?: "Online 6-Digit Room"
            },
            onBack = {
                onLeaveOnlineRoom()
                onBack()
            },
            trailingAction = {
                IconButton(
                    onClick = { resetRack() },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(GamesColors.CardDark)
                        .border(1.dp, GamesColors.Gold.copy(alpha = 0.35f), CircleShape)
                        .testTag("pool_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Re-rack Pool Table",
                        tint = GamesColors.GoldLight
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            GameModeSelectorRow(
                selectedMode = mode,
                onSelectMode = { nextMode ->
                    if (nextMode != mode) {
                        if (mode == GamePlayMode.ONLINE) onLeaveOnlineRoom()
                        joinedAsCreator = null
                        mode = nextMode
                        resetRack()
                    }
                }
            )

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
                        val fresh = PoolGameState(statusMessage = "Break shot! Drag from cue ball to aim")
                        gameState = fresh
                        simBalls = fresh.balls
                        onCreateOnlineRoom(PoolEngine.stateToMap(fresh), selectedStakeCredits)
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
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Players + Assigned Groups Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PoolPlayerCard(
                    name = p1Label,
                    group = gameState.p1Group,
                    remaining = if (gameState.p1Group == PoolGroup.OPEN) 7 else PoolEngine.remainingGroupCount(simBalls, gameState.p1Group),
                    isActive = gameState.currentTurn == 1 && gameState.winner == 0,
                    isWinner = gameState.winner == 1,
                    modifier = Modifier.weight(1f)
                )
                PoolPlayerCard(
                    name = p2Label,
                    group = gameState.p2Group,
                    remaining = if (gameState.p2Group == PoolGroup.OPEN) 7 else PoolEngine.remainingGroupCount(simBalls, gameState.p2Group),
                    isActive = gameState.currentTurn == 2 && gameState.winner == 0,
                    isWinner = gameState.winner == 2,
                    modifier = Modifier.weight(1f)
                )
            }

            // Visual Rack Strip so spectators immediately see remaining Solids, 8-Ball, Stripes
            PoolBallRackStrip(balls = simBalls)

            if (gameState.winner == 0 && onlineReady && !isSimulating) {
                TurnTimerBar(
                    secondsLeft = turnSecondsLeft,
                    maxSeconds = 30,
                    turnOwnerLabel = if (gameState.currentTurn == 1) p1Label else p2Label
                )
            }

            // Pro Pool Table Canvas + Right Power Bar
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val maxTableW = maxWidth - 28.dp
                val maxTableH = maxHeight
                val ratio = PoolEngine.TABLE_W / PoolEngine.TABLE_H
                val tableH = minOf(maxTableH, maxTableW / ratio)
                val tableW = tableH * ratio

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = tableW, height = tableH)
                            .shadow(18.dp, RoundedCornerShape(24.dp), ambientColor = GamesColors.Gold.copy(alpha = 0.25f))
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.8.dp, GamesColors.GoldBorderBrush, RoundedCornerShape(24.dp))
                                .pointerInput(canHumanShoot, gameState.ballInHand, simBalls) {
                                    detectTapGestures { tapOffset ->
                                        if (!canHumanShoot || !gameState.ballInHand) return@detectTapGestures
                                        val tx = tapOffset.x * PoolEngine.TABLE_W / size.width
                                        val ty = tapOffset.y * PoolEngine.TABLE_H / size.height
                                        if (PoolEngine.canPlaceCueBallAt(simBalls, tx, ty)) {
                                            val updated = simBalls.map { b ->
                                                if (b.isCue) b.copy(x = tx, y = ty, vx = 0f, vy = 0f, potted = false)
                                                else b
                                            }
                                            simBalls = updated
                                            gameState = gameState.copy(
                                                balls = updated,
                                                statusMessage = "Cue placed! Drag from cue ball to shoot"
                                            )
                                        }
                                    }
                                }
                                .pointerInput(canHumanShoot, simBalls) {
                                    detectDragGestures(
                                        onDragStart = { startOffset ->
                                            if (!canHumanShoot) return@detectDragGestures
                                            val cue = simBalls.firstOrNull { it.isCue && !it.potted } ?: return@detectDragGestures
                                            val sx = startOffset.x * PoolEngine.TABLE_W / size.width
                                            val sy = startOffset.y * PoolEngine.TABLE_H / size.height
                                            if (hypot(sx - cue.x, sy - cue.y) <= 110f) {
                                                isAiming = true
                                                aimPower = 0f
                                            }
                                        },
                                        onDrag = { change, _ ->
                                            if (!isAiming) return@detectDragGestures
                                            change.consume()
                                            val cue = simBalls.firstOrNull { it.isCue && !it.potted } ?: return@detectDragGestures
                                            val px = change.position.x * PoolEngine.TABLE_W / size.width
                                            val py = change.position.y * PoolEngine.TABLE_H / size.height
                                            // Pull-back slingshot: aim goes opposite to pull vector
                                            val pullX = cue.x - px
                                            val pullY = cue.y - py
                                            val dist = hypot(pullX, pullY)
                                            if (dist > 6f) {
                                                aimDirX = pullX / dist
                                                aimDirY = pullY / dist
                                                aimPower = ((dist - 10f) / 170f).coerceIn(0f, 1f)
                                            } else {
                                                aimPower = 0f
                                            }
                                        },
                                        onDragEnd = {
                                            if (isAiming && aimPower >= 0.06f && canHumanShoot) {
                                                val speed = aimPower * PoolEngine.MAX_SHOT_SPEED
                                                launchCueShot(aimDirX * speed, aimDirY * speed)
                                            }
                                            isAiming = false
                                            aimPower = 0f
                                        },
                                        onDragCancel = {
                                            isAiming = false
                                            aimPower = 0f
                                        }
                                    )
                                }
                                .testTag("pool_table_canvas")
                        ) {
                            val sx = size.width / PoolEngine.TABLE_W
                            val sy = size.height / PoolEngine.TABLE_H

                            // 1. Rich Mahogany / Walnut Outer Rails
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color(0xFF4B2B1D), Color(0xFF2B170F), Color(0xFF1A0D08))
                                ),
                                size = size
                            )
                            // Subtle outer bevel highlight line on walnut frame
                            drawRoundRect(
                                color = Color(0xFF7D4B34).copy(alpha = 0.45f),
                                topLeft = Offset(3f, 3f),
                                size = Size(size.width - 6f, size.height - 6f),
                                cornerRadius = CornerRadius(22f, 22f),
                                style = Stroke(width = 2f)
                            )

                            // 2. Gold/Brass Corner Collars & Rail Diamond Sights
                            val cornerAccentSize = 40f * sx
                            listOf(
                                Offset(0f, 0f),
                                Offset(size.width - cornerAccentSize, 0f),
                                Offset(0f, size.height - cornerAccentSize),
                                Offset(size.width - cornerAccentSize, size.height - cornerAccentSize)
                            ).forEach { topLeft ->
                                drawRoundRect(
                                    brush = GamesColors.GoldGradientBrush,
                                    topLeft = topLeft,
                                    size = Size(cornerAccentSize, cornerAccentSize),
                                    cornerRadius = CornerRadius(14f, 14f),
                                    alpha = 0.62f
                                )
                            }

                            // Diamond rail sights (3 per short rail, 6 per long rail)
                            val railMidTop = PoolEngine.CUSHION * 0.5f * sy
                            val railMidBot = (PoolEngine.TABLE_H - PoolEngine.CUSHION * 0.5f) * sy
                            val railMidLeft = PoolEngine.CUSHION * 0.5f * sx
                            val railMidRight = (PoolEngine.TABLE_W - PoolEngine.CUSHION * 0.5f) * sx
                            listOf(0.28f, 0.5f, 0.72f).forEach { frac ->
                                val dx = PoolEngine.TABLE_W * frac * sx
                                drawDiamondSight(Offset(dx, railMidTop), 4.2f * sx)
                                drawDiamondSight(Offset(dx, railMidBot), 4.2f * sx)
                            }
                            listOf(0.18f, 0.30f, 0.41f, 0.59f, 0.70f, 0.82f).forEach { frac ->
                                val dy = PoolEngine.TABLE_H * frac * sy
                                drawDiamondSight(Offset(railMidLeft, dy), 4.2f * sx)
                                drawDiamondSight(Offset(railMidRight, dy), 4.2f * sx)
                            }

                            // 3. Tournament Simonis Emerald Felt Surface
                            val cushionPxX = PoolEngine.CUSHION * sx
                            val cushionPxY = PoolEngine.CUSHION * sy
                            val feltLeft = cushionPxX
                            val feltTop = cushionPxY
                            val feltW = size.width - cushionPxX * 2f
                            val feltH = size.height - cushionPxY * 2f

                            drawRoundRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF137950), GamesColors.FeltEmerald, GamesColors.FeltDeep),
                                    center = Offset(size.width / 2f, size.height * 0.44f),
                                    radius = size.height * 0.6f
                                ),
                                topLeft = Offset(feltLeft, feltTop),
                                size = Size(feltW, feltH),
                                cornerRadius = CornerRadius(14f, 14f)
                            )

                            // Felt inner cushion shadow rim for real depth
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.42f),
                                topLeft = Offset(feltLeft, feltTop),
                                size = Size(feltW, feltH),
                                cornerRadius = CornerRadius(14f, 14f),
                                style = Stroke(width = 7f * sx)
                            )
                            drawRoundRect(
                                color = Color(0xFF0B4930),
                                topLeft = Offset(feltLeft, feltTop),
                                size = Size(feltW, feltH),
                                cornerRadius = CornerRadius(14f, 14f),
                                style = Stroke(width = 2.5f * sx)
                            )

                            // 4. Crisp Baulk Line, Baulk D-Arc & Foot Spot
                            val headY = (PoolEngine.TABLE_H * 0.76f) * sy
                            drawLine(
                                color = Color.White.copy(alpha = 0.20f),
                                start = Offset(feltLeft + 10f, headY),
                                end = Offset(size.width - feltLeft - 10f, headY),
                                strokeWidth = 2f
                            )
                            val arcRadius = 72f * sx
                            drawArc(
                                color = Color.White.copy(alpha = 0.18f),
                                startAngle = 0f,
                                sweepAngle = 180f,
                                useCenter = false,
                                topLeft = Offset(size.width / 2f - arcRadius, headY - arcRadius),
                                size = Size(arcRadius * 2f, arcRadius * 2f),
                                style = Stroke(width = 2f)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.35f),
                                radius = 4.5f * sx,
                                center = Offset((PoolEngine.TABLE_W / 2f) * sx, (PoolEngine.TABLE_H * 0.28f) * sy)
                            )

                            // 5. 6 Leather & Brass Drop Pockets
                            PoolEngine.POCKETS.forEach { (px, py) ->
                                val c = Offset(px * sx, py * sy)
                                val pr = PoolEngine.POCKET_RADIUS * sx
                                drawCircle(
                                    brush = GamesColors.GoldGradientBrush,
                                    radius = pr * 1.18f,
                                    center = c
                                )
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(Color(0xFF040407), Color(0xFF151521)),
                                        center = Offset(c.x, c.y + 2f),
                                        radius = pr
                                    ),
                                    radius = pr,
                                    center = c
                                )
                            }

                            // Pocket sink golden ripple bursts
                            pocketFlashSpots.forEach { (fx, fy) ->
                                drawCircle(
                                    color = GamesColors.GoldLight.copy(alpha = 0.55f),
                                    radius = PoolEngine.POCKET_RADIUS * 1.45f * sx,
                                    center = Offset(fx * sx, fy * sy),
                                    style = Stroke(width = 3.5f)
                                )
                            }

                            // 6. Raycast Ghost-Ball & Target Deflection Aim Guide + Luxury Cue Stick
                            val cue = simBalls.firstOrNull { it.isCue && !it.potted }
                            if (cue != null && gameState.ballInHand && canHumanShoot) {
                                drawCircle(
                                    color = GamesColors.GoldLight.copy(alpha = 0.85f),
                                    radius = PoolEngine.BALL_RADIUS * 1.85f * sx,
                                    center = Offset(cue.x * sx, cue.y * sy),
                                    style = Stroke(width = 3.2f)
                                )
                            }
                            if (isAiming && cue != null && aimPower > 0.02f) {
                                val hit = computeRaycastAimHit(
                                    cue = cue,
                                    dirX = aimDirX,
                                    dirY = aimDirY,
                                    balls = simBalls
                                )
                                val startPt = Offset(cue.x * sx, cue.y * sy)
                                val ghostPt = Offset(hit.ghostX * sx, hit.ghostY * sy)

                                // Crisp dashed cue trajectory line
                                drawLine(
                                    color = Color.White.copy(alpha = 0.86f),
                                    start = startPt,
                                    end = ghostPt,
                                    strokeWidth = 2.6f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f),
                                    cap = StrokeCap.Round
                                )
                                // Ghost ball impact circle
                                drawCircle(
                                    color = GamesColors.GoldLight.copy(alpha = 0.82f),
                                    radius = PoolEngine.BALL_RADIUS * sx,
                                    center = ghostPt,
                                    style = Stroke(width = 2.4f)
                                )
                                // Target ball deflection vector when aiming at an object ball!
                                if (hit.hitBall != null) {
                                    val tb = hit.hitBall
                                    val bx = tb.x * sx
                                    val by = tb.y * sy
                                    val tdx = tb.x - hit.ghostX
                                    val tdy = tb.y - hit.ghostY
                                    val tMag = hypot(tdx, tdy).coerceAtLeast(0.001f)
                                    val targetRayEnd = Offset(
                                        bx + (tdx / tMag) * 90f * sx,
                                        by + (tdy / tMag) * 90f * sy
                                    )
                                    drawLine(
                                        color = GamesColors.GoldLight,
                                        start = Offset(bx, by),
                                        end = targetRayEnd,
                                        strokeWidth = 3.2f,
                                        cap = StrokeCap.Round
                                    )
                                    drawCircle(
                                        color = GamesColors.GoldLight,
                                        radius = 4f * sx,
                                        center = targetRayEnd
                                    )
                                }

                                // Luxury Inlaid Cue Stick drawn behind cue ball
                                drawPoolCueStick(
                                    cueX = cue.x,
                                    cueY = cue.y,
                                    dirX = aimDirX,
                                    dirY = aimDirY,
                                    pullBackOffset = PoolEngine.BALL_RADIUS * 1.55f + aimPower * 96f,
                                    sx = sx,
                                    sy = sy
                                )
                            } else if (strikeCueProgress > 0f) {
                                activeStrikeCueBall?.let { sc ->
                                    // Animated forward strike lunge on release!
                                    drawPoolCueStick(
                                        cueX = sc.x,
                                        cueY = sc.y,
                                        dirX = strikeDir.x,
                                        dirY = strikeDir.y,
                                        pullBackOffset = PoolEngine.BALL_RADIUS * (1.1f + strikeCueProgress * 2.2f),
                                        sx = sx,
                                        sy = sy
                                    )
                                }
                            }

                            // 7. True 3D Numbered Pool Balls (clipped stripes + radial sphere lighting + real numbers)
                            simBalls.forEach { ball ->
                                if (ball.potted) return@forEach
                                val cx = ball.x * sx
                                val cy = ball.y * sy
                                val r = PoolEngine.BALL_RADIUS * sx
                                val baseColor = poolBallColor(ball.number)

                                // Table felt cast shadow
                                drawCircle(
                                    color = Color.Black.copy(alpha = 0.44f),
                                    radius = r * 1.03f,
                                    center = Offset(cx + 3f * sx, cy + 4f * sy)
                                )

                                if (ball.isStripe) {
                                    // Ivory ball with clipped horizontal colored band
                                    val ballClip = Path().apply {
                                        addOval(Rect(cx - r, cy - r, cx + r, cy + r))
                                    }
                                    clipPath(ballClip) {
                                        drawCircle(color = Color(0xFFFDFBF4), radius = r, center = Offset(cx, cy))
                                        drawRect(
                                            color = baseColor,
                                            topLeft = Offset(cx - r * 1.05f, cy - r * 0.54f),
                                            size = Size(r * 2.1f, r * 1.08f)
                                        )
                                        // Sphere shading gradient overlay
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    Color.White.copy(alpha = 0.25f),
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = 0.36f)
                                                ),
                                                center = Offset(cx - r * 0.32f, cy - r * 0.32f),
                                                radius = r * 1.45f
                                            ),
                                            radius = r,
                                            center = Offset(cx, cy)
                                        )
                                    }
                                } else {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                lightenPoolColor(baseColor, 0.35f),
                                                baseColor,
                                                darkenPoolColor(baseColor, 0.45f)
                                            ),
                                            center = Offset(cx - r * 0.32f, cy - r * 0.32f),
                                            radius = r * 1.38f
                                        ),
                                        radius = r,
                                        center = Offset(cx, cy)
                                    )
                                }

                                // Ivory number disc + Crisp number digit (1..15)
                                if (!ball.isCue) {
                                    drawCircle(
                                        color = Color(0xFFFDFBF4),
                                        radius = r * 0.49f,
                                        center = Offset(cx, cy)
                                    )
                                    val layout = ballNumberLayouts[ball.number]
                                    if (layout != null) {
                                        drawText(
                                            textLayoutResult = layout,
                                            topLeft = Offset(
                                                cx - layout.size.width / 2f,
                                                cy - layout.size.height / 2f
                                            )
                                        )
                                    }
                                }

                                // Specular studio lamp reflection dot
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.58f),
                                    radius = r * 0.21f,
                                    center = Offset(cx - r * 0.35f, cy - r * 0.35f)
                                )
                            }
                        }

                        // Floating Spectator Shot Callout Badge over Table
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !tableCallout.isNullOrBlank(),
                            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.85f),
                            exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.9f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = GamesColors.BgDark.copy(alpha = 0.92f),
                                border = BorderStroke(1.4.dp, GamesColors.GoldLight),
                                shadowElevation = 10.dp
                            ) {
                                Text(
                                    text = tableCallout.orEmpty(),
                                    color = GamesColors.GoldLight,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Power Bar Meter on right side of table
                    Column(
                        modifier = Modifier
                            .width(18.dp)
                            .height(tableH * 0.72f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "PWR",
                            color = GamesColors.GoldLight,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .width(14.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(GamesColors.CardDark)
                                .border(1.dp, GamesColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            val activeFraction = aimPower.coerceIn(0f, 1f)
                            if (activeFraction > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(activeFraction)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    GamesColors.Danger,
                                                    GamesColors.GoldLight,
                                                    GamesColors.Success
                                                )
                                            )
                                        )
                                )
                            }
                        }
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

            // Bottom Status / Winner Dock
            GamesGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (gameState.winner != 0) {
                    val winnerName = if (gameState.winner == 1) p1Label else p2Label
                    val stakedSummary = if (mode == GamePlayMode.ONLINE && activeRoom?.isStaked == true) {
                        "+${activeRoom.winnerPayoutCredits} cr to winner • ${activeRoom.adminFeeCredits} cr Admin fee"
                    } else {
                        gameState.statusMessage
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
                                contentDescription = "Pool Winner",
                                tint = GamesColors.GoldLight,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "$winnerName Wins!",
                                    color = GamesColors.GoldLight,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = stakedSummary,
                                    color = if (mode == GamePlayMode.ONLINE && activeRoom?.isStaked == true) GamesColors.Success else GamesColors.TextMuted,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (mode == GamePlayMode.ONLINE && activeRoom?.isStaked == true) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        GoldGradientButton(
                            text = if (mode == GamePlayMode.ONLINE && activeRoom?.isStaked == true) "New Match" else "Rematch",
                            onClick = {
                                if (mode == GamePlayMode.ONLINE && activeRoom?.isStaked == true) {
                                    joinedAsCreator = null
                                    onLeaveOnlineRoom()
                                } else {
                                    resetRack()
                                }
                            },
                            modifier = Modifier.width(124.dp),
                            testTag = "pool_play_again_button"
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isSimulating -> "Shot in motion..."
                                    !onlineReady && activeRoom != null -> "Waiting for P2 (Code: ${activeRoom.code})"
                                    !onlineReady -> "Create or join an Online Room above"
                                    else -> gameState.statusMessage
                                },
                                color = if (gameState.ballInHand) GamesColors.GoldLight else GamesColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    isAiming -> "Power ${(aimPower * 100).toInt()}% — Release to shoot"
                                    gameState.ballInHand && canHumanShoot ->
                                        "Tap table to move cue ball, then drag from cue ball to shoot"
                                    canHumanShoot -> "Drag back from cue ball to aim & release to shoot"
                                    mode == GamePlayMode.VS_COMPUTER -> "Momi Bot is lining up a shot..."
                                    else -> "Opponent's turn — syncing live"
                                },
                                color = GamesColors.Gold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PoolBallRackStrip(balls: List<PoolBall>) {
    val byNum = remember(balls) { balls.associateBy { it.number } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GamesColors.CardDark.copy(alpha = 0.72f))
            .border(1.dp, GamesColors.Gold.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        (1..15).forEach { num ->
            val potted = byNum[num]?.potted == true
            val col = poolBallColor(num)
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(
                        if (potted) Color.White.copy(alpha = 0.08f)
                        else col
                    )
                    .border(
                        width = if (num == 8 && !potted) 1.4.dp else 0.8.dp,
                        color = if (potted) Color.White.copy(alpha = 0.14f)
                        else if (num > 8) Color.White
                        else GamesColors.Gold.copy(alpha = 0.55f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!potted && num > 8) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                } else if (!potted && num == 8) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(GamesColors.GoldLight)
                    )
                }
            }
        }
    }
}

private data class PoolAimHit(
    val ghostX: Float,
    val ghostY: Float,
    val hitBall: PoolBall?
)

private fun computeRaycastAimHit(
    cue: PoolBall,
    dirX: Float,
    dirY: Float,
    balls: List<PoolBall>
): PoolAimHit {
    val minX = PoolEngine.CUSHION + PoolEngine.BALL_RADIUS
    val maxX = PoolEngine.TABLE_W - PoolEngine.CUSHION - PoolEngine.BALL_RADIUS
    val minY = PoolEngine.CUSHION + PoolEngine.BALL_RADIUS
    val maxY = PoolEngine.TABLE_H - PoolEngine.CUSHION - PoolEngine.BALL_RADIUS

    var bestT = 560f
    if (dirX > 0.0001f) bestT = minOf(bestT, (maxX - cue.x) / dirX)
    if (dirX < -0.0001f) bestT = minOf(bestT, (minX - cue.x) / dirX)
    if (dirY > 0.0001f) bestT = minOf(bestT, (maxY - cue.y) / dirY)
    if (dirY < -0.0001f) bestT = minOf(bestT, (minY - cue.y) / dirY)
    bestT = bestT.coerceAtLeast(1f)

    val hitRadius = PoolEngine.BALL_RADIUS * 2f
    var hitBall: PoolBall? = null

    for (b in balls) {
        if (b.potted || b.isCue) continue
        val ocX = cue.x - b.x
        val ocY = cue.y - b.y
        val proj = ocX * dirX + ocY * dirY
        val c = ocX * ocX + ocY * ocY - hitRadius * hitRadius
        val disc = proj * proj - c
        if (disc >= 0f) {
            val t = -proj - sqrt(disc)
            if (t > 0.5f && t < bestT) {
                bestT = t
                hitBall = b
            }
        }
    }

    return PoolAimHit(
        ghostX = (cue.x + dirX * bestT).coerceIn(minX, maxX),
        ghostY = (cue.y + dirY * bestT).coerceIn(minY, maxY),
        hitBall = hitBall
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDiamondSight(
    center: Offset,
    radius: Float
) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius * 0.72f, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius * 0.72f, center.y)
        close()
    }
    drawPath(path = path, brush = GamesColors.GoldGradientBrush)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPoolCueStick(
    cueX: Float,
    cueY: Float,
    dirX: Float,
    dirY: Float,
    pullBackOffset: Float,
    sx: Float,
    sy: Float
) {
    val stickLen = 225f
    val tipX = (cueX - dirX * pullBackOffset) * sx
    val tipY = (cueY - dirY * pullBackOffset) * sy
    val ferruleX = (cueX - dirX * (pullBackOffset + 8f)) * sx
    val ferruleY = (cueY - dirY * (pullBackOffset + 8f)) * sy
    val midX = (cueX - dirX * (pullBackOffset + stickLen * 0.55f)) * sx
    val midY = (cueY - dirY * (pullBackOffset + stickLen * 0.55f)) * sy
    val buttX = (cueX - dirX * (pullBackOffset + stickLen)) * sx
    val buttY = (cueY - dirY * (pullBackOffset + stickLen)) * sy

    // Cue drop shadow on felt
    drawLine(
        color = Color.Black.copy(alpha = 0.35f),
        start = Offset(tipX + 3f * sx, tipY + 5f * sy),
        end = Offset(buttX + 4f * sx, buttY + 6f * sy),
        strokeWidth = 9.5f * sx,
        cap = StrokeCap.Round
    )
    // Ebony inlaid butt
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF422719), Color(0xFF190E09)),
            start = Offset(midX, midY),
            end = Offset(buttX, buttY)
        ),
        start = Offset(midX, midY),
        end = Offset(buttX, buttY),
        strokeWidth = 10.5f * sx,
        cap = StrokeCap.Round
    )
    // Gold joint collar ring
    drawCircle(
        color = GamesColors.GoldLight,
        radius = 5.4f * sx,
        center = Offset(midX, midY)
    )
    // Maple shaft
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFF6E7CE), Color(0xFFD6AC73)),
            start = Offset(ferruleX, ferruleY),
            end = Offset(midX, midY)
        ),
        start = Offset(ferruleX, ferruleY),
        end = Offset(midX, midY),
        strokeWidth = 7f * sx,
        cap = StrokeCap.Round
    )
    // Ivory ferrule + chalked blue tip
    drawLine(
        color = Color(0xFFFAF7F0),
        start = Offset(tipX, tipY),
        end = Offset(ferruleX, ferruleY),
        strokeWidth = 6.5f * sx,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color(0xFF289DF4),
        radius = 3.6f * sx,
        center = Offset(tipX, tipY)
    )
}

@Composable
private fun PoolPlayerCard(
    name: String,
    group: PoolGroup,
    remaining: Int,
    isActive: Boolean,
    isWinner: Boolean,
    modifier: Modifier = Modifier
) {
    val groupLabel = when (group) {
        PoolGroup.OPEN -> "Open"
        PoolGroup.SOLIDS -> "Solids ($remaining)"
        PoolGroup.STRIPES -> "Stripes ($remaining)"
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) GamesColors.CardGlassTop else GamesColors.CardDark,
        border = BorderStroke(
            width = if (isActive || isWinner) 1.4.dp else 1.dp,
            color = if (isActive || isWinner) GamesColors.Gold else Color.White.copy(alpha = 0.12f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = name,
                color = GamesColors.TextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = groupLabel,
                color = GamesColors.GoldLight,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun poolBallColor(number: Int): Color = when (number) {
    0 -> Color(0xFFFDFBF6)
    1, 9 -> Color(0xFFF4B400)   // Yellow
    2, 10 -> Color(0xFF2563EB)  // Blue
    3, 11 -> Color(0xFFE63946)  // Red
    4, 12 -> Color(0xFF7B2CBF)  // Purple
    5, 13 -> Color(0xFFF77F00)  // Orange
    6, 14 -> Color(0xFF2A9D8F)  // Teal/Green
    7, 15 -> Color(0xFF8B1E3F)  // Burgundy
    8 -> Color(0xFF14141C)      // 8-Ball Black
    else -> Color(0xFFD4AF37)
}

private fun lightenPoolColor(color: Color, factor: Float): Color = Color(
    red = (color.red + (1f - color.red) * factor).coerceIn(0f, 1f),
    green = (color.green + (1f - color.green) * factor).coerceIn(0f, 1f),
    blue = (color.blue + (1f - color.blue) * factor).coerceIn(0f, 1f),
    alpha = color.alpha
)

private fun darkenPoolColor(color: Color, factor: Float): Color = Color(
    red = (color.red * (1f - factor)).coerceIn(0f, 1f),
    green = (color.green * (1f - factor)).coerceIn(0f, 1f),
    blue = (color.blue * (1f - factor)).coerceIn(0f, 1f),
    alpha = color.alpha
)
