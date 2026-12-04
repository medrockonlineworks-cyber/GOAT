package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Outbox
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.auth.InviteGiftCodeEngine
import com.example.data.InviterAppliedOutcome
import com.example.data.UserPreferences
import com.example.data.WalletTransactionEntity
import com.example.domain.BirrTapConfig
import com.example.domain.SupportedCountry
import com.example.ui.components.formatWholeNumber
import com.example.ui.theme.LocalBirrTapColors

private fun launchTextShareSheet(
    context: Context,
    subject: String,
    message: String,
) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, message)
    }
    val chooser = Intent.createChooser(sendIntent, subject).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}

@Composable
private fun SingleTopicRuleCard(
    headerTitle: String,
    ruleIcon: ImageVector,
    accentColor: Color,
    ruleTitle: String,
    ruleDetail: String,
    testTagName: String,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTagName),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Gavel,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = ruleIcon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ruleTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = ruleDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Recharge tab ONLY: Official Minimum Recharge Rule.
 */
@Composable
fun RechargeRuleCard(
    country: SupportedCountry,
    modifier: Modifier = Modifier,
) {
    val extended = LocalBirrTapColors.current
    val minRechargeFormatted = country.formatAmount(country.minRechargeLocal)
    SingleTopicRuleCard(
        headerTitle = "Recharge Rule",
        ruleIcon = Icons.Rounded.AccountBalanceWallet,
        accentColor = extended.emeraldText,
        ruleTitle = "Minimum Recharge: $minRechargeFormatted",
        ruleDetail = "Minimum deposit is $minRechargeFormatted (${BirrTapConfig.MIN_RECHARGE_COINS_EQUIV} GOAT Coins value) via CBE. Contact Customer Service on Telegram for the deposit account, upload your FT Code & receipt, and approve offline with your Admin Code.",
        testTagName = "wallet_recharge_rule_card",
        modifier = modifier,
    )
}

/**
 * Exchange tab ONLY: Official Coin-to-Currency & Tap-Tap Exchange Rule.
 */
@Composable
fun ExchangeRuleCard(
    country: SupportedCountry,
    modifier: Modifier = Modifier,
) {
    val extended = LocalBirrTapColors.current
    SingleTopicRuleCard(
        headerTitle = "Exchange Rule",
        ruleIcon = Icons.Rounded.CurrencyExchange,
        accentColor = extended.goldText,
        ruleTitle = "Rate: 1 GOAT Coin = ${country.formatRatePerCoin()} • ${BirrTapConfig.TAPS_PER_COIN} Taps = 1 Coin",
        ruleDetail = "Exchange GOAT Coins into ${country.currencyCode} before withdrawing, or swap recharged ${country.currencyCode} into GOAT Coins and Tap-Tap Boosts (${country.formatAmount(country.minTapPurchaseLocal)}–${country.formatAmount(country.maxTapPurchaseLocal)}). All swaps are instant with zero fee.",
        testTagName = "wallet_exchange_rule_card",
        modifier = modifier,
    )
}

/**
 * Withdraw tab ONLY: Official Minimum Withdrawal Rule.
 */
@Composable
fun WithdrawalRuleCard(
    country: SupportedCountry,
    modifier: Modifier = Modifier,
) {
    val extended = LocalBirrTapColors.current
    val minWithdrawFormatted = country.formatAmount(country.minWithdrawalLocal)
    SingleTopicRuleCard(
        headerTitle = "Withdrawal Rule",
        ruleIcon = Icons.Rounded.Outbox,
        accentColor = extended.goldText,
        ruleTitle = "Minimum Withdrawal: $minWithdrawFormatted",
        ruleDetail = "Minimum payout is $minWithdrawFormatted (${formatWholeNumber(BirrTapConfig.MIN_WITHDRAWAL_COINS.toLong())} GOAT Coins / ${formatWholeNumber(BirrTapConfig.MIN_WITHDRAWAL_TAPS)} Taps). Exchange coins to ${country.currencyCode} first, withdraw via Telebirr, CBE, Dashen Bank, or Coop, and approve offline with your Admin Code.",
        testTagName = "wallet_withdrawal_rule_card",
        modifier = modifier,
    )
}

/**
 * Gift tab ONLY: Official Invitation & 5-Coin Gift Bonus Rule.
 */
@Composable
fun GiftInvitationRuleCard(
    modifier: Modifier = Modifier,
) {
    val extended = LocalBirrTapColors.current
    SingleTopicRuleCard(
        headerTitle = "Invitation & Gift Bonus Rule",
        ruleIcon = Icons.Rounded.CardGiftcard,
        accentColor = extended.goldText,
        ruleTitle = "Invitation Bonus: +${InviteGiftCodeEngine.INVITE_BONUS_COINS} GOAT Coins (One Time)",
        ruleDetail = "Share your APK download link & Inviter Code. When your invited friend enters your code in Gift & Bonus, GOAT shows your Name & Phone and creates a unique Gift Code for you. Your friend sends that Gift Code back via Telegram or social media — redeem it below to earn +${InviteGiftCodeEngine.INVITE_BONUS_COINS} GOAT Coins once per invited friend.",
        testTagName = "wallet_gift_rule_card",
        modifier = modifier,
    )
}

