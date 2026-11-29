package com.example.ui.screens.Games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Timer
import androidx.compose.ui.text.style.TextAlign
import com.example.data.model.ArcadeEconomy
import com.example.data.model.GamePlayMode
import com.example.data.model.GameRoom
import com.example.data.model.UserProfile
import com.example.data.model.UserWallet
import com.example.data.supabase.SupabaseRealtimeConnectionState
import com.example.data.supabase.SupabaseRealtimeStatus

object GamesColors {
    val BgDark = Color(0xFF0F0F1A)
    val BgElevated = Color(0xFF151526)
    val CardDark = Color(0xFF1A1A2E)
    val CardGlassTop = Color(0xFF23233D)
    val Gold = Color(0xFFD4AF37)
    val GoldLight = Color(0xFFF5DF92)
    val GoldDark = Color(0xFFA67C1E)
    val TextPrimary = Color(0xFFF8F6EF)
    val TextMuted = Color(0xFFA9A6BA)
    val PlayerRed = Color(0xFFE63946)
    val PlayerRedGlow = Color(0xFFFF6B76)
    val PlayerBlue = Color(0xFF3A86FF)
    val PlayerBlueGlow = Color(0xFF72A8FF)
    val FeltEmerald = Color(0xFF0E5E3E)
    val FeltDeep = Color(0xFF073A26)
    val RailWood = Color(0xFF281912)
    val Danger = Color(0xFFFF5C6C)
    val Success = Color(0xFF3AD29F)

    val GoldGradientBrush = Brush.linearGradient(
        colors = listOf(GoldLight, Gold, GoldDark)
    )

    val GoldBorderBrush = Brush.linearGradient(
        colors = listOf(
            GoldLight.copy(alpha = 0.65f),
            Gold.copy(alpha = 0.28f),
            GoldLight.copy(alpha = 0.50f)
        )
    )

    val CardGlassBrush = Brush.verticalGradient(
        colors = listOf(
            CardGlassTop.copy(alpha = 0.90f),
            CardDark.copy(alpha = 0.96f)
        )
    )
}

@Composable
fun GamesGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = GamesColors.Gold.copy(alpha = 0.20f),
                spotColor = Color.Black.copy(alpha = 0.65f)
            )
            .clip(shape)
            .background(GamesColors.CardGlassBrush)
            .border(
                width = 1.dp,
                brush = GamesColors.GoldBorderBrush,
                shape = shape
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GoldGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val shape = RoundedCornerShape(16.dp)
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = Color(0xFF14110A),
            disabledContentColor = GamesColors.TextMuted
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .heightIn(min = 52.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(shape)
                .background(
                    if (enabled) GamesColors.GoldGradientBrush
                    else Brush.linearGradient(
                        listOf(
                            Color(0xFF2B2B40),
                            Color(0xFF232336)
                        )
                    )
                )
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = if (enabled) Color(0xFF14110A) else GamesColors.TextMuted
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = if (enabled) Color(0xFF14110A) else GamesColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GamesTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(GamesColors.CardDark)
                .border(1.dp, GamesColors.Gold.copy(alpha = 0.35f), CircleShape)
                .testTag("games_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = GamesColors.GoldLight
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = GamesColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = GamesColors.Gold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingAction != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailingAction()
        }
    }
}

