package com.example.data.model

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

import kotlin.math.ceil

enum class GameType(val dbKey: String, val displayName: String) {
    LUDO("LUDO", "Ludo 1v1"),
    POOL("POOL", "8 Ball Pool 1v1");

    companion object {
        fun fromDbKey(raw: String?): GameType =
            entries.firstOrNull { it.dbKey.equals(raw?.trim(), ignoreCase = true) } ?: LUDO
    }
}

enum class GamePlayMode(val label: String) {
    SAME_DEVICE("Friend 1v1"),
    VS_COMPUTER("vs Computer"),
    ONLINE("Online Room")
}

data class ArcadePotBreakdown(
    val stakePerPlayer: Long,
    val totalPot: Long,
    val adminFee: Long,
    val winnerPayout: Long
)

object ArcadeEconomy {
    const val ADMIN_EMAIL = "syali6511@gmail.com"
    const val ADMIN_FEE_RATE = 0.05
    const val MIN_ADMIN_FEE_CREDITS = 2L
    val STAKE_OPTIONS: List<Long> = listOf(0L, 5L, 10L, 25L, 50L, 100L)
    val QUICK_REACTIONS: List<String> = listOf("🔥", "👏", "👑", "🎯", "😂", "⚡")

    fun computePotBreakdown(stakePerPlayer: Long): ArcadePotBreakdown {
        val cleanStake = stakePerPlayer.coerceAtLeast(0L)
        if (cleanStake == 0L) {
            return ArcadePotBreakdown(
                stakePerPlayer = 0L,
                totalPot = 0L,
                adminFee = 0L,
                winnerPayout = 0L
            )
        }
        val totalPot = cleanStake * 2L
        val fivePct = ceil(totalPot * ADMIN_FEE_RATE).toLong()
        val adminFee = maxOf(MIN_ADMIN_FEE_CREDITS, fivePct).coerceAtMost(totalPot - 1L)
        return ArcadePotBreakdown(
            stakePerPlayer = cleanStake,
            totalPot = totalPot,
            adminFee = adminFee,
            winnerPayout = totalPot - adminFee
        )
    }

    fun validateBoughtCreditsForStake(
        wallet: UserWallet?,
        stakeCredits: Long,
        isOwnerAccount: Boolean = false
    ): String? {
        if (stakeCredits <= 0L || isOwnerAccount) return null
        if (wallet == null || wallet.totalPurchased <= 0L) {
            return "Credits must be bought in Wallet (PKR) before entering staked matches."
        }
        if (wallet.balance < stakeCredits) {
            return "Need $stakeCredits bought credits (Balance: ${wallet.balance} cr). Top up in Wallet."
        }
        return null
    }
}

data class ArcadeLeaderboardEntry(
    val playerKey: String,
    val playerName: String,
    val wins: Int,
    val gamesPlayed: Int = wins,
    val creditsWon: Long = 0L
) {
    val winRatePercent: Int
        get() = if (gamesPlayed <= 0) 0 else ((wins.coerceAtLeast(0) * 100f) / gamesPlayed).toInt().coerceIn(0, 100)
}

