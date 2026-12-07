package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.BirrTapConfig
import com.example.domain.LevelCatalog
import com.example.domain.SupportedCountry
import com.example.localization.LocalStrings
import com.example.notifications.GoatNotificationHelper
import com.example.ui.BirrTapRoutes
import com.example.ui.components.formatWholeNumber
import com.example.ui.theme.LocalBirrTapColors

/**
 * Bottom sheet allowing users to purchase Tap-Taps using strictly Local Currency (e.g., 500–50,000 Birr).
 * Rate: 500 Birr = 5,000 Tap-Taps (10 Tap-Taps per 1 Birr), minting GOAT Coins at 50 Taps = 1 Coin (VIP-scaled).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TapPurchaseModalSheet(
    country: SupportedCountry,
    purchaseWalletLocalBalance: Double,
    currentLevel: Int,
    currentTapProgress: Int,
    onDismiss: () -> Unit,
    onNavigateToRecharge: () -> Unit,
    onConfirmPurchase: (
        localAmount: Double,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val minLocal = country.minTapPurchaseLocal
    val maxLocal = country.maxTapPurchaseLocal
    val presets = remember(country.isoCode) { country.tapPurchasePresetsLocal }
    val allowDecimals = country.decimalPlaces > 0
    val levelSpec = remember(currentLevel) { LevelCatalog.forLevel(currentLevel) }

    var amountInput by remember(country.isoCode) {
        mutableStateOf(formatNumericInput(minLocal, country.decimalPlaces))
    }
    var errorMsg by remember(country.isoCode) { mutableStateOf<String?>(null) }

    val parsedAmount = amountInput.toDoubleOrNull() ?: 0.0
    val previewTaps = country.calculatePurchasedTaps(parsedAmount)
    val previewCoins = (((currentTapProgress.toLong() + previewTaps) / BirrTapConfig.TAPS_PER_COIN).toInt()) * levelSpec.coinsPer50Taps
    val needsMoreCash = purchaseWalletLocalBalance + 0.001 < minLocal || (parsedAmount > 0.0 && purchaseWalletLocalBalance + 0.001 < parsedAmount)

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
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = extended.gold.copy(alpha = 0.2f),
                    modifier = Modifier.size(42.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = extended.goldText,
                        modifier = Modifier.padding(9.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.buyTapTapModalTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = strings.buyTapTapLocalOnlyBadge(country.currencyCode),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = extended.emeraldText,
                    )
                }
            }

            // Rate & Range Banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = extended.gold.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = strings.buyTapTapRateSummary(
                        country.formatAmount(minLocal),
                        country.formatAmount(maxLocal),
                        country.formatAmount(minLocal),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp),
                )
            }

            // Cash Wallet Local Balance Box + Quick Recharge CTA if insufficient
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (needsMoreCash) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    1.dp,
                    if (needsMoreCash) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = extended.emeraldText,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = strings.purchaseWalletLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = country.formatAmount(purchaseWalletLocalBalance),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("tap_purchase_available_cash"),
                            )
                            Text(
                                text = strings.purchaseWalletSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (needsMoreCash) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onDismiss()
                                onNavigateToRecharge()
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extended.emerald,
                                contentColor = Color(0xFF002114),
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("tap_purchase_go_recharge"),
                        ) {
                            Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = strings.buyTapTapRechargeNowCta,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Custom Amount Input
            OutlinedTextField(
                value = amountInput,
                onValueChange = { v ->
                    if (isValidAmountInput(v, allowDecimals)) {
                        amountInput = v
                        errorMsg = null
                    }
                },
                label = { Text(strings.buyTapTapAmountLabel(country.currencyCode)) },
                supportingText = {
                    Text("Min: ${country.formatAmount(minLocal)}  •  Max: ${country.formatAmount(maxLocal)}")
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (allowDecimals) KeyboardType.Decimal else KeyboardType.Number,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tap_purchase_amount_input"),
            )

            // Quick-Fill Local Currency Presets (500, 1,000, 5,000, 10,000, 50,000 ETB)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                itemsIndexed(presets) { idx, preset ->
                    val presetTaps = country.calculatePurchasedTaps(preset)
                    val isSelected = kotlin.math.abs(parsedAmount - preset) < 0.01
                    OutlinedButton(
                        onClick = {
                            amountInput = formatNumericInput(preset, country.decimalPlaces)
                            errorMsg = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) extended.gold else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isSelected) extended.gold.copy(alpha = 0.16f) else Color.Transparent,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("tap_purchase_preset_$idx"),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = country.formatAmount(preset),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "+${formatWholeNumber(presetTaps)} Taps",
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.goldText,
                            )
                        }
                    }
                }
            }

            // Instant Reward Breakdown Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = extended.emeraldContainer,
                border = BorderStroke(1.dp, extended.emerald.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = extended.emeraldText,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.buyTapTapPreviewTapsLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Text(
                            text = "+${formatWholeNumber(previewTaps)}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = extended.emerald,
                            modifier = Modifier.testTag("tap_purchase_preview_taps"),
                        )
                    }
                    HorizontalDivider(color = extended.emerald.copy(alpha = 0.25f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.MonetizationOn,
                                contentDescription = null,
                                tint = extended.goldText,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.buyTapTapPreviewCoinsLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Text(
                            text = "+${formatWholeNumber(previewCoins.toLong())} ${strings.coinsUnit}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = extended.goldText,
                            modifier = Modifier.testTag("tap_purchase_preview_coins"),
                        )
                    }
                }
            }

            if (errorMsg != null) {
                ErrorBanner(errorMsg.orEmpty())
            }

            // Action Buttons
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
                            parsedAmount + 0.001 < minLocal -> {
                                errorMsg = strings.buyTapTapMinError(country.formatAmount(minLocal))
                            }
                            parsedAmount - 0.001 > maxLocal -> {
                                errorMsg = strings.buyTapTapMaxError(country.formatAmount(maxLocal))
                            }
                            parsedAmount > purchaseWalletLocalBalance + 0.001 -> {
                                val msg = strings.insufficientPurchaseWalletError(country.formatAmount(purchaseWalletLocalBalance))
                                errorMsg = msg
                                GoatNotificationHelper.showInstantAlertNotification(
                                    context = context,
                                    title = "GOAT • Purchase Wallet Alert",
                                    message = msg,
                                    targetRoute = BirrTapRoutes.WALLET,
                                )
                            }
                            else -> {
                                onConfirmPurchase(
                                    parsedAmount,
                                    onDismiss,
                                ) { err ->
                                    val msg = when {
                                        err.startsWith("MIN_TAP_PURCHASE:") -> strings.buyTapTapMinError(err.removePrefix("MIN_TAP_PURCHASE:"))
                                        err.startsWith("MAX_TAP_PURCHASE:") -> strings.buyTapTapMaxError(err.removePrefix("MAX_TAP_PURCHASE:"))
                                        err.startsWith("INSUFFICIENT_PURCHASE_WALLET:") || err.startsWith("INSUFFICIENT_LOCAL_BALANCE:") ->
                                            strings.insufficientPurchaseWalletError(country.formatAmount(purchaseWalletLocalBalance))
                                        else -> err
                                    }
                                    errorMsg = msg
                                    if (err.startsWith("INSUFFICIENT_PURCHASE_WALLET:") || err.startsWith("INSUFFICIENT_LOCAL_BALANCE:")) {
                                        GoatNotificationHelper.showInstantAlertNotification(
                                            context = context,
                                            title = "GOAT • Purchase Wallet Alert",
                                            message = msg,
                                            targetRoute = BirrTapRoutes.WALLET,
                                        )
                                    }
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.gold,
                        contentColor = Color(0xFF1A1200),
                    ),
                    modifier = Modifier
                        .weight(1.5f)
                        .defaultMinSize(minHeight = 50.dp)
                        .testTag("confirm_tap_purchase_button"),
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.buyTapTapConfirmCta, fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
