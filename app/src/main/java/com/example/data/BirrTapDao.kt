package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.domain.BirrTapConfig
import com.example.domain.LevelCatalog
import com.example.domain.SupportedCountry
import kotlinx.coroutines.flow.Flow
import kotlin.math.max

@Dao
interface BirrTapDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("SELECT * FROM saved_payout_accounts ORDER BY createdAt DESC")
    fun observeSavedAccounts(): Flow<List<SavedPayoutAccountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedAccount(account: SavedPayoutAccountEntity)

    @Query("DELETE FROM saved_payout_accounts WHERE id = :id")
    suspend fun deleteSavedAccount(id: Int)

    @Query("SELECT * FROM saved_payout_accounts WHERE providerId = :providerId AND accountIdentifier = :identifier LIMIT 1")
    suspend fun findSavedAccount(providerId: String, identifier: String): SavedPayoutAccountEntity?

    @Query("SELECT * FROM wallet_transactions ORDER BY createdAt DESC")
    fun observeWalletTransactions(): Flow<List<WalletTransactionEntity>>

    @Query("SELECT * FROM wallet_transactions WHERE id = :txId LIMIT 1")
    suspend fun getTransactionById(txId: Int): WalletTransactionEntity?

    @Query(
        "SELECT * FROM wallet_transactions " +
            "WHERE (type = 'RECHARGE' AND status = 'PENDING_APPROVAL') " +
            "OR (type = 'WITHDRAWAL' AND status IN ('PENDING', 'TAX_SUBMITTED')) " +
            "ORDER BY createdAt DESC"
    )
    suspend fun getPendingApprovableTransactionsOnce(): List<WalletTransactionEntity>

    @Query(
        "SELECT COUNT(*) FROM wallet_transactions " +
            "WHERE type = 'RECHARGE' AND LOWER(accountIdentifier) = LOWER(:txRef) " +
            "AND status IN ('PENDING_APPROVAL', 'APPROVED', 'COMPLETED')"
    )
    suspend fun countActiveRechargeReference(txRef: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWalletTransaction(tx: WalletTransactionEntity): Long

    @Query("UPDATE wallet_transactions SET status = :status WHERE id = :txId")
    suspend fun updateTransactionStatus(txId: Int, status: String)

    @Query(
        "UPDATE wallet_transactions " +
            "SET taxRef = :taxRef, taxScreenshotBase64 = :taxScreenshotBase64, status = 'TAX_SUBMITTED' " +
            "WHERE id = :txId"
    )
    suspend fun updateWithdrawalTaxProof(
        txId: Int,
        taxRef: String,
        taxScreenshotBase64: String,
    )

    @Query(
        "SELECT COALESCE(SUM(usdEquivalent), 0.0) FROM wallet_transactions " +
            "WHERE type = 'WITHDRAWAL' AND status != 'REJECTED' AND createdAt >= :startOfDayMillis"
    )
    suspend fun sumTodayWithdrawalsUsd(startOfDayMillis: Long): Double

    @Query("SELECT code FROM used_verification_codes")
    fun observeUsedVerificationCodes(): Flow<List<String>>

    @Query("SELECT code FROM used_verification_codes")
    suspend fun getUsedVerificationCodesOnce(): List<String>

    @Query("SELECT COUNT(*) FROM used_verification_codes WHERE code = :code")
    suspend fun countUsedCode(code: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUsedCode(entity: UsedVerificationCodeEntity)

    @Query("SELECT * FROM generated_verification_codes ORDER BY createdAt DESC")
    fun observeGeneratedCodes(): Flow<List<GeneratedCodeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGeneratedCode(entity: GeneratedCodeEntity): Long

    @Query(
        "UPDATE wallet_transactions " +
            "SET type = :type, accountIdentifier = :accountIdentifier, coinsDelta = :coinsDelta, " +
            "usdEquivalent = :usdEquivalent, status = :status " +
            "WHERE id = :txId"
    )
    suspend fun updateGameBetSettlement(
        txId: Int,
        type: String,
        accountIdentifier: String,
        coinsDelta: Int,
        usdEquivalent: Double,
        status: String,
    )

    @Query("SELECT taskKey FROM task_claims WHERE dayKey = :dayKey")
    fun observeClaimedTaskKeysForDay(dayKey: String): Flow<List<String>>

    @Query("SELECT taskKey FROM task_claims WHERE dayKey = :dayKey")
    suspend fun getClaimedTaskKeysForDayOnce(dayKey: String): List<String>

    @Query("SELECT COUNT(*) FROM task_claims WHERE taskKey = :taskKey AND dayKey = :dayKey")
    suspend fun countTaskClaim(taskKey: String, dayKey: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaskClaim(claim: TaskClaimEntity)

    @Query("SELECT * FROM leaderboard_peers ORDER BY allTimeCoins DESC")
    fun observeLeaderboardPeers(): Flow<List<LeaderboardPeerEntity>>

    @Query("SELECT COUNT(*) FROM leaderboard_peers")
    suspend fun countLeaderboardPeers(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeaderboardPeers(peers: List<LeaderboardPeerEntity>)

    @Query("DELETE FROM saved_payout_accounts")
    suspend fun clearSavedAccounts()

    @Query("DELETE FROM wallet_transactions")
    suspend fun clearWalletTransactions()

    @Query("DELETE FROM task_claims")
    suspend fun clearTaskClaims()

    @Transaction
    suspend fun resetLocalAccountDataTransaction(displayName: String, todayKey: String) {
        val cleaned = displayName.trim().take(28).ifEmpty { "GOAT Earner" }
        clearSavedAccounts()
        clearWalletTransactions()
        clearTaskClaims()
        upsertProfile(
            UserProfileEntity(
                id = 1,
                displayName = cleaned,
                avatarColorLong = 0xFFF5B700L,
                lastTapDayKey = todayKey,
            )
        )
    }

    private fun resetDailyIfNeeded(profile: UserProfileEntity, todayKey: String): UserProfileEntity {
        return if (profile.lastTapDayKey == todayKey) {
            profile
        } else {
            profile.copy(
                dailyTaps = 0,
                dailyCoinsEarned = 0,
                dailySpinsUsed = 0,
                dailyGamesPlayed = 0,
                dailyExchangesDone = 0,
                lastTapDayKey = todayKey,
            )
        }
    }

    @Transaction
    suspend fun applyTapsTransaction(tapDelta: Int, todayKey: String): Int {
        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = todayKey), todayKey)
        val levelSpec = LevelCatalog.forLevel(base.currentLevel)

        val totalProgress = base.currentTapProgress + tapDelta
        val batchesCompleted = totalProgress / BirrTapConfig.TAPS_PER_COIN
        val remainderProgress = totalProgress % BirrTapConfig.TAPS_PER_COIN
        val coinsEarned = batchesCompleted * levelSpec.coinsPer50Taps

        upsertProfile(
            base.copy(
                totalTaps = base.totalTaps + tapDelta,
                currentTapProgress = remainderProgress,
                coinBalance = base.coinBalance + coinsEarned,
                lifetimeCoinsEarned = base.lifetimeCoinsEarned + coinsEarned,
                dailyTaps = base.dailyTaps + tapDelta,
                dailyCoinsEarned = base.dailyCoinsEarned + coinsEarned,
                lastTapDayKey = todayKey,
            )
        )
        return coinsEarned
    }

    /**
     * Atomically purchases Tap-Taps using strictly the user's Local Currency Cash Wallet (walletFiatUsd).
     * Adds purchasedTaps to totalTaps & dailyTaps and mints GOAT Coins at 50 taps = 1 coin (scaled by VIP level).
     */
    @Transaction
    suspend fun purchaseTapsTransaction(
        localAmountToSpend: Double,
        purchasedTaps: Long,
        country: SupportedCountry,
        referenceCode: String,
        todayKey: String,
    ): WalletTransactionEntity? {
        if (localAmountToSpend <= 0.0 || purchasedTaps <= 0L) return null
        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = todayKey), todayKey)
        val usdCost = country.localToUsd(localAmountToSpend)
        if (base.walletFiatUsd + 0.0005 < usdCost) return null

        val levelSpec = LevelCatalog.forLevel(base.currentLevel)
        val totalProgress = base.currentTapProgress.toLong() + purchasedTaps
        val batchesCompleted = (totalProgress / BirrTapConfig.TAPS_PER_COIN).toInt()
        val remainderProgress = (totalProgress % BirrTapConfig.TAPS_PER_COIN).toInt()
        val coinsEarned = batchesCompleted * levelSpec.coinsPer50Taps

        upsertProfile(
            base.copy(
                totalTaps = base.totalTaps + purchasedTaps,
                currentTapProgress = remainderProgress,
                coinBalance = base.coinBalance + coinsEarned,
                lifetimeCoinsEarned = base.lifetimeCoinsEarned + coinsEarned,
                dailyTaps = (base.dailyTaps.toLong() + purchasedTaps).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                dailyCoinsEarned = base.dailyCoinsEarned + coinsEarned,
                walletFiatUsd = (base.walletFiatUsd - usdCost).coerceAtLeast(0.0),
                lastTapDayKey = todayKey,
            )
        )

        val formattedTaps = java.lang.String.format(java.util.Locale.US, "%,d", purchasedTaps)
        val tx = WalletTransactionEntity(
            referenceCode = referenceCode,
            type = "PURCHASE_TAPS",
            providerId = "tap_boost",
            title = "Buy Tap-Tap",
            accountHolderName = base.displayName,
            accountIdentifier = "+$formattedTaps Taps (+$coinsEarned Coins)",
            coinsDelta = coinsEarned,
            localAmountDelta = -localAmountToSpend,
            currencyCode = country.currencyCode,
            usdEquivalent = usdCost,
            status = "COMPLETED",
            description = "Purchased $formattedTaps Tap-Taps using ${country.formatAmount(localAmountToSpend)}",
        )
        val insertedId = insertWalletTransaction(tx)
        return tx.copy(id = insertedId.toInt())
    }

    /**
     * Submits a recharge deposit proof with status = PENDING_APPROVAL.
     * Does NOT credit walletFiatUsd until an operator/system approves the transaction.
     * Returns null if the same bank transaction/reference ID is already pending or approved.
     */
    @Transaction
    suspend fun submitPendingRechargeTransaction(
        tx: WalletTransactionEntity,
    ): WalletTransactionEntity? {
        if (countActiveRechargeReference(tx.accountIdentifier) > 0) return null
        val pendingTx = tx.copy(status = "PENDING_APPROVAL")
        val insertedId = insertWalletTransaction(pendingTx)
        return pendingTx.copy(id = insertedId.toInt())
    }

    /**
     * Operator/System approval: atomically verifies the recharge is still PENDING_APPROVAL,
     * marks it APPROVED, and credits walletFiatUsd once.
     */
    @Transaction
    suspend fun approveRechargeTransaction(
        txId: Int,
        todayKey: String,
    ): WalletTransactionEntity? {
        val existing = getTransactionById(txId) ?: return null
        if (existing.type != "RECHARGE" || existing.status != "PENDING_APPROVAL") return null
        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = todayKey), todayKey)
        upsertProfile(
            base.copy(
                walletFiatUsd = base.walletFiatUsd + existing.usdEquivalent,
            )
        )
        updateTransactionStatus(txId = txId, status = "APPROVED")
        return existing.copy(status = "APPROVED")
    }

    /**
     * Operator/System rejection: atomically marks a PENDING_APPROVAL recharge as REJECTED
     * without crediting any funds to the user's wallet.
     */
    @Transaction
    suspend fun rejectRechargeTransaction(
        txId: Int,
    ): WalletTransactionEntity? {
        val existing = getTransactionById(txId) ?: return null
        if (existing.type != "RECHARGE" || existing.status != "PENDING_APPROVAL") return null
        updateTransactionStatus(txId = txId, status = "REJECTED")
        return existing.copy(status = "REJECTED")
    }

    /**
     * Offline cryptographic recharge approval:
     * Atomically verifies code is unused and recharge is PENDING_APPROVAL,
     * marks code used, sets status APPROVED, and credits walletFiatUsd once.
     */
    @Transaction
    suspend fun verifyAndApproveRechargeWithCode(
        txId: Int,
        canonicalCode: String,
        todayKey: String,
    ): WalletTransactionEntity? {
        if (countUsedCode(canonicalCode) > 0) return null
        val existing = getTransactionById(txId) ?: return null
        if (existing.type != "RECHARGE" || existing.status != "PENDING_APPROVAL") return null
        insertUsedCode(UsedVerificationCodeEntity(code = canonicalCode, txId = txId))
        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = todayKey), todayKey)
        upsertProfile(
            base.copy(
                walletFiatUsd = base.walletFiatUsd + existing.usdEquivalent,
            )
        )
        updateTransactionStatus(txId = txId, status = "APPROVED")
        return existing.copy(status = "APPROVED")
    }

    /**
     * Submits tax reference and compressed screenshot for a pending withdrawal,
     * transitioning status from PENDING to TAX_SUBMITTED.
     */
    @Transaction
    suspend fun submitWithdrawalTaxTransaction(
        txId: Int,
        taxRef: String,
        taxScreenshotBase64: String,
    ): WalletTransactionEntity? {
        val existing = getTransactionById(txId) ?: return null
        if (existing.type != "WITHDRAWAL" || existing.status != "PENDING") return null
        updateWithdrawalTaxProof(
            txId = txId,
            taxRef = taxRef,
            taxScreenshotBase64 = taxScreenshotBase64,
        )
        return existing.copy(
            taxRef = taxRef,
            taxScreenshotBase64 = taxScreenshotBase64,
            status = "TAX_SUBMITTED",
        )
    }

    /**
     * Offline cryptographic withdrawal / tax approval:
     * Atomically verifies code is unused and withdrawal is PENDING or TAX_SUBMITTED,
     * marks code used, and sets status APPROVED.
     */
    @Transaction
    suspend fun verifyAndApproveWithdrawalWithCode(
        txId: Int,
        canonicalCode: String,
    ): WalletTransactionEntity? {
        if (countUsedCode(canonicalCode) > 0) return null
        val existing = getTransactionById(txId) ?: return null
        if (existing.type != "WITHDRAWAL" || existing.status !in listOf("PENDING", "TAX_SUBMITTED")) return null
        insertUsedCode(UsedVerificationCodeEntity(code = canonicalCode, txId = txId))
        updateTransactionStatus(txId = txId, status = "APPROVED")
        return existing.copy(status = "APPROVED")
    }

    /**
     * Admin manual approval for a PENDING or TAX_SUBMITTED withdrawal.
     */
    @Transaction
    suspend fun approveWithdrawalTransaction(
        txId: Int,
    ): WalletTransactionEntity? {
        val existing = getTransactionById(txId) ?: return null
        if (existing.type != "WITHDRAWAL" || existing.status !in listOf("PENDING", "TAX_SUBMITTED")) return null
        updateTransactionStatus(txId = txId, status = "APPROVED")
        return existing.copy(status = "APPROVED")
    }

    /**
     * Admin manual rejection for a PENDING or TAX_SUBMITTED withdrawal:
     * Atomically marks it REJECTED and refunds tx.usdEquivalent back to walletFiatUsd.
     */
    @Transaction
    suspend fun rejectWithdrawalAndRefundTransaction(
        txId: Int,
        todayKey: String,
    ): WalletTransactionEntity? {
        val existing = getTransactionById(txId) ?: return null
        if (existing.type != "WITHDRAWAL" || existing.status !in listOf("PENDING", "TAX_SUBMITTED")) return null
        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = todayKey), todayKey)
        upsertProfile(
            base.copy(
                walletFiatUsd = base.walletFiatUsd + existing.usdEquivalent,
            )
        )
        updateTransactionStatus(txId = txId, status = "REJECTED")
        return existing.copy(status = "REJECTED")
    }

    /**
     * Exchange GOAT Coins -> User's Local Currency Cash Wallet (required before withdrawing).
     */
    @Transaction
    suspend fun exchangeCoinsToCurrencyTransaction(
        coinsToSell: Int,
        country: SupportedCountry,
        referenceCode: String,
        todayKey: String,
    ): WalletTransactionEntity? {
        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = todayKey), todayKey)
        if (coinsToSell <= 0 || base.coinBalance < coinsToSell) return null

        val usdGained = coinsToSell * BirrTapConfig.USD_PER_COIN
        val localGained = coinsToSell * country.currencyPerCoin
        upsertProfile(
            base.copy(
                coinBalance = base.coinBalance - coinsToSell,
                walletFiatUsd = base.walletFiatUsd + usdGained,
                dailyExchangesDone = base.dailyExchangesDone + 1,
            )
        )
        val tx = WalletTransactionEntity(
            referenceCode = referenceCode,
            type = "EXCHANGE_SELL",
            providerId = "goat_exchange",
            title = "GOAT Exchange",
            accountHolderName = base.displayName,
            accountIdentifier = "$coinsToSell Coins → ${country.formatAmount(localGained)}",
            coinsDelta = -coinsToSell,
            localAmountDelta = localGained,
            currencyCode = country.currencyCode,
            usdEquivalent = usdGained,
            status = "COMPLETED",
        )
        val insertedId = insertWalletTransaction(tx)
        return tx.copy(id = insertedId.toInt())
    }

    /**
     * Exchange User's Local Currency Cash Wallet -> GOAT Coins (required to purchase VIP levels on platform).
     */
    @Transaction
    suspend fun exchangeCurrencyToCoinsTransaction(
        localAmountToSpend: Double,
        country: SupportedCountry,
        referenceCode: String,
        todayKey: String,
    ): WalletTransactionEntity? {
        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = todayKey), todayKey)
        val coinsGained = (localAmountToSpend / country.currencyPerCoin).toInt()
        if (coinsGained <= 0) return null

        val exactLocalCost = coinsGained * country.currencyPerCoin
        val exactUsdCost = coinsGained * BirrTapConfig.USD_PER_COIN
        if (base.walletFiatUsd + 0.0005 < exactUsdCost) return null

        upsertProfile(
            base.copy(
                coinBalance = base.coinBalance + coinsGained,
                walletFiatUsd = (base.walletFiatUsd - exactUsdCost).coerceAtLeast(0.0),
                dailyExchangesDone = base.dailyExchangesDone + 1,
            )
        )
        val tx = WalletTransactionEntity(
            referenceCode = referenceCode,
            type = "EXCHANGE_BUY",
            providerId = "goat_exchange",
            title = "GOAT Exchange",
            accountHolderName = base.displayName,
            accountIdentifier = "${country.formatAmount(exactLocalCost)} → $coinsGained Coins",
            coinsDelta = coinsGained,
            localAmountDelta = -exactLocalCost,
            currencyCode = country.currencyCode,
            usdEquivalent = exactUsdCost,
            status = "COMPLETED",
        )
        val insertedId = insertWalletTransaction(tx)
        return tx.copy(id = insertedId.toInt())
    }

    /**
     * Withdraw strictly deducts from the user's Local Currency Cash Wallet (walletFiatUsd).
     * Users must exchange GOAT Coins into their local currency before withdrawing.
     */
    @Transaction
    suspend fun executeCurrencyWithdrawalTransaction(
        tx: WalletTransactionEntity,
        usdToDeduct: Double,
        saveAccount: Boolean,
        todayKey: String,
    ): WalletTransactionEntity? {
        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = todayKey), todayKey)
        if (usdToDeduct <= 0.0 || base.walletFiatUsd + 0.0005 < usdToDeduct) return null

        upsertProfile(
            base.copy(
                walletFiatUsd = (base.walletFiatUsd - usdToDeduct).coerceAtLeast(0.0),
            )
        )
        val insertedId = insertWalletTransaction(tx)

        if (saveAccount) {
            val existing = findSavedAccount(tx.providerId, tx.accountIdentifier)
            if (existing == null) {
                insertSavedAccount(
                    SavedPayoutAccountEntity(
                        providerId = tx.providerId,
                        accountHolderName = tx.accountHolderName,
                        accountIdentifier = tx.accountIdentifier,
                    )
                )
            }
        }
        return tx.copy(id = insertedId.toInt())
    }

    /**
     * Starter Level (0) is free by default; Levels 1..10 are purchased using Local Currency
     * from the user's fiat cash wallet (`walletFiatUsd`).
     */
    @Transaction
    suspend fun purchaseLevelWithLocalCurrencyTransaction(
        targetLevel: Int,
        country: SupportedCountry,
        referenceCode: String,
        todayKey: String,
    ): WalletTransactionEntity? {
        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = todayKey), todayKey)
        if (targetLevel <= base.currentLevel || targetLevel <= 0) return null
        val spec = LevelCatalog.forLevel(targetLevel)
        if (spec.level != targetLevel || spec.priceEtbBase <= 0.0) return null

        val localPrice = spec.priceLocal(country)
        val usdCost = country.localToUsd(localPrice)
        if (base.walletFiatUsd + 0.0005 < usdCost) return null

        upsertProfile(
            base.copy(
                walletFiatUsd = (base.walletFiatUsd - usdCost).coerceAtLeast(0.0),
                currentLevel = targetLevel,
            )
        )
        val tx = WalletTransactionEntity(
            referenceCode = referenceCode,
            type = "LEVEL_PURCHASE",
            providerId = "vip_level",
            title = spec.nameEn,
            accountHolderName = base.displayName,
            accountIdentifier = "${country.formatAmount(localPrice)} • ${spec.tapMultiplierLabel} Tap-Tap",
            coinsDelta = 0,
            localAmountDelta = -localPrice,
            currencyCode = country.currencyCode,
            usdEquivalent = usdCost,
            status = "COMPLETED",
            description = "Upgraded account to ${spec.accountTitle} (${spec.tapMultiplierLabel}: 50 Taps = ${spec.coinsPer50Taps} Coins)",
        )
        val insertedId = insertWalletTransaction(tx)
        return tx.copy(id = insertedId.toInt())
    }

    @Transaction
    suspend fun claimTaskTransaction(
        taskKey: String,
        dayKey: String,
        coinsAwarded: Int,
        isCheckIn: Boolean,
        taskTitle: String,
        referenceCode: String,
    ): Boolean {
        if (countTaskClaim(taskKey, dayKey) > 0) return false
        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = dayKey), dayKey)
        val newStreak = if (isCheckIn) (base.checkInStreak % 7) + 1 else base.checkInStreak
        upsertProfile(
            base.copy(
                coinBalance = base.coinBalance + coinsAwarded,
                lifetimeCoinsEarned = base.lifetimeCoinsEarned + coinsAwarded,
                dailyCoinsEarned = base.dailyCoinsEarned + coinsAwarded,
                checkInStreak = newStreak,
                lastCheckInDayKey = if (isCheckIn) dayKey else base.lastCheckInDayKey,
            )
        )
        insertTaskClaim(
            TaskClaimEntity(
                taskKey = taskKey,
                dayKey = dayKey,
                coinsAwarded = coinsAwarded,
            )
        )
        insertWalletTransaction(
            WalletTransactionEntity(
                referenceCode = referenceCode,
                type = "TASK_REWARD",
                providerId = "task_reward",
                title = taskTitle,
                accountHolderName = base.displayName,
                accountIdentifier = "+$coinsAwarded GOAT Coins",
                coinsDelta = coinsAwarded,
                localAmountDelta = 0.0,
                currencyCode = "COINS",
                usdEquivalent = coinsAwarded * BirrTapConfig.USD_PER_COIN,
                status = "COMPLETED",
            )
        )
        return true
    }

    /**
     * Atomically places a GOAT Coin bet before a game round starts.
     * Deducts stakeCoins immediately so players can genuinely lose their wager.
     * Returns the inserted transaction ID (> 0) on success, or -1L if balance is insufficient.
     */
    @Transaction
    suspend fun placeGameBetTransaction(
        gameTitle: String,
        stakeCoins: Int,
        isSpinWheel: Boolean,
        todayKey: String,
        referenceCode: String,
    ): Long {
        if (stakeCoins <= 0) return -1L
        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = todayKey), todayKey)
        if (base.coinBalance < stakeCoins) return -1L

        upsertProfile(
            base.copy(
                coinBalance = base.coinBalance - stakeCoins,
                dailyGamesPlayed = base.dailyGamesPlayed + 1,
                dailySpinsUsed = if (isSpinWheel) base.dailySpinsUsed + 1 else base.dailySpinsUsed,
            )
        )
        return insertWalletTransaction(
            WalletTransactionEntity(
                referenceCode = referenceCode,
                type = "GAME_BET",
                providerId = "game_bet",
                title = gameTitle,
                accountHolderName = base.displayName,
                accountIdentifier = "Staked $stakeCoins GOAT Coins",
                coinsDelta = -stakeCoins,
                localAmountDelta = 0.0,
                currencyCode = "COINS",
                usdEquivalent = stakeCoins * BirrTapConfig.USD_PER_COIN,
                status = "PROCESSING",
            )
        )
    }

    /**
     * Settles a previously placed GOAT Coin bet after the round concludes.
     * Credits payoutCoins (0 on full loss, >0 on partial return or win) and updates the wallet ledger.
     */
    @Transaction
    suspend fun settleGameBetTransaction(
        txId: Int,
        stakeCoins: Int,
        payoutCoins: Int,
        catcherScore: Int,
        todayKey: String,
    ) {
        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = todayKey), todayKey)
        val safePayout = payoutCoins.coerceAtLeast(0)
        val netDelta = safePayout - stakeCoins
        val netProfit = netDelta.coerceAtLeast(0)

        upsertProfile(
            base.copy(
                coinBalance = base.coinBalance + safePayout,
                lifetimeCoinsEarned = base.lifetimeCoinsEarned + netProfit,
                dailyCoinsEarned = base.dailyCoinsEarned + netProfit,
                bestCatcherScore = max(base.bestCatcherScore, catcherScore),
            )
        )

        if (txId > 0) {
            val isLoss = safePayout < stakeCoins
            val txType = if (isLoss) "GAME_LOSS" else "GAME_REWARD"
            val summary = when {
                safePayout == 0 -> "Bet $stakeCoins → Lost"
                isLoss -> "Bet $stakeCoins → Returned $safePayout Coins"
                else -> "Bet $stakeCoins → Won $safePayout Coins"
            }
            updateGameBetSettlement(
                txId = txId,
                type = txType,
                accountIdentifier = summary,
                coinsDelta = netDelta,
                usdEquivalent = kotlin.math.abs(netDelta) * BirrTapConfig.USD_PER_COIN,
                status = "COMPLETED",
            )
        }
    }

    /**
     * Atomically redeems an invite gift bonus code once per invited user's phone key.
     * Credits [bonusCoins] (5 GOAT Coins) and records the dedupe key in `used_verification_codes`
     * so the same invited friend can never grant a second bonus.
     */
    @Transaction
    suspend fun claimInviteGiftBonusTransaction(
        canonicalDedupeKey: String,
        inviteeName: String,
        bonusCoins: Int,
        referenceCode: String,
        todayKey: String,
    ): WalletTransactionEntity? {
        if (bonusCoins <= 0 || canonicalDedupeKey.isBlank()) return null
        if (countUsedCode(canonicalDedupeKey) > 0) return null

        val base = resetDailyIfNeeded(getProfileOnce() ?: UserProfileEntity(lastTapDayKey = todayKey), todayKey)
        upsertProfile(
            base.copy(
                coinBalance = base.coinBalance + bonusCoins,
                lifetimeCoinsEarned = base.lifetimeCoinsEarned + bonusCoins,
                dailyCoinsEarned = base.dailyCoinsEarned + bonusCoins,
            )
        )
        val tx = WalletTransactionEntity(
            referenceCode = referenceCode,
            type = "GIFT_BONUS",
            providerId = "invite_gift",
            title = "Invite Gift Bonus",
            accountHolderName = inviteeName,
            accountIdentifier = "Invited $inviteeName • +$bonusCoins Coins",
            coinsDelta = bonusCoins,
            localAmountDelta = 0.0,
            currencyCode = "COINS",
            usdEquivalent = bonusCoins * BirrTapConfig.USD_PER_COIN,
            status = "COMPLETED",
            description = "One-time +$bonusCoins GOAT Coins bonus from invited friend $inviteeName",
        )
        val insertedId = insertWalletTransaction(tx).toInt()
        insertUsedCode(UsedVerificationCodeEntity(code = canonicalDedupeKey, txId = insertedId))
        return tx.copy(id = insertedId)
    }
}