object LudoLeaderboardStore {
    private fun escapeJson(value: String): String = buildString(value.length + 8) {
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) {
                    append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    append(ch)
                }
            }
        }
    }

    fun serialize(entries: List<ArcadeLeaderboardEntry>): String = buildString {
        append('[')
        entries.forEachIndexed { idx, e ->
            if (idx > 0) append(',')
            val safeWins = e.wins.coerceAtLeast(0)
            val safePlayed = e.gamesPlayed.coerceAtLeast(safeWins)
            val safeCredits = e.creditsWon.coerceAtLeast(0L)
            append("{\"playerKey\":\"").append(escapeJson(e.playerKey)).append('"')
            append(",\"playerName\":\"").append(escapeJson(e.playerName)).append('"')
            append(",\"wins\":").append(safeWins)
            append(",\"gamesPlayed\":").append(safePlayed)
            append(",\"creditsWon\":").append(safeCredits)
            append('}')
        }
        append(']')
    }

    fun parse(raw: String?): List<ArcadeLeaderboardEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val s = raw.trim()
            if (!s.startsWith('[') || !s.endsWith(']')) return emptyList()
            val items = mutableListOf<ArcadeLeaderboardEntry>()
            var i = 1
            val n = s.length - 1

            fun skipWs() {
                while (i < n && s[i].isWhitespace()) i++
            }

            fun readJsonString(): String? {
                skipWs()
                if (i >= n || s[i] != '"') return null
                i++
                val sb = StringBuilder()
                while (i < n) {
                    val c = s[i++]
                    when (c) {
                        '"' -> return sb.toString()
                        '\\' -> {
                            if (i >= n) return null
                            when (val esc = s[i++]) {
                                '"', '\\', '/' -> sb.append(esc)
                                'n' -> sb.append('\n')
                                'r' -> sb.append('\r')
                                't' -> sb.append('\t')
                                'b' -> sb.append('\b')
                                'u' -> {
                                    if (i + 4 <= n) {
                                        val code = s.substring(i, i + 4).toIntOrNull(16)
                                        if (code != null) sb.append(code.toChar())
                                        i += 4
                                    }
                                }
                                else -> sb.append(esc)
                            }
                        }
                        else -> sb.append(c)
                    }
                }
                return null
            }

            fun readScalarToken(): String {
                skipWs()
                val start = i
                while (i < n && s[i] != ',' && s[i] != '}' && !s[i].isWhitespace()) i++
                return s.substring(start, i)
            }

            while (i < n) {
                skipWs()
                if (i < n && s[i] == ',') { i++; continue }
                if (i >= n || s[i] != '{') { i++; continue }
                i++
                val fields = hashMapOf<String, String>()
                while (i < n) {
                    skipWs()
                    if (i < n && s[i] == '}') { i++; break }
                    if (i < n && s[i] == ',') { i++; continue }
                    val key = readJsonString() ?: break
                    skipWs()
                    if (i < n && s[i] == ':') i++ else break
                    skipWs()
                    val valStr = if (i < n && s[i] == '"') {
                        readJsonString().orEmpty()
                    } else {
                        readScalarToken()
                    }
                    fields[key] = valStr
                }
                val key = fields["playerKey"]?.trim().orEmpty()
                val name = fields["playerName"]?.trim().orEmpty()
                if (key.isNotBlank() && name.isNotBlank()) {
                    val wins = (fields["wins"]?.toIntOrNull() ?: 0).coerceAtLeast(0)
                    val played = (fields["gamesPlayed"]?.toIntOrNull() ?: wins).coerceAtLeast(wins)
                    val credits = (fields["creditsWon"]?.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                    items.add(
                        ArcadeLeaderboardEntry(
                            playerKey = key,
                            playerName = name,
                            wins = wins,
                            gamesPlayed = played,
                            creditsWon = credits
                        )
                    )
                }
            }
            sortEntries(items)
        }.getOrDefault(emptyList())
    }

    fun recordMatch(
        existing: List<ArcadeLeaderboardEntry>,
        winnerKey: String,
        winnerName: String,
        loserKey: String? = null,
        loserName: String? = null,
        creditsWon: Long = 0L
    ): List<ArcadeLeaderboardEntry> {
        val map = existing.associateBy { it.playerKey }.toMutableMap()
        val cleanWinnerKey = winnerKey.trim()
        val cleanWinnerName = winnerName.trim().ifBlank { "Player" }
        if (cleanWinnerKey.isNotBlank()) {
            val prev = map[cleanWinnerKey]
            val nextWins = (prev?.wins ?: 0) + 1
            val nextPlayed = maxOf((prev?.gamesPlayed ?: 0) + 1, nextWins)
            map[cleanWinnerKey] = ArcadeLeaderboardEntry(
                playerKey = cleanWinnerKey,
                playerName = cleanWinnerName,
                wins = nextWins,
                gamesPlayed = nextPlayed,
                creditsWon = (prev?.creditsWon ?: 0L) + creditsWon.coerceAtLeast(0L)
            )
        }
        val cleanLoserKey = loserKey?.trim().orEmpty()
        val cleanLoserName = loserName?.trim().orEmpty().ifBlank { "Opponent" }
        if (cleanLoserKey.isNotBlank() && cleanLoserKey != cleanWinnerKey) {
            val prev = map[cleanLoserKey]
            val prevWins = prev?.wins ?: 0
            map[cleanLoserKey] = ArcadeLeaderboardEntry(
                playerKey = cleanLoserKey,
                playerName = cleanLoserName,
                wins = prevWins,
                gamesPlayed = maxOf((prev?.gamesPlayed ?: 0) + 1, prevWins),
                creditsWon = prev?.creditsWon ?: 0L
            )
        }
        return sortEntries(map.values.toList())
    }

    fun merge(
        local: List<ArcadeLeaderboardEntry>,
        remote: List<ArcadeLeaderboardEntry>
    ): List<ArcadeLeaderboardEntry> {
        val map = linkedMapOf<String, ArcadeLeaderboardEntry>()
        local.forEach { map[it.playerKey] = it }
        remote.forEach { r ->
            val prev = map[r.playerKey]
            if (prev == null) {
                map[r.playerKey] = r
            } else {
                val bestWins = maxOf(prev.wins, r.wins)
                val bestPlayed = maxOf(prev.gamesPlayed, r.gamesPlayed, bestWins)
                map[r.playerKey] = ArcadeLeaderboardEntry(
                    playerKey = r.playerKey,
                    playerName = r.playerName.ifBlank { prev.playerName },
                    wins = bestWins,
                    gamesPlayed = bestPlayed,
                    creditsWon = maxOf(prev.creditsWon, r.creditsWon)
                )
            }
        }
        return sortEntries(map.values.toList())
    }

    fun sortEntries(entries: List<ArcadeLeaderboardEntry>): List<ArcadeLeaderboardEntry> =
        entries.sortedWith(
            compareByDescending<ArcadeLeaderboardEntry> { it.wins }
                .thenByDescending { it.winRatePercent }
                .thenByDescending { it.gamesPlayed }
                .thenByDescending { it.creditsWon }
                .thenBy { it.playerName.lowercase() }
        )
}

data class ArcadeInvitePayload(
    val game: GameType,
    val roomCode: String,
    val stakeCredits: Long
)

object ArcadeInviteCodec {
    private const val PREFIX = "[ARCADE_INVITE|"

    fun encodeInviteMessage(game: GameType, roomCode: String, stakeCredits: Long): String {
        val stakeText = if (stakeCredits > 0L) "$stakeCredits cr Stake" else "Free Match"
        return "$PREFIX${game.dbKey}|${roomCode.trim()}|${stakeCredits.coerceAtLeast(0L)}] 🎮 Join my ${game.displayName} Room #$roomCode ($stakeText)!"
    }

    fun parseInviteMessage(rawText: String?): ArcadeInvitePayload? {
        val text = rawText?.trim() ?: return null
        if (!text.startsWith(PREFIX)) return null
        val endIdx = text.indexOf(']')
        if (endIdx <= PREFIX.length) return null
        val parts = text.substring(PREFIX.length, endIdx).split('|')
        if (parts.size < 2) return null
        val game = GameType.fromDbKey(parts[0])
        val code = parts[1].trim()
        if (code.length != 6 || !code.all { it.isDigit() }) return null
        val stake = parts.getOrNull(2)?.trim()?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        return ArcadeInvitePayload(game = game, roomCode = code, stakeCredits = stake)
    }
}

