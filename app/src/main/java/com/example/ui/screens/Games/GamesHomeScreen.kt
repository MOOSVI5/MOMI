package com.example.ui.screens.Games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsBaseball
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import com.example.data.model.ArcadeEconomy
import com.example.data.model.ArcadeLeaderboardEntry
import com.example.data.model.UserWallet

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamesHomeScreen(
    playerName: String,
    isSupabaseConfigured: Boolean,
    onPlayLudo: () -> Unit,
    onPlayPool: () -> Unit,
    wallet: UserWallet? = null,
    leaderboard: List<ArcadeLeaderboardEntry> = emptyList(),
    isAdminAccount: Boolean = false,
    adminArcadeFeeTotal: Long = 0L,
    onOpenWallet: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        GamesColors.BgDark,
                        Color(0xFF131326),
                        GamesColors.BgDark
                    )
                )
            )
    ) {
        // Subtle ambient gold radial glow at top
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GamesColors.Gold.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.08f),
                    radius = size.width * 0.65f
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.82f, size.height * 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GamesColors.PlayerBlue.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.55f),
                    radius = size.width * 0.55f
                ),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.12f, size.height * 0.55f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Luxury Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MOMI ARCADE",
                        color = GamesColors.Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.4.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "1v1 VIP Lounge",
                        color = GamesColors.TextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "Welcome, ${playerName.ifBlank { "Challenger" }} — play Free or Staked",
                        color = GamesColors.TextMuted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                // Bought Credits Wallet Chip
                Surface(
                    shape = RoundedCornerShape(50),
                    color = GamesColors.CardDark,
                    border = BorderStroke(1.2.dp, GamesColors.GoldBorderBrush),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onOpenWallet() }
                        .testTag("games_wallet_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = "Open Wallet",
                            tint = GamesColors.GoldLight,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val bal = wallet?.balance ?: 0L
                        val canStake = isAdminAccount || (wallet?.totalPurchased ?: 0L) > 0L
                        Column {
                            Text(
                                text = if (isAdminAccount) "∞ Unlimited" else "$bal cr",
                                color = GamesColors.GoldLight,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = when {
                                    isAdminAccount -> "Owner Control ($bal cr)"
                                    canStake -> "Stake Ready"
                                    else -> "Buy in PKR"
                                },
                                color = if (canStake) GamesColors.Success else GamesColors.TextMuted,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Status Strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GamesColors.CardDark.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, GamesColors.Gold.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Wifi,
                        contentDescription = null,
                        tint = if (isSupabaseConfigured) GamesColors.Success else GamesColors.Gold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isSupabaseConfigured) {
                            "Free & Bought-Credit Stakes • 5% (min 2 cr) Admin Auto-Fee"
                        } else {
                            "Friend 1v1 & vs Computer ready offline"
                        },
                        color = GamesColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Admin Revenue Card (syali6511@gmail.com only)
            if (isAdminAccount) {
                GamesGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_arcade_revenue_card"),
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(GamesColors.Gold.copy(alpha = 0.18f))
                                    .border(1.dp, GamesColors.Gold, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = "Admin Commission",
                                    tint = GamesColors.GoldLight,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Admin Arcade Revenue",
                                    color = GamesColors.GoldLight,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Admin 5% (min 2 cr) Auto Commission • ${ArcadeEconomy.ADMIN_EMAIL}",
                                    color = GamesColors.TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = GamesColors.Success.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, GamesColors.Success.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "$adminArcadeFeeTotal cr collected",
                                color = GamesColors.Success,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Card 1: Ludo 1v1
            GamesGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_ludo_1v1"),
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF191930),
                                    Color(0xFF111122)
                                )
                            )
                        )
                        .border(1.dp, GamesColors.Gold.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                ) {
                    LudoPreviewArtwork(modifier = Modifier.fillMaxSize())
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = GamesColors.BgDark.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, GamesColors.Gold.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Casino,
                                contentDescription = null,
                                tint = GamesColors.GoldLight,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "CLASSIC BOARD",
                                color = GamesColors.GoldLight,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Ludo 1v1",
                    color = GamesColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Fast 2-token duel. Roll 6 to launch & earn extra turns, capture rivals back to base, and race home first.",
                    color = GamesColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ArcadeTagChip("2 Tokens Fast Mode")
                    ArcadeTagChip("Red vs Blue")
                    ArcadeTagChip("Offline + Online")
                }
                Spacer(modifier = Modifier.height(16.dp))
                GoldGradientButton(
                    text = "Play Ludo 1v1",
                    onClick = onPlayLudo,
                    icon = Icons.Filled.PlayArrow,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "play_ludo_button"
                )
            }

            // Card 2: 8 Ball Pool 1v1
            GamesGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_pool_1v1"),
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(GamesColors.FeltDeep)
                        .border(1.dp, GamesColors.Gold.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                ) {
                    PoolPreviewArtwork(modifier = Modifier.fillMaxSize())
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = GamesColors.BgDark.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, GamesColors.Gold.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SportsBaseball,
                                contentDescription = null,
                                tint = GamesColors.GoldLight,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "PRECISION PHYSICS",
                                color = GamesColors.GoldLight,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "8 Ball Pool 1v1",
                    color = GamesColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Drag from the cue ball to line up bank shots, dial shot power, pot Solids or Stripes, and sink the 8-Ball.",
                    color = GamesColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ArcadeTagChip("Touch Drag & Power")
                    ArcadeTagChip("Solids vs Stripes")
                    ArcadeTagChip("Offline + Online")
                }
                Spacer(modifier = Modifier.height(16.dp))
                GoldGradientButton(
                    text = "Play 8 Ball Pool",
                    onClick = onPlayPool,
                    icon = Icons.Filled.PlayArrow,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "play_pool_button"
                )
            }

            // VIP Arcade Leaderboard
            GamesGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vip_arcade_leaderboard_card"),
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Leaderboard,
                            contentDescription = null,
                            tint = GamesColors.GoldLight,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "VIP Arcade Leaderboard",
                            color = GamesColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = GamesColors.Gold.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, GamesColors.Gold.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "TOP PLAYERS",
                            color = GamesColors.GoldLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (leaderboard.isEmpty()) {
                    Text(
                        text = "No finished online matches yet — challenge a friend and claim #1!",
                        color = GamesColors.TextMuted,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        leaderboard.forEachIndexed { index, entry ->
                            val rank = index + 1
                            val rankColor = when (rank) {
                                1 -> GamesColors.GoldLight
                                2 -> Color(0xFFD8DEE9)
                                3 -> Color(0xFFCD8B5B)
                                else -> GamesColors.TextMuted
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(GamesColors.BgDark.copy(alpha = 0.65f))
                                    .border(
                                        1.dp,
                                        if (rank == 1) GamesColors.Gold.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.08f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(rankColor.copy(alpha = 0.18f))
                                        .border(1.dp, rankColor.copy(alpha = 0.6f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "#$rank",
                                        color = rankColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = entry.playerName,
                                    color = GamesColors.TextPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${entry.wins} ${if (entry.wins == 1) "win" else "wins"}",
                                        color = GamesColors.GoldLight,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    if (entry.creditsWon > 0L) {
                                        Text(
                                            text = "+${entry.creditsWon} cr",
                                            color = GamesColors.Success,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ArcadeTagChip(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = GamesColors.BgDark.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, GamesColors.Gold.copy(alpha = 0.3f))
    ) {
        Text(
            text = text,
            color = GamesColors.GoldLight,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun LudoPreviewArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val boardSize = minOf(w, h) * 0.84f
        val left = w * 0.52f
        val top = (h - boardSize) / 2f

        // Walnut + gold bezel frame
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF4B2B1D), Color(0xFF23150F)),
                start = Offset(left, top),
                end = Offset(left + boardSize, top + boardSize)
            ),
            topLeft = Offset(left - 5f, top - 5f),
            size = Size(boardSize + 10f, boardSize + 10f),
            cornerRadius = CornerRadius(18f, 18f)
        )
        drawRoundRect(
            color = GamesColors.Gold.copy(alpha = 0.65f),
            topLeft = Offset(left - 5f, top - 5f),
            size = Size(boardSize + 10f, boardSize + 10f),
            cornerRadius = CornerRadius(18f, 18f),
            style = Stroke(width = 1.6f)
        )

        // Warm ivory board surface
        drawRoundRect(
            color = Color(0xFFF2ECE0),
            topLeft = Offset(left, top),
            size = Size(boardSize, boardSize),
            cornerRadius = CornerRadius(14f, 14f)
        )

        val cell = boardSize / 7f
        // Subtle track cell grid lines
        for (i in 1..6) {
            drawLine(
                color = Color(0xFFD5CBB8),
                start = Offset(left + cell * i, top),
                end = Offset(left + cell * i, top + boardSize),
                strokeWidth = 1f
            )
            drawLine(
                color = Color(0xFFD5CBB8),
                start = Offset(left, top + cell * i),
                end = Offset(left + boardSize, top + cell * i),
                strokeWidth = 1f
            )
        }

        // Red Base (Top-Left) with cream courtyard
        drawRoundRect(
            color = Color(0xFFD62839),
            topLeft = Offset(left + 2f, top + 2f),
            size = Size(cell * 2.7f, cell * 2.7f),
            cornerRadius = CornerRadius(10f, 10f)
        )
        drawRoundRect(
            color = Color(0xFFFAF6EE),
            topLeft = Offset(left + cell * 0.42f, top + cell * 0.42f),
            size = Size(cell * 1.86f, cell * 1.86f),
            cornerRadius = CornerRadius(8f, 8f)
        )

        // Blue Base (Bottom-Right) with cream courtyard
        val blueX = left + boardSize - cell * 2.7f - 2f
        val blueY = top + boardSize - cell * 2.7f - 2f
        drawRoundRect(
            color = Color(0xFF2563EB),
            topLeft = Offset(blueX, blueY),
            size = Size(cell * 2.7f, cell * 2.7f),
            cornerRadius = CornerRadius(10f, 10f)
        )
        drawRoundRect(
            color = Color(0xFFFAF6EE),
            topLeft = Offset(blueX + cell * 0.42f, blueY + cell * 0.42f),
            size = Size(cell * 1.86f, cell * 1.86f),
            cornerRadius = CornerRadius(8f, 8f)
        )

        // Center faceted origami finish square
        val cx = left + boardSize * 0.5f
        val cy = top + boardSize * 0.5f
        val halfC = cell * 0.85f
        val topLeftPt = Offset(cx - halfC, cy - halfC)
        val topRightPt = Offset(cx + halfC, cy - halfC)
        val botLeftPt = Offset(cx - halfC, cy + halfC)
        val botRightPt = Offset(cx + halfC, cy + halfC)
        val centerPt = Offset(cx, cy)

        drawPath(
            Path().apply { moveTo(topLeftPt.x, topLeftPt.y); lineTo(botLeftPt.x, botLeftPt.y); lineTo(centerPt.x, centerPt.y); close() },
            color = Color(0xFFD62839)
        )
        drawPath(
            Path().apply { moveTo(topRightPt.x, topRightPt.y); lineTo(botRightPt.x, botRightPt.y); lineTo(centerPt.x, centerPt.y); close() },
            color = Color(0xFF2563EB)
        )
        drawPath(
            Path().apply { moveTo(topLeftPt.x, topLeftPt.y); lineTo(topRightPt.x, topRightPt.y); lineTo(centerPt.x, centerPt.y); close() },
            color = Color(0xFFE9C46A)
        )
        drawPath(
            Path().apply { moveTo(botLeftPt.x, botLeftPt.y); lineTo(botRightPt.x, botRightPt.y); lineTo(centerPt.x, centerPt.y); close() },
            color = Color(0xFF2A9D8F)
        )
        drawCircle(color = GamesColors.GoldLight, radius = halfC * 0.34f, center = centerPt)

        // 3D Sculpted Pawns
        drawPreviewPawn(Offset(left + cell * 0.95f, top + cell * 1.35f), cell * 0.42f, Color(0xFFFF5E6C), Color(0xFF991322))
        drawPreviewPawn(Offset(left + cell * 3.5f, top + cell * 1.65f), cell * 0.42f, Color(0xFFFF5E6C), Color(0xFF991322))
        drawPreviewPawn(Offset(blueX + cell * 1.35f, blueY + cell * 1.35f), cell * 0.42f, Color(0xFF60A5FA), Color(0xFF1D4ED8))
        drawPreviewPawn(Offset(left + cell * 3.5f, top + cell * 5.2f), cell * 0.42f, Color(0xFF60A5FA), Color(0xFF1D4ED8))

        // Sculpted ivory-gold dice on left
        val diceSize = h * 0.42f
        val diceX = w * 0.14f
        val diceY = h * 0.38f
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(diceX + 3f, diceY + 5f),
            size = Size(diceSize, diceSize),
            cornerRadius = CornerRadius(14f, 14f)
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFF8E6), Color(0xFFF0D48A), Color(0xFFC59B27)),
                start = Offset(diceX, diceY),
                end = Offset(diceX + diceSize, diceY + diceSize)
            ),
            topLeft = Offset(diceX, diceY),
            size = Size(diceSize, diceSize),
            cornerRadius = CornerRadius(14f, 14f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.6f),
            topLeft = Offset(diceX + 1.5f, diceY + 1.5f),
            size = Size(diceSize - 3f, diceSize - 3f),
            cornerRadius = CornerRadius(13f, 13f),
            style = Stroke(width = 1.4f)
        )
        val pipR = diceSize * 0.085f
        val pips = listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.28f to 0.5f, 0.72f to 0.5f, 0.28f to 0.72f, 0.72f to 0.72f)
        pips.forEach { (px, py) ->
            drawCircle(
                color = Color(0xFF1E140A),
                radius = pipR,
                center = Offset(diceX + diceSize * px, diceY + diceSize * py)
            )
        }
    }
}

