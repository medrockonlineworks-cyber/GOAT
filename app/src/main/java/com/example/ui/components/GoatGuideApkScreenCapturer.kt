package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.UserPreferences
import com.example.data.UserProfileEntity
import com.example.domain.CountryRegistry
import com.example.localization.AppLanguage
import com.example.localization.LocalStrings
import com.example.localization.stringsFor
import com.example.ui.BirrTapUiState
import com.example.ui.audio.LocalTapSoundEngine
import com.example.ui.audio.TapSoundEngine
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.TapArenaScreen
import com.example.ui.screens.TasksLevelsScreen
import com.example.ui.screens.WalletGiftBonusPanel
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.BirrTapTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

enum class GuideScreenShotKey {
    AUTH,
    TAP_ARENA,
    GAMES,
    TASKS_VIP,
    GIFT,
    WALLET,
}

/**
 * Captures real, live screenshots directly from the installed GOAT APK's Jetpack Compose screens
 * in the requested [AppLanguage] so the PDF manual embeds genuine app screens framed inside
 * realistic phone mockups.
 *
 * Strictly uses a clean sample [BirrTapUiState] with zero pending tax orders and zero leaderboard
 * screens so neither withdrawal tax nor rankings ever appear in the PDF.
 */
object GoatGuideApkScreenCapturer {

    // Crisp phone viewport: 360dp x 640dp rendered at 1.5x density = 540 x 960 px
    private const val CAPTURE_DP_W = 360f
    private const val CAPTURE_DP_H = 640f
    private const val CAPTURE_DENSITY = 1.5f
    private const val CAPTURE_PX_W = (CAPTURE_DP_W * CAPTURE_DENSITY).toInt()
    private const val CAPTURE_PX_H = (CAPTURE_DP_H * CAPTURE_DENSITY).toInt()