data class GameRoom(
    val id: String = "",
    val code: String = "",
    val game: GameType = GameType.LUDO,
    val player1Uid: String = "",
    val player1Name: String = "Player 1",
    val player2Uid: String = "",
    val player2Name: String = "",
    val status: String = "WAITING", // WAITING | PLAYING | FINISHED
    val stateMap: Map<String, Any?> = emptyMap(),
    val turn: Int = 1,
    val winner: String = "",
    val winnerUid: String = "",
    val stakeCredits: Long = 0L,
    val adminFeeCredits: Long = 0L,
    val winnerPayoutCredits: Long = 0L,
    val settled: Boolean = false
) {
    val isStaked: Boolean get() = stakeCredits > 0L
    val breakdown: ArcadePotBreakdown get() = ArcadeEconomy.computePotBreakdown(stakeCredits)
}

// ============================================================================
// LUDO 1v1 ENGINE (2 Players: Player 1 Red, Player 2 Blue, 2 Tokens each)
// ============================================================================

data class LudoGameState(
    val p1Tokens: List<Int> = listOf(-1, -1), // -1 = Base, 0..50 = Outer Track, 51..55 = Home Stretch, 56 = Finished
    val p2Tokens: List<Int> = listOf(-1, -1),
    val currentTurn: Int = 1, // 1 = Red, 2 = Blue
    val diceValue: Int = 1,
    val hasRolled: Boolean = false,
    val winner: Int = 0, // 0 = None, 1 = Red, 2 = Blue
    val statusMessage: String = "Red's turn — Roll the dice!",
    val moveSeq: Int = 0,
    val reactionEmoji: String = "",
    val reactionBy: String = "",
    val reactionSeq: Int = 0
)

object LudoEngine {
    const val TOKEN_BASE = -1
    const val TRACK_LEN = 52
    const val HOME_STRETCH_START = 51
    const val FINISH_PROGRESS = 56
    const val P1_START_OFFSET = 0
    const val P2_START_OFFSET = 26

    val SAFE_GLOBAL_INDICES = setOf(0, 8, 13, 21, 26, 34, 39, 47)

    val OUTER_TRACK_COORDS: List<Pair<Int, Int>> = listOf(
        // Red arm top row -> center (0..4)
        1 to 6, 2 to 6, 3 to 6, 4 to 6, 5 to 6,
        // Top arm left col up (5..10)
        6 to 5, 6 to 4, 6 to 3, 6 to 2, 6 to 1, 6 to 0,
        // Top turn (11..12)
        7 to 0, 8 to 0,
        // Top arm right col down (13..17)
        8 to 1, 8 to 2, 8 to 3, 8 to 4, 8 to 5,
        // Right arm top row -> right (18..23)
        9 to 6, 10 to 6, 11 to 6, 12 to 6, 13 to 6, 14 to 6,
        // Right turn (24..25)
        14 to 7, 14 to 8,
        // Right arm bottom row <- left (26..30)
        13 to 8, 12 to 8, 11 to 8, 10 to 8, 9 to 8,
        // Bottom arm right col down (31..36)
        8 to 9, 8 to 10, 8 to 11, 8 to 12, 8 to 13, 8 to 14,
        // Bottom turn (37..38)
        7 to 14, 6 to 14,
        // Bottom arm left col up (39..43)
        6 to 13, 6 to 12, 6 to 11, 6 to 10, 6 to 9,
        // Left arm bottom row <- left (44..49)
        5 to 8, 4 to 8, 3 to 8, 2 to 8, 1 to 8, 0 to 8,
        // Left turn (50..51)
        0 to 7, 0 to 6
    )

    val P1_HOME_STRETCH_COORDS: List<Pair<Int, Int>> = listOf(
        1 to 7, 2 to 7, 3 to 7, 4 to 7, 5 to 7
    )

    val P2_HOME_STRETCH_COORDS: List<Pair<Int, Int>> = listOf(
        13 to 7, 12 to 7, 11 to 7, 10 to 7, 9 to 7
    )

    val P1_BASE_SPOTS: List<Pair<Float, Float>> = listOf(1.9f to 2.8f, 3.6f to 2.8f)
    val P2_BASE_SPOTS: List<Pair<Float, Float>> = listOf(10.9f to 11.8f, 12.6f to 11.8f)

    fun toGlobalTrackIndex(player: Int, progress: Int): Int? {
        if (progress !in 0 until HOME_STRETCH_START) return null
        val offset = if (player == 1) P1_START_OFFSET else P2_START_OFFSET
        return (offset + progress) % TRACK_LEN
    }

    fun tokenBoardPosition(player: Int, tokenIdx: Int, progress: Int): Pair<Float, Float> {
        return when {
            progress < 0 -> {
                val spots = if (player == 1) P1_BASE_SPOTS else P2_BASE_SPOTS
                spots.getOrElse(tokenIdx.coerceIn(0, 1)) { spots[0] }
            }
            progress < HOME_STRETCH_START -> {
                val g = toGlobalTrackIndex(player, progress) ?: 0
                val (cx, cy) = OUTER_TRACK_COORDS[g]
                (cx + 0.5f) to (cy + 0.5f)
            }
            progress < FINISH_PROGRESS -> {
                val stretchIdx = (progress - HOME_STRETCH_START).coerceIn(0, 4)
                val (cx, cy) = if (player == 1) {
                    P1_HOME_STRETCH_COORDS[stretchIdx]
                } else {
                    P2_HOME_STRETCH_COORDS[stretchIdx]
                }
                (cx + 0.5f) to (cy + 0.5f)
            }
            else -> {
                if (player == 1) {
                    (6.55f) to (6.95f + tokenIdx * 0.65f)
                } else {
                    (8.45f) to (7.35f + tokenIdx * 0.65f)
                }
            }
        }
    }

