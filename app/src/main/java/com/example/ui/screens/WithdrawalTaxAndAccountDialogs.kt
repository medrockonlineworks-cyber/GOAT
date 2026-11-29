package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.auth.VerificationCodeEngine
import com.example.data.UserPreferences
import com.example.data.WalletTransactionEntity
import com.example.domain.PaymentCatalog
import com.example.domain.PaymentProvider
import com.example.domain.PayoutInputType
import com.example.localization.AppLanguage
import com.example.localization.LocalStrings
import com.example.ui.components.BankChannelDropdownSelector
import com.example.ui.components.ProviderMonogramBadge
import com.example.ui.components.ReceiptScreenshotPickerBox
import com.example.ui.theme.LocalBirrTapColors
import kotlin.math.abs

/**
 * Displays the user's registered withdrawal bank account with masked account number (e.g. `1000 *********`).
 */
@Composable
fun RegisteredWithdrawalAccountCard(
    preferences: UserPreferences,
    language: AppLanguage,
    onEditClick: () -> Unit,
    onQuickWithdrawClick: (PaymentProvider) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalBirrTapColors.current
    val provider = remember(preferences.withdrawalProviderId) {
        PaymentCatalog.findById(preferences.withdrawalProviderId)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(1.dp, extended.emerald.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("registered_withdrawal_account_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = extended.emeraldText,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (language == AppLanguage.AMHARIC) {
                            "የተመዘገበ የማውጫ ሂሳብ"
                        } else {
                            "Registered Payout Account"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                OutlinedButton(
                    onClick = onEditClick,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("edit_registered_withdrawal_account_button"),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (preferences.hasRegisteredWithdrawalAccount) "Update" else "Register",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            val isAllowedRegisteredProvider = provider != null && PaymentCatalog.isWithdrawalProviderAllowed(provider.id)
            if (preferences.hasRegisteredWithdrawalAccount && isAllowedRegisteredProvider && provider != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProviderMonogramBadge(
                        shortCode = provider.shortCode,
                        brandColor = provider.brandColor,
                        size = 44.dp,
                        providerId = provider.id,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = provider.localizedName(language),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = VerificationCodeEngine.maskAccountNumber(preferences.withdrawalAccNo),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = extended.goldText,
                            modifier = Modifier.testTag("masked_withdrawal_account_text"),
                        )
                        Text(
                            text = preferences.withdrawalAccName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = { onQuickWithdrawClick(provider) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.gold,
                        contentColor = extended.onGold,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("withdraw_to_registered_account_button"),
                ) {
                    Text(
                        text = "Withdraw to Registered Account",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            } else {
                Text(
                    text = "Register your Telebirr, CBE, Dashen Bank, or Coop payout account for instant pre-filled withdrawals.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterWithdrawalAccountModal(
    providers: List<PaymentProvider>,
    initialProviderId: String,
    initialAccNo: String,
    initialAccName: String,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (providerId: String, accountNumber: String, accountHolderName: String) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialProvider = remember(initialProviderId, providers) {
        providers.firstOrNull { it.id == initialProviderId } ?: providers.first()
    }
    var selectedProvider by remember(initialProvider) { mutableStateOf(initialProvider) }
    var accNumber by remember(initialAccNo) { mutableStateOf(initialAccNo) }
    var accHolder by remember(initialAccName) { mutableStateOf(initialAccName) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalance,
                    contentDescription = null,
                    tint = extended.goldText,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Register Withdrawal Account",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            BankChannelDropdownSelector(
                label = "Payout Bank / Channel",
                selectedProvider = selectedProvider,
                providers = providers,
                language = language,
                onSelect = {
                    selectedProvider = it
                    errorMsg = null
                },
                testTagName = "register_withdrawal_bank_dropdown",
            )

            OutlinedTextField(
                value = accHolder,
                onValueChange = {
                    accHolder = it.take(48)
                    errorMsg = null
                },
                label = { Text(strings.accountHolderLabel) },
                placeholder = { Text(strings.accountHolderPlaceholder) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("register_withdrawal_name_input"),
            )

            OutlinedTextField(
                value = accNumber,
                onValueChange = {
                    accNumber = it.take(36)
                    errorMsg = null
                },
                label = { Text("Account Number / ID") },
                placeholder = { Text(selectedProvider.placeholder) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = when (selectedProvider.inputType) {
                        PayoutInputType.BANK_ACCOUNT, PayoutInputType.CARD_NUMBER -> KeyboardType.Number
                        PayoutInputType.MOBILE_PHONE -> KeyboardType.Phone
                        PayoutInputType.EMAIL -> KeyboardType.Email
                        else -> KeyboardType.Ascii
                    },
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("register_withdrawal_accno_input"),
            )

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
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 50.dp),
                ) {
                    Text(strings.cancelCta)
                }
                Button(
                    onClick = {
                        when {
                            accHolder.trim().length < 2 -> errorMsg = strings.emptyNameError
                            !PaymentCatalog.validateIdentifier(selectedProvider, accNumber) -> {
                                errorMsg = "Enter a valid ${selectedProvider.nameEn} account identifier."
                            }
                            else -> {
                                onSave(selectedProvider.id, accNumber.trim(), accHolder.trim())
                                onDismiss()
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.gold,
                        contentColor = extended.onGold,
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .defaultMinSize(minHeight = 50.dp)
                        .testTag("save_withdrawal_account_button"),
                ) {
                    Text("Save Account", fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WithdrawalTaxSubmissionModal(
    tx: WalletTransactionEntity,
    onDismiss: () -> Unit,
    onSubmitTax: (
        txId: Int,
        taxRef: String,
        taxScreenshotBase64: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var taxRef by remember(tx.id) { mutableStateOf("") }
    var taxScreenshot by remember(tx.id) { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Gavel,
                    contentDescription = null,
                    tint = extended.goldText,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Submit Withdrawal Tax Verification",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "${tx.referenceCode} • ${formatRecordedCurrency(abs(tx.localAmountDelta), tx.currencyCode)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = taxRef,
                onValueChange = {
                    taxRef = it.take(42)
                    errorMsg = null
                },
                label = { Text("Tax Payment Reference / TXID") },
                placeholder = { Text("e.g., TAX260192837") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("withdrawal_tax_ref_input"),
            )

            ReceiptScreenshotPickerBox(
                title = "Tax Payment Receipt Screenshot",
                screenshotBase64 = taxScreenshot,
                onScreenshotChanged = {
                    taxScreenshot = it
                    errorMsg = null
                },
                testTagName = "withdrawal_tax_screenshot_upload",
            )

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
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 50.dp),
                ) {
                    Text(strings.cancelCta)
                }
                Button(
                    onClick = {
                        when {
                            !PaymentCatalog.validateTransactionReference(taxRef) -> {
                                errorMsg = strings.invalidTransactionRefError
                            }
                            taxScreenshot.isBlank() -> {
                                errorMsg = "Please upload your compressed tax payment receipt screenshot."
                            }
                            else -> {
                                onSubmitTax(
                                    tx.id,
                                    taxRef.trim(),
                                    taxScreenshot,
                                    { onDismiss() },
                                    { err -> errorMsg = err },
                                )
                            }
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
                        .testTag("submit_withdrawal_tax_button"),
                ) {
                    Text("Submit Tax Proof", fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
