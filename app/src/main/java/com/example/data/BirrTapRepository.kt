package com.example.data

import android.content.Context
import com.example.auth.GiftBonusVerifyResult
import com.example.auth.InviteGiftCodeEngine
import com.example.auth.InviterCodeDecodeResult
import com.example.auth.PasswordSecurity
import com.example.auth.SecureCredentialVault
import com.example.auth.VerificationCodeEngine
import com.example.auth.VerificationResult
import com.example.domain.CountryRegistry
import com.example.domain.PaymentCatalog
import com.example.domain.PaymentProvider
import com.example.domain.ProcessingTier
import com.example.domain.SupportedCountry
import com.example.localization.AppLanguage
import com.example.notifications.GoatNotificationHelper
import com.example.notifications.GoatWorkScheduler
import com.example.update.InAppUpdateInstaller
import com.example.update.InstallLaunchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

enum class AuthSessionRole {
    USER,
    ADMIN,
}

data class AuthLoginOutcome(
    val role: AuthSessionRole,
    val usedTempRecoveryPassword: Boolean = false,
)

enum class PasskeyRecoveryEligibility {
    ELIGIBLE,
    INVALID_PHONE,
    NO_ACCOUNT,
    PHONE_MISMATCH,
    PASSKEY_NOT_ACTIVATED,
    ADMIN_NOT_SUPPORTED,
}

data class RecoveryPasswordIssued(
    val phoneNumber: String,
    val notificationSent: Boolean,
    val validMinutes: Int,
)

data class InviterAppliedOutcome(
    val inviterName: String,
    val inviterPhone: String,
    val generatedGiftCode: String,
)