    fun getValidTokenIndices(state: LudoGameState): List<Int> {
        if (state.winner != 0 || !state.hasRolled) return emptyList()
        val tokens = if (state.currentTurn == 1) state.p1Tokens else state.p2Tokens
        val dice = state.diceValue
        return tokens.mapIndexedNotNull { idx, progress ->
            when {
                progress == TOKEN_BASE -> if (dice == 6) idx else null
                progress >= FINISH_PROGRESS -> null
                progress + dice <= FINISH_PROGRESS -> idx
                else -> null
            }
        }
    }

    fun applyRoll(
        state: LudoGameState,
        rolledDice: Int,
        p1Label: String = "Red",
        p2Label: String = "Blue"
    ): LudoGameState {
        if (state.winner != 0 || state.hasRolled) return state
        val safeDice = rolledDice.coerceIn(1, 6)
        val rolledState = state.copy(
            diceValue = safeDice,
            hasRolled = true,
            moveSeq = state.moveSeq + 1
        )
        val valid = getValidTokenIndices(rolledState)
        if (valid.isEmpty()) {
            val nextTurn = if (state.currentTurn == 1) 2 else 1
            val nextLabel = if (nextTurn == 1) p1Label else p2Label
            return rolledState.copy(
                currentTurn = nextTurn,
                hasRolled = false,
                statusMessage = "Rolled $safeDice — No moves! $nextLabel's turn"
            )
        }
        val activeLabel = if (state.currentTurn == 1) p1Label else p2Label
        return rolledState.copy(
            statusMessage = "$activeLabel rolled $safeDice — Tap a glowing token!"
        )
    }

    fun applyMove(
        state: LudoGameState,
        tokenIndex: Int,
        p1Label: String = "Red",
        p2Label: String = "Blue"
    ): LudoGameState {
        if (state.winner != 0 || !state.hasRolled) return state
        val valid = getValidTokenIndices(state)
        if (tokenIndex !in valid) return state

        val isP1 = state.currentTurn == 1
        val myTokens = (if (isP1) state.p1Tokens else state.p2Tokens).toMutableList()
        val oppTokens = (if (isP1) state.p2Tokens else state.p1Tokens).toMutableList()

        val oldProgress = myTokens[tokenIndex]
        val newProgress = if (oldProgress == TOKEN_BASE) 0 else oldProgress + state.diceValue
        myTokens[tokenIndex] = newProgress

        var captured = false
        val landedGlobal = toGlobalTrackIndex(state.currentTurn, newProgress)
        if (landedGlobal != null && landedGlobal !in SAFE_GLOBAL_INDICES) {
            val oppPlayer = if (isP1) 2 else 1
            for (i in oppTokens.indices) {
                val oppGlobal = toGlobalTrackIndex(oppPlayer, oppTokens[i])
                if (oppGlobal == landedGlobal) {
                    oppTokens[i] = TOKEN_BASE
                    captured = true
                }
            }
        }

        val newP1 = if (isP1) myTokens else oppTokens
        val newP2 = if (isP1) oppTokens else myTokens

        val finishedBoth = myTokens.all { it >= FINISH_PROGRESS }
        val activeLabel = if (isP1) p1Label else p2Label
        if (finishedBoth) {
            return state.copy(
                p1Tokens = newP1,
                p2Tokens = newP2,
                hasRolled = false,
                winner = state.currentTurn,
                statusMessage = "$activeLabel wins the match!",
                moveSeq = state.moveSeq + 1
            )
        }

        val gotExtraTurn = state.diceValue == 6
        val nextTurn = if (gotExtraTurn) state.currentTurn else if (isP1) 2 else 1
        val nextLabel = if (nextTurn == 1) p1Label else p2Label
        val reason = when {
            captured && gotExtraTurn -> "$activeLabel captured a token & rolled 6! Roll again"
            captured -> "$activeLabel captured opponent's token! $nextLabel's turn"
            newProgress == FINISH_PROGRESS && gotExtraTurn -> "Token home & rolled 6! $activeLabel rolls again"
            newProgress == FINISH_PROGRESS -> "Token reached home! $nextLabel's turn"
            gotExtraTurn -> "Rolled 6! Extra turn for $activeLabel"
            else -> "$nextLabel's turn — Roll the dice"
        }

        return state.copy(
            p1Tokens = newP1,
            p2Tokens = newP2,
            currentTurn = nextTurn,
            hasRolled = false,
            statusMessage = reason,
            moveSeq = state.moveSeq + 1
        )
    }

    fun chooseAiTokenIndex(state: LudoGameState): Int? {
        val valid = getValidTokenIndices(state)
        if (valid.isEmpty()) return null
        val isP1 = state.currentTurn == 1
        val myTokens = if (isP1) state.p1Tokens else state.p2Tokens
        val oppTokens = if (isP1) state.p2Tokens else state.p1Tokens
        val oppPlayer = if (isP1) 2 else 1

        return valid.maxByOrNull { idx ->
            val oldP = myTokens[idx]
            val newP = if (oldP == TOKEN_BASE) 0 else oldP + state.diceValue
            val landedGlobal = toGlobalTrackIndex(state.currentTurn, newP)
            var score = newP
            if (newP == FINISH_PROGRESS) score += 200
            if (oldP == TOKEN_BASE) score += 120
            if (landedGlobal != null && landedGlobal !in SAFE_GLOBAL_INDICES) {
                val hitsOpp = oppTokens.any { toGlobalTrackIndex(oppPlayer, it) == landedGlobal }
                if (hitsOpp) score += 160
            } else if (landedGlobal in SAFE_GLOBAL_INDICES) {
                score += 40
            }
            if (newP >= HOME_STRETCH_START) score += 70
            score
        }
    }

