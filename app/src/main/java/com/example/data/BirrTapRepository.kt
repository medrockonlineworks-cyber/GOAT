package com.example.data

import android.content.Context
import com.example.domain.CountryRegistry
import com.example.domain.PaymentCatalog
import com.example.domain.PaymentProvider
import com.example.domain.ProcessingTier
import com.example.domain.SupportedCountry
import com.example.localization.AppLanguage
import com.example.notifications.GoatNotificationHelper
import com.example.notifications.GoatWorkScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class BirrTapRepository(
    private val appContext: Context,
    private val dao: BirrTapDao,
    private val preferencesRepository: UserPreferencesRepository,
) {
    val profileFlow: Flow<UserProfileEntity?> = dao.observeProfile()
    val savedAccountsFlow: Flow<List<SavedPayoutAccountEntity>> = dao.observeSavedAccounts()
    val walletTransactionsFlow: Flow<List<WalletTransactionEntity>> = dao.observeWalletTransactions()
    val leaderboardPeersFlow: Flow<List<LeaderboardPeerEntity>> = dao.observeLeaderboardPeers()
    val preferencesFlow: Flow<UserPreferences> = preferencesRepository.preferencesFlow

    fun observeClaimedTasksToday(): Flow<List<String>> =
        dao.observeClaimedTaskKeysForDay(currentDayKey())

    suspend fun ensureInitialized() {
        val today = currentDayKey()
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(
                UserProfileEntity(
                    id = 1,
                    displayName = "GOAT Earner",
                    avatarColorLong = 0xFFF5B700L,
                    lastTapDayKey = today,
                )
            )
        }
        if (dao.countLeaderboardPeers() == 0) {
            dao.insertLeaderboardPeers(defaultLocalLeaguePeers())
        }
    }

    suspend fun recordTaps(tapDelta: Int): Int {
        if (tapDelta <= 0) return 0
        return dao.applyTapsTransaction(tapDelta = tapDelta, todayKey = currentDayKey())
    }

    suspend fun updateProfileIdentity(displayName: String, avatarColorLong: Long) {
        val current = dao.getProfileOnce() ?: UserProfileEntity(lastTapDayKey = currentDayKey())
        val cleanedName = displayName.trim().take(28).ifEmpty { current.displayName }
        dao.upsertProfile(
            current.copy(
                displayName = cleanedName,
                avatarColorLong = avatarColorLong,
            )
        )
    }

    suspend fun rechargeWallet(
        provider: PaymentProvider,
        country: SupportedCountry,
        localAmount: Double,
        transactionReference: String,
        senderName: String,
    ): Result<WalletTransactionEntity> {
        if (localAmount + 0.001 < country.minCashTransactionLocal) {
            return Result.failure(
                IllegalArgumentException("Minimum recharge is ${country.formatAmount(country.minCashTransactionLocal)}")
            )
        }
        val cleanTxRef = transactionReference.trim().uppercase(Locale.US)
        if (!PaymentCatalog.validateTransactionReference(cleanTxRef)) {
            return Result.failure(IllegalArgumentException("INVALID_TX_REF"))
        }
        val usdToAdd = country.localToUsd(localAmount)
        val tx = WalletTransactionEntity(
            referenceCode = buildReferenceCode("RCH-${provider.shortCode}"),
            type = "RECHARGE",
            providerId = provider.id,
            title = provider.nameEn,
            accountHolderName = senderName.trim().ifEmpty { "Bank Transfer Proof" },
            accountIdentifier = cleanTxRef,
            coinsDelta = 0,
            localAmountDelta = localAmount,
            currencyCode = country.currencyCode,
            usdEquivalent = usdToAdd,
            status = "PENDING_APPROVAL",
            createdAt = System.currentTimeMillis(),
        )
        val saved = dao.submitPendingRechargeTransaction(tx)
            ?: return Result.failure(IllegalStateException("DUPLICATE_TX_REF"))
        return Result.success(saved)
    }

    suspend fun approveRecharge(txId: Int): Result<WalletTransactionEntity> {
        val approved = dao.approveRechargeTransaction(txId = txId, todayKey = currentDayKey())
            ?: return Result.failure(IllegalStateException("Recharge is no longer pending"))
        val amountFormatted = formatTxLocalAmount(approved.localAmountDelta, approved.currencyCode)
        GoatWorkScheduler.enqueueTransactionNotification(
            context = appContext,
            txId = approved.id,
            txType = "RECHARGE_APPROVED",
            referenceCode = approved.accountIdentifier,
            methodLabel = approved.title,
            amountSummary = amountFormatted,
            delaySeconds = 1L,
            markCompleted = false,
        )
        return Result.success(approved)
    }

    suspend fun rejectRecharge(txId: Int): Result<WalletTransactionEntity> {
        val rejected = dao.rejectRechargeTransaction(txId = txId)
            ?: return Result.failure(IllegalStateException("Recharge is no longer pending"))
        val amountFormatted = formatTxLocalAmount(rejected.localAmountDelta, rejected.currencyCode)
        GoatWorkScheduler.enqueueTransactionNotification(
            context = appContext,
            txId = rejected.id,
            txType = "RECHARGE_REJECTED",
            referenceCode = rejected.accountIdentifier,
            methodLabel = rejected.title,
            amountSummary = amountFormatted,
            delaySeconds = 1L,
            markCompleted = false,
        )
        return Result.success(rejected)
    }

    private fun formatTxLocalAmount(amount: Double, currencyCode: String): String {
        val match = CountryRegistry.countries.firstOrNull { it.currencyCode == currencyCode }
        return match?.formatAmount(amount)
            ?: String.format(Locale.US, "%,.2f %s", amount, currencyCode)
    }

    suspend fun exchangeCoinsToCurrency(
        coins: Int,
        country: SupportedCountry,
    ): Result<WalletTransactionEntity> {
        val saved = dao.exchangeCoinsToCurrencyTransaction(
            coinsToSell = coins,
            country = country,
            referenceCode = buildReferenceCode("EXC"),
            todayKey = currentDayKey(),
        )
        return if (saved != null) {
            GoatWorkScheduler.enqueueTransactionNotification(
                context = appContext,
                txId = saved.id,
                txType = saved.type,
                referenceCode = saved.referenceCode,
                methodLabel = "GOAT Exchange",
                amountSummary = saved.accountIdentifier,
                delaySeconds = 2L,
                markCompleted = false,
            )
            Result.success(saved)
        } else {
            Result.failure(IllegalStateException("Insufficient GOAT Coin balance"))
        }
    }

    suspend fun exchangeCurrencyToCoins(
        localAmount: Double,
        country: SupportedCountry,
    ): Result<WalletTransactionEntity> {
        val saved = dao.exchangeCurrencyToCoinsTransaction(
            localAmountToSpend = localAmount,
            country = country,
            referenceCode = buildReferenceCode("EXC"),
            todayKey = currentDayKey(),
        )
        return if (saved != null) {
            GoatWorkScheduler.enqueueTransactionNotification(
                context = appContext,
                txId = saved.id,
                txType = saved.type,
                referenceCode = saved.referenceCode,
                methodLabel = "GOAT Exchange",
                amountSummary = saved.accountIdentifier,
                delaySeconds = 2L,
                markCompleted = false,
            )
            Result.success(saved)
        } else {
            Result.failure(IllegalStateException("Insufficient ${country.currencyCode} wallet balance"))
        }
    }

    suspend fun requestCurrencyWithdrawal(
        provider: PaymentProvider,
        country: SupportedCountry,
        accountHolderName: String,
        accountIdentifier: String,
        localAmount: Double,
        saveAccount: Boolean,
    ): Result<WalletTransactionEntity> {
        val usdToDeduct = country.localToUsd(localAmount)
        val status = if (provider.processingTier == ProcessingTier.INSTANT) {
            "PROCESSING"
        } else {
            "PENDING"
        }
        val tx = WalletTransactionEntity(
            referenceCode = buildReferenceCode("WD-${provider.shortCode}"),
            type = "WITHDRAWAL",
            providerId = provider.id,
            title = provider.nameEn,
            accountHolderName = accountHolderName.trim(),
            accountIdentifier = accountIdentifier.trim(),
            coinsDelta = 0,
            localAmountDelta = -localAmount,
            currencyCode = country.currencyCode,
            usdEquivalent = usdToDeduct,
            status = status,
            createdAt = System.currentTimeMillis(),
        )
        val saved = dao.executeCurrencyWithdrawalTransaction(
            tx = tx,
            usdToDeduct = usdToDeduct,
            saveAccount = saveAccount,
            todayKey = currentDayKey(),
        )
        return if (saved != null) {
            val processingDelaySec = if (provider.processingTier == ProcessingTier.INSTANT) 5L else 8L
            GoatWorkScheduler.enqueueTransactionNotification(
                context = appContext,
                txId = saved.id,
                txType = saved.type,
                referenceCode = saved.referenceCode,
                methodLabel = provider.nameEn,
                amountSummary = country.formatAmount(localAmount),
                delaySeconds = processingDelaySec,
                markCompleted = true,
            )
            Result.success(saved)
        } else {
            Result.failure(IllegalStateException("Insufficient ${country.currencyCode} cash wallet balance"))
        }
    }

    suspend fun purchaseLevelWithCoins(targetLevel: Int): Result<WalletTransactionEntity> {
        val saved = dao.purchaseLevelWithCoinsTransaction(
            targetLevel = targetLevel,
            referenceCode = buildReferenceCode("LV$targetLevel"),
            todayKey = currentDayKey(),
        )
        return if (saved != null) Result.success(saved)
        else Result.failure(IllegalStateException("Insufficient GOAT Coins for level upgrade"))
    }

    suspend fun claimTask(
        taskKey: String,
        coinsAwarded: Int,
        isCheckIn: Boolean,
        taskTitle: String,
    ): Boolean {
        return dao.claimTaskTransaction(
            taskKey = taskKey,
            dayKey = currentDayKey(),
            coinsAwarded = coinsAwarded,
            isCheckIn = isCheckIn,
            taskTitle = taskTitle,
            referenceCode = buildReferenceCode("TSK"),
        )
    }

    suspend fun placeGameBet(
        gameTitle: String,
        stakeCoins: Int,
        isSpinWheel: Boolean,
    ): Long {
        return dao.placeGameBetTransaction(
            gameTitle = gameTitle,
            stakeCoins = stakeCoins,
            isSpinWheel = isSpinWheel,
            todayKey = currentDayKey(),
            referenceCode = buildReferenceCode("BET"),
        )
    }

    suspend fun settleGameBet(
        txId: Int,
        stakeCoins: Int,
        payoutCoins: Int,
        catcherScore: Int = 0,
    ) {
        dao.settleGameBetTransaction(
            txId = txId,
            stakeCoins = stakeCoins,
            payoutCoins = payoutCoins,
            catcherScore = catcherScore,
            todayKey = currentDayKey(),
        )
    }

    suspend fun deleteSavedAccount(id: Int) {
        dao.deleteSavedAccount(id)
    }

    suspend fun setLanguage(language: AppLanguage) {
        preferencesRepository.setLanguage(language)
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        preferencesRepository.setDarkTheme(enabled)
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        preferencesRepository.setHapticsEnabled(enabled)
    }

    suspend fun setCountryOverride(isoCode: String?) {
        preferencesRepository.setCountryOverride(isoCode)
    }

    suspend fun setDailyRemindersEnabled(enabled: Boolean) {
        preferencesRepository.setDailyRemindersEnabled(enabled)
        val prefs = preferencesRepository.preferencesFlow.first()
        GoatWorkScheduler.syncDailyTaskReminder(appContext, enabled, prefs.reminderHour)
    }

    suspend fun setTransactionAlertsEnabled(enabled: Boolean) {
        preferencesRepository.setTransactionAlertsEnabled(enabled)
    }

    suspend fun setReminderHour(hour: Int) {
        preferencesRepository.setReminderHour(hour)
        val prefs = preferencesRepository.preferencesFlow.first()
        GoatWorkScheduler.syncDailyTaskReminder(appContext, prefs.dailyRemindersEnabled, hour)
    }

    fun sendTestDailyReminder() {
        GoatWorkScheduler.triggerTestDailyReminder(appContext)
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        preferencesRepository.setAutoCheckUpdates(enabled)
        GoatWorkScheduler.syncPeriodicUpdateCheck(appContext, enabled)
    }

    suspend fun setDismissedUpdateVersion(version: String) {
        preferencesRepository.setDismissedUpdateVersion(version)
    }

    suspend fun notifyUpdateAvailableIfNew(latestVersion: String) {
        val prefs = preferencesRepository.preferencesFlow.first()
        if (prefs.lastNotifiedUpdateVersion != latestVersion) {
            GoatNotificationHelper.showAppUpdateAvailable(
                context = appContext,
                language = prefs.language,
                latestVersion = latestVersion,
            )
            preferencesRepository.setLastNotifiedUpdateVersion(latestVersion)
        }
    }

    fun currentDayKey(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    private fun buildReferenceCode(prefix: String): String {
        val suffix = Random.nextInt(100000, 999999)
        return "GOAT-$prefix-$suffix"
    }

    private fun defaultLocalLeaguePeers(): List<LeaderboardPeerEntity> = listOf(
        LeaderboardPeerEntity(
            displayName = "Dawit Mekonnen",
            avatarColorLong = 0xFF00B876L,
            allTimeCoins = 640,
            weeklyCoins = 148,
            todayCoins = 28,
            totalTaps = 32000L,
        ),
        LeaderboardPeerEntity(
            displayName = "Selamawit Tadesse",
            avatarColorLong = 0xFFE0484AL,
            allTimeCoins = 515,
            weeklyCoins = 122,
            todayCoins = 22,
            totalTaps = 25750L,
        ),
        LeaderboardPeerEntity(
            displayName = "Bereket Tesfaye",
            avatarColorLong = 0xFF009FE3L,
            allTimeCoins = 410,
            weeklyCoins = 95,
            todayCoins = 18,
            totalTaps = 20500L,
        ),
        LeaderboardPeerEntity(
            displayName = "Tigist Hailu",
            avatarColorLong = 0xFF8E44ADL,
            allTimeCoins = 285,
            weeklyCoins = 68,
            todayCoins = 14,
            totalTaps = 14250L,
        ),
        LeaderboardPeerEntity(
            displayName = "Yohannes Alemu",
            avatarColorLong = 0xFFD95B16L,
            allTimeCoins = 175,
            weeklyCoins = 42,
            todayCoins = 9,
            totalTaps = 8750L,
        ),
        LeaderboardPeerEntity(
            displayName = "Hanna Girma",
            avatarColorLong = 0xFF00897BL,
            allTimeCoins = 92,
            weeklyCoins = 26,
            todayCoins = 6,
            totalTaps = 4600L,
        ),
        LeaderboardPeerEntity(
            displayName = "Natnael Bekele",
            avatarColorLong = 0xFF1F3C88L,
            allTimeCoins = 44,
            weeklyCoins = 14,
            todayCoins = 4,
            totalTaps = 2200L,
        ),
        LeaderboardPeerEntity(
            displayName = "Meron Kebede",
            avatarColorLong = 0xFFB88100L,
            allTimeCoins = 18,
            weeklyCoins = 7,
            todayCoins = 2,
            totalTaps = 900L,
        ),
        LeaderboardPeerEntity(
            displayName = "Rediet Solomon",
            avatarColorLong = 0xFFC2185BL,
            allTimeCoins = 6,
            weeklyCoins = 3,
            todayCoins = 1,
            totalTaps = 300L,
        ),
    )
}