@Composable
fun GameModeSelectorRow(
    selectedMode: GamePlayMode,
    onSelectMode: (GamePlayMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GamePlayMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val icon = when (mode) {
                GamePlayMode.SAME_DEVICE -> Icons.Filled.Groups
                GamePlayMode.VS_COMPUTER -> Icons.Filled.SmartToy
                GamePlayMode.ONLINE -> Icons.Filled.Public
            }
            val shape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .background(
                        if (selected) GamesColors.Gold.copy(alpha = 0.18f)
                        else GamesColors.CardDark.copy(alpha = 0.9f)
                    )
                    .border(
                        width = if (selected) 1.3.dp else 1.dp,
                        color = if (selected) GamesColors.Gold else Color.White.copy(alpha = 0.10f),
                        shape = shape
                    )
                    .clickable { onSelectMode(mode) }
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .testTag("mode_${mode.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = mode.label,
                    modifier = Modifier.size(16.dp),
                    tint = if (selected) GamesColors.GoldLight else GamesColors.TextMuted
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = mode.label,
                    color = if (selected) GamesColors.GoldLight else GamesColors.TextMuted,
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TurnTimerBar(
    secondsLeft: Int,
    maxSeconds: Int = 30,
    turnOwnerLabel: String,
    modifier: Modifier = Modifier
) {
    val fraction = (secondsLeft.toFloat() / maxSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val barColor = when {
        secondsLeft <= 7 -> GamesColors.Danger
        secondsLeft <= 15 -> GamesColors.GoldLight
        else -> GamesColors.Success
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Timer,
                    contentDescription = null,
                    tint = barColor,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$turnOwnerLabel turn",
                    color = GamesColors.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${secondsLeft}s",
                color = barColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = 0.10f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(barColor)
            )
        }
    }
}

@Composable
fun ArcadeReactionBar(
    enabled: Boolean,
    latestReactionEmoji: String,
    latestReactionBy: String,
    onSendReaction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(ArcadeEconomy.QUICK_REACTIONS, key = { it }) { emoji ->
                Surface(
                    shape = CircleShape,
                    color = GamesColors.CardDark.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, GamesColors.Gold.copy(alpha = 0.32f)),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(enabled = enabled) { onSendReaction(emoji) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = emoji, fontSize = 16.sp)
                    }
                }
            }
        }
        if (latestReactionEmoji.isNotBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = GamesColors.Gold.copy(alpha = 0.20f),
                border = BorderStroke(1.dp, GamesColors.GoldLight.copy(alpha = 0.55f))
            ) {
                Text(
                    text = "$latestReactionEmoji ${latestReactionBy.ifBlank { "Player" }}",
                    color = GamesColors.GoldLight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
fun OnlineRoomLobbyCard(
    activeRoom: GameRoom?,
    localPlayerNumber: Int,
    realtimeStatus: SupabaseRealtimeStatus,
    isBusy: Boolean,
    errorMessage: String?,
    wallet: UserWallet? = null,
    selectedStakeCredits: Long = 0L,
    onSelectStakeCredits: (Long) -> Unit = {},
    inviteCreators: List<UserProfile> = emptyList(),
    onOpenWallet: () -> Unit = {},
    onInviteCreator: (UserProfile, String, Long) -> Unit = { _, _, _ -> },
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onLeaveRoom: () -> Unit,
    onDismissError: () -> Unit,
    isOwnerAccount: Boolean = false,
    modifier: Modifier = Modifier
) {
    var codeInput by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf(false) }
    var invitedUids by remember(activeRoom?.code) { mutableStateOf<Set<String>>(emptySet()) }
    val clipboardManager = LocalClipboardManager.current

    GamesGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (activeRoom == null) "Online 1v1 Room" else "Room #${activeRoom.code}",
                color = GamesColors.GoldLight,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )

            val wsConnected = realtimeStatus.state == SupabaseRealtimeConnectionState.CONNECTED
            Surface(
                shape = RoundedCornerShape(50),
                color = (if (wsConnected) GamesColors.Success else GamesColors.Gold).copy(alpha = 0.16f),
                border = BorderStroke(
                    1.dp,
                    (if (wsConnected) GamesColors.Success else GamesColors.Gold).copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (wsConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = if (wsConnected) GamesColors.Success else GamesColors.GoldLight
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (wsConnected) "Realtime Live" else "Sync Fallback",
                        color = if (wsConnected) GamesColors.Success else GamesColors.GoldLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GamesColors.Danger.copy(alpha = 0.16f))
                    .border(1.dp, GamesColors.Danger.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = errorMessage,
                    color = Color(0xFFFFB8C0),
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismissError,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss error",
                        tint = Color(0xFFFFB8C0),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (activeRoom == null) {
            // Free + Credits Stake selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Match Entry Stake",
                    color = GamesColors.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(GamesColors.Gold.copy(alpha = 0.14f))
                        .clickable { onOpenWallet() }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = "Open Wallet",
                        tint = GamesColors.GoldLight,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    val bal = wallet?.balance ?: 0L
                    val boughtTag = when {
                        isOwnerAccount -> "∞ Unlimited (Admin)"
                        (wallet?.totalPurchased ?: 0L) > 0L -> "$bal cr"
                        else -> "$bal cr (Buy in PKR)"
                    }
                    Text(
                        text = boughtTag,
                        color = GamesColors.GoldLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(ArcadeEconomy.STAKE_OPTIONS, key = { it }) { stake ->
                    val isSelected = selectedStakeCredits == stake
                    val label = if (stake == 0L) "Free" else "$stake cr"
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) GamesColors.Gold.copy(alpha = 0.24f) else GamesColors.BgDark.copy(alpha = 0.8f),
                        border = BorderStroke(
                            width = if (isSelected) 1.4.dp else 1.dp,
                            color = if (isSelected) GamesColors.Gold else Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectStakeCredits(stake) }
                            .testTag("stake_option_$stake")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) GamesColors.GoldLight else GamesColors.TextMuted,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            val breakdown = remember(selectedStakeCredits) {
                ArcadeEconomy.computePotBreakdown(selectedStakeCredits)
            }
            val stakeEligibilityErr = remember(wallet, selectedStakeCredits, isOwnerAccount) {
                ArcadeEconomy.validateBoughtCreditsForStake(wallet, selectedStakeCredits, isOwnerAccount)
            }
            if (selectedStakeCredits > 0L) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GamesColors.BgDark.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, GamesColors.Gold.copy(alpha = 0.28f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${breakdown.stakePerPlayer} vs ${breakdown.stakePerPlayer} cr • Total Pot ${breakdown.totalPot} cr",
                            color = GamesColors.GoldLight,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Winner gets ${breakdown.winnerPayout} cr • 5% Admin Fee (min 2 cr): ${breakdown.adminFee} cr auto-transferred",
                            color = GamesColors.TextMuted,
                            fontSize = 10.5.sp
                        )
                    }
                }
            }

            if (stakeEligibilityErr != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GamesColors.Gold.copy(alpha = 0.14f))
                        .border(1.dp, GamesColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stakeEligibilityErr,
                        color = GamesColors.GoldLight,
                        fontSize = 11.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onOpenWallet,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GamesColors.Gold),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Text("Buy Credits", color = GamesColors.GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            GoldGradientButton(
                text = when {
                    isBusy -> "Creating Room..."
                    selectedStakeCredits > 0L -> "Create $selectedStakeCredits cr Room"
                    else -> "Create Free 6-Digit Room"
                },
                onClick = onCreateRoom,
                enabled = !isBusy && stakeEligibilityErr == null,
                modifier = Modifier.fillMaxWidth(),
                testTag = "create_online_room_button"
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { raw ->
                        codeInput = raw.filter { it.isDigit() }.take(6)
                    },
                    placeholder = {
                        Text("6-digit code", color = GamesColors.TextMuted, fontSize = 13.sp)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GamesColors.Gold,
                        unfocusedBorderColor = GamesColors.Gold.copy(alpha = 0.35f),
                        focusedTextColor = GamesColors.TextPrimary,
                        unfocusedTextColor = GamesColors.TextPrimary,
                        cursorColor = GamesColors.Gold
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("join_room_code_input")
                )
                OutlinedButton(
                    onClick = { onJoinRoom(codeInput) },
                    enabled = !isBusy && codeInput.length == 6,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (codeInput.length == 6) GamesColors.Gold else GamesColors.Gold.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("join_online_room_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = GamesColors.Gold
                        )
                    } else {
                        Text(
                            text = "Join",
                            color = GamesColors.GoldLight,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GamesColors.BgDark.copy(alpha = 0.7f))
                    .border(1.dp, GamesColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = activeRoom.code,
                            color = GamesColors.GoldLight,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 3.sp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = (if (activeRoom.isStaked) GamesColors.Gold else GamesColors.Success).copy(alpha = 0.18f),
                            border = BorderStroke(
                                1.dp,
                                (if (activeRoom.isStaked) GamesColors.Gold else GamesColors.Success).copy(alpha = 0.45f)
                            )
                        ) {
                            Text(
                                text = if (activeRoom.isStaked) "${activeRoom.stakeCredits} cr Stake" else "FREE",
                                color = if (activeRoom.isStaked) GamesColors.GoldLight else GamesColors.Success,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    val opponentText = if (activeRoom.player2Name.isBlank()) {
                        "Waiting for Player 2 to join..."
                    } else {
                        "${activeRoom.player1Name} (P1) vs ${activeRoom.player2Name} (P2)"
                    }
                    Text(
                        text = opponentText,
                        color = GamesColors.TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (activeRoom.isStaked) {
                            "Pot ${activeRoom.breakdown.totalPot} cr • Winner +${activeRoom.winnerPayoutCredits} cr • Fee ${activeRoom.adminFeeCredits} cr"
                        } else {
                            if (localPlayerNumber == 1) "You are Player 1" else "You are Player 2"
                        },
                        color = GamesColors.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(activeRoom.code))
                        copiedNotice = true
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy room code",
                        tint = if (copiedNotice) GamesColors.Success else GamesColors.GoldLight
                    )
                }
                OutlinedButton(
                    onClick = onLeaveRoom,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GamesColors.Danger.copy(alpha = 0.5f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Leave", color = Color(0xFFFFB8C0), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // 1-Tap DM Match Invites while waiting for P2
            if (activeRoom.player2Name.isBlank() && inviteCreators.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Invite a Friend via DM",
                    color = GamesColors.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(inviteCreators.take(10), key = { it.userId }) { creator ->
                        val sent = creator.userId in invitedUids
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (sent) GamesColors.Success.copy(alpha = 0.16f) else GamesColors.BgDark.copy(alpha = 0.85f),
                            border = BorderStroke(
                                1.dp,
                                if (sent) GamesColors.Success else GamesColors.Gold.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !sent) {
                                    invitedUids = invitedUids + creator.userId
                                    onInviteCreator(creator, activeRoom.code, activeRoom.stakeCredits)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Send,
                                    contentDescription = null,
                                    tint = if (sent) GamesColors.Success else GamesColors.GoldLight,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (sent) "Sent @${creator.username}" else "@${creator.username}",
                                    color = if (sent) GamesColors.Success else GamesColors.TextPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