    fun stateToMap(state: LudoGameState): Map<String, Any?> = linkedMapOf(
        "p1_0" to state.p1Tokens.getOrElse(0) { -1 },
        "p1_1" to state.p1Tokens.getOrElse(1) { -1 },
        "p2_0" to state.p2Tokens.getOrElse(0) { -1 },
        "p2_1" to state.p2Tokens.getOrElse(1) { -1 },
        "turn" to state.currentTurn,
        "dice" to state.diceValue,
        "rolled" to state.hasRolled,
        "winner" to state.winner,
        "msg" to state.statusMessage,
        "seq" to state.moveSeq,
        "rx" to state.reactionEmoji,
        "rxBy" to state.reactionBy,
        "rxSeq" to state.reactionSeq
    )

    fun stateFromMap(map: Map<String, Any?>, fallbackTurn: Int = 1): LudoGameState {
        if (map.isEmpty()) return LudoGameState(currentTurn = fallbackTurn.coerceIn(1, 2))
        fun intVal(key: String, def: Int): Int = when (val v = map[key]) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: def
            else -> def
        }
        fun boolVal(key: String, def: Boolean): Boolean = when (val v = map[key]) {
            is Boolean -> v
            is String -> v.equals("true", ignoreCase = true)
            else -> def
        }
        return LudoGameState(
            p1Tokens = listOf(intVal("p1_0", -1), intVal("p1_1", -1)),
            p2Tokens = listOf(intVal("p2_0", -1), intVal("p2_1", -1)),
            currentTurn = intVal("turn", fallbackTurn).coerceIn(1, 2),
            diceValue = intVal("dice", 1).coerceIn(1, 6),
            hasRolled = boolVal("rolled", false),
            winner = intVal("winner", 0).coerceIn(0, 2),
            statusMessage = map["msg"]?.toString()?.takeIf { it.isNotBlank() }
                ?: "Tap roll to play",
            moveSeq = intVal("seq", 0),
            reactionEmoji = map["rx"]?.toString().orEmpty(),
            reactionBy = map["rxBy"]?.toString().orEmpty(),
            reactionSeq = intVal("rxSeq", 0)
        )
    }
}

// ============================================================================
// 8 BALL POOL 1v1 ENGINE (Canvas table, 6 pockets, cue + 1..15 balls, physics)
// ============================================================================

enum class PoolGroup {
    OPEN,
    SOLIDS,  // Balls 1..7
    STRIPES; // Balls 9..15

    fun opposite(): PoolGroup = when (this) {
        SOLIDS -> STRIPES
        STRIPES -> SOLIDS
        OPEN -> OPEN
    }
}

data class PoolBall(
    val number: Int, // 0 = cue, 1..7 = solids, 8 = eight-ball, 9..15 = stripes
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val potted: Boolean = false
) {
    val isCue: Boolean get() = number == 0
    val isEight: Boolean get() = number == 8
    val isSolid: Boolean get() = number in 1..7
    val isStripe: Boolean get() = number in 9..15
}

data class PoolGameState(
    val balls: List<PoolBall> = PoolEngine.createInitialRack(),
    val currentTurn: Int = 1, // 1 or 2
    val p1Group: PoolGroup = PoolGroup.OPEN,
    val p2Group: PoolGroup = PoolGroup.OPEN,
    val ballInHand: Boolean = false,
    val winner: Int = 0, // 0 = playing, 1 = P1 won, 2 = P2 won
    val statusMessage: String = "Break shot! Drag from cue ball to aim",
    val shotSeq: Int = 0,
    val reactionEmoji: String = "",
    val reactionBy: String = "",
    val reactionSeq: Int = 0
)

data class PoolShotResolution(
    val nextState: PoolGameState,
    val pottedThisShot: List<Int>
)

object PoolEngine {
    const val TABLE_W = 560f
    const val TABLE_H = 1000f
    const val CUSHION = 44f
    const val BALL_RADIUS = 14.5f
    const val POCKET_RADIUS = 25f
    const val MAX_SHOT_SPEED = 29f
    const val FRICTION = 0.986f
    const val MIN_SPEED_EPS = 0.08f
    const val RESTITUTION_WALL = 0.82f
    const val RESTITUTION_BALL = 0.96f

    val POCKETS: List<Pair<Float, Float>> = listOf(
        CUSHION to CUSHION,
        (TABLE_W - CUSHION) to CUSHION,
        (CUSHION - 6f) to (TABLE_H / 2f),
        (TABLE_W - CUSHION + 6f) to (TABLE_H / 2f),
        CUSHION to (TABLE_H - CUSHION),
        (TABLE_W - CUSHION) to (TABLE_H - CUSHION)
    )

    fun createInitialRack(): List<PoolBall> {
        val list = mutableListOf<PoolBall>()
        val cueX = TABLE_W / 2f
        val cueY = TABLE_H * 0.76f
        list.add(PoolBall(number = 0, x = cueX, y = cueY))

        val apexX = TABLE_W / 2f
        val apexY = TABLE_H * 0.28f
        val dx = BALL_RADIUS * 2.06f
        val dy = BALL_RADIUS * 1.80f

        // Classic balanced 8-ball rack order (apex = 1, center = 8, bottom corners = solid 7 & stripe 15)
        val rackOrder = listOf(
            1,
            9, 2,
            3, 8, 10,
            11, 4, 12, 5,
            6, 13, 14, 7, 15
        )
        var k = 0
        for (row in 0 until 5) {
            val count = row + 1
            val rowY = apexY - row * dy
            val startX = apexX - (count - 1) * dx / 2f
            for (col in 0 until count) {
                val num = rackOrder[k++]
                list.add(PoolBall(number = num, x = startX + col * dx, y = rowY))
            }
        }
        return list
    }