private fun DrawScope.drawPreviewPawn(
    center: Offset,
    radius: Float,
    lightColor: Color,
    darkColor: Color
) {
    // Cast shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.36f),
        topLeft = Offset(center.x - radius * 0.9f, center.y + radius * 0.25f),
        size = Size(radius * 1.85f, radius * 0.78f)
    )
    // Pedestal disc
    drawCircle(color = Color(0xFFFDF8EE), radius = radius * 0.95f, center = center)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(lightColor, darkColor),
            center = Offset(center.x - radius * 0.26f, center.y - radius * 0.26f),
            radius = radius * 1.1f
        ),
        radius = radius * 0.78f,
        center = center
    )
    // Specular shine
    drawCircle(
        color = Color.White.copy(alpha = 0.62f),
        radius = radius * 0.24f,
        center = Offset(center.x - radius * 0.24f, center.y - radius * 0.24f)
    )
}

@Composable
private fun PoolPreviewArtwork(modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pad = 10f
        val rail = 14f

        // Mahogany wood rail
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF5C3522), Color(0xFF2B170F)),
                start = Offset(pad, pad),
                end = Offset(w - pad, h - pad)
            ),
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2, h - pad * 2),
            cornerRadius = CornerRadius(24f, 24f)
        )
        // Simonis emerald felt
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF147D55), GamesColors.FeltDeep),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = w * 0.58f
            ),
            topLeft = Offset(pad + rail, pad + rail),
            size = Size(w - (pad + rail) * 2, h - (pad + rail) * 2),
            cornerRadius = CornerRadius(15f, 15f)
        )

        // Gold diamond rail sights
        listOf(0.28f, 0.5f, 0.72f).forEach { rx ->
            val sx = pad + rail + (w - (pad + rail) * 2) * rx
            drawCircle(color = GamesColors.GoldLight, radius = 2.4f, center = Offset(sx, pad + rail * 0.5f))
            drawCircle(color = GamesColors.GoldLight, radius = 2.4f, center = Offset(sx, h - pad - rail * 0.5f))
        }

        // Leather & brass drop pockets
        val pockets = listOf(
            Offset(pad + rail + 3f, pad + rail + 3f),
            Offset(w * 0.5f, pad + rail),
            Offset(w - pad - rail - 3f, pad + rail + 3f),
            Offset(pad + rail + 3f, h - pad - rail - 3f),
            Offset(w * 0.5f, h - pad - rail),
            Offset(w - pad - rail - 3f, h - pad - rail - 3f)
        )
        pockets.forEach { p ->
            drawCircle(color = GamesColors.Gold.copy(alpha = 0.5f), radius = 12.5f, center = p)
            drawCircle(color = Color(0xFF07070C), radius = 10.5f, center = p)
        }

        val cueCenter = Offset(w * 0.29f, h * 0.61f)
        val eightCenter = Offset(w * 0.62f, h * 0.45f)
        val dx = eightCenter.x - cueCenter.x
        val dy = eightCenter.y - cueCenter.y
        val angle = atan2(dy, dx)
        val ballR = 14.5f
        val ghostCenter = Offset(
            eightCenter.x - cos(angle) * ballR * 2f,
            eightCenter.y - sin(angle) * ballR * 2f
        )

        // Ghost-ball aim trajectory & deflection arrow
        drawLine(
            color = Color.White.copy(alpha = 0.75f),
            start = cueCenter,
            end = ghostCenter,
            strokeWidth = 2.4f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.65f),
            radius = ballR,
            center = ghostCenter,
            style = Stroke(width = 1.6f)
        )
        drawLine(
            color = GamesColors.GoldLight,
            start = eightCenter,
            end = Offset(eightCenter.x + cos(angle) * 52f, eightCenter.y + sin(angle) * 52f),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )

        // Luxury inlaid cue stick
        val dirX = cos(angle)
        val dirY = sin(angle)
        val tipPos = Offset(cueCenter.x - dirX * (ballR + 6f), cueCenter.y - dirY * (ballR + 6f))
        val buttPos = Offset(cueCenter.x - dirX * 92f, cueCenter.y - dirY * 92f)
        drawLine(
            color = Color(0xFF2A1810),
            start = buttPos,
            end = Offset(
                buttPos.x + (tipPos.x - buttPos.x) * 0.45f,
                buttPos.y + (tipPos.y - buttPos.y) * 0.45f
            ),
            strokeWidth = 7.5f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFE7C792),
            start = Offset(
                buttPos.x + (tipPos.x - buttPos.x) * 0.45f,
                buttPos.y + (tipPos.y - buttPos.y) * 0.45f
            ),
            end = tipPos,
            strokeWidth = 4.6f,
            cap = StrokeCap.Round
        )
        drawCircle(color = Color(0xFF38BDF8), radius = 2.6f, center = tipPos)

        // 3D Balls
        drawPreviewPoolBall(cueCenter, ballR, Color(0xFFFDFBF6), number = null, isStriped = false, textMeasurer = textMeasurer)
        drawPreviewPoolBall(eightCenter, ballR + 0.5f, Color(0xFF151620), number = "8", isStriped = false, textMeasurer = textMeasurer)
        drawPreviewPoolBall(Offset(w * 0.77f, h * 0.34f), ballR, Color(0xFFF5B700), number = "1", isStriped = false, textMeasurer = textMeasurer)
        drawPreviewPoolBall(Offset(w * 0.78f, h * 0.59f), ballR, Color(0xFFD62839), number = "11", isStriped = true, textMeasurer = textMeasurer)
    }
}

