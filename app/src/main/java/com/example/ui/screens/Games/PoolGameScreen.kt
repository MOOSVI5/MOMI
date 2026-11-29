package com.example.ui.screens.Games

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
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
import com.example.data.model.PoolBall
import com.example.data.model.PoolEngine
import com.example.data.model.PoolGameState
import com.example.data.model.PoolGroup
import com.example.data.model.UserProfile
import com.example.data.model.UserWallet
import com.example.data.supabase.SupabaseRealtimeStatus
import kotlin.math.hypot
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
        val fresh = PoolGameState(statusMessage = "Break shot! Drag from cue ball to aim")
        gameState = fresh
        simBalls = fresh.balls
        syncIfOnline(fresh)
    }

    fun launchCueShot(vx: Float, vy: Float) {
        if (isSimulating || gameState.winner != 0) return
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

        while (safetyFrames < 900) {
            simBalls = PoolEngine.stepPhysics(
                balls = simBalls,
                onFirstCueHit = { num ->
                    if (firstHit == null) firstHit = num
                },
                onPocketed = { num ->
                    if (num !in pottedThisShot) pottedThisShot.add(num)
                }
            )
            safetyFrames++
            if (!PoolEngine.anyBallMoving(simBalls)) break
            delay(16L)
        }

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
                GamePlayMode.SAME_DEVICE -> "Same Device • Solids vs Stripes"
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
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

            if (gameState.winner == 0 && onlineReady && !isSimulating) {
                TurnTimerBar(
                    secondsLeft = turnSecondsLeft,
                    maxSeconds = 30,
                    turnOwnerLabel = if (gameState.currentTurn == 1) p1Label else p2Label
                )
            }

            // Pool Table Canvas + Right Power Bar
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val maxTableW = maxWidth - 26.dp
                val maxTableH = maxHeight
                val ratio = PoolEngine.TABLE_W / PoolEngine.TABLE_H
                val tableH = minOf(maxTableH, maxTableW / ratio)
                val tableW = tableH * ratio

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Pool Table Surface
                    Canvas(
                        modifier = Modifier
                            .size(width = tableW, height = tableH)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.5.dp, GamesColors.GoldBorderBrush, RoundedCornerShape(22.dp))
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
                                        if (hypot(sx - cue.x, sy - cue.y) <= 105f) {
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

                        // Dark walnut wood rails
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF3A2218), GamesColors.RailWood, Color(0xFF1E110C))
                            ),
                            size = size
                        )

                        // Gold corner bracket accents
                        val cornerAccentSize = 36f * sx
                        val cornerAccents = listOf(
                            Offset(0f, 0f),
                            Offset(size.width - cornerAccentSize, 0f),
                            Offset(0f, size.height - cornerAccentSize),
                            Offset(size.width - cornerAccentSize, size.height - cornerAccentSize)
                        )
                        cornerAccents.forEach { topLeft ->
                            drawRoundRect(
                                color = GamesColors.Gold.copy(alpha = 0.45f),
                                topLeft = topLeft,
                                size = Size(cornerAccentSize, cornerAccentSize),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }

                        // Emerald green felt surface
                        val cushionPxX = PoolEngine.CUSHION * sx
                        val cushionPxY = PoolEngine.CUSHION * sy
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(GamesColors.FeltEmerald, GamesColors.FeltDeep),
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.height * 0.55f
                            ),
                            topLeft = Offset(cushionPxX, cushionPxY),
                            size = Size(size.width - cushionPxX * 2f, size.height - cushionPxY * 2f),
                            cornerRadius = CornerRadius(14f, 14f)
                        )

                        // Head string & foot spot
                        val headY = (PoolEngine.TABLE_H * 0.76f) * sy
                        drawLine(
                            color = Color.White.copy(alpha = 0.14f),
                            start = Offset(cushionPxX + 8f, headY),
                            end = Offset(size.width - cushionPxX - 8f, headY),
                            strokeWidth = 2f
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.25f),
                            radius = 4f * sx,
                            center = Offset((PoolEngine.TABLE_W / 2f) * sx, (PoolEngine.TABLE_H * 0.28f) * sy)
                        )

                        // 6 Pockets with gold rim
                        PoolEngine.POCKETS.forEach { (px, py) ->
                            val c = Offset(px * sx, py * sy)
                            val pr = PoolEngine.POCKET_RADIUS * sx
                            drawCircle(
                                color = GamesColors.Gold.copy(alpha = 0.65f),
                                radius = pr * 1.12f,
                                center = c
                            )
                            drawCircle(
                                color = Color(0xFF07070C),
                                radius = pr,
                                center = c
                            )
                        }

                        // Aim Guide Line + Cue Stick when aiming
                        val cue = simBalls.firstOrNull { it.isCue && !it.potted }
                        if (cue != null && gameState.ballInHand && canHumanShoot) {
                            drawCircle(
                                color = GamesColors.GoldLight.copy(alpha = 0.75f),
                                radius = PoolEngine.BALL_RADIUS * 1.8f * sx,
                                center = Offset(cue.x * sx, cue.y * sy),
                                style = Stroke(width = 3f)
                            )
                        }
                        if (isAiming && cue != null && aimPower > 0.02f) {
                            val rayLen = 280f + aimPower * 220f
                            val startPt = Offset(cue.x * sx, cue.y * sy)
                            val endPt = Offset(
                                (cue.x + aimDirX * rayLen).coerceIn(PoolEngine.CUSHION, PoolEngine.TABLE_W - PoolEngine.CUSHION) * sx,
                                (cue.y + aimDirY * rayLen).coerceIn(PoolEngine.CUSHION, PoolEngine.TABLE_H - PoolEngine.CUSHION) * sy
                            )
                            drawLine(
                                color = GamesColors.GoldLight.copy(alpha = 0.85f),
                                start = startPt,
                                end = endPt,
                                strokeWidth = 3f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                            )
                            drawCircle(
                                color = GamesColors.GoldLight.copy(alpha = 0.55f),
                                radius = PoolEngine.BALL_RADIUS * sx,
                                center = endPt,
                                style = Stroke(width = 2.5f)
                            )

                            // Cue Stick drawn behind cue ball
                            val pullBackOffset = PoolEngine.BALL_RADIUS * 1.6f + aimPower * 95f
                            val stickLen = 210f
                            val tipX = (cue.x - aimDirX * pullBackOffset) * sx
                            val tipY = (cue.y - aimDirY * pullBackOffset) * sy
                            val buttX = (cue.x - aimDirX * (pullBackOffset + stickLen)) * sx
                            val buttY = (cue.y - aimDirY * (pullBackOffset + stickLen)) * sy
                            drawLine(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color(0xFFF3DEC0), Color(0xFFB57C3C), Color(0xFF2B180F)),
                                    start = Offset(tipX, tipY),
                                    end = Offset(buttX, buttY)
                                ),
                                start = Offset(tipX, tipY),
                                end = Offset(buttX, buttY),
                                strokeWidth = 9f * sx,
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = Color(0xFF3FA9F5),
                                radius = 4f * sx,
                                center = Offset(tipX, tipY)
                            )
                        }

                        // Draw Balls
                        simBalls.forEach { ball ->
                            if (ball.potted) return@forEach
                            val cx = ball.x * sx
                            val cy = ball.y * sy
                            val r = PoolEngine.BALL_RADIUS * sx
                            val baseColor = poolBallColor(ball.number)

                            // Drop shadow
                            drawCircle(
                                color = Color.Black.copy(alpha = 0.42f),
                                radius = r,
                                center = Offset(cx + 2.5f, cy + 3.5f)
                            )

                            if (ball.isStripe) {
                                // White shell + colored stripe band
                                drawCircle(color = Color(0xFFF8F7F2), radius = r, center = Offset(cx, cy))
                                drawRect(
                                    color = baseColor,
                                    topLeft = Offset(cx - r * 0.88f, cy - r * 0.46f),
                                    size = Size(r * 1.76f, r * 0.92f)
                                )
                                drawCircle(
                                    color = Color(0xFF141422),
                                    radius = r,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 1.4f)
                                )
                            } else {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            baseColor.copy(alpha = 0.95f),
                                            baseColor
                                        ),
                                        center = Offset(cx - r * 0.3f, cy - r * 0.3f),
                                        radius = r * 1.3f
                                    ),
                                    radius = r,
                                    center = Offset(cx, cy)
                                )
                            }

                            // Number center dot on colored balls
                            if (!ball.isCue) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.92f),
                                    radius = r * 0.42f,
                                    center = Offset(cx, cy)
                                )
                                if (ball.isEight) {
                                    drawCircle(
                                        color = Color(0xFF14110A),
                                        radius = r * 0.22f,
                                        center = Offset(cx, cy)
                                    )
                                }
                            }

                            // Specular shine
                            drawCircle(
                                color = Color.White.copy(alpha = 0.42f),
                                radius = r * 0.22f,
                                center = Offset(cx - r * 0.32f, cy - r * 0.32f)
                            )
                        }
                    }

                    // Power Bar Meter on right side of table
                    Column(
                        modifier = Modifier
                            .width(16.dp)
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