    fun anyBallMoving(balls: List<PoolBall>): Boolean =
        balls.any { !it.potted && (abs(it.vx) > MIN_SPEED_EPS || abs(it.vy) > MIN_SPEED_EPS) }

    fun stepPhysics(
        balls: List<PoolBall>,
        onFirstCueHit: (Int) -> Unit = {},
        onPocketed: (Int) -> Unit = {}
    ): List<PoolBall> {
        val work = balls.map { it.copy() }.toMutableList()
        val subSteps = 4

        repeat(subSteps) {
            val subFriction = FRICTION.toDouble().pow(1.0 / subSteps).toFloat()

            // 1. Move + pocket + rail collisions
            for (i in work.indices) {
                val b = work[i]
                if (b.potted) continue
                var nx = b.x + b.vx / subSteps
                var ny = b.y + b.vy / subSteps
                var nvx = b.vx * subFriction
                var nvy = b.vy * subFriction

                if (hypot(nvx, nvy) < MIN_SPEED_EPS) {
                    nvx = 0f
                    nvy = 0f
                }

                // Pocket check
                var fellInPocket = false
                for ((px, py) in POCKETS) {
                    if (hypot(nx - px, ny - py) <= POCKET_RADIUS) {
                        fellInPocket = true
                        break
                    }
                }
                if (fellInPocket) {
                    work[i] = b.copy(x = nx, y = ny, vx = 0f, vy = 0f, potted = true)
                    onPocketed(b.number)
                    continue
                }

                // Near pocket mouth opening tolerance (don't bounce off rail inside pocket mouth)
                val nearTopOrBottomCorner = (nx < CUSHION + POCKET_RADIUS || nx > TABLE_W - CUSHION - POCKET_RADIUS) &&
                    (ny < CUSHION + POCKET_RADIUS || ny > TABLE_H - CUSHION - POCKET_RADIUS)
                val nearSideMouth = abs(ny - TABLE_H / 2f) < POCKET_RADIUS * 1.1f

                val minX = CUSHION + BALL_RADIUS
                val maxX = TABLE_W - CUSHION - BALL_RADIUS
                val minY = CUSHION + BALL_RADIUS
                val maxY = TABLE_H - CUSHION - BALL_RADIUS

                if (!nearSideMouth && !nearTopOrBottomCorner) {
                    if (nx < minX) {
                        nx = minX
                        nvx = abs(nvx) * RESTITUTION_WALL
                    } else if (nx > maxX) {
                        nx = maxX
                        nvx = -abs(nvx) * RESTITUTION_WALL
                    }
                }
                if (!nearTopOrBottomCorner) {
                    if (ny < minY) {
                        ny = minY
                        nvy = abs(nvy) * RESTITUTION_WALL
                    } else if (ny > maxY) {
                        ny = maxY
                        nvy = -abs(nvy) * RESTITUTION_WALL
                    }
                }

                work[i] = b.copy(x = nx, y = ny, vx = nvx, vy = nvy)
            }

            // 2. Ball-to-ball elastic collisions
            val minDist = BALL_RADIUS * 2f
            for (i in 0 until work.size) {
                val a = work[i]
                if (a.potted) continue
                for (j in i + 1 until work.size) {
                    val b = work[j]
                    if (b.potted) continue
                    val dx = b.x - a.x
                    val dy = b.y - a.y
                    val dist = hypot(dx, dy)
                    if (dist < minDist && dist > 0.0001f) {
                        if (a.isCue) onFirstCueHit(b.number)
                        else if (b.isCue) onFirstCueHit(a.number)

                        val nx = dx / dist
                        val ny = dy / dist
                        val overlap = (minDist - dist) * 0.5f

                        val ax = a.x - nx * overlap
                        val ay = a.y - ny * overlap
                        val bx = b.x + nx * overlap
                        val by = b.y + ny * overlap

                        val rvx = b.vx - a.vx
                        val rvy = b.vy - a.vy
                        val velAlongNormal = rvx * nx + rvy * ny

                        var avx = a.vx
                        var avy = a.vy
                        var bvx = b.vx
                        var bvy = b.vy

                        if (velAlongNormal < 0f) {
                            val impulse = -(1f + RESTITUTION_BALL) * velAlongNormal / 2f
                            avx -= impulse * nx
                            avy -= impulse * ny
                            bvx += impulse * nx
                            bvy += impulse * ny
                        }

                        work[i] = a.copy(x = ax, y = ay, vx = avx, vy = avy)
                        work[j] = b.copy(x = bx, y = by, vx = bvx, vy = bvy)
                    }
                }
            }
        }
        return work
    }

    fun respawnCueBall(balls: List<PoolBall>): List<PoolBall> {
        val candidates = listOf(
            (TABLE_W / 2f) to (TABLE_H * 0.76f),
            (TABLE_W / 2f - 40f) to (TABLE_H * 0.76f),
            (TABLE_W / 2f + 40f) to (TABLE_H * 0.76f),
            (TABLE_W / 2f) to (TABLE_H * 0.62f),
            (TABLE_W / 2f) to (TABLE_H * 0.84f)
        )
        val spot = candidates.firstOrNull { (cx, cy) ->
            balls.none { !it.potted && !it.isCue && hypot(it.x - cx, it.y - cy) < BALL_RADIUS * 2.2f }
        } ?: candidates[0]
        return balls.map { b ->
            if (b.isCue) b.copy(x = spot.first, y = spot.second, vx = 0f, vy = 0f, potted = false)
            else b
        }
    }

