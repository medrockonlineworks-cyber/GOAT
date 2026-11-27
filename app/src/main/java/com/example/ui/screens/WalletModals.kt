package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.SavedPayoutAccountEntity
import com.example.data.WalletTransactionEntity
import com.example.domain.CountryRegistry
import com.example.domain.PaymentCatalog
import com.example.domain.PaymentProvider
import com.example.domain.PayoutInputType
import com.example.domain.SupportedCountry
import com.example.localization.AppLanguage
import com.example.localization.LocalStrings
import com.example.ui.components.ProviderMonogramBadge
import com.example.ui.components.formatUsd
import com.example.ui.theme.LocalBirrTapColors
import java.util.Locale
import kotlin.math.abs

internal fun isValidAmountInput(input: String, allowDecimals: Boolean): Boolean {
    if (input.length > 10) return false
    if (!allowDecimals) return input.all { it.isDigit() }
    var dotCount = 0
    for (ch in input) {
        if (ch == '.') {
            dotCount++
            if (dotCount > 1) return false
        } else if (!ch.isDigit()) {
            return false
        }
    }
    val parts = input.split('.')
    return parts.size <= 2 && (parts.size < 2 || parts[1].length <= 2)
}

internal fun formatNumericInput(value: Double, decimalPlaces: Int): String =
    if (decimalPlaces > 0) String.format(Locale.US, "%.${decimalPlaces}f", value)
    else value.toLong().toString()

