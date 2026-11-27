package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.BirrTapRepository
import com.example.data.LeaderboardPeerEntity
import com.example.data.SavedPayoutAccountEntity
import com.example.data.UserPreferences
import com.example.data.UserProfileEntity
import com.example.data.WalletTransactionEntity
import com.example.domain.CountryRegistry
import com.example.domain.PaymentProvider
import com.example.domain.SupportedCountry
import com.example.BuildConfig
import com.example.localization.AppLanguage
import com.example.update.AppUpdateChecker
import com.example.update.AppUpdateStatus
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LeaderboardFilter {
    ALL_TIME,
    WEEKLY,
    TODAY,
}

data class LeaderboardEntry(
    val rank: Int,
    val displayName: String,
    val avatarColorLong: Long,
    val coins: Int,
    val totalTaps: Long,
    val isCurrentUser: Boolean,
)

data class BirrTapUiState(
    val profile: UserProfileEntity = UserProfileEntity(),
    val preferences: UserPreferences = UserPreferences(),
    val activeCountry: SupportedCountry = CountryRegistry.byIso("ET"),
    val walletLocalBalance: Double = 0.0,
    val savedAccounts: List<SavedPayoutAccountEntity> = emptyList(),
    val walletTransactions: List<WalletTransactionEntity> = emptyList(),
    val claimedTaskKeysToday: Set<String> = emptySet(),
    val leaderboardFilter: LeaderboardFilter = LeaderboardFilter.ALL_TIME,
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    val userLeaderboardEntry: LeaderboardEntry? = null,
    val nextRankAboveUser: LeaderboardEntry? = null,
    val coinEarnedEventCount: Int = 0,
    val lastCoinsMintedBatch: Int = 1,
    val latestTransactionReceipt: WalletTransactionEntity? = null,
    val updateStatus: AppUpdateStatus = AppUpdateStatus.Idle,
    val showStartupUpdateDialog: Boolean = false,
    val isLoaded: Boolean = false,
)