    fun canPlaceCueBallAt(balls: List<PoolBall>, x: Float, y: Float): Boolean {
        val minX = CUSHION + BALL_RADIUS + 2f
        val maxX = TABLE_W - CUSHION - BALL_RADIUS - 2f
        val minY = CUSHION + BALL_RADIUS + 2f
        val maxY = TABLE_H - CUSHION - BALL_RADIUS - 2f
        if (x !in minX..maxX || y !in minY..maxY) return false
        return balls.none { !it.potted && !it.isCue && hypot(it.x - x, it.y - y) < BALL_RADIUS * 2.15f }
    }

    fun remainingGroupCount(balls: List<PoolBall>, group: PoolGroup): Int = when (group) {
        PoolGroup.SOLIDS -> balls.count { !it.potted && it.isSolid }
        PoolGroup.STRIPES -> balls.count { !it.potted && it.isStripe }
        PoolGroup.OPEN -> balls.count { !it.potted && (it.isSolid || it.isStripe) }
    }

    fun evaluateShotOutcome(
        beforeState: PoolGameState,
        settledBalls: List<PoolBall>,
        pottedNumbers: List<Int>,
        firstHitBallNumber: Int?,
        p1Label: String = "Player 1",
        p2Label: String = "Player 2"
    ): PoolShotResolution {
        val activePlayer = beforeState.currentTurn
        val otherPlayer = if (activePlayer == 1) 2 else 1
        val activeLabel = if (activePlayer == 1) p1Label else p2Label
        val otherLabel = if (otherPlayer == 1) p1Label else p2Label

        val activeGroupBefore = if (activePlayer == 1) beforeState.p1Group else beforeState.p2Group
        val cuePotted = 0 in pottedNumbers
        val eightPotted = 8 in pottedNumbers
        val solidPotted = pottedNumbers.any { it in 1..7 }
        val stripePotted = pottedNumbers.any { it in 9..15 }

        // Check if player hit an illegal first ball
        val groupRemainingBefore = if (activeGroupBefore != PoolGroup.OPEN) {
            remainingGroupCount(beforeState.balls, activeGroupBefore)
        } else 7

        val wrongFirstHit = when {
            firstHitBallNumber == null -> true // missed all balls
            activeGroupBefore == PoolGroup.OPEN -> firstHitBallNumber == 8
            groupRemainingBefore > 0 -> {
                if (activeGroupBefore == PoolGroup.SOLIDS) firstHitBallNumber !in 1..7
                else firstHitBallNumber !in 9..15
            }
            else -> firstHitBallNumber != 8
        }

        val finalBalls = if (cuePotted) respawnCueBall(settledBalls) else settledBalls
        val isFoul = cuePotted || wrongFirstHit

        // 8-ball potted check
        if (eightPotted) {
            val clearedOwnGroup = activeGroupBefore != PoolGroup.OPEN && groupRemainingBefore == 0
            val wonCleanly = clearedOwnGroup && !isFoul
            val winner = if (wonCleanly) activePlayer else otherPlayer
            val winnerLabel = if (winner == 1) p1Label else p2Label
            val msg = if (wonCleanly) {
                "$winnerLabel sinks the 8-Ball and wins!"
            } else if (cuePotted) {
                "Scratch on 8-Ball! $winnerLabel wins!"
            } else {
                "Early 8-Ball pot! $winnerLabel wins!"
            }
            return PoolShotResolution(
                nextState = beforeState.copy(
                    balls = finalBalls,
                    winner = winner,
                    ballInHand = false,
                    statusMessage = msg,
                    shotSeq = beforeState.shotSeq + 1
                ),
                pottedThisShot = pottedNumbers
            )
        }

        // Group assignment on open table (when no foul and a colored ball fell)
        var newP1Group = beforeState.p1Group
        var newP2Group = beforeState.p2Group
        var groupNotice = ""
        if (activeGroupBefore == PoolGroup.OPEN && !isFoul) {
            val firstGroupBall = pottedNumbers.firstOrNull { it in 1..7 || it in 9..15 }
            if (firstGroupBall != null) {
                val chosen = if (firstGroupBall in 1..7) PoolGroup.SOLIDS else PoolGroup.STRIPES
                if (activePlayer == 1) {
                    newP1Group = chosen
                    newP2Group = chosen.opposite()
                } else {
                    newP2Group = chosen
                    newP1Group = chosen.opposite()
                }
                groupNotice = "$activeLabel is ${chosen.name.lowercase().replaceFirstChar { it.uppercase() }}! "
            }
        }

        val activeGroupAfter = if (activePlayer == 1) newP1Group else newP2Group
        val pottedOwnBall = when (activeGroupAfter) {
            PoolGroup.SOLIDS -> solidPotted
            PoolGroup.STRIPES -> stripePotted
            PoolGroup.OPEN -> solidPotted || stripePotted
        }

        val keepTurn = !isFoul && pottedOwnBall
        val nextTurn = if (keepTurn) activePlayer else otherPlayer
        val nextLabel = if (nextTurn == 1) p1Label else p2Label

        val status = when {
            cuePotted -> "Scratch foul! $nextLabel has ball in hand"
            wrongFirstHit -> "Foul (missed target ball)! $nextLabel has ball in hand"
            keepTurn -> "${groupNotice}Nice pot! $activeLabel shoots again"
            else -> "$nextLabel's turn"
        }

        return PoolShotResolution(
            nextState = beforeState.copy(
                balls = finalBalls,
                currentTurn = nextTurn,
                p1Group = newP1Group,
                p2Group = newP2Group,
                ballInHand = isFoul,
                winner = 0,
                statusMessage = status,
                shotSeq = beforeState.shotSeq + 1
            ),
            pottedThisShot = pottedNumbers
        )
    }

