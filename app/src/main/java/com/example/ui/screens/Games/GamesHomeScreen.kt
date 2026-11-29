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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                        val canStake = (wallet?.totalPurchased ?: 0L) > 0L
                        Column {
                            Text(
                                text = "$bal cr",
                                color = GamesColors.GoldLight,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (canStake) "Stake Ready" else "Buy Credits",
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
        val gridSize = minOf(w, h) * 0.78f
        val left = w * 0.56f
        val top = (h - gridSize) / 2f

        // Mini Ludo board glow
        drawRoundRect(
            color = Color(0xFF1F2038),
            topLeft = Offset(left, top),
            size = Size(gridSize, gridSize),
            cornerRadius = CornerRadius(14f, 14f)
        )
        val cell = gridSize / 5f
        // Red quadrant
        drawRoundRect(
            color = GamesColors.PlayerRed.copy(alpha = 0.85f),
            topLeft = Offset(left + 4f, top + 4f),
            size = Size(cell * 2f - 4f, cell * 2f - 4f),
            cornerRadius = CornerRadius(10f, 10f)
        )
        // Blue quadrant
        drawRoundRect(
            color = GamesColors.PlayerBlue.copy(alpha = 0.85f),
            topLeft = Offset(left + cell * 3f, top + cell * 3f),
            size = Size(cell * 2f - 4f, cell * 2f - 4f),
            cornerRadius = CornerRadius(10f, 10f)
        )
        // Gold star center
        drawRoundRect(
            color = GamesColors.Gold,
            topLeft = Offset(left + cell * 2f, top + cell * 2f),
            size = Size(cell, cell),
            cornerRadius = CornerRadius(6f, 6f)
        )
        // Tokens
        drawCircle(
            color = Color.White,
            radius = cell * 0.36f,
            center = Offset(left + cell * 1f, top + cell * 1f)
        )
        drawCircle(
            color = GamesColors.PlayerRed,
            radius = cell * 0.25f,
            center = Offset(left + cell * 1f, top + cell * 1f)
        )
        drawCircle(
            color = Color.White,
            radius = cell * 0.36f,
            center = Offset(left + cell * 4f, top + cell * 4f)
        )
        drawCircle(
            color = GamesColors.PlayerBlue,
            radius = cell * 0.25f,
            center = Offset(left + cell * 4f, top + cell * 4f)
        )

        // Luxury tumbling dice on left
        val diceSize = h * 0.42f
        val diceX = w * 0.16f
        val diceY = h * 0.38f
        drawRoundRect(
            brush = GamesColors.GoldGradientBrush,
            topLeft = Offset(diceX, diceY),
            size = Size(diceSize, diceSize),
            cornerRadius = CornerRadius(16f, 16f)
        )
        val pipR = diceSize * 0.085f
        val pips = listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.28f to 0.5f, 0.72f to 0.5f, 0.28f to 0.72f, 0.72f to 0.72f)
        pips.forEach { (px, py) ->
            drawCircle(
                color = Color(0xFF14110A),
                radius = pipR,
                center = Offset(diceX + diceSize * px, diceY + diceSize * py)
            )
        }
    }
}

@Composable
private fun PoolPreviewArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pad = 12f
        drawRoundRect(
            color = GamesColors.RailWood,
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2, h - pad * 2),
            cornerRadius = CornerRadius(24f, 24f)
        )
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(GamesColors.FeltEmerald, GamesColors.FeltDeep),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = w * 0.6f
            ),
            topLeft = Offset(pad + 14f, pad + 14f),
            size = Size(w - (pad + 14f) * 2, h - (pad + 14f) * 2),
            cornerRadius = CornerRadius(16f, 16f)
        )
        // Pockets
        val pockets = listOf(
            Offset(pad + 16f, pad + 16f),
            Offset(w * 0.5f, pad + 14f),
            Offset(w - pad - 16f, pad + 16f),
            Offset(pad + 16f, h - pad - 16f),
            Offset(w * 0.5f, h - pad - 14f),
            Offset(w - pad - 16f, h - pad - 16f)
        )
        pockets.forEach { p ->
            drawCircle(color = Color(0xFF0A0A10), radius = 12f, center = p)
        }

        // Dotted aim line from cue ball to 8-ball
        val cueCenter = Offset(w * 0.27f, h * 0.62f)
        val eightCenter = Offset(w * 0.65f, h * 0.44f)
        drawLine(
            color = GamesColors.GoldLight.copy(alpha = 0.7f),
            start = cueCenter,
            end = eightCenter,
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )

        // Cue stick
        drawLine(
            color = Color(0xFFD9B273),
            start = Offset(w * 0.08f, h * 0.78f),
            end = Offset(cueCenter.x - 18f, cueCenter.y + 14f),
            strokeWidth = 7f,
            cap = StrokeCap.Round
        )

        // Cue ball
        drawCircle(color = Color.White, radius = 14f, center = cueCenter)
        // 8-ball
        drawCircle(color = Color(0xFF111118), radius = 15f, center = eightCenter)
        drawCircle(color = Color.White, radius = 6.5f, center = eightCenter)
        // Solid yellow + stripe red accents
        drawCircle(color = Color(0xFFF5B700), radius = 13f, center = Offset(w * 0.77f, h * 0.34f))
        drawCircle(color = GamesColors.PlayerRed, radius = 13f, center = Offset(w * 0.78f, h * 0.56f))
        drawCircle(
            color = Color.White,
            radius = 13f,
            center = Offset(w * 0.78f, h * 0.56f),
            style = Stroke(width = 3.5f)
        )
    }
}