internal fun formatRecordedCurrency(amount: Double, currencyCode: String): String {
    val match = CountryRegistry.countries.firstOrNull { it.currencyCode == currencyCode }
    return match?.formatAmount(amount)
        ?: String.format(Locale.US, "%,.2f %s", amount, currencyCode)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RechargeModalSheet(
    provider: PaymentProvider,
    country: SupportedCountry,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onConfirm: (localAmount: Double, senderRef: String, onError: (String) -> Unit) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val defaultPreset = country.rechargePresetsLocal.getOrElse(1) { country.minCashTransactionLocal }
    val minLocal = country.minCashTransactionLocal
    var amountInput by remember(country.isoCode) {
        mutableStateOf(formatNumericInput(defaultPreset, country.decimalPlaces))
    }
    var senderRef by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedAmount = amountInput.toDoubleOrNull() ?: 0.0
    val allowDecimals = country.decimalPlaces > 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProviderMonogramBadge(
                    shortCode = provider.shortCode,
                    brandColor = provider.brandColor,
                    size = 46.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = strings.rechargeVia(provider.localizedName(language)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${provider.processingLabel(strings)}  •  ${strings.minLocalTag(country.formatAmount(minLocal))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = amountInput,
                onValueChange = { v ->
                    if (isValidAmountInput(v, allowDecimals)) {
                        amountInput = v
                        errorMsg = null
                    }
                },
                label = { Text(strings.rechargeAmountLabel(country.currencyCode)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (allowDecimals) KeyboardType.Decimal else KeyboardType.Number,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recharge_amount_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                country.rechargePresetsLocal.forEachIndexed { idx, amt ->
                    val label = if (country.decimalPlaces > 0) {
                        "${country.currencySymbol}${formatNumericInput(amt, 0)}"
                    } else {
                        formatNumericInput(amt, 0)
                    }
                    OutlinedButton(
                        onClick = {
                            amountInput = formatNumericInput(amt, country.decimalPlaces)
                            errorMsg = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("recharge_preset_$idx"),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }

            OutlinedTextField(
                value = senderRef,
                onValueChange = { senderRef = it },
                label = { Text(strings.senderReferenceLabel) },
                placeholder = { Text(strings.senderReferencePlaceholder) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recharge_sender_input"),
            )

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
                        text = strings.availableCashLabel(country.currencyCode),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = "+${country.formatAmount(parsedAmount)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = extended.emerald,
                    )
                }
            }

            if (errorMsg != null) {
                ErrorBanner(errorMsg.orEmpty())
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 50.dp),
                ) {
                    Text(strings.cancelCta)
                }
                Button(
                    onClick = {
                        if (parsedAmount < minLocal - 0.001) {
                            errorMsg = strings.invalidRechargeAmountError(country.formatAmount(minLocal))
                        } else {
                            onConfirm(parsedAmount, senderRef.trim()) { err -> errorMsg = err }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.emerald,
                        contentColor = Color(0xFF002114),
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .defaultMinSize(minHeight = 50.dp)
                        .testTag("confirm_recharge_button"),
                ) {
                    Text(strings.confirmRechargeCta, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/**
 * Strictly withdraws from the user's tracked country's local currency wallet.
 * Users must exchange GOAT Coins -> Local Currency first before withdrawing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WithdrawModalSheet(
    provider: PaymentProvider,
    country: SupportedCountry,
    language: AppLanguage,
    walletLocalBalance: Double,
    prefillAccount: SavedPayoutAccountEntity?,
    onDismiss: () -> Unit,
    onGoToExchange: () -> Unit,
    onConfirm: (
        holderName: String,
        identifier: String,
        localAmount: Double,
        saveAccount: Boolean,
        onError: (String) -> Unit,
    ) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val minLocal = provider.minCoinsEquivalent * country.currencyPerCoin
    val allowDecimals = country.decimalPlaces > 0

    var accountHolder by remember(prefillAccount) { mutableStateOf(prefillAccount?.accountHolderName ?: "") }
    var accountIdentifier by remember(prefillAccount) { mutableStateOf(prefillAccount?.accountIdentifier ?: "") }
    var amountInput by remember(country.isoCode, walletLocalBalance) {
        mutableStateOf(
            if (walletLocalBalance >= minLocal) {
                formatNumericInput(walletLocalBalance, country.decimalPlaces)
            } else {
                formatNumericInput(minLocal, country.decimalPlaces)
            }
        )
    }
    var saveAccount by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedAmount = amountInput.toDoubleOrNull() ?: 0.0
    val previewUsd = country.localToUsd(parsedAmount)
    val needsExchangeFirst = walletLocalBalance + 0.001 < minLocal

    val identifierLabel = when (provider.inputType) {
        PayoutInputType.BANK_ACCOUNT -> strings.bankAccountLabel
        PayoutInputType.MOBILE_PHONE -> strings.phoneNumberLabel
        PayoutInputType.EMAIL -> strings.emailAddressLabel
        PayoutInputType.CRYPTO_TRC20 -> strings.walletAddressLabel
        PayoutInputType.CARD_NUMBER -> strings.cardNumberLabel
        PayoutInputType.IBAN_OR_SWIFT -> strings.ibanSwiftLabel
    }
    val identifierKeyboard = when (provider.inputType) {
        PayoutInputType.BANK_ACCOUNT, PayoutInputType.CARD_NUMBER -> KeyboardType.Number
        PayoutInputType.MOBILE_PHONE -> KeyboardType.Phone
        PayoutInputType.EMAIL -> KeyboardType.Email
        PayoutInputType.CRYPTO_TRC20, PayoutInputType.IBAN_OR_SWIFT -> KeyboardType.Ascii
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProviderMonogramBadge(
                    shortCode = provider.shortCode,
                    brandColor = provider.brandColor,
                    size = 46.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = strings.withdrawVia(provider.localizedName(language)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${provider.processingLabel(strings)}  •  ${strings.minLocalTag(country.formatAmount(minLocal))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Currency Wallet Balance Notice (No direct coin withdrawals)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (needsExchangeFirst) MaterialTheme.colorScheme.tertiaryContainer else extended.gold.copy(alpha = 0.14f),
                border = BorderStroke(
                    1.dp,
                    if (needsExchangeFirst) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else extended.gold.copy(alpha = 0.5f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.withdrawCurrencyNotice(country.currencyCode),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${strings.availableCashLabel(country.currencyCode)}: ${country.formatAmount(walletLocalBalance)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (needsExchangeFirst) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onGoToExchange,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extended.gold,
                                contentColor = Color(0xFF1A1200),
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("withdraw_sheet_go_exchange"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CurrencyExchange,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.goToExchangeCta, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = accountHolder,
                onValueChange = {
                    accountHolder = it
                    errorMessage = null
                },
                label = { Text(strings.accountHolderLabel) },
                placeholder = { Text(strings.accountHolderPlaceholder) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("withdrawal_holder_input"),
            )

            OutlinedTextField(
                value = accountIdentifier,
                onValueChange = {
                    accountIdentifier = it
                    errorMessage = null
                },
                label = { Text(identifierLabel) },
                placeholder = { Text(provider.placeholder) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = identifierKeyboard),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("withdrawal_account_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { v ->
                        if (isValidAmountInput(v, allowDecimals)) {
                            amountInput = v
                            errorMessage = null
                        }
                    },
                    label = { Text(strings.currencyToWithdrawLabel(country.currencyCode)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (allowDecimals) KeyboardType.Decimal else KeyboardType.Number,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("withdrawal_amount_input"),
                )
                OutlinedButton(
                    onClick = {
                        amountInput = formatNumericInput(walletLocalBalance, country.decimalPlaces)
                        errorMessage = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("withdrawal_max_button"),
                ) {
                    Text(strings.maxButton, fontWeight = FontWeight.Bold)
                }
            }

            // Payout Preview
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
                        text = strings.youWillReceiveLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = country.formatAmount(parsedAmount),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = extended.emerald,
                        )
                        if (country.currencyCode != "USD") {
                            Text(
                                text = "≈ ${formatUsd(previewUsd)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = saveAccount,
                    onCheckedChange = { saveAccount = it },
                    colors = CheckboxDefaults.colors(checkedColor = extended.gold),
                )
                Text(
                    text = strings.saveAccountToggle,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            if (errorMessage != null) {
                ErrorBanner(errorMessage.orEmpty())
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 50.dp),
                ) {
                    Text(strings.cancelCta)
                }
                Button(
                    onClick = {
                        when {
                            accountHolder.trim().length < 2 -> {
                                errorMessage = strings.emptyNameError
                            }
                            !PaymentCatalog.validateIdentifier(provider, accountIdentifier) -> {
                                errorMessage = when (provider.inputType) {
                                    PayoutInputType.BANK_ACCOUNT -> strings.invalidAccountError
                                    PayoutInputType.MOBILE_PHONE -> strings.invalidPhoneError
                                    PayoutInputType.EMAIL -> strings.invalidEmailError
                                    PayoutInputType.CRYPTO_TRC20 -> strings.invalidWalletError
                                    PayoutInputType.CARD_NUMBER -> strings.invalidCardError
                                    PayoutInputType.IBAN_OR_SWIFT -> strings.invalidIbanError
                                }
                            }
                            parsedAmount < minLocal - 0.001 -> {
                                errorMessage = strings.invalidCashWithdrawError(country.formatAmount(minLocal))
                            }
                            parsedAmount > walletLocalBalance + 0.001 -> {
                                errorMessage = strings.insufficientCurrencyError(country.formatAmount(walletLocalBalance))
                            }
                            else -> {
                                onConfirm(
                                    accountHolder.trim(),
                                    accountIdentifier.trim(),
                                    parsedAmount,
                                    saveAccount,
                                ) { err -> errorMessage = err }
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.gold,
                        contentColor = Color(0xFF1A1200),
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .defaultMinSize(minHeight = 50.dp)
                        .testTag("confirm_withdrawal_button"),
                ) {
                    Text(strings.confirmWithdrawalCta, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountryPickerBottomSheet(
    activeCountry: SupportedCountry,
    isAutoDetected: Boolean,
    language: AppLanguage,
    onSelectCountryOverride: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = extended.gold,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.selectCountryTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Auto-Detect Option
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isAutoDetected) extended.emeraldContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = if (isAutoDetected) 1.5.dp else 1.dp,
                    color = if (isAutoDetected) extended.emerald else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        onSelectCountryOverride(null)
                        onDismiss()
                    }
                    .testTag("country_auto_detect_option"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = extended.emerald,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.useAutoDetectCountry,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (isAutoDetected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = extended.emerald,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            CountryRegistry.countries.forEach { country ->
                val isSelected = !isAutoDetected && activeCountry.isoCode == country.isoCode
                val isCurrentActive = activeCountry.isoCode == country.isoCode
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCurrentActive) extended.gold.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        width = if (isCurrentActive) 1.5.dp else 1.dp,
                        color = if (isCurrentActive) extended.gold else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onSelectCountryOverride(country.isoCode)
                            onDismiss()
                        }
                        .testTag("country_option_${country.isoCode}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = country.flagEmoji,
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = country.localizedName(language),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${country.currencyCode}  •  1 Coin = ${country.formatRatePerCoin()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (isSelected || isCurrentActive) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = extended.gold,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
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
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}

@Composable
fun WalletReceiptDialog(
    receipt: WalletTransactionEntity,
    language: AppLanguage,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val provider = PaymentCatalog.findById(receipt.providerId)

    val subtitle = when (receipt.type) {
        "RECHARGE" -> strings.rechargeSuccessSub
        "EXCHANGE_SELL", "EXCHANGE_BUY" -> strings.exchangeSuccessSub
        "LEVEL_PURCHASE" -> strings.levelPurchasedSub
        else -> strings.withdrawalSubmittedSub
    }

    val amountSummary = buildString {
        if (receipt.localAmountDelta != 0.0) {
            val sign = if (receipt.localAmountDelta > 0) "+" else "-"
            append("$sign${formatRecordedCurrency(abs(receipt.localAmountDelta), receipt.currencyCode)}")
        }
        if (receipt.coinsDelta != 0) {
            if (isNotEmpty()) append("  /  ")
            val sign = if (receipt.coinsDelta > 0) "+" else "-"
            append("$sign${abs(receipt.coinsDelta)} ${strings.coinsUnit}")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = extended.emerald,
                modifier = Modifier.size(44.dp),
            )
        },
        title = {
            Text(
                text = strings.transactionSuccessTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                ReceiptLine(strings.referenceNumberLabel, receipt.referenceCode)
                ReceiptLine(strings.methodLabel, provider?.localizedName(language) ?: receipt.title)
                ReceiptLine(strings.recipientLabel, receipt.accountIdentifier)
                ReceiptLine(strings.amountLabel, amountSummary)
                ReceiptLine(
                    strings.statusLabel,
                    when (receipt.status) {
                        "COMPLETED" -> strings.statusCompleted
                        "PROCESSING" -> strings.statusProcessing
                        else -> strings.statusPending
                    },
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.localModeNotice,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = extended.gold,
                    contentColor = Color(0xFF1A1200),
                ),
                modifier = Modifier.testTag("receipt_done_button"),
            ) {
                Text(strings.doneCta, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
private fun ReceiptLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
