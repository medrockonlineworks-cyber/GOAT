package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Outbox
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SavedPayoutAccountEntity
import com.example.data.WalletTransactionEntity
import com.example.domain.PaymentCatalog
import com.example.domain.PaymentCategory
import com.example.domain.PaymentProvider
import com.example.domain.SupportedCountry
import com.example.localization.AppLanguage
import com.example.localization.LocalStrings
import com.example.ui.BirrTapUiState
import com.example.ui.components.ProviderMonogramBadge
import com.example.ui.components.formatUsd
import com.example.ui.components.formatWholeNumber
import com.example.ui.theme.LocalBirrTapColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private enum class WalletMode {
    RECHARGE,
    EXCHANGE,
    WITHDRAW,
}

@Composable
fun WalletScreen(
    uiState: BirrTapUiState,
    onSelectCountryOverride: (String?) -> Unit,
    onSubmitRecharge: (provider: PaymentProvider, localAmount: Double, senderRef: String, onError: (String) -> Unit) -> Unit,
    onExchangeCoinsToCurrency: (coins: Int, onError: (String) -> Unit) -> Unit,
    onExchangeCurrencyToCoins: (localAmount: Double, onError: (String) -> Unit) -> Unit,
    onSubmitCurrencyWithdrawal: (
        provider: PaymentProvider,
        holderName: String,
        identifier: String,
        localAmount: Double,
        saveAccount: Boolean,
        onError: (String) -> Unit,
    ) -> Unit,
    onDismissReceipt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val language = uiState.preferences.language
    val country = uiState.activeCountry
    val isAutoCountry = uiState.preferences.isAutoDetectedCountry

    var walletMode by remember { mutableStateOf(WalletMode.RECHARGE) }
    var selectedCategory by remember { mutableStateOf(PaymentCategory.LOCAL_COUNTRY) }
    var showHistoryView by remember { mutableStateOf(false) }
    var showCountryPicker by remember { mutableStateOf(false) }

    var activeWithdrawProvider by remember { mutableStateOf<PaymentProvider?>(null) }
    var prefillAccount by remember { mutableStateOf<SavedPayoutAccountEntity?>(null) }
    var activeRechargeProvider by remember { mutableStateOf<PaymentProvider?>(null) }

    val providers = remember(selectedCategory, country.isoCode) {
        when (selectedCategory) {
            PaymentCategory.LOCAL_COUNTRY -> PaymentCatalog.localProvidersForCountry(country.isoCode)
            PaymentCategory.UNIVERSAL_GLOBAL -> PaymentCatalog.universalProviders
        }
    }

    val coinBalance = uiState.profile.coinBalance
    val walletLocalCash = uiState.walletLocalBalance

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Dual-Balance GOAT Wallet Hero Banner + Active Country Tracker Pill
            item(key = "wallet_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .height(216.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ethiopia_banner),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xF00A1014),
                                        Color(0xCC0A1014),
                                        Color(0x880A1014),
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Top Row: Wallet Title + History Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = extended.gold,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.walletTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0x33FFFFFF),
                                border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { showHistoryView = !showHistoryView }
                                    .testTag("toggle_history_button"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = if (showHistoryView) Icons.Rounded.AccountBalanceWallet else Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = extended.gold,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (showHistoryView) {
                                            strings.backToWalletCta
                                        } else {
                                            "${strings.viewHistoryCta} (${uiState.walletTransactions.size})"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                }
                            }
                        }

                        // Active Tracked Country & Currency Selector Pill
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0x40000000),
                            border = BorderStroke(1.dp, extended.emerald.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { showCountryPicker = true }
                                .testTag("wallet_country_selector"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "${country.flagEmoji} ${country.localizedName(language)} • ${country.currencyCode}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = extended.emerald.copy(alpha = 0.25f),
                                ) {
                                    Text(
                                        text = if (isAutoCountry) strings.countryAutoDetectedTag else strings.countrySelectedTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF7AF2C0),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = strings.selectCountryTitle,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        // Dual Balances: Local Currency Cash Wallet + GOAT Coin Balance
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0x45000000),
                                border = BorderStroke(1.dp, extended.emerald.copy(alpha = 0.5f)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = strings.availableCashLabel(country.currencyCode),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFB7D6C9),
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = country.formatAmount(walletLocalCash),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF7AF2C0),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("wallet_local_balance_text"),
                                    )
                                    Text(
                                        text = if (country.currencyCode == "USD") {
                                            "1 Coin = ${country.formatRatePerCoin()}"
                                        } else {
                                            formatUsd(uiState.profile.walletFiatUsd)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFCFD8DC),
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0x45000000),
                                border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.5f)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = strings.availableCoinsLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFF3E2B3),
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${formatWholeNumber(coinBalance.toLong())} ${strings.coinsUnit}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = extended.gold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("wallet_coin_balance_text"),
                                    )
                                    Text(
                                        text = "≈ ${country.formatAmount(coinBalance * country.currencyPerCoin)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFCFD8DC),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showHistoryView) {
                item(key = "history_header") {
                    Text(
                        text = strings.walletHistoryTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                if (uiState.walletTransactions.isEmpty()) {
                    item(key = "empty_history") {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    tint = extended.gold,
                                    modifier = Modifier.size(44.dp),
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = strings.noHistoryYet,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = strings.noHistorySub,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.walletTransactions, key = { "tx_${it.id}" }) { tx ->
                        WalletTransactionRowCard(tx = tx, language = language)
                    }
                }
            } else {
                // 3-Mode Primary Wallet Bar: Recharge | Exchange | Withdraw
                item(key = "wallet_mode_tabs") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            WalletModeTab(
                                label = strings.walletTabRecharge,
                                icon = Icons.Rounded.AddCard,
                                selected = walletMode == WalletMode.RECHARGE,
                                onClick = { walletMode = WalletMode.RECHARGE },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wallet_mode_recharge"),
                            )
                            WalletModeTab(
                                label = strings.walletTabExchange,
                                icon = Icons.Rounded.CurrencyExchange,
                                selected = walletMode == WalletMode.EXCHANGE,
                                onClick = { walletMode = WalletMode.EXCHANGE },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wallet_mode_exchange"),
                            )
                            WalletModeTab(
                                label = strings.walletTabWithdraw,
                                icon = Icons.Rounded.Outbox,
                                selected = walletMode == WalletMode.WITHDRAW,
                                onClick = { walletMode = WalletMode.WITHDRAW },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wallet_mode_withdraw"),
                            )
                        }
                    }
                }

                when (walletMode) {
                    WalletMode.EXCHANGE -> {
                        item(key = "exchange_panel") {
                            PlatformCoinExchangePanel(
                                country = country,
                                coinBalance = coinBalance,
                                walletLocalBalance = walletLocalCash,
                                onSellCoins = onExchangeCoinsToCurrency,
                                onBuyCoins = onExchangeCurrencyToCoins,
                            )
                        }
                    }

                    WalletMode.RECHARGE, WalletMode.WITHDRAW -> {
                        val isWithdraw = walletMode == WalletMode.WITHDRAW

                        // Mandatory Exchange Policy Info Banner + 1-Tap Switch to Exchange
                        item(key = "exchange_policy_banner") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = extended.gold.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapHoriz,
                                            contentDescription = null,
                                            tint = extended.gold,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (isWithdraw) {
                                                strings.withdrawMustExchangeBanner(country.currencyCode)
                                            } else {
                                                strings.rechargeMustExchangeBanner(country.currencyCode)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { walletMode = WalletMode.EXCHANGE },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, extended.gold),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 44.dp)
                                            .testTag("banner_go_exchange_button"),
                                    ) {
                                        Text(
                                            text = strings.goToExchangeCta,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = extended.gold,
                                        )
                                    }
                                }
                            }
                        }

                        // Saved Accounts Strip in Withdraw Mode
                        if (isWithdraw && uiState.savedAccounts.isNotEmpty()) {
                            item(key = "saved_accounts_section") {
                                SavedAccountsCarousel(
                                    savedAccounts = uiState.savedAccounts,
                                    language = language,
                                    onSelect = { saved, provider ->
                                        prefillAccount = saved
                                        activeWithdrawProvider = provider
                                    },
                                )
                            }
                        }

                        // Sub-selector: Tracked Country Local Banks | Universal Global Methods
                        item(key = "provider_category_selector") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    CategoryPillButton(
                                        label = "${country.flagEmoji} ${strings.localCountryMethodsTab(country.localizedName(language))}",
                                        icon = Icons.Rounded.AccountBalance,
                                        selected = selectedCategory == PaymentCategory.LOCAL_COUNTRY,
                                        onClick = { selectedCategory = PaymentCategory.LOCAL_COUNTRY },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tab_local_country_banks"),
                                    )
                                    CategoryPillButton(
                                        label = strings.universalMethodsTab,
                                        icon = Icons.Rounded.Public,
                                        selected = selectedCategory == PaymentCategory.UNIVERSAL_GLOBAL,
                                        onClick = { selectedCategory = PaymentCategory.UNIVERSAL_GLOBAL },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tab_universal_global"),
                                    )
                                }
                            }
                        }

                        item(key = "provider_section_title") {
                            Text(
                                text = if (isWithdraw) {
                                    strings.selectWithdrawMethodTitle(country.currencyCode)
                                } else {
                                    strings.selectRechargeMethodTitle(country.currencyCode)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }

                        items(providers, key = { "${walletMode.name}_${country.isoCode}_${it.id}" }) { provider ->
                            WalletProviderCard(
                                provider = provider,
                                country = country,
                                isRecharge = !isWithdraw,
                                language = language,
                                onClick = {
                                    if (isWithdraw) {
                                        prefillAccount = uiState.savedAccounts.firstOrNull { it.providerId == provider.id }
                                        activeWithdrawProvider = provider
                                    } else {
                                        activeRechargeProvider = provider
                                    }
                                },
                            )
                        }
                    }
                }
            }

            item(key = "wallet_bottom_spacer") {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showCountryPicker) {
        CountryPickerBottomSheet(
            activeCountry = country,
            isAutoDetected = isAutoCountry,
            language = language,
            onSelectCountryOverride = onSelectCountryOverride,
            onDismiss = { showCountryPicker = false },
        )
    }

    activeRechargeProvider?.let { provider ->
        RechargeModalSheet(
            provider = provider,
            country = country,
            language = language,
            onDismiss = { activeRechargeProvider = null },
            onConfirm = { localAmount, senderRef, onError ->
                onSubmitRecharge(provider, localAmount, senderRef, onError)
                activeRechargeProvider = null
            },
        )
    }

    activeWithdrawProvider?.let { provider ->
        WithdrawModalSheet(
            provider = provider,
            country = country,
            language = language,
            walletLocalBalance = walletLocalCash,
            prefillAccount = prefillAccount,
            onDismiss = {
                activeWithdrawProvider = null
                prefillAccount = null
            },
            onGoToExchange = {
                activeWithdrawProvider = null
                prefillAccount = null
                walletMode = WalletMode.EXCHANGE
            },
            onConfirm = { holderName, identifier, localAmount, saveAccount, onError ->
                onSubmitCurrencyWithdrawal(provider, holderName, identifier, localAmount, saveAccount, onError)
                activeWithdrawProvider = null
                prefillAccount = null
            },
        )
    }

    uiState.latestTransactionReceipt?.let { receipt ->
        WalletReceiptDialog(
            receipt = receipt,
            language = language,
            onDismiss = onDismissReceipt,
        )
    }
}