    fun computeBestAiShot(state: PoolGameState): Pair<Float, Float> {
        val cue = state.balls.firstOrNull { it.isCue && !it.potted }
            ?: return 0f to -16f
        val myGroup = if (state.currentTurn == 1) state.p1Group else state.p2Group
        val targets = when (myGroup) {
            PoolGroup.OPEN -> state.balls.filter { !it.potted && !it.isCue && !it.isEight }
            PoolGroup.SOLIDS -> {
                val rem = state.balls.filter { !it.potted && it.isSolid }
                rem.ifEmpty { state.balls.filter { !it.potted && it.isEight } }
            }
            PoolGroup.STRIPES -> {
                val rem = state.balls.filter { !it.potted && it.isStripe }
                rem.ifEmpty { state.balls.filter { !it.potted && it.isEight } }
            }
        }
        if (targets.isEmpty()) return 0f to -14f

        var bestScore = Float.NEGATIVE_INFINITY
        var bestVx = 0f
        var bestVy = -14f

        for (target in targets) {
            for ((px, py) in POCKETS) {
                val toPocketX = px - target.x
                val toPocketY = py - target.y
                val pocketDist = hypot(toPocketX, toPocketY).coerceAtLeast(1f)
                val uPx = toPocketX / pocketDist
                val uPy = toPocketY / pocketDist

                // Ghost cue impact spot behind target ball
                val ghostX = target.x - uPx * (BALL_RADIUS * 2f)
                val ghostY = target.y - uPy * (BALL_RADIUS * 2f)

                val toGhostX = ghostX - cue.x
                val toGhostY = ghostY - cue.y
                val cueDist = hypot(toGhostX, toGhostY).coerceAtLeast(1f)
                val uCx = toGhostX / cueDist
                val uCy = toGhostY / cueDist

                // Alignment dot product (1.0 = dead straight)
                val alignment = uCx * uPx + uCy * uPy
                if (alignment < 0.25f) continue

                val score = alignment * 100f - (cueDist + pocketDist) * 0.05f
                if (score > bestScore) {
                    bestScore = score
                    val speed = (12f + (cueDist + pocketDist) * 0.014f).coerceIn(11f, MAX_SHOT_SPEED * 0.88f)
                    val jitter = (Random.nextFloat() - 0.5f) * 0.03f
                    val angle = kotlin.math.atan2(uCy, uCx) + jitter
                    bestVx = cos(angle) * speed
                    bestVy = sin(angle) * speed
                }
            }
        }
        if (bestScore == Float.NEGATIVE_INFINITY) {
            val fallback = targets.minByOrNull { hypot(it.x - cue.x, it.y - cue.y) } ?: return 0f to -14f
            val dx = fallback.x - cue.x
            val dy = fallback.y - cue.y
            val d = hypot(dx, dy).coerceAtLeast(1f)
            return (dx / d) * 16f to (dy / d) * 16f
        }
        return bestVx to bestVy
    }

    fun stateToMap(state: PoolGameState): Map<String, Any?> {
        val ballsList = state.balls.map { b ->
            linkedMapOf(
                "n" to b.number,
                "x" to ((b.x * 10f).toInt() / 10.0),
                "y" to ((b.y * 10f).toInt() / 10.0),
                "p" to b.potted
            )
        }
        return linkedMapOf(
            "balls" to ballsList,
            "turn" to state.currentTurn,
            "p1g" to state.p1Group.name,
            "p2g" to state.p2Group.name,
            "bih" to state.ballInHand,
            "winner" to state.winner,
            "msg" to state.statusMessage,
            "seq" to state.shotSeq,
            "rx" to state.reactionEmoji,
            "rxBy" to state.reactionBy,
            "rxSeq" to state.reactionSeq
        )
    }

    fun stateFromMap(map: Map<String, Any?>, fallbackTurn: Int = 1): PoolGameState {
        if (map.isEmpty()) return PoolGameState(currentTurn = fallbackTurn.coerceIn(1, 2))
        fun intVal(key: String, def: Int): Int = when (val v = map[key]) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: def
            else -> def
        }
        fun boolVal(key: String, def: Boolean): Boolean = when (val v = map[key]) {
            is Boolean -> v
            is String -> v.equals("true", ignoreCase = true)
            else -> def
        }
        fun groupVal(key: String): PoolGroup {
            val s = map[key]?.toString().orEmpty()
            return PoolGroup.entries.firstOrNull { it.name.equals(s, ignoreCase = true) } ?: PoolGroup.OPEN
        }
        @Suppress("UNCHECKED_CAST")
        val rawBalls = (map["balls"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val num = (m["n"] as? Number)?.toInt() ?: m["n"]?.toString()?.toIntOrNull() ?: return@mapNotNull null
            val bx = (m["x"] as? Number)?.toFloat() ?: m["x"]?.toString()?.toFloatOrNull() ?: return@mapNotNull null
            val by = (m["y"] as? Number)?.toFloat() ?: m["y"]?.toString()?.toFloatOrNull() ?: return@mapNotNull null
            val bp = when (val p = m["p"]) {
                is Boolean -> p
                is String -> p.equals("true", ignoreCase = true)
                else -> false
            }
            PoolBall(number = num, x = bx, y = by, potted = bp)
        }.orEmpty()

        return PoolGameState(
            balls = if (rawBalls.size >= 2) rawBalls else createInitialRack(),
            currentTurn = intVal("turn", fallbackTurn).coerceIn(1, 2),
            p1Group = groupVal("p1g"),
            p2Group = groupVal("p2g"),
            ballInHand = boolVal("bih", false),
            winner = intVal("winner", 0).coerceIn(0, 2),
            statusMessage = map["msg"]?.toString()?.takeIf { it.isNotBlank() }
                ?: "Drag from cue ball to shoot",
            shotSeq = intVal("seq", 0),
            reactionEmoji = map["rx"]?.toString().orEmpty(),
            reactionBy = map["rxBy"]?.toString().orEmpty(),
            reactionSeq = intVal("rxSeq", 0)
        )
    }
}