class BirrTapRepository(
    private val appContext: Context,
    private val dao: BirrTapDao,
    private val preferencesRepository: UserPreferencesRepository,
) {
    val profileFlow: Flow<UserProfileEntity?> = dao.observeProfile()
        .catch { emit(null) }
    val savedAccountsFlow: Flow<List<SavedPayoutAccountEntity>> = dao.observeSavedAccounts()
        .catch { emit(emptyList()) }
    val walletTransactionsFlow: Flow<List<WalletTransactionEntity>> = dao.observeWalletTransactions()
        .catch { emit(emptyList()) }
    val leaderboardPeersFlow: Flow<List<LeaderboardPeerEntity>> = dao.observeLeaderboardPeers()
        .catch { emit(emptyList()) }
    val generatedCodesFlow: Flow<List<GeneratedCodeEntity>> = dao.observeGeneratedCodes()
        .catch { emit(emptyList()) }
    val usedCodesFlow: Flow<List<String>> = dao.observeUsedVerificationCodes()
        .catch { emit(emptyList()) }
    val preferencesFlow: Flow<UserPreferences> = preferencesRepository.preferencesFlow

    fun observeClaimedTasksToday(): Flow<List<String>> =
        dao.observeClaimedTaskKeysForDay(currentDayKey())
            .catch { emit(emptyList()) }

    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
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

    suspend fun registerAccount(
        displayName: String,
        rawPhone: String,
        rawPassword: String,
        rememberMe: Boolean = false,
    ): Result<AuthSessionRole> {
        if (!PasswordSecurity.isValidPhone(rawPhone)) {
            return Result.failure(IllegalArgumentException("INVALID_PHONE"))
        }
        if (!PasswordSecurity.isValidPassword(rawPassword)) {
            return Result.failure(IllegalArgumentException("INVALID_PASSWORD"))
        }
        if (PasswordSecurity.isReservedAdminPhone(rawPhone)) {
            val adminOk = withContext(Dispatchers.Default) {
                PasswordSecurity.verifyAdminCredentials(rawPhone, rawPassword)
            }
            return if (adminOk) {
                Result.success(AuthSessionRole.ADMIN)
            } else {
                Result.failure(IllegalArgumentException("INVALID_CREDENTIALS"))
            }
        }
        val existingPrefs = preferencesRepository.preferencesFlow.first()
        val replacingExistingAccount = existingPrefs.hasRegisteredAccount
        if (replacingExistingAccount) {
            val inputKey = PasswordSecurity.phoneMatchKey(rawPhone)
            val storedKey = PasswordSecurity.phoneMatchKey(existingPrefs.registeredPhone)
            if (inputKey == storedKey) {
                return Result.failure(IllegalStateException("ACCOUNT_EXISTS"))
            }
        }
        val normalizedPhone = PasswordSecurity.normalizePhone(rawPhone)
        val passwordHash = withContext(Dispatchers.Default) {
            PasswordSecurity.hashPassword(rawPassword)
        }
        val cleanedName = displayName.trim().take(28)
        if (replacingExistingAccount) {
            dao.resetLocalAccountDataTransaction(
                displayName = cleanedName,
                todayKey = currentDayKey(),
            )
        } else if (cleanedName.isNotEmpty()) {
            val current = dao.getProfileOnce() ?: UserProfileEntity(lastTapDayKey = currentDayKey())
            dao.upsertProfile(current.copy(displayName = cleanedName))
        }
        preferencesRepository.saveRegisteredAccount(
            normalizedPhone = normalizedPhone,
            passwordHash = passwordHash,
        )
        if (rememberMe) {
            val encrypted = withContext(Dispatchers.Default) {
                SecureCredentialVault.encryptForRememberMe(rawPassword)
            }
            preferencesRepository.setRememberMe(enabled = encrypted.isNotBlank(), encryptedPassword = encrypted)
        } else {
            preferencesRepository.setRememberMe(enabled = false)
        }
        return Result.success(AuthSessionRole.USER)
    }

    suspend fun loginAccount(
        rawPhone: String,
        rawPassword: String,
        rememberMe: Boolean = false,
    ): Result<AuthLoginOutcome> {
        if (!PasswordSecurity.isValidPhone(rawPhone)) {
            return Result.failure(IllegalArgumentException("INVALID_PHONE"))
        }
        if (rawPassword.isEmpty()) {
            return Result.failure(IllegalArgumentException("INVALID_PASSWORD"))
        }
        if (PasswordSecurity.isReservedAdminPhone(rawPhone)) {
            val adminOk = withContext(Dispatchers.Default) {
                PasswordSecurity.verifyAdminCredentials(rawPhone, rawPassword)
            }
            return if (adminOk) {
                Result.success(AuthLoginOutcome(role = AuthSessionRole.ADMIN))
            } else {
                Result.failure(IllegalArgumentException("INVALID_CREDENTIALS"))
            }
        }
        val prefs = preferencesRepository.preferencesFlow.first()
        if (!prefs.hasRegisteredAccount) {
            return Result.failure(IllegalStateException("NO_ACCOUNT"))
        }
        val inputKey = PasswordSecurity.phoneMatchKey(rawPhone)
        val storedKey = PasswordSecurity.phoneMatchKey(prefs.registeredPhone)
        if (inputKey != storedKey) {
            return Result.failure(IllegalArgumentException("INVALID_CREDENTIALS"))
        }

        val permanentOk = withContext(Dispatchers.Default) {
            PasswordSecurity.verifyPassword(rawPassword, prefs.registeredPasswordHash)
        }
        if (permanentOk) {
            if (prefs.tempRecoveryPasswordHash.isNotBlank()) {
                preferencesRepository.clearTempRecoveryPassword()
            }
            if (rememberMe) {
                val encrypted = withContext(Dispatchers.Default) {
                    SecureCredentialVault.encryptForRememberMe(rawPassword)
                }
                preferencesRepository.setRememberMe(enabled = encrypted.isNotBlank(), encryptedPassword = encrypted)
            } else {
                preferencesRepository.setRememberMe(enabled = false)
            }
            return Result.success(AuthLoginOutcome(role = AuthSessionRole.USER, usedTempRecoveryPassword = false))
        }

        // Check short-time recovery password if passkey recovery was activated and not expired
        val nowMs = System.currentTimeMillis()
        val hasValidTemp = prefs.passkeyRecoveryEnabled &&
            prefs.tempRecoveryPasswordHash.isNotBlank() &&
            nowMs <= prefs.tempRecoveryPasswordExpiryMs
        if (hasValidTemp) {
            val candidateTemp = rawPassword.trim()
            val tempOk = withContext(Dispatchers.Default) {
                PasswordSecurity.verifyPassword(candidateTemp, prefs.tempRecoveryPasswordHash) ||
                    PasswordSecurity.verifyPassword(candidateTemp.uppercase(Locale.US), prefs.tempRecoveryPasswordHash)
            }
            if (tempOk) {
                // One-time use: invalidate the temporary recovery password right after login
                preferencesRepository.clearTempRecoveryPassword()
                // Never persist a temporary recovery password in Remember Me
                preferencesRepository.setRememberMe(enabled = false)
                return Result.success(AuthLoginOutcome(role = AuthSessionRole.USER, usedTempRecoveryPassword = true))
            }
        } else if (prefs.tempRecoveryPasswordHash.isNotBlank() && nowMs > prefs.tempRecoveryPasswordExpiryMs) {
            preferencesRepository.clearTempRecoveryPassword()
        }

        return Result.failure(IllegalArgumentException("INVALID_CREDENTIALS"))
    }

    suspend fun getRememberedPassword(): String {
        val prefs = preferencesRepository.preferencesFlow.first()
        if (!prefs.rememberMeEnabled || prefs.rememberedPasswordCipher.isBlank()) return ""
        return withContext(Dispatchers.Default) {
            SecureCredentialVault.decryptRememberMe(prefs.rememberedPasswordCipher)
        }
    }

    suspend fun setPasskeyRecoveryEnabled(enabled: Boolean) {
        preferencesRepository.setPasskeyRecoveryEnabled(enabled)
    }

    suspend fun checkPasskeyRecoveryEligibility(rawPhone: String): PasskeyRecoveryEligibility {
        if (!PasswordSecurity.isValidPhone(rawPhone)) {
            return PasskeyRecoveryEligibility.INVALID_PHONE
        }
        if (PasswordSecurity.isReservedAdminPhone(rawPhone)) {
            return PasskeyRecoveryEligibility.ADMIN_NOT_SUPPORTED
        }
        val prefs = preferencesRepository.preferencesFlow.first()
        if (!prefs.hasRegisteredAccount) {
            return PasskeyRecoveryEligibility.NO_ACCOUNT
        }
        val inputKey = PasswordSecurity.phoneMatchKey(rawPhone)
        val storedKey = PasswordSecurity.phoneMatchKey(prefs.registeredPhone)
        if (inputKey != storedKey) {
            return PasskeyRecoveryEligibility.PHONE_MISMATCH
        }
        if (!prefs.passkeyRecoveryEnabled) {
            return PasskeyRecoveryEligibility.PASSKEY_NOT_ACTIVATED
        }
        return PasskeyRecoveryEligibility.ELIGIBLE
    }

    suspend fun issueShortTimeRecoveryPassword(rawPhone: String): Result<RecoveryPasswordIssued> {
        val eligibility = checkPasskeyRecoveryEligibility(rawPhone)
        if (eligibility != PasskeyRecoveryEligibility.ELIGIBLE) {
            return Result.failure(IllegalStateException(eligibility.name))
        }
        val prefs = preferencesRepository.preferencesFlow.first()
        val validMinutes = 10
        val tempPassword = PasswordSecurity.generateShortTimeRecoveryPassword(length = 8)
        val tempHash = withContext(Dispatchers.Default) {
            PasswordSecurity.hashPassword(tempPassword)
        }
        val expiryMs = System.currentTimeMillis() + validMinutes * 60_000L
        preferencesRepository.saveTempRecoveryPassword(passwordHash = tempHash, expiryMs = expiryMs)
        val notificationSent = GoatNotificationHelper.showRecoveryPasswordNotification(
            context = appContext,
            language = prefs.language,
            phoneNumber = prefs.registeredPhone,
            tempPassword = tempPassword,
            validMinutes = validMinutes,
        )
        return Result.success(
            RecoveryPasswordIssued(
                phoneNumber = prefs.registeredPhone,
                notificationSent = notificationSent,
                validMinutes = validMinutes,
            ),
        )
    }

    suspend fun changeAccountPassword(
        currentPassword: String,
        newPassword: String,
        allowRecoveryBypass: Boolean,
    ): Result<Unit> {
        if (!PasswordSecurity.isValidPassword(newPassword)) {
            return Result.failure(IllegalArgumentException("INVALID_NEW_PASSWORD"))
        }
        val prefs = preferencesRepository.preferencesFlow.first()
        if (!prefs.hasRegisteredAccount) {
            return Result.failure(IllegalStateException("NO_ACCOUNT"))
        }
        if (!allowRecoveryBypass) {
            val currentOk = withContext(Dispatchers.Default) {
                PasswordSecurity.verifyPassword(currentPassword, prefs.registeredPasswordHash)
            }
            if (!currentOk) {
                return Result.failure(IllegalArgumentException("WRONG_CURRENT_PASSWORD"))
            }
        }
        val newHash = withContext(Dispatchers.Default) {
            PasswordSecurity.hashPassword(newPassword)
        }
        val updatedRememberCipher = if (prefs.rememberMeEnabled) {
            withContext(Dispatchers.Default) {
                SecureCredentialVault.encryptForRememberMe(newPassword)
            }
        } else {
            null
        }
        preferencesRepository.updatePasswordHash(
            newPasswordHash = newHash,
            updatedEncryptedRememberMe = updatedRememberCipher,
        )
        return Result.success(Unit)
    }

    suspend fun rechargeWallet(
        provider: PaymentProvider,
        country: SupportedCountry,
        localAmount: Double,
        transactionReference: String,
        senderName: String,
        screenshotBase64: String = "",
    ): Result<WalletTransactionEntity> {
        if (!PaymentCatalog.isRechargeProviderAvailable(provider.id)) {
            return Result.failure(IllegalArgumentException("COMING_SOON"))
        }
        if (localAmount + 0.001 < country.minRechargeLocal) {
            return Result.failure(
                IllegalArgumentException("Minimum recharge is ${country.formatAmount(country.minRechargeLocal)}")
            )
        }
        val cleanTxRef = transactionReference.trim().uppercase(Locale.US)
        if (!PaymentCatalog.validateTransactionReference(cleanTxRef)) {
            return Result.failure(IllegalArgumentException("INVALID_TX_REF"))
        }
        val prefs = preferencesRepository.preferencesFlow.first()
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
            userPhone = prefs.registeredPhone,
            description = "Recharge via ${provider.nameEn}",
            screenshotBase64 = screenshotBase64,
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

    suspend fun purchaseTaps(
        localAmount: Double,
        country: SupportedCountry,
    ): Result<WalletTransactionEntity> {
        val minLocal = country.minTapPurchaseLocal
        val maxLocal = country.maxTapPurchaseLocal
        if (localAmount + 0.001 < minLocal) {
            return Result.failure(IllegalArgumentException("MIN_TAP_PURCHASE:${country.formatAmount(minLocal)}"))
        }
        if (localAmount - 0.001 > maxLocal) {
            return Result.failure(IllegalArgumentException("MAX_TAP_PURCHASE:${country.formatAmount(maxLocal)}"))
        }
        val purchasedTaps = country.calculatePurchasedTaps(localAmount)
        if (purchasedTaps <= 0L) {
            return Result.failure(IllegalArgumentException("MIN_TAP_PURCHASE:${country.formatAmount(minLocal)}"))
        }
        val saved = dao.purchaseTapsTransaction(
            localAmountToSpend = localAmount,
            purchasedTaps = purchasedTaps,
            country = country,
            referenceCode = buildReferenceCode("TAP"),
            todayKey = currentDayKey(),
        )
        return if (saved != null) {
            GoatWorkScheduler.enqueueTransactionNotification(
                context = appContext,
                txId = saved.id,
                txType = saved.type,
                referenceCode = saved.referenceCode,
                methodLabel = "Buy Tap-Tap",
                amountSummary = saved.accountIdentifier,
                delaySeconds = 1L,
                markCompleted = false,
            )
            Result.success(saved)
        } else {
            Result.failure(IllegalStateException("INSUFFICIENT_LOCAL_BALANCE:${country.currencyCode}"))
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
        if (!PaymentCatalog.isWithdrawalProviderAllowed(provider.id)) {
            return Result.failure(IllegalArgumentException("WITHDRAWAL_CHANNEL_UNSUPPORTED"))
        }
        val minWithdrawLocal = country.minWithdrawalLocal
        if (localAmount + 0.001 < minWithdrawLocal) {
            return Result.failure(
                IllegalArgumentException("MIN_WITHDRAWAL:${country.formatAmount(minWithdrawLocal)}")
            )
        }
        val prefs = preferencesRepository.preferencesFlow.first()
        if (prefs.requireTaskForWithdraw) {
            val claimedToday = dao.getClaimedTaskKeysForDayOnce(currentDayKey())
            if (claimedToday.isEmpty()) {
                return Result.failure(IllegalStateException("TASK_PREREQ_REQUIRED"))
            }
        }
        val usdToDeduct = country.localToUsd(localAmount)
        val todayWithdrawUsd = dao.sumTodayWithdrawalsUsd(startOfTodayMillis())
        if (todayWithdrawUsd + usdToDeduct > DAILY_WITHDRAWAL_LIMIT_USD + 0.001) {
            val remainingLocal = country.usdToLocal((DAILY_WITHDRAWAL_LIMIT_USD - todayWithdrawUsd).coerceAtLeast(0.0))
            return Result.failure(
                IllegalStateException("DAILY_LIMIT:${country.formatAmount(remainingLocal)}")
            )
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
            status = "PENDING",
            createdAt = System.currentTimeMillis(),
            userPhone = prefs.registeredPhone,
            description = "Payout to ${provider.nameEn} (0–72 hours)",
        )
        val saved = dao.executeCurrencyWithdrawalTransaction(
            tx = tx,
            usdToDeduct = usdToDeduct,
            saveAccount = saveAccount,
            todayKey = currentDayKey(),
        )
        return if (saved != null) {
            if (saveAccount) {
                preferencesRepository.saveWithdrawalAccount(
                    providerId = provider.id,
                    accountNumber = accountIdentifier.trim(),
                    accountHolderName = accountHolderName.trim(),
                )
            }
            GoatWorkScheduler.enqueueTransactionNotification(
                context = appContext,
                txId = saved.id,
                txType = saved.type,
                referenceCode = saved.referenceCode,
                methodLabel = provider.nameEn,
                amountSummary = country.formatAmount(localAmount),
                delaySeconds = 2L,
                markCompleted = false,
            )
            Result.success(saved)
        } else {
            Result.failure(IllegalStateException("Insufficient ${country.currencyCode} cash wallet balance"))
        }
    }

    suspend fun submitWithdrawalTaxProof(
        txId: Int,
        taxRef: String,
        taxScreenshotBase64: String,
    ): Result<WalletTransactionEntity> {
        val cleanRef = taxRef.trim().uppercase(Locale.US)
        if (!PaymentCatalog.validateTransactionReference(cleanRef)) {
            return Result.failure(IllegalArgumentException("INVALID_TX_REF"))
        }
        val updated = dao.submitWithdrawalTaxTransaction(
            txId = txId,
            taxRef = cleanRef,
            taxScreenshotBase64 = taxScreenshotBase64,
        ) ?: return Result.failure(IllegalStateException("Withdrawal is not awaiting tax submission"))
        return Result.success(updated)
    }

    private fun candidatePhonesForTransaction(
        tx: WalletTransactionEntity,
        prefs: UserPreferences,
    ): List<String> = buildList {
        if (tx.userPhone.isNotBlank()) add(tx.userPhone)
        if (prefs.registeredPhone.isNotBlank()) add(prefs.registeredPhone)
    }

    private fun candidateRefsForTransaction(tx: WalletTransactionEntity): List<String> = buildList {
        if (tx.type == "WITHDRAWAL") {
            if (tx.taxRef.isNotBlank()) add(tx.taxRef)
            if (tx.referenceCode.isNotBlank()) add(tx.referenceCode)
            if (tx.accountIdentifier.isNotBlank()) add(tx.accountIdentifier)
        } else {
            if (tx.accountIdentifier.isNotBlank()) add(tx.accountIdentifier)
            if (tx.referenceCode.isNotBlank()) add(tx.referenceCode)
        }
    }

    private suspend fun finalizeVerifiedTransaction(
        tx: WalletTransactionEntity,
        canonicalCode: String,
    ): Result<WalletTransactionEntity> {
        return when (tx.type) {
            "RECHARGE" -> {
                val approved = dao.verifyAndApproveRechargeWithCode(
                    txId = tx.id,
                    canonicalCode = canonicalCode,
                    todayKey = currentDayKey(),
                ) ?: return Result.failure(IllegalStateException("CODE_ALREADY_USED"))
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
                Result.success(approved)
            }
            "WITHDRAWAL" -> {
                val approved = dao.verifyAndApproveWithdrawalWithCode(
                    txId = tx.id,
                    canonicalCode = canonicalCode,
                ) ?: return Result.failure(IllegalStateException("CODE_ALREADY_USED"))
                val amountFormatted = formatTxLocalAmount(abs(approved.localAmountDelta), approved.currencyCode)
                GoatWorkScheduler.enqueueTransactionNotification(
                    context = appContext,
                    txId = approved.id,
                    txType = "WITHDRAWAL_APPROVED",
                    referenceCode = approved.taxRef.ifBlank { approved.referenceCode },
                    methodLabel = approved.title,
                    amountSummary = amountFormatted,
                    delaySeconds = 1L,
                    markCompleted = false,
                )
                Result.success(approved)
            }
            else -> Result.failure(IllegalStateException("Unsupported transaction type"))
        }
    }

    suspend fun verifyTransactionWithCode(
        txId: Int,
        enteredCode: String,
    ): Result<WalletTransactionEntity> {
        val tx = dao.getTransactionById(txId)
            ?: return Result.failure(IllegalStateException("Transaction not found"))
        val prefs = preferencesRepository.preferencesFlow.first()
        val usedSet = dao.getUsedVerificationCodesOnce().toSet()
        val candidatePhones = candidatePhonesForTransaction(tx, prefs)
        val candidateRefs = candidateRefsForTransaction(tx)
        val amountAbs = abs(tx.localAmountDelta)

        val verification = withContext(Dispatchers.Default) {
            VerificationCodeEngine.verifyCodeForCandidates(
                enteredCode = enteredCode,
                candidatePhones = candidatePhones,
                amount = amountAbs,
                candidateReferences = candidateRefs,
                usedCodes = usedSet,
            )
        }

        return when (verification) {
            is VerificationResult.Valid -> finalizeVerifiedTransaction(tx, verification.canonicalCode)
            VerificationResult.InvalidFormat -> Result.failure(IllegalArgumentException("CODE_INVALID_FORMAT"))
            VerificationResult.AlreadyUsed -> Result.failure(IllegalStateException("CODE_ALREADY_USED"))
            VerificationResult.Expired -> Result.failure(IllegalStateException("CODE_EXPIRED"))
            VerificationResult.Mismatch -> Result.failure(IllegalArgumentException("CODE_MISMATCH"))
        }
    }

    /**
     * Automatically matches an Admin-generated offline code (bound to Phone + Amount + FT Code / Transaction Number)
     * against ALL pending local Recharges and Withdrawals on this device and approves the matching transaction.
     */
    suspend fun verifyAnyPendingTransactionWithCode(
        enteredCode: String,
    ): Result<WalletTransactionEntity> {
        val rawClean = enteredCode.trim().uppercase(Locale.US).replace("-", "").replace(" ", "")
        if (rawClean.length != 10 || !rawClean.all { it.isLetterOrDigit() }) {
            return Result.failure(IllegalArgumentException("CODE_INVALID_FORMAT"))
        }
        val pendingList = dao.getPendingApprovableTransactionsOnce()
        if (pendingList.isEmpty()) {
            return Result.failure(IllegalStateException("NO_PENDING_TRANSACTIONS"))
        }
        val prefs = preferencesRepository.preferencesFlow.first()
        val usedSet = dao.getUsedVerificationCodesOnce().toSet()

        val matchOutcome: Pair<WalletTransactionEntity?, VerificationResult> = withContext(Dispatchers.Default) {
            var bestError: VerificationResult = VerificationResult.Mismatch
            for (tx in pendingList) {
                val res = VerificationCodeEngine.verifyCodeForCandidates(
                    enteredCode = enteredCode,
                    candidatePhones = candidatePhonesForTransaction(tx, prefs),
                    amount = abs(tx.localAmountDelta),
                    candidateReferences = candidateRefsForTransaction(tx),
                    usedCodes = usedSet,
                )
                if (res is VerificationResult.Valid) {
                    return@withContext tx to res
                }
                if (res is VerificationResult.AlreadyUsed) {
                    bestError = res
                } else if (res is VerificationResult.Expired && bestError !is VerificationResult.AlreadyUsed) {
                    bestError = res
                }
            }
            null to bestError
        }

        val matchedTx = matchOutcome.first
        return when (val result = matchOutcome.second) {
            is VerificationResult.Valid -> {
                if (matchedTx == null) {
                    Result.failure(IllegalArgumentException("CODE_MISMATCH"))
                } else {
                    finalizeVerifiedTransaction(matchedTx, result.canonicalCode)
                }
            }
            VerificationResult.InvalidFormat -> Result.failure(IllegalArgumentException("CODE_INVALID_FORMAT"))
            VerificationResult.AlreadyUsed -> Result.failure(IllegalStateException("CODE_ALREADY_USED"))
            VerificationResult.Expired -> Result.failure(IllegalStateException("CODE_EXPIRED"))
            VerificationResult.Mismatch -> Result.failure(IllegalArgumentException("CODE_MISMATCH"))
        }
    }

    suspend fun generateAdminVerificationCode(
        phone: String,
        amount: String,
        reference: String,
        expiryMinutes: Long,
    ): Result<GeneratedCodeEntity> {
        val cleanRef = reference.trim()
        val parsedAmount = amount.trim().replace(",", "").toDoubleOrNull()
        if (phone.trim().isEmpty()) {
            return Result.failure(IllegalArgumentException("Phone or ALL is required"))
        }
        if (parsedAmount == null || parsedAmount <= 0.0) {
            return Result.failure(IllegalArgumentException("Enter a valid positive amount"))
        }
        if (cleanRef.length < 3) {
            return Result.failure(IllegalArgumentException("Enter a valid reference or tax ID"))
        }
        val output = withContext(Dispatchers.Default) {
            VerificationCodeEngine.generateCode(
                phone = phone,
                amount = amount,
                reference = cleanRef,
                expiryMinutesFromNow = expiryMinutes,
            )
        }
        val entity = GeneratedCodeEntity(
            code = output.code,
            phone = output.normalizedPhone,
            amount = output.normalizedAmount,
            reference = output.normalizedRef,
            expiryTime = output.expiryEpochSeconds,
            createdAt = System.currentTimeMillis(),
        )
        val insertedId = dao.insertGeneratedCode(entity)
        return Result.success(entity.copy(id = insertedId.toInt()))
    }

    suspend fun approveWithdrawal(txId: Int): Result<WalletTransactionEntity> {
        val approved = dao.approveWithdrawalTransaction(txId)
            ?: return Result.failure(IllegalStateException("Withdrawal is no longer pending"))
        return Result.success(approved)
    }

    suspend fun rejectWithdrawal(txId: Int): Result<WalletTransactionEntity> {
        val rejected = dao.rejectWithdrawalAndRefundTransaction(txId = txId, todayKey = currentDayKey())
            ?: return Result.failure(IllegalStateException("Withdrawal is no longer pending"))
        return Result.success(rejected)
    }

    suspend fun saveRegisteredWithdrawalAccount(
        providerId: String,
        accountNumber: String,
        accountHolderName: String,
    ) {
        preferencesRepository.saveWithdrawalAccount(
            providerId = providerId,
            accountNumber = accountNumber,
            accountHolderName = accountHolderName,
        )
        val existing = dao.findSavedAccount(providerId, accountNumber.trim())
        if (existing == null) {
            dao.insertSavedAccount(
                SavedPayoutAccountEntity(
                    providerId = providerId,
                    accountHolderName = accountHolderName.trim(),
                    accountIdentifier = accountNumber.trim(),
                )
            )
        }
    }

    suspend fun setRequireTaskForWithdraw(required: Boolean) =
        preferencesRepository.setRequireTaskForWithdraw(required)

    suspend fun applyInviterCode(rawInviterCode: String): Result<InviterAppliedOutcome> {
        val prefs = preferencesRepository.preferencesFlow.first()
        val myPhone = prefs.registeredPhone.trim()
        if (myPhone.isEmpty()) {
            return Result.failure(IllegalStateException("NO_ACCOUNT_PHONE"))
        }
        if (prefs.hasBoundInviter) {
            return Result.failure(IllegalStateException("ALREADY_BOUND_INVITER"))
        }

        val decodeResult = withContext(Dispatchers.Default) {
            InviteGiftCodeEngine.decodeInviterCode(
                rawCode = rawInviterCode,
                currentUserPhone = myPhone,
            )
        }
        return when (decodeResult) {
            InviterCodeDecodeResult.InvalidFormat -> {
                Result.failure(IllegalArgumentException("INVITER_CODE_INVALID"))
            }
            InviterCodeDecodeResult.SelfInviteNotAllowed -> {
                Result.failure(IllegalArgumentException("SELF_INVITE_NOT_ALLOWED"))
            }
            is InviterCodeDecodeResult.Valid -> {
                val profile = dao.getProfileOnce() ?: UserProfileEntity(lastTapDayKey = currentDayKey())
                val giftCode = withContext(Dispatchers.Default) {
                    InviteGiftCodeEngine.generateGiftCodeForInviter(
                        inviterPhone = decodeResult.info.inviterPhone,
                        inviteeName = profile.displayName,
                        inviteePhone = myPhone,
                    )
                }
                if (giftCode.isBlank()) {
                    return Result.failure(IllegalStateException("INVITER_CODE_INVALID"))
                }
                preferencesRepository.saveBoundInviter(
                    inviterName = decodeResult.info.inviterName,
                    inviterPhone = decodeResult.info.inviterPhone,
                    generatedGiftCode = giftCode,
                )
                Result.success(
                    InviterAppliedOutcome(
                        inviterName = decodeResult.info.inviterName,
                        inviterPhone = decodeResult.info.inviterPhone,
                        generatedGiftCode = giftCode,
                    ),
                )
            }
        }
    }

    suspend fun redeemInviteGiftBonusCode(rawGiftCode: String): Result<WalletTransactionEntity> {
        val prefs = preferencesRepository.preferencesFlow.first()
        val myPhone = prefs.registeredPhone.trim()
        if (myPhone.isEmpty()) {
            return Result.failure(IllegalStateException("NO_ACCOUNT_PHONE"))
        }
        val usedSet = dao.getUsedVerificationCodesOnce().toSet()
        val verifyResult = withContext(Dispatchers.Default) {
            InviteGiftCodeEngine.verifyGiftBonusCode(
                rawCode = rawGiftCode,
                redeemerPhone = myPhone,
                alreadyUsedCodes = usedSet,
            )
        }
        return when (verifyResult) {
            GiftBonusVerifyResult.InvalidFormat -> {
                Result.failure(IllegalArgumentException("GIFT_CODE_INVALID"))
            }
            GiftBonusVerifyResult.NotForThisAccount -> {
                Result.failure(IllegalArgumentException("GIFT_CODE_NOT_FOR_YOU"))
            }
            GiftBonusVerifyResult.SelfReferralNotAllowed -> {
                Result.failure(IllegalArgumentException("GIFT_SELF_REFERRAL"))
            }
            GiftBonusVerifyResult.AlreadyRedeemed -> {
                Result.failure(IllegalStateException("GIFT_ALREADY_CLAIMED"))
            }
            is GiftBonusVerifyResult.Valid -> {
                val tx = dao.claimInviteGiftBonusTransaction(
                    canonicalDedupeKey = verifyResult.bonus.canonicalDedupeKey,
                    inviteeName = verifyResult.bonus.inviteeName,
                    bonusCoins = InviteGiftCodeEngine.INVITE_BONUS_COINS,
                    referenceCode = buildReferenceCode("GIFT"),
                    todayKey = currentDayKey(),
                ) ?: return Result.failure(IllegalStateException("GIFT_ALREADY_CLAIMED"))
                Result.success(tx)
            }
        }
    }

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    companion object {
        const val DAILY_WITHDRAWAL_LIMIT_USD: Double = 20_000.0 // 2,500,000 ETB daily cap (above 200,000 ETB / 1M tap minimum)
    }

    suspend fun purchaseLevelWithLocalCurrency(
        targetLevel: Int,
        country: SupportedCountry,
    ): Result<WalletTransactionEntity> {
        val spec = com.example.domain.LevelCatalog.forLevel(targetLevel)
        val localPrice = spec.priceLocal(country)
        val saved = dao.purchaseLevelWithLocalCurrencyTransaction(
            targetLevel = targetLevel,
            country = country,
            referenceCode = buildReferenceCode("LV$targetLevel"),
            todayKey = currentDayKey(),
        )
        return if (saved != null) Result.success(saved)
        else Result.failure(
            IllegalStateException(
                "Insufficient ${country.currencyCode} balance. Need ${country.formatAmount(localPrice)} in Wallet."
            )
        )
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

    suspend fun setSoundEnabled(enabled: Boolean) {
        preferencesRepository.setSoundEnabled(enabled)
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

    suspend fun downloadUpdateApk(
        version: String,
        downloadUrl: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = InAppUpdateInstaller.downloadUpdateApk(
        context = appContext,
        version = version,
        downloadUrl = downloadUrl,
        onProgress = onProgress,
    )

    fun launchDownloadedUpdateInstaller(apkFilePath: String): InstallLaunchResult =
        InAppUpdateInstaller.launchApkInstaller(
            context = appContext,
            apkFilePath = apkFilePath,
        )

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