@Composable
private fun PlatformCoinExchangePanel(
    country: SupportedCountry,
    coinBalance: Int,
    walletLocalBalance: Double,
    onSellCoins: (Int, (String) -> Unit) -> Unit,
    onBuyCoins: (Double, (String) -> Unit) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current

    var sellingCoins by remember { mutableStateOf(true) }
    var amountInput by remember(country.isoCode) { mutableStateOf("") }
    var errorMsg by remember(country.isoCode) { mutableStateOf<String?>(null) }

    val allowDecimals = !sellingCoins && country.decimalPlaces > 0
    val numericDouble = amountInput.toDoubleOrNull() ?: 0.0
    val numericInt = amountInput.toIntOrNull() ?: 0

    val previewOutputText = if (sellingCoins) {
        val localOut = numericInt * country.currencyPerCoin
        country.formatAmount(localOut)
    } else {
        val coinsOut = ((numericDouble + 1e-6) / country.currencyPerCoin).toInt()
        "$coinsOut ${strings.coinsUnit}"
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.exchangeTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = strings.exchangeSubtitle(country.currencyCode),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.CurrencyExchange,
                    contentDescription = null,
                    tint = extended.gold,
                    modifier = Modifier.size(30.dp),
                )
            }

            // Direction Toggle Pills: Coins -> Currency | Currency -> Coins
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (sellingCoins) extended.gold else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (sellingCoins) extended.gold else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            sellingCoins = true
                            amountInput = ""
                            errorMsg = null
                        }
                        .testTag("exchange_sell_coins_tab"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = strings.sellCoinsMode(country.currencyCode),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (sellingCoins) Color(0xFF1A1200) else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (!sellingCoins) extended.emerald else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (!sellingCoins) extended.emerald else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            sellingCoins = false
                            amountInput = ""
                            errorMsg = null
                        }
                        .testTag("exchange_buy_coins_tab"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = strings.buyCoinsMode(country.currencyCode),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (!sellingCoins) Color(0xFF002114) else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Live Rate Pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = extended.emerald,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.exchangeRateLabel(country.formatRatePerCoin()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Amount Field
            val availableHint = if (sellingCoins) {
                "$coinBalance ${strings.coinsUnit}"
            } else {
                country.formatAmount(walletLocalBalance)
            }
            OutlinedTextField(
                value = amountInput,
                onValueChange = { value ->
                    if (isValidAmountInput(value, allowDecimals)) {
                        amountInput = value
                        errorMsg = null
                    }
                },
                label = { Text("${strings.amountToConvertLabel} ($availableHint)") },
                placeholder = {
                    Text(
                        if (sellingCoins) "10"
                        else formatNumericInput(country.currencyPerCoin * 10, country.decimalPlaces)
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (allowDecimals) KeyboardType.Decimal else KeyboardType.Number,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exchange_amount_input"),
            )

            // Quick Percentage Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val presets: List<Pair<String, String>> = if (sellingCoins) {
                    listOf(
                        (coinBalance / 4).coerceAtLeast(1).toString() to "25%",
                        (coinBalance / 2).coerceAtLeast(1).toString() to "50%",
                        coinBalance.coerceAtLeast(1).toString() to strings.maxButton,
                    )
                } else {
                    val maxBuyableCoins = ((walletLocalBalance + 1e-6) / country.currencyPerCoin).toInt()
                    val qCoins = (maxBuyableCoins / 4).coerceAtLeast(1)
                    val hCoins = (maxBuyableCoins / 2).coerceAtLeast(1)
                    val mCoins = maxBuyableCoins.coerceAtLeast(1)
                    listOf(
                        formatNumericInput(qCoins * country.currencyPerCoin, country.decimalPlaces) to "25%",
                        formatNumericInput(hCoins * country.currencyPerCoin, country.decimalPlaces) to "50%",
                        formatNumericInput(mCoins * country.currencyPerCoin, country.decimalPlaces) to strings.maxButton,
                    )
                }
                presets.forEachIndexed { idx, (amtStr, label) ->
                    OutlinedButton(
                        onClick = {
                            amountInput = amtStr
                            errorMsg = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("exchange_preset_$idx"),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Receive Preview Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = extended.emeraldContainer,
                border = BorderStroke(1.dp, extended.emerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.youReceivePreviewLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = previewOutputText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = extended.emerald,
                    )
                }
            }

            if (errorMsg != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = errorMsg.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (sellingCoins) {
                        when {
                            numericInt <= 0 -> errorMsg = strings.invalidCoinsAmountError(1)
                            numericInt > coinBalance -> errorMsg = strings.insufficientCoinsError(coinBalance)
                            else -> {
                                onSellCoins(numericInt) { err -> errorMsg = err }
                                amountInput = ""
                            }
                        }
                    } else {
                        when {
                            numericDouble < country.currencyPerCoin - 0.0001 -> {
                                errorMsg = strings.minOneCoinError(country.formatRatePerCoin())
                            }
                            numericDouble > walletLocalBalance + 0.001 -> {
                                errorMsg = strings.insufficientCurrencyError(country.formatAmount(walletLocalBalance))
                            }
                            else -> {
                                onBuyCoins(numericDouble) { err -> errorMsg = err }
                                amountInput = ""
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = extended.gold,
                    contentColor = Color(0xFF1A1200),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("execute_exchange_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CurrencyExchange,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.executeExchangeCta,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun SavedAccountsCarousel(
    savedAccounts: List<SavedPayoutAccountEntity>,
    language: AppLanguage,
    onSelect: (SavedPayoutAccountEntity, PaymentProvider) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Bookmark,
                contentDescription = null,
                tint = extended.gold,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = strings.savedAccountsTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(savedAccounts, key = { "saved_${it.id}" }) { saved ->
                val provider = PaymentCatalog.findById(saved.providerId)
                if (provider != null) {
                    Card(
                        onClick = { onSelect(saved, provider) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                        border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ProviderMonogramBadge(
                                shortCode = provider.shortCode,
                                brandColor = provider.brandColor,
                                size = 36.dp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = provider.localizedName(language),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = saved.accountIdentifier,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletModeTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalBirrTapColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) extended.gold else Color.Transparent,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color(0xFF1A1200) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color(0xFF1A1200) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CategoryPillButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalBirrTapColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) extended.emerald else Color.Transparent,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color(0xFF002114) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color(0xFF002114) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WalletProviderCard(
    provider: PaymentProvider,
    country: SupportedCountry,
    isRecharge: Boolean,
    language: AppLanguage,
    onClick: () -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val minLocalAmount = if (isRecharge) {
        country.minCashTransactionLocal
    } else {
        provider.minCoinsEquivalent * country.currencyPerCoin
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("provider_${if (isRecharge) "recharge" else "withdraw"}_${provider.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProviderMonogramBadge(
                shortCode = provider.shortCode,
                brandColor = provider.brandColor,
                size = 46.dp,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = provider.localizedName(language),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = extended.emerald,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = provider.processingLabel(strings),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.emerald,
                        )
                    }
                    Text(
                        text = "•  ${strings.minLocalTag(country.formatAmount(minLocalAmount))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun WalletTransactionRowCard(
    tx: WalletTransactionEntity,
    language: AppLanguage,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val provider = PaymentCatalog.findById(tx.providerId)
    val typeLabel = when (tx.type) {
        "RECHARGE" -> strings.txTypeRecharge
        "EXCHANGE_SELL" -> strings.txTypeExchangeSell
        "EXCHANGE_BUY" -> strings.txTypeExchangeBuy
        "WITHDRAWAL" -> strings.txTypeWithdrawal
        "LEVEL_PURCHASE" -> strings.txTypeLevelPurchase
        "GAME_REWARD" -> strings.txTypeGameReward
        "GAME_LOSS" -> strings.txTypeGameLoss
        "GAME_BET" -> strings.txTypeGameBet
        "TASK_REWARD" -> strings.txTypeTaskReward
        else -> tx.type
    }
    val badgeColor = when (tx.type) {
        "RECHARGE", "GAME_REWARD", "TASK_REWARD" -> extended.emerald
        "EXCHANGE_SELL", "EXCHANGE_BUY", "GAME_BET" -> extended.gold
        "LEVEL_PURCHASE" -> Color(0xFF9C27B0)
        "GAME_LOSS" -> extended.crimson
        else -> provider?.brandColor ?: extended.crimson
    }
    val shortCode = provider?.shortCode ?: when (tx.type) {
        "EXCHANGE_SELL", "EXCHANGE_BUY" -> "FX"
        "LEVEL_PURCHASE" -> "VIP"
        "GAME_REWARD" -> "WIN"
        "GAME_LOSS" -> "LS"
        "GAME_BET" -> "BET"
        "TASK_REWARD" -> "TSK"
        else -> "PAY"
    }
    val formattedDate = remember(tx.createdAt) {
        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(tx.createdAt))
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProviderMonogramBadge(
                shortCode = shortCode,
                brandColor = badgeColor,
                size = 42.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = typeLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${provider?.localizedName(language) ?: tx.title} • ${tx.accountIdentifier}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${tx.referenceCode} • $formattedDate",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                if (tx.localAmountDelta != 0.0) {
                    val sign = if (tx.localAmountDelta > 0) "+" else "-"
                    Text(
                        text = "$sign${formatRecordedCurrency(abs(tx.localAmountDelta), tx.currencyCode)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (tx.localAmountDelta > 0) extended.emerald else extended.crimson,
                    )
                }
                if (tx.coinsDelta != 0) {
                    val sign = if (tx.coinsDelta > 0) "+" else "-"
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = null,
                            tint = extended.gold,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "$sign${abs(tx.coinsDelta)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (tx.coinsDelta > 0) extended.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
