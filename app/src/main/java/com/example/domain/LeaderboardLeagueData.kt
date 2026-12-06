package com.example.domain

import com.example.data.LeaderboardPeerEntity
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Top 200 Realistic Leaderboard roster.
 *
 * Rules:
 * - 200 users smoothly span from 2,000,000 ETB (200,000 GOAT Coins) at #1 down to
 *   1,000 ETB (100 GOAT Coins) at #200 with a realistic exponential progression.
 * - Top 56 All-Time earners stay above 250,000 ETB (> 25,000 GOAT Coins).
 * - Any user earning strictly above 1,000 ETB (> 100 GOAT Coins) enters the Top 200 list
 *   at their real earnings rank.
 * - Users earning 1,000 ETB or less rank after #200 (#201+, factoring in silent inviter
 *   rank + inviter code copy count when invited).
 */
object LeaderboardLeagueData {

    const val ELITE_TOP_COUNT = 200

    /** Top earner target: 2,000,000 ETB = 200,000 GOAT Coins (at 10 ETB per coin). */
    const val TOP_200_CEILING_COINS = 200_000

    /** Top 200 entry threshold: 1,000 ETB = 100 GOAT Coins (at 10 ETB per coin). */
    const val TOP_200_FLOOR_COINS = 100

    /** 250,000 ETB / 10 ETB per coin = 25,000 GOAT Coins (Top 56 All-Time threshold). */
    const val MIN_ELITE_COINS_EXCLUSIVE = 25_000

    private val firstNames: List<String> = listOf(
        "Dawit",
        "Selamawit",
        "Bereket",
        "Tigist",
        "Yohannes",
        "Hanna",
        "Natnael",
        "Meron",
        "Rediet",
        "Abebe",
        "Rahel",
        "Elias",
        "Bethlehem",
        "Samuel",
        "Kidist",
        "Henok",
        "Mekdes",
        "Biniam",
        "Tsion",
        "Abel",
        "Hiwot",
        "Mikias",
        "Kalkidan",
        "Nahom",
        "Mahlet",
    )

    private val lastNames: List<String> = listOf(
        "Mekonnen",
        "Tadesse",
        "Tesfaye",
        "Hailu",
        "Alemu",
        "Girma",
        "Bekele",
        "Kebede",
        "Solomon",
        "Desta",
        "Worku",
        "Assefa",
        "Mengistu",
        "Fikadu",
        "Abera",
        "Tefera",
        "Getachew",
        "Mulatu",
        "Kassahun",
        "Negash",
    )

    private val eliteNames: List<String> = List(ELITE_TOP_COUNT) { idx ->
        val firstIdx = idx % firstNames.size // 25 distinct first names
        val batch = idx / firstNames.size    // 0..7
        // gcd(3, 20) == 1 ensures all 200 (firstName, lastName) pairs are 100% unique
        val lastIdx = (batch * 3 + firstIdx * 7) % lastNames.size
        "${firstNames[firstIdx]} ${lastNames[lastIdx]}"
    }

    private val avatarPalette: List<Long> = listOf(
        0xFF00B876L,
        0xFFE0484AL,
        0xFF009FE3L,
        0xFF8E44ADL,
        0xFFD95B16L,
        0xFF00897BL,
        0xFF1F3C88L,
        0xFFB88100L,
        0xFFC2185BL,
        0xFF2E7D32L,
        0xFF6A1B9AL,
        0xFF0277BDL,
    )

    /**
     * Smooth exponential progression from [ceilingCoins] at index 0 (#1) down to [floorCoins]
     * at index 199 (#200), ensuring realistic step sizes across the entire Top 200.
     */
    fun realisticCurveCoins(
        rankIndex: Int,
        ceilingCoins: Int,
        floorCoins: Int,
        exponent: Double,
    ): Int {
        if (rankIndex <= 0) return ceilingCoins
        if (rankIndex >= ELITE_TOP_COUNT - 1) return floorCoins
        val progress = rankIndex.toDouble() / (ELITE_TOP_COUNT - 1).toDouble()
        val decay = (1.0 - progress).pow(exponent)
        val ratio = ceilingCoins.toDouble() / floorCoins.toDouble()
        val raw = floorCoins.toDouble() * ratio.pow(decay)
        return raw.roundToInt().coerceIn(floorCoins + 1, ceilingCoins - 1)
    }

    /**
     * Generates 200 realistic leaderboard users spanning:
     * - All-Time: 2,000,000 ETB (200,000 coins) down to 1,000 ETB (100 coins)
     * - Weekly: 1,200,000 ETB (120,000 coins) down to 1,000 ETB (100 coins)
     * - Today: 500,000 ETB (50,000 coins) down to 1,000 ETB (100 coins)
     */
    fun defaultElitePeers(): List<LeaderboardPeerEntity> {
        require(eliteNames.size == ELITE_TOP_COUNT)
        return eliteNames.mapIndexed { idx, name ->
            val allTimeCoins = realisticCurveCoins(
                rankIndex = idx,
                ceilingCoins = TOP_200_CEILING_COINS,
                floorCoins = TOP_200_FLOOR_COINS,
                exponent = 0.96,
            )
            // Distinct bijective orderings for Weekly and Today (gcd(37, 200) == 1, gcd(61, 200) == 1)
            val weeklyRankIdx = (idx * 37 + 19) % ELITE_TOP_COUNT
            val weeklyCoins = realisticCurveCoins(
                rankIndex = weeklyRankIdx,
                ceilingCoins = 120_000,
                floorCoins = TOP_200_FLOOR_COINS,
                exponent = 0.98,
            )
            val todayRankIdx = (idx * 61 + 13) % ELITE_TOP_COUNT
            val todayCoins = realisticCurveCoins(
                rankIndex = todayRankIdx,
                ceilingCoins = 50_000,
                floorCoins = TOP_200_FLOOR_COINS,
                exponent = 1.0,
            )

            LeaderboardPeerEntity(
                displayName = name,
                avatarColorLong = avatarPalette[idx % avatarPalette.size],
                allTimeCoins = allTimeCoins,
                weeklyCoins = weeklyCoins,
                todayCoins = todayCoins,
                totalTaps = allTimeCoins.toLong() * 50L,
            )
        }
    }

    /**
     * Computes a realistic proportional live fluctuation (every 15 minutes) so nearby ranks
     * shift naturally while keeping #200 anchored at 1,000 ETB (100 coins) and #1 near 2,000,000 ETB.
     */
    fun liveAdjustedEliteCoins(
        baseCoins: Int,
        peerSeed: Int,
        filterSalt: Int,
        nowMillis: Long,
    ): Int {
        if (baseCoins <= TOP_200_FLOOR_COINS) {
            return TOP_200_FLOOR_COINS
        }
        val timeBucket = nowMillis / (15L * 60L * 1000L)
        val hash = abs(((peerSeed.toLong() * 2654435761L) xor (timeBucket * 2246822519L) xor (filterSalt.toLong() * 3266489917L)))
        val maxDelta = maxOf(1, (baseCoins * 3) / 100)
        val signedDelta = (hash % (maxDelta.toLong() * 2L + 1L)).toInt() - maxDelta
        val minAllowed = if (baseCoins > MIN_ELITE_COINS_EXCLUSIVE) {
            MIN_ELITE_COINS_EXCLUSIVE + 50
        } else {
            TOP_200_FLOOR_COINS + 1
        }
        return (baseCoins + signedDelta).coerceIn(minAllowed, TOP_200_CEILING_COINS)
    }
}