/**
 * Full Gift & Bonus / Invitation Panel inside Wallet:
 * 1. Official GOAT Rules (Min Recharge, Min Withdrawal, Invitation Bonus Rule)
 * 2. Share Your APK Download Link + Personal Inviter Code (encodes your Name & Phone)
 * 3. Enter Inviter Code (Invited Friend) -> reveals Inviter Name & Phone + generates Gift Code to send back
 * 4. Redeem Gift / Bonus Box (Inviter) -> enter received Gift Code from Telegram/Social Media -> +5 GOAT Coins (1 time)
 */
@Composable
fun WalletGiftBonusPanel(
    displayName: String,
    preferences: UserPreferences,
    country: SupportedCountry,
    claimedGiftCount: Int,
    onApplyInviterCode: (
        rawInviterCode: String,
        onSuccess: (InviterAppliedOutcome) -> Unit,
        onError: (String) -> Unit,
    ) -> Unit,
    onRedeemGiftCode: (
        rawGiftCode: String,
        onSuccess: (WalletTransactionEntity) -> Unit,
        onError: (String) -> Unit,
    ) -> Unit,
    onShowToast: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val extended = LocalBirrTapColors.current

    val myInviterCode = remember(displayName, preferences.registeredPhone) {
        InviteGiftCodeEngine.generateInviterCode(
            inviterName = displayName,
            inviterPhone = preferences.registeredPhone,
        )
    }

    var inviterCodeInput by remember { mutableStateOf("") }
    var inviterCodeError by remember { mutableStateOf<String?>(null) }
    var isApplyingInviter by remember { mutableStateOf(false) }

    var giftCodeInput by remember { mutableStateOf("") }
    var giftCodeError by remember { mutableStateOf<String?>(null) }
    var giftSuccessMsg by remember { mutableStateOf<String?>(null) }
    var isRedeemingGift by remember { mutableStateOf(false) }

    fun mapInviterError(code: String): String = when (code) {
        "NO_ACCOUNT_PHONE" -> "Please sign in with a registered phone number first."
        "ALREADY_BOUND_INVITER" -> "You already linked an inviter on this account."
        "SELF_INVITE_NOT_ALLOWED" -> "You cannot enter your own Inviter Code."
        else -> "Invalid Inviter Code. Paste the full GOAT-INV-... code from your friend."
    }

    fun mapGiftError(code: String): String = when (code) {
        "NO_ACCOUNT_PHONE" -> "Please sign in with a registered phone number first."
        "GIFT_CODE_NOT_FOR_YOU" -> "This Gift Code was generated for a different inviter's phone number."
        "GIFT_SELF_REFERRAL" -> "Self-referral gift codes cannot be redeemed."
        "GIFT_ALREADY_CLAIMED" -> "You already claimed the one-time +5 GOAT Coins bonus for this invited user."
        else -> "Invalid Gift Bonus Code. Paste the full GOAT-GIFT-... code sent by your invited friend."
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Gift & Invitation Rule Card (Gift tab only)
        GiftInvitationRuleCard()

        // 2. Share Invite Link (Download APK) & Personal Inviter Code Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            border = BorderStroke(1.5.dp, extended.gold.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("invite_share_card"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = extended.goldText,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Invite Friends & Share APK Link",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Your Name & Phone are encoded inside your Inviter Code",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = extended.emeraldContainer,
                    ) {
                        Text(
                            text = "+${InviteGiftCodeEngine.INVITE_BONUS_COINS} Coins",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = extended.emeraldText,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }

                if (myInviterCode.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "YOUR PERSONAL INVITER CODE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = extended.goldText,
                            )
                            Text(
                                text = myInviterCode,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("my_inviter_code_text"),
                            )
                            Text(
                                text = "Encoded: $displayName • ${preferences.registeredPhone}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Official GOAT APK Download • Included when you share",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = extended.emeraldText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(myInviterCode))
                                onShowToast("Inviter Code copied!", true)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, extended.gold),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("copy_my_inviter_code_button"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Code", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                val msg = InviteGiftCodeEngine.buildInviteShareMessage(
                                    inviterName = displayName,
                                    inviterCode = myInviterCode,
                                )
                                launchTextShareSheet(
                                    context = context,
                                    subject = "Download GOAT APK & Use My Invite Code",
                                    message = msg,
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extended.gold,
                                contentColor = extended.onGold,
                            ),
                            modifier = Modifier
                                .weight(1.35f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("share_invite_apk_link_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share APK & Code", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                } else {
                    Text(
                        text = "Register and sign in with your phone number to generate your personal Inviter Code and APK share link.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 3. Invited User Section: Enter Inviter Code -> Show Inviter Name & Phone + Generate Gift Code
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            border = BorderStroke(1.dp, extended.emerald.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("enter_inviter_code_card"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = extended.emeraldText,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Invited by Someone? Send Them a Gift",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Enter their Inviter Code to see their Name & Phone and generate their Gift Code.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (preferences.hasBoundInviter) {
                    // Show Decoded Inviter Info + Generated Gift Code to share back
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = extended.emeraldContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, extended.emerald),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bound_inviter_info_box"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "INVITER VERIFIED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = extended.emeraldText,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = extended.goldText, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Inviter Name: ${preferences.boundInviterName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("decoded_inviter_name_text"),
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Phone, contentDescription = null, tint = extended.goldText, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Inviter Phone: ${preferences.boundInviterPhone}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("decoded_inviter_phone_text"),
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Text(
                                text = "GENERATED GIFT CODE FOR YOUR INVITER",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = extended.goldText,
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = preferences.generatedGiftCodeForInviter,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = extended.emeraldText,
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .testTag("generated_gift_code_output"),
                                )
                            }
                            Text(
                                text = "Share this Gift Code back to ${preferences.boundInviterName} via Telegram or any social media so they can claim +${InviteGiftCodeEngine.INVITE_BONUS_COINS} GOAT Coins!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(preferences.generatedGiftCodeForInviter))
                                        onShowToast("Gift Code copied! Send it to ${preferences.boundInviterName}.", true)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("copy_generated_gift_code_button"),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy", fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {
                                        val shareText = InviteGiftCodeEngine.buildGiftCodeShareMessage(
                                            inviterName = preferences.boundInviterName,
                                            inviteeName = displayName,
                                            giftCode = preferences.generatedGiftCodeForInviter,
                                        )
                                        launchTextShareSheet(
                                            context = context,
                                            subject = "Your GOAT +5 Coins Gift Bonus Code",
                                            message = shareText,
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = extended.emerald,
                                        contentColor = Color(0xFF002114),
                                    ),
                                    modifier = Modifier
                                        .weight(1.45f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("share_generated_gift_code_button"),
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Send to Inviter", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = inviterCodeInput,
                        onValueChange = {
                            inviterCodeInput = it.take(120)
                            inviterCodeError = null
                        },
                        label = { Text("Paste Inviter Code (GOAT-INV-...)") },
                        placeholder = { Text("GOAT-INV-...") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inviter_code_input"),
                    )

                    if (inviterCodeError != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = inviterCodeError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (isApplyingInviter) return@Button
                            inviterCodeError = null
                            isApplyingInviter = true
                            onApplyInviterCode(
                                inviterCodeInput,
                                { outcome ->
                                    isApplyingInviter = false
                                    inviterCodeInput = ""
                                    onShowToast(
                                        "Inviter ${outcome.inviterName} (${outcome.inviterPhone}) verified! Share the Gift Code back.",
                                        true,
                                    )
                                },
                                { err ->
                                    isApplyingInviter = false
                                    inviterCodeError = mapInviterError(err)
                                },
                            )
                        },
                        enabled = !isApplyingInviter && inviterCodeInput.trim().length >= 12,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extended.emerald,
                            contentColor = Color(0xFF002114),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("apply_inviter_code_button"),
                    ) {
                        Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Verify Inviter & Generate Gift Code", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // 4. Inviter Section: Gift / Bonus Box -> Redeem Received Gift Code for +5 GOAT Coins (One Time)
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            border = BorderStroke(1.5.dp, extended.gold.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("redeem_gift_bonus_card"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = extended.goldText,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Gift / Bonus Box (Redeem Code)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Enter the Gift Code received from your invited friend via Telegram or social media for +${InviteGiftCodeEngine.INVITE_BONUS_COINS} GOAT Coins (1 time each).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (claimedGiftCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = extended.gold.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = "$claimedGiftCount Claimed",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = extended.goldText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = giftCodeInput,
                    onValueChange = {
                        giftCodeInput = it.take(140)
                        giftCodeError = null
                        giftSuccessMsg = null
                    },
                    label = { Text("Paste Gift Bonus Code (GOAT-GIFT-...)") },
                    placeholder = { Text("GOAT-GIFT-...") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("redeem_gift_code_input"),
                )

                if (giftSuccessMsg != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = extended.emeraldContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = extended.emerald,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = giftSuccessMsg.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                if (giftCodeError != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = giftCodeError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("redeem_gift_code_error"),
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isRedeemingGift) return@Button
                        giftCodeError = null
                        giftSuccessMsg = null
                        isRedeemingGift = true
                        onRedeemGiftCode(
                            giftCodeInput,
                            { tx ->
                                isRedeemingGift = false
                                giftCodeInput = ""
                                val msg = "+${tx.coinsDelta} GOAT Coins claimed! Invite bonus from ${tx.accountHolderName}."
                                giftSuccessMsg = msg
                                onShowToast(msg, true)
                            },
                            { err ->
                                isRedeemingGift = false
                                giftCodeError = mapGiftError(err)
                            },
                        )
                    },
                    enabled = !isRedeemingGift && giftCodeInput.trim().length >= 12,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.gold,
                        contentColor = extended.onGold,
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("redeem_gift_code_button"),
                ) {
                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Claim +${InviteGiftCodeEngine.INVITE_BONUS_COINS} GOAT Coins Bonus",
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}