private fun DrawScope.drawPreviewPoolBall(
    center: Offset,
    radius: Float,
    color: Color,
    number: String?,
    isStriped: Boolean,
    textMeasurer: androidx.compose.ui.text.TextMeasurer
) {
    drawOval(
        color = Color.Black.copy(alpha = 0.4f),
        topLeft = Offset(center.x - radius * 0.85f, center.y + radius * 0.3f),
        size = Size(radius * 1.9f, radius * 0.85f)
    )
    if (isStriped) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFFDF9), Color(0xFFD8D0BE)),
                center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
                radius = radius * 1.4f
            ),
            radius = radius,
            center = center
        )
        val clipBall = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
        }
        clipPath(clipBall) {
            drawRect(
                color = color,
                topLeft = Offset(center.x - radius, center.y - radius * 0.45f),
                size = Size(radius * 2f, radius * 0.9f)
            )
        }
    } else {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.95f), color, Color.Black.copy(alpha = 0.45f)),
                center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
                radius = radius * 1.5f
            ),
            radius = radius,
            center = center
        )
    }

    if (number != null) {
        drawCircle(color = Color(0xFFFDFBF6), radius = radius * 0.44f, center = center)
        val layout = textMeasurer.measure(
            text = number,
            style = TextStyle(
                color = Color(0xFF121218),
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold
            )
        )
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f)
        )
    }
    // Glossy specular highlight
    drawCircle(
        color = Color.White.copy(alpha = 0.55f),
        radius = radius * 0.24f,
        center = Offset(center.x - radius * 0.32f, center.y - radius * 0.32f)
    )
}