    suspend fun captureAllScreens(
        context: Context,
        language: AppLanguage,
        sharedSoundEngine: TapSoundEngine? = null,
    ): Map<GuideScreenShotKey, Bitmap> = withContext(Dispatchers.Main) {
        val activity = context.findActivity() ?: return@withContext emptyMap()
        val contentRoot = activity.window?.decorView?.findViewById<ViewGroup>(android.R.id.content)
            ?: return@withContext emptyMap()

        val sampleState = buildSampleUiState(language)
        val result = LinkedHashMap<GuideScreenShotKey, Bitmap>()

        val specs: List<Pair<GuideScreenShotKey, @Composable () -> Unit>> = listOf(
            GuideScreenShotKey.AUTH to {
                AuthScreen(
                    hasRegisteredAccount = false,
                    savedPhone = "",
                    activeCountryIso = "ET",
                    rememberMeEnabled = true,
                    rememberedPassword = "",
                    language = language,
                    onSelectLanguage = {},
                    onRegister = { _, _, _, _, _ -> },
                    onLogin = { _, _, _, _ -> },
                    onCheckRecoveryEligibility = { _, _ -> },
                    onIssueRecoveryPassword = { _, _ -> },
                )
            },
            GuideScreenShotKey.TAP_ARENA to {
                TapArenaScreen(
                    uiState = sampleState,
                    onTapCoin = {},
                    onToggleSound = {},
                    onPurchaseTaps = { _, _, _ -> },
                    onDismissReceipt = {},
                    onNavigateToWallet = {},
                    onNavigateToTasksLevels = {},
                    onNavigateToLeaderboard = {},
                )
            },
            GuideScreenShotKey.GAMES to {
                GamesScreen(
                    uiState = sampleState,
                    onPlaceGameBet = { _, _, _, _ -> },
                    onSettleGameBet = { _, _, _, _ -> },
                    onNavigateToWallet = {},
                )
            },
            GuideScreenShotKey.TASKS_VIP to {
                TasksLevelsScreen(
                    uiState = sampleState,
                    onClaimTask = { _, _, _, _ -> },
                    onPurchaseLevel = { _, _ -> },
                    onNavigateToWallet = {},
                    onDismissReceipt = {},
                    initialShowVipLevels = true,
                )
            },
            GuideScreenShotKey.GIFT to {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        WalletGiftBonusPanel(
                            displayName = sampleState.profile.displayName,
                            preferences = sampleState.preferences,
                            country = sampleState.activeCountry,
                            claimedGiftCount = 2,
                            currentUserRank = 0,
                            onRecordInviterCodeCopy = {},
                            onApplyInviterCode = { _, _, _ -> },
                            onRedeemGiftCode = { _, _, _ -> },
                            onShowToast = { _, _ -> },
                        )
                    }
                }
            },
            GuideScreenShotKey.WALLET to {
                WalletScreen(
                    uiState = sampleState,
                    onSelectCountryOverride = {},
                    onSubmitRecharge = { _, _, _, _, _, _, _ -> },
                    onVerifyTransactionWithCode = { _, _, _, _ -> },
                    onVerifyAnyPendingCode = { _, _, _, _ -> },
                    onApplyInviterCode = { _, _, _ -> },
                    onRecordInviterCodeCopy = {},
                    onRedeemInviteGiftCode = { _, _, _ -> },
                    onSubmitWithdrawalTaxProof = { _, _, _, _, _ -> },
                    onSaveRegisteredWithdrawalAccount = { _, _, _ -> },
                    onApproveRecharge = { _, _ -> },
                    onRejectRecharge = { _, _ -> },
                    onExchangeCoinsToCurrency = { _, _ -> },
                    onExchangeCurrencyToCoins = { _, _ -> },
                    onPurchaseTaps = { _, _, _ -> },
                    onSubmitCurrencyWithdrawal = { _, _, _, _, _, _, _ -> },
                    onDismissReceipt = {},
                    initialWalletModeName = "WITHDRAW",
                )
            },
        )

        for ((key, content) in specs) {
            val bmp = captureSingleComposable(
                activity = activity,
                contentRoot = contentRoot,
                language = language,
                sharedSoundEngine = sharedSoundEngine,
                content = content,
            )
            if (bmp != null) {
                result[key] = bmp
            }
        }
        result
    }

    private suspend fun captureSingleComposable(
        activity: Activity,
        contentRoot: ViewGroup,
        language: AppLanguage,
        sharedSoundEngine: TapSoundEngine?,
        content: @Composable () -> Unit,
    ): Bitmap? {
        // Off-screen host container: translated far outside the visible viewport so the user sees
        // zero flicker while ComposeView itself renders at full opacity (alpha = 1f).
        val host = FrameLayout(activity).apply {
            translationX = 100_000f
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        val composeView = ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val localizedStrings = stringsFor(language)
                CompositionLocalProvider(
                    LocalStrings provides localizedStrings,
                    LocalTapSoundEngine provides sharedSoundEngine,
                    LocalDensity provides Density(density = CAPTURE_DENSITY, fontScale = 1f),
                ) {
                    BirrTapTheme(
                        darkTheme = true,
                        isAmharic = language == AppLanguage.AMHARIC,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                        ) {
                            content()
                        }
                    }
                }
            }
        }

        host.addView(composeView, FrameLayout.LayoutParams(CAPTURE_PX_W, CAPTURE_PX_H))

        return try {
            contentRoot.addView(host, ViewGroup.LayoutParams(CAPTURE_PX_W, CAPTURE_PX_H))

            // Force explicit measure & layout at exact phone screenshot pixel dimensions
            val wSpec = View.MeasureSpec.makeMeasureSpec(CAPTURE_PX_W, View.MeasureSpec.EXACTLY)
            val hSpec = View.MeasureSpec.makeMeasureSpec(CAPTURE_PX_H, View.MeasureSpec.EXACTLY)
            host.measure(wSpec, hSpec)
            host.layout(0, 0, CAPTURE_PX_W, CAPTURE_PX_H)

            // Wait for two Compose frame passes so all text, vector icons & bitmaps finish drawing
            withFrameNanos {}
            delay(30L)
            host.measure(wSpec, hSpec)
            host.layout(0, 0, CAPTURE_PX_W, CAPTURE_PX_H)
            withFrameNanos {}

            val bitmap = Bitmap.createBitmap(CAPTURE_PX_W, CAPTURE_PX_H, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(android.graphics.Color.parseColor("#080E1A"))
            composeView.draw(canvas)
            bitmap
        } catch (_: Throwable) {
            null
        } finally {
            runCatching {
                composeView.disposeComposition()
                contentRoot.removeView(host)
            }
        }
    }

    private fun buildSampleUiState(language: AppLanguage): BirrTapUiState {
        val et = CountryRegistry.byIso("ET")
        val sampleProfile = UserProfileEntity(
            displayName = "Abebe Bekele",
            avatarColorLong = 0xFFF5B700L,
            totalTaps = 48_600L,
            currentTapProgress = 148,
            coinBalance = 1_250,
            walletFiatUsd = 500.0,
            purchaseWalletUsd = 50.0,
            lifetimeCoinsEarned = 2_480,
            currentLevel = 1,
            dailyTaps = 1_400,
            dailyCoinsEarned = 14,
            dailySpinsUsed = 2,
            dailyGamesPlayed = 3,
            dailyExchangesDone = 1,
            checkInStreak = 4,
        )
        val samplePrefs = UserPreferences(
            language = language,
            darkTheme = true,
            hapticsEnabled = false,
            soundEnabled = false,
            countryIso = "ET",
            registeredPhone = "0911223344",
            registeredPasswordHash = "sample_hash",
            passkeyRecoveryEnabled = true,
            rememberMeEnabled = true,
            inviterCodeCopyCount = 1,
        )
        return BirrTapUiState(
            profile = sampleProfile,
            preferences = samplePrefs,
            activeCountry = et,
            walletLocalBalance = 55_000.0,
            purchaseWalletLocalBalance = 5_000.0,
            walletTransactions = emptyList(), // Strictly empty so zero pending tax orders ever show
            isAuthenticated = true,
            isAdmin = false,
            isLoaded = true,
        )
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