class BirrTapViewModel(
    private val repository: BirrTapRepository,
) : ViewModel() {

    private val leaderboardFilterFlow = MutableStateFlow(LeaderboardFilter.ALL_TIME)
    private val coinEarnedEventFlow = MutableStateFlow(0 to 1)
    private val latestReceiptFlow = MutableStateFlow<WalletTransactionEntity?>(null)
    private val updateStatusFlow = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
    private val showStartupUpdateDialogFlow = MutableStateFlow(false)
    private val tapChannel = Channel<Int>(Channel.UNLIMITED)

    private val coreDataFlow = combine(
        repository.profileFlow,
        repository.preferencesFlow,
        repository.savedAccountsFlow,
        repository.walletTransactionsFlow,
        repository.leaderboardPeersFlow,
    ) { profile, prefs, savedAccounts, transactions, peers ->
        CoreDataBundle(profile, prefs, savedAccounts, transactions, peers)
    }

    private val extrasFlow = combine(
        repository.observeClaimedTasksToday(),
        leaderboardFilterFlow,
        coinEarnedEventFlow,
        latestReceiptFlow,
        combine(updateStatusFlow, showStartupUpdateDialogFlow) { status, showDialog ->
            status to showDialog
        },
    ) { claimedKeys, filter, coinEvent, latestReceipt, updateBundle ->
        ExtrasBundle(
            claimedKeys = claimedKeys.toSet(),
            filter = filter,
            coinEvent = coinEvent,
            latestReceipt = latestReceipt,
            updateStatus = updateBundle.first,
            showStartupUpdateDialog = updateBundle.second,
        )
    }

    val uiState: StateFlow<BirrTapUiState> = combine(
        coreDataFlow,
        extrasFlow,
    ) { core, extras ->
        val effectiveProfile = core.profile ?: UserProfileEntity()
        val country = CountryRegistry.byIso(core.preferences.countryIso)
        val localCash = country.usdToLocal(effectiveProfile.walletFiatUsd)
        val ranked = buildRankedLeaderboard(
            peers = core.peers,
            user = effectiveProfile,
            filter = extras.filter,
        )
        val userEntry = ranked.firstOrNull { it.isCurrentUser }
        val nextAbove = userEntry?.let { entry ->
            if (entry.rank > 1) ranked.getOrNull(entry.rank - 2) else null
        }

        BirrTapUiState(
            profile = effectiveProfile,
            preferences = core.preferences,
            activeCountry = country,
            walletLocalBalance = localCash,
            savedAccounts = core.savedAccounts,
            walletTransactions = core.transactions,
            claimedTaskKeysToday = extras.claimedKeys,
            leaderboardFilter = extras.filter,
            leaderboard = ranked,
            userLeaderboardEntry = userEntry,
            nextRankAboveUser = nextAbove,
            coinEarnedEventCount = extras.coinEvent.first,
            lastCoinsMintedBatch = extras.coinEvent.second,
            latestTransactionReceipt = extras.latestReceipt,
            updateStatus = extras.updateStatus,
            showStartupUpdateDialog = extras.showStartupUpdateDialog,
            isLoaded = core.profile != null,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BirrTapUiState(),
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
        viewModelScope.launch {
            for (firstTap in tapChannel) {
                var batch = firstTap
                while (true) {
                    val next = tapChannel.tryReceive().getOrNull() ?: break
                    batch += next
                }
                val coinsEarned = repository.recordTaps(batch)
                if (coinsEarned > 0) {
                    val prev = coinEarnedEventFlow.value.first
                    coinEarnedEventFlow.value = (prev + 1) to coinsEarned
                }
            }
        }
    }

    fun onCoinTapped() {
        tapChannel.trySend(1)
    }

    fun setLeaderboardFilter(filter: LeaderboardFilter) {
        leaderboardFilterFlow.value = filter
    }

    fun toggleLanguage() {
        val current = uiState.value.preferences.language
        val next = if (current == AppLanguage.ENGLISH) AppLanguage.AMHARIC else AppLanguage.ENGLISH
        setLanguage(next)
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setLanguage(language)
        }
    }

    fun setCountryOverride(isoCode: String?) {
        viewModelScope.launch {
            repository.setCountryOverride(isoCode)
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDarkTheme(enabled)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHapticsEnabled(enabled)
        }
    }

    fun setDailyRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDailyRemindersEnabled(enabled)
        }
    }

    fun setTransactionAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setTransactionAlertsEnabled(enabled)
        }
    }

    fun setReminderHour(hour: Int) {
        viewModelScope.launch {
            repository.setReminderHour(hour)
        }
    }

    fun sendTestDailyReminder() {
        repository.sendTestDailyReminder()
    }

    fun saveUpdateRepoSlug(rawInput: String): Boolean {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            viewModelScope.launch {
                repository.setUpdateRepoSlug("")
                updateStatusFlow.value = AppUpdateStatus.NoRepoConfigured
                showStartupUpdateDialogFlow.value = false
            }
            return true
        }
        val normalized = AppUpdateChecker.normalizeGitHubRepoSlug(trimmed) ?: return false
        viewModelScope.launch {
            repository.setUpdateRepoSlug(normalized)
            checkForAppUpdateInternal(repoSlug = normalized, isAutoCheck = false)
        }
        return true
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoCheckUpdates(enabled)
        }
    }

    fun checkForAppUpdate(isAutoCheck: Boolean = false) {
        val slug = uiState.value.preferences.updateRepoSlug
        if (slug.isBlank()) {
            if (!isAutoCheck) {
                updateStatusFlow.value = AppUpdateStatus.NoRepoConfigured
            }
            return
        }
        viewModelScope.launch {
            checkForAppUpdateInternal(repoSlug = slug, isAutoCheck = isAutoCheck)
        }
    }

    private suspend fun checkForAppUpdateInternal(repoSlug: String, isAutoCheck: Boolean) {
        if (updateStatusFlow.value is AppUpdateStatus.Checking) return
        updateStatusFlow.value = AppUpdateStatus.Checking
        val result = AppUpdateChecker.checkLatestRelease(
            rawRepoSlug = repoSlug,
            currentVersion = BuildConfig.VERSION_NAME,
        )
        updateStatusFlow.value = result
        if (result is AppUpdateStatus.UpdateAvailable) {
            val dismissed = uiState.value.preferences.dismissedUpdateVersion
            if (!isAutoCheck || dismissed != result.latestVersion) {
                showStartupUpdateDialogFlow.value = true
            }
        }
    }

    fun dismissUpdateDialog(versionToSnooze: String?) {
        showStartupUpdateDialogFlow.value = false
        if (!versionToSnooze.isNullOrBlank()) {
            viewModelScope.launch {
                repository.setDismissedUpdateVersion(versionToSnooze)
            }
        }
    }

    fun updateProfile(displayName: String, avatarColorLong: Long) {
        viewModelScope.launch {
            repository.updateProfileIdentity(displayName, avatarColorLong)
        }
    }

    fun deleteSavedAccount(id: Int) {
        viewModelScope.launch {
            repository.deleteSavedAccount(id)
        }
    }

    fun submitRecharge(
        provider: PaymentProvider,
        localAmount: Double,
        senderReference: String,
        onError: (String) -> Unit,
    ) {
        val country = uiState.value.activeCountry
        viewModelScope.launch {
            repository.rechargeWallet(provider, country, localAmount, senderReference)
                .onSuccess { receipt -> latestReceiptFlow.value = receipt }
                .onFailure { err -> onError(err.message ?: "Recharge failed") }
        }
    }

    fun exchangeCoinsToCurrency(
        coins: Int,
        onError: (String) -> Unit,
    ) {
        val country = uiState.value.activeCountry
        viewModelScope.launch {
            repository.exchangeCoinsToCurrency(coins, country)
                .onSuccess { receipt -> latestReceiptFlow.value = receipt }
                .onFailure { err -> onError(err.message ?: "Exchange failed") }
        }
    }

    fun exchangeCurrencyToCoins(
        localAmount: Double,
        onError: (String) -> Unit,
    ) {
        val country = uiState.value.activeCountry
        viewModelScope.launch {
            repository.exchangeCurrencyToCoins(localAmount, country)
                .onSuccess { receipt -> latestReceiptFlow.value = receipt }
                .onFailure { err -> onError(err.message ?: "Exchange failed") }
        }
    }

    fun submitCurrencyWithdrawal(
        provider: PaymentProvider,
        accountHolderName: String,
        accountIdentifier: String,
        localAmount: Double,
        saveAccount: Boolean,
        onError: (String) -> Unit,
    ) {
        val country = uiState.value.activeCountry
        viewModelScope.launch {
            repository.requestCurrencyWithdrawal(
                provider = provider,
                country = country,
                accountHolderName = accountHolderName,
                accountIdentifier = accountIdentifier,
                localAmount = localAmount,
                saveAccount = saveAccount,
            ).onSuccess { receipt ->
                latestReceiptFlow.value = receipt
            }.onFailure { err ->
                onError(err.message ?: "Withdrawal failed")
            }
        }
    }

    fun purchaseLevelWithCoins(
        targetLevel: Int,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            repository.purchaseLevelWithCoins(targetLevel)
                .onSuccess { receipt -> latestReceiptFlow.value = receipt }
                .onFailure { err -> onError(err.message ?: "Level purchase failed") }
        }
    }

    fun claimTask(
        taskKey: String,
        coinsAwarded: Int,
        isCheckIn: Boolean,
        taskTitle: String,
        onResult: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val ok = repository.claimTask(
                taskKey = taskKey,
                coinsAwarded = coinsAwarded,
                isCheckIn = isCheckIn,
                taskTitle = taskTitle,
            )
            onResult(ok)
        }
    }

    fun placeGameBet(
        gameTitle: String,
        stakeCoins: Int,
        isSpinWheel: Boolean,
        onResult: (Long) -> Unit,
    ) {
        viewModelScope.launch {
            val txId = repository.placeGameBet(
                gameTitle = gameTitle,
                stakeCoins = stakeCoins,
                isSpinWheel = isSpinWheel,
            )
            onResult(txId)
        }
    }

    fun settleGameBet(
        txId: Int,
        stakeCoins: Int,
        payoutCoins: Int,
        catcherScore: Int = 0,
    ) {
        viewModelScope.launch {
            repository.settleGameBet(
                txId = txId,
                stakeCoins = stakeCoins,
                payoutCoins = payoutCoins,
                catcherScore = catcherScore,
            )
        }
    }

    fun dismissTransactionReceipt() {
        latestReceiptFlow.value = null
    }

    private fun buildRankedLeaderboard(
        peers: List<LeaderboardPeerEntity>,
        user: UserProfileEntity,
        filter: LeaderboardFilter,
    ): List<LeaderboardEntry> {
        val raw = mutableListOf<LeaderboardEntry>()
        peers.forEach { peer ->
            val coins = when (filter) {
                LeaderboardFilter.ALL_TIME -> peer.allTimeCoins
                LeaderboardFilter.WEEKLY -> peer.weeklyCoins
                LeaderboardFilter.TODAY -> peer.todayCoins
            }
            raw.add(
                LeaderboardEntry(
                    rank = 0,
                    displayName = peer.displayName,
                    avatarColorLong = peer.avatarColorLong,
                    coins = coins,
                    totalTaps = peer.totalTaps,
                    isCurrentUser = false,
                )
            )
        }
        val userCoins = when (filter) {
            LeaderboardFilter.ALL_TIME -> user.lifetimeCoinsEarned
            LeaderboardFilter.WEEKLY -> user.lifetimeCoinsEarned
            LeaderboardFilter.TODAY -> user.dailyCoinsEarned
        }
        raw.add(
            LeaderboardEntry(
                rank = 0,
                displayName = user.displayName,
                avatarColorLong = user.avatarColorLong,
                coins = userCoins,
                totalTaps = user.totalTaps,
                isCurrentUser = true,
            )
        )
        return raw
            .sortedWith(
                compareByDescending<LeaderboardEntry> { it.coins }
                    .thenByDescending { it.totalTaps }
                    .thenByDescending { it.isCurrentUser }
            )
            .mapIndexed { index, entry -> entry.copy(rank = index + 1) }
    }

    private data class CoreDataBundle(
        val profile: UserProfileEntity?,
        val preferences: UserPreferences,
        val savedAccounts: List<SavedPayoutAccountEntity>,
        val transactions: List<WalletTransactionEntity>,
        val peers: List<LeaderboardPeerEntity>,
    )

    private data class ExtrasBundle(
        val claimedKeys: Set<String>,
        val filter: LeaderboardFilter,
        val coinEvent: Pair<Int, Int>,
        val latestReceipt: WalletTransactionEntity?,
        val updateStatus: AppUpdateStatus,
        val showStartupUpdateDialog: Boolean,
    )

    companion object {
        fun factory(repository: BirrTapRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BirrTapViewModel(repository) as T
                }
            }
    }
}
