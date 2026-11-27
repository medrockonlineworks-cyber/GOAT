package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "GOAT Earner",
    val avatarColorLong: Long = 0xFFF5B700L,
    val totalTaps: Long = 0L,
    val currentTapProgress: Int = 0, // 0..49
    val coinBalance: Int = 0,
    val walletFiatUsd: Double = 0.0, // Canonical fiat cash wallet value, displayed in user's tracked country currency
    val lifetimeCoinsEarned: Int = 0,
    val currentLevel: Int = 0, // 0..5
    val dailyTaps: Int = 0,
    val dailyCoinsEarned: Int = 0,
    val dailySpinsUsed: Int = 0,
    val dailyGamesPlayed: Int = 0,
    val dailyExchangesDone: Int = 0,
    val bestCatcherScore: Int = 0,
    val checkInStreak: Int = 0,
    val lastCheckInDayKey: String = "",
    val lastTapDayKey: String = "",
)

@Entity(tableName = "saved_payout_accounts")
data class SavedPayoutAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val providerId: String,
    val accountHolderName: String,
    val accountIdentifier: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Unified financial ledger for GOAT Wallet activity:
 * RECHARGE, EXCHANGE_SELL, EXCHANGE_BUY, WITHDRAWAL, LEVEL_PURCHASE, GAME_REWARD, TASK_REWARD
 */
@Entity(tableName = "wallet_transactions")
data class WalletTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val referenceCode: String,
    val type: String,
    val providerId: String,
    val title: String,
    val accountHolderName: String,
    val accountIdentifier: String,
    val coinsDelta: Int,
    val localAmountDelta: Double,
    val currencyCode: String,
    val usdEquivalent: Double,
    val status: String, // COMPLETED, PROCESSING, PENDING
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "task_claims")
data class TaskClaimEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val taskKey: String,
    val dayKey: String,
    val coinsAwarded: Int,
    val claimedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "leaderboard_peers")
data class LeaderboardPeerEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val displayName: String,
    val avatarColorLong: Long,
    val allTimeCoins: Int,
    val weeklyCoins: Int,
    val todayCoins: Int,
    val totalTaps: Long,
)
