package com.example.domain

import com.example.data.LeaderboardPeerEntity
import kotlin.math.abs

/**
 * Exclusive Top 200 Elite League roster.
 *
 * Rules:
 * - Exactly 200 elite users occupy ranks #1 through #200.
 * - Every single one of the 200 users earns strictly MORE than 250,000 ETB
 *   (at 10 ETB per GOAT Coin, strictly > 25,000 GOAT Coins).
 * - Only these 200 users dynamically change rankings between #1 and #200.
 * - All other users and newly registered accounts strictly rank after #200 (#201+).
 */
object LeaderboardLeagueData {

    const val ELITE_TOP_COUNT = 200

    /** 250,000 ETB / 10 ETB per coin = 25,000 GOAT Coins threshold. Every elite user strictly exceeds this. */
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
     * Generates the 200 elite users with base All-Time, Weekly, and Today earnings all strictly
     * above 250,000 ETB (> 25,000 GOAT Coins).
     */
    fun defaultElitePeers(): List<LeaderboardPeerEntity> {
        require(eliteNames.size == ELITE_TOP_COUNT)
        return eliteNames.mapIndexed { idx, name ->
            val rankFromBottom = ELITE_TOP_COUNT - idx // 200 down to 1
            // All-Time: 25,350 coins (253,500 ETB) up to ~115,200 coins (1,152,000 ETB)
            val allTimeCoins = 25_350 + (rankFromBottom - 1) * 450 + ((idx * 137) % 290)
            // Weekly: 25,180 coins (251,800 ETB) up to ~62,100 coins (621,000 ETB) with distinct order (gcd(37, 200) == 1)
            val weeklyOrder = (idx * 37 + 19) % ELITE_TOP_COUNT
            val weeklyCoins = 25_180 + weeklyOrder * 185 + ((idx * 73) % 140)
            // Today: 25,060 coins (250,600 ETB) up to ~41,080 coins (410,800 ETB) with distinct order (gcd(61, 200) == 1)
            val todayOrder = (idx * 61 + 13) % ELITE_TOP_COUNT
            val todayCoins = 25_060 + todayOrder * 80 + ((idx * 53) % 95)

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
     * Computes a deterministic live fluctuation for an elite peer so the 200 elite users
     * actively compete and swap rankings between #1 and #200 over time while ALWAYS remaining
     * strictly above 250,000 ETB (> 25,000 GOAT Coins).
     */
    fun liveAdjustedEliteCoins(
        baseCoins: Int,
        peerSeed: Int,
        filterSalt: Int,
        nowMillis: Long,
    ): Int {
        // Rotate rankings every 15 minutes so positions #1..#200 shift naturally among the 200 elite users
        val timeBucket = nowMillis / (15L * 60L * 1000L)
        val hash = abs(((peerSeed.toLong() * 2654435761L) xor (timeBucket * 2246822519L) xor (filterSalt.toLong() * 3266489917L)))
        val delta = (hash % 3_600L).toInt()
        return (baseCoins.coerceAtLeast(MIN_ELITE_COINS_EXCLUSIVE + 50)) + delta
    }
}
