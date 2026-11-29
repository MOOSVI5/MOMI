package com.example.ui.screens.Games

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ArcadeLeaderboardEntry

@Composable
fun LudoLeaderboardPillButton(
    entries: List<ArcadeLeaderboardEntry>,
    currentUserKey: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val myRankIdx = entries.indexOfFirst { it.playerKey == currentUserKey }
    val myEntry = if (myRankIdx >= 0) entries[myRankIdx] else null
    val labelText = if (myEntry != null) {
        "#${myRankIdx + 1} • ${myEntry.wins}W/${myEntry.gamesPlayed}G"
    } else {
        "Ranks (${entries.size})"
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = GamesColors.CardDark,
        border = BorderStroke(1.dp, GamesColors.Gold.copy(alpha = 0.45f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("ludo_leaderboard_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = "Open Ludo Leaderboard",
                tint = GamesColors.GoldLight,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = labelText,
                color = GamesColors.GoldLight,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LudoLeaderboardCard(
    entries: List<ArcadeLeaderboardEntry>,
    currentUserKey: String,
    onRefresh: () -> Unit,
    onOpenFullSheet: (() -> Unit)? = null,
    maxVisibleRows: Int = 5,
    initiallyExpanded: Boolean = true,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val myRankIndex = entries.indexOfFirst { it.playerKey == currentUserKey }
    val myEntry = if (myRankIndex >= 0) entries[myRankIndex] else null
    val visibleEntries = entries.take(maxVisibleRows)

    GamesGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ludo_leaderboard_card"),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(GamesColors.Gold.copy(alpha = 0.16f))
                        .border(1.dp, GamesColors.Gold.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Leaderboard,
                        contentDescription = "Ludo Leaderboard",
                        tint = GamesColors.GoldLight,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ludo Leaderboard",
                        color = GamesColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (myEntry != null) {
                            "Your record: #${myRankIndex + 1} • ${myEntry.wins} Wins • ${myEntry.gamesPlayed} Games Played"
                        } else {
                            "Persistent Wins & Games Played"
                        },
                        color = GamesColors.GoldLight.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ludo_leaderboard_refresh")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh Leaderboard",
                        tint = GamesColors.GoldLight,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ludo_leaderboard_toggle")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse Leaderboard" else "Expand Leaderboard",
                        tint = GamesColors.TextMuted
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(10.dp))
                if (entries.isEmpty()) {
                    LudoLeaderboardEmptyState()
                } else {
                    LudoLeaderboardColumnHeaders()
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        visibleEntries.forEachIndexed { idx, entry ->
                            LudoLeaderboardRow(
                                rank = idx + 1,
                                entry = entry,
                                isCurrentUser = entry.playerKey == currentUserKey
                            )
                        }
                        if (myEntry != null && myRankIndex >= maxVisibleRows) {
                            HorizontalDivider(
                                color = GamesColors.Gold.copy(alpha = 0.2f),
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                            LudoLeaderboardRow(
                                rank = myRankIndex + 1,
                                entry = myEntry,
                                isCurrentUser = true
                            )
                        }
                    }
                    if (onOpenFullSheet != null && entries.size > maxVisibleRows) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onOpenFullSheet,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ludo_leaderboard_view_all")
                            ) {
                                Text(
                                    text = "View All (${entries.size})",
                                    color = GamesColors.GoldLight,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LudoLeaderboardSheet(
    entries: List<ArcadeLeaderboardEntry>,
    currentUserKey: String,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GamesColors.CardDark,
        contentColor = GamesColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .testTag("ludo_leaderboard_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = GamesColors.GoldLight,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Ludo Hall of Fame",
                            color = GamesColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "Wins & Games Played across matches",
                            color = GamesColors.TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh Standings",
                        tint = GamesColors.GoldLight
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            if (entries.isEmpty()) {
                LudoLeaderboardEmptyState()
            } else {
                LudoLeaderboardColumnHeaders()
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = entries,
                        key = { _, item -> item.playerKey }
                    ) { idx, entry ->
                        LudoLeaderboardRow(
                            rank = idx + 1,
                            entry = entry,
                            isCurrentUser = entry.playerKey == currentUserKey
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LudoLeaderboardColumnHeaders() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "PLAYER",
            color = GamesColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "WINS",
            color = GamesColors.GoldLight,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(52.dp)
        )
        Text(
            text = "GAMES PLAYED",
            color = GamesColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(84.dp)
        )
        Text(
            text = "WIN %",
            color = GamesColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(44.dp)
        )
    }
}

@Composable
private fun LudoLeaderboardRow(
    rank: Int,
    entry: ArcadeLeaderboardEntry,
    isCurrentUser: Boolean
) {
    val rankColor = when (rank) {
        1 -> GamesColors.GoldLight
        2 -> Color(0xFFD8DEE9)
        3 -> Color(0xFFCD8B5B)
        else -> GamesColors.TextMuted
    }
    val rowBg = if (isCurrentUser) {
        GamesColors.Gold.copy(alpha = 0.14f)
    } else {
        GamesColors.BgDark.copy(alpha = 0.68f)
    }
    val rowBorder = when {
        isCurrentUser -> GamesColors.GoldLight.copy(alpha = 0.65f)
        rank == 1 -> GamesColors.Gold.copy(alpha = 0.35f)
        else -> Color.White.copy(alpha = 0.08f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(rowBg)
            .border(1.dp, rowBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("ludo_leaderboard_row_${entry.playerKey}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(rankColor.copy(alpha = 0.18f))
                .border(1.dp, rankColor.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "#$rank",
                color = rankColor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.playerName,
                    color = GamesColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = if (isCurrentUser) FontWeight.ExtraBold else FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isCurrentUser) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = GamesColors.Gold.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, GamesColors.GoldLight.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "YOU",
                            color = GamesColors.GoldLight,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            if (entry.creditsWon > 0L) {
                Text(
                    text = "+${entry.creditsWon} cr won",
                    color = GamesColors.Success,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Text(
            text = "${entry.wins}",
            color = GamesColors.GoldLight,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(52.dp)
        )
        Text(
            text = "${entry.gamesPlayed}",
            color = GamesColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(84.dp)
        )
        Text(
            text = "${entry.winRatePercent}%",
            color = if (entry.winRatePercent >= 50) GamesColors.Success else GamesColors.TextMuted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.width(44.dp)
        )
    }
}

@Composable
private fun LudoLeaderboardEmptyState() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GamesColors.BgDark.copy(alpha = 0.6f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.EmojiEvents,
            contentDescription = null,
            tint = GamesColors.GoldLight.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Finish a Ludo match to record your Wins and Games Played on the leaderboard.",
            color = GamesColors.TextMuted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}
