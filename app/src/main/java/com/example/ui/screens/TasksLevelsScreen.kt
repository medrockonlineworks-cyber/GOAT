package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DailyMissionType
import com.example.domain.DailyTaskSpec
import com.example.domain.LevelCatalog
import com.example.domain.LevelChallengeType
import com.example.domain.LevelTaskSpec
import com.example.domain.VipLevelSpec
import com.example.localization.LocalStrings
import com.example.ui.BirrTapUiState
import com.example.ui.theme.LocalBirrTapColors
import kotlin.math.roundToInt

private enum class TasksHubTab {
    DAILY_TASKS,
    VIP_LEVELS,
}

@Composable
fun TasksLevelsScreen(
    uiState: BirrTapUiState,
    onClaimTask: (taskKey: String, coins: Int, isCheckIn: Boolean, title: String) -> Unit,
    onPurchaseLevel: (targetLevel: Int, onError: (String) -> Unit) -> Unit,
    onNavigateToWallet: () -> Unit,
    onDismissReceipt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val language = uiState.preferences.language
    val profile = uiState.profile
    val country = uiState.activeCountry
    val currentLevelSpec = LevelCatalog.forLevel(profile.currentLevel)

    var selectedTab by remember { mutableStateOf(TasksHubTab.DAILY_TASKS) }
    var activeChallengeTask by remember { mutableStateOf<LevelTaskSpec?>(null) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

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
            // Header + Segmented Switcher
            item(key = "tasks_hub_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.tasksHubTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = currentLevelSpec.badgeColor.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, currentLevelSpec.badgeColor),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = currentLevelSpec.badgeColor,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${strings.levelBadgeShort(profile.currentLevel)} • ${currentLevelSpec.tapMultiplierLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            item(key = "tasks_tab_switcher") {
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TasksTabButton(
                            label = strings.tabDailyTasks,
                            icon = Icons.Rounded.TaskAlt,
                            selected = selectedTab == TasksHubTab.DAILY_TASKS,
                            onClick = {
                                selectedTab = TasksHubTab.DAILY_TASKS
                                feedbackBanner = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_daily_tasks"),
                        )
                        TasksTabButton(
                            label = strings.tabVipLevels,
                            icon = Icons.Rounded.WorkspacePremium,
                            selected = selectedTab == TasksHubTab.VIP_LEVELS,
                            onClick = {
                                selectedTab = TasksHubTab.VIP_LEVELS
                                feedbackBanner = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_vip_levels"),
                        )
                    }
                }
            }

            if (feedbackBanner != null) {
                item(key = "feedback_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = extended.emeraldContainer,
                        border = BorderStroke(1.dp, extended.emerald),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = extended.emerald,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = feedbackBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                TasksHubTab.DAILY_TASKS -> {
                    // 7-Day Daily Check-In Streak Card
                    item(key = "daily_checkin_card") {
                        DailyCheckInCard(
                            uiState = uiState,
                            levelMultiplier = currentLevelSpec.rewardMultiplier,
                            onClaimCheckIn = { rewardCoins ->
                                onClaimTask("daily_checkin", rewardCoins, true, "Daily Check-In Streak")
                                feedbackBanner = strings.correctRewardToast(rewardCoins)
                            },
                        )
                    }

                    item(key = "daily_missions_heading") {
                        Text(
                            text = strings.dailyMissionsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }

                    items(LevelCatalog.dailyTasks, key = { it.id }) { task ->
                        DailyMissionCard(
                            task = task,
                            uiState = uiState,
                            levelMultiplier = currentLevelSpec.rewardMultiplier,
                            onClaim = { boostedCoins ->
                                onClaimTask(task.id, boostedCoins, false, task.titleEn)
                                feedbackBanner = strings.correctRewardToast(boostedCoins)
                            },
                        )
                    }
                }

                TasksHubTab.VIP_LEVELS -> {
                    // Wallet Balance Quick Banner for Purchasing Levels
                    item(key = "level_wallet_banner") {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                            border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${strings.currentLevelLabel}: ${strings.levelBadgeShort(profile.currentLevel)} ${currentLevelSpec.localizedName(language)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = extended.goldText,
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "${profile.coinBalance} ${strings.coinsUnit}  •  ${strings.availableCashLabel(country.currencyCode)}: ${country.formatAmount(uiState.walletLocalBalance)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = strings.coinOnlyPlatformRule,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = extended.goldText,
                                    )
                                    Text(
                                        text = strings.needMoreCoinsHint(country.currencyCode),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = extended.emeraldText,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = onNavigateToWallet,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("levels_go_wallet_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountBalanceWallet,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(strings.navWallet, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    // All VIP Levels + Their Unique Non-Tap Tasks (Strictly Coin Purchases)
                    items(LevelCatalog.levels, key = { "level_${it.level}" }) { levelSpec ->
                        VipLevelCard(
                            levelSpec = levelSpec,
                            uiState = uiState,
                            onBuyLevelWithCoins = {
                                onPurchaseLevel(levelSpec.level) { err ->
                                    feedbackBanner = err
                                }
                            },
                            onStartLevelTask = { task ->
                                if (task.challengeType == LevelChallengeType.ACTION_CLAIM) {
                                    val boosted = (task.baseCoins * currentLevelSpec.rewardMultiplier).roundToInt()
                                    onClaimTask(task.id, boosted, false, task.titleEn)
                                    feedbackBanner = strings.correctRewardToast(boosted)
                                } else {
                                    activeChallengeTask = task
                                }
                            },
                        )
                    }
                }
            }

            item(key = "tasks_bottom_spacer") {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // Interactive Non-Tap Level Challenge Dialog (Quiz / Math / Memory / Audit)
    activeChallengeTask?.let { challenge ->
        val boostedReward = (challenge.baseCoins * currentLevelSpec.rewardMultiplier).roundToInt()
        LevelChallengeDialog(
            task = challenge,
            rewardCoins = boostedReward,
            language = language,
            onDismiss = { activeChallengeTask = null },
            onSolved = {
                onClaimTask(challenge.id, boostedReward, false, challenge.titleEn)
                feedbackBanner = strings.correctRewardToast(boostedReward)
                activeChallengeTask = null
            },
        )
    }

    // Level Upgrade Confirmation Receipt
    uiState.latestTransactionReceipt?.takeIf { it.type == "LEVEL_PURCHASE" }?.let { receipt ->
        WalletReceiptDialog(
            receipt = receipt,
            language = language,
            onDismiss = onDismissReceipt,
        )
    }
}

@Composable
private fun TasksTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color(0xFF1A1200) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color(0xFF1A1200) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DailyCheckInCard(
    uiState: BirrTapUiState,
    levelMultiplier: Double,
    onClaimCheckIn: (Int) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val alreadyClaimedToday = "daily_checkin" in uiState.claimedTaskKeysToday
    val streak = uiState.profile.checkInStreak
    val nextDayIndex = if (alreadyClaimedToday) ((streak - 1).coerceAtLeast(0)) % 7 else streak % 7
    val todayReward = (LevelCatalog.dailyCheckInRewards[nextDayIndex] * levelMultiplier).roundToInt()

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = extended.gold,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.dailyCheckInTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = extended.emeraldContainer,
                ) {
                    Text(
                        text = strings.streakDaysLabel(streak),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // 7-Day Reward Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                LevelCatalog.dailyCheckInRewards.forEachIndexed { idx, baseReward ->
                    val boosted = (baseReward * levelMultiplier).roundToInt()
                    val isDone = idx < (streak % 7) || (alreadyClaimedToday && idx == nextDayIndex)
                    val isCurrent = !alreadyClaimedToday && idx == nextDayIndex
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isDone -> extended.emeraldContainer
                            isCurrent -> extended.gold.copy(alpha = 0.22f)
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isCurrent) 1.5.dp else 1.dp,
                            color = when {
                                isDone -> extended.emerald
                                isCurrent -> extended.gold
                                else -> MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                        ) {
                            Text(
                                text = strings.dayShort(idx + 1),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            if (isDone) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = extended.emerald,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Text(
                                    text = "+$boosted",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isCurrent) extended.goldText else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onClaimCheckIn(todayReward) },
                enabled = !alreadyClaimedToday,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = extended.gold,
                    contentColor = Color(0xFF1A1200),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("claim_daily_checkin_button"),
            ) {
                Text(
                    text = if (alreadyClaimedToday) {
                        strings.claimedLabel
                    } else {
                        "${strings.claimCta} +$todayReward ${strings.coinsUnit}"
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun DailyMissionCard(
    task: DailyTaskSpec,
    uiState: BirrTapUiState,
    levelMultiplier: Double,
    onClaim: (Int) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val language = uiState.preferences.language
    val profile = uiState.profile
    val isClaimed = task.id in uiState.claimedTaskKeysToday

    val currentProgress = when (task.type) {
        DailyMissionType.LOGIN_BONUS -> 1
        DailyMissionType.TAPS_50 -> profile.dailyTaps
        DailyMissionType.PLAY_GAME -> profile.dailyGamesPlayed
        DailyMissionType.EXCHANGE_COINS -> profile.dailyExchangesDone
        DailyMissionType.DAILY_GOAL_250 -> profile.dailyTaps
    }.coerceAtMost(task.targetValue)

    val isReady = currentProgress >= task.targetValue
    val boostedCoins = (task.baseCoins * levelMultiplier).roundToInt().coerceAtLeast(1)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isReady && !isClaimed) extended.gold else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title(language),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = task.description(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = { onClaim(boostedCoins) },
                    enabled = isReady && !isClaimed,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isClaimed) extended.emeraldContainer else extended.gold,
                        contentColor = Color(0xFF1A1200),
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("claim_task_${task.id}"),
                ) {
                    Text(
                        text = when {
                            isClaimed -> strings.claimedLabel
                            isReady -> "${strings.claimCta} +$boostedCoins"
                            else -> "+$boostedCoins"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LinearProgressIndicator(
                    progress = { currentProgress.toFloat() / task.targetValue.toFloat() },
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (isClaimed) extended.emerald else extended.gold,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                Text(
                    text = "$currentProgress/${task.targetValue}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun VipLevelCard(
    levelSpec: VipLevelSpec,
    uiState: BirrTapUiState,
    onBuyLevelWithCoins: () -> Unit,
    onStartLevelTask: (LevelTaskSpec) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val language = uiState.preferences.language
    val country = uiState.activeCountry
    val userLevel = uiState.profile.currentLevel
    val isUnlocked = userLevel >= levelSpec.level
    val isCurrent = userLevel == levelSpec.level
    val activeMultiplier = LevelCatalog.forLevel(userLevel).rewardMultiplier
    val localPrice = levelSpec.priceLocal(country)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(
            width = if (isCurrent) 2.dp else 1.dp,
            color = if (isCurrent) levelSpec.badgeColor else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vip_level_card_${levelSpec.level}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(levelSpec.badgeColor.copy(alpha = 0.2f))
                            .border(1.5.dp, levelSpec.badgeColor, CircleShape),
                    ) {
                        Text(
                            text = if (levelSpec.level == 0) "1x" else levelSpec.tapMultiplierLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = levelSpec.badgeColor,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = levelSpec.localizedName(language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = levelSpec.localizedPerk(language),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = extended.emeraldText,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = when {
                        isCurrent -> levelSpec.badgeColor
                        isUnlocked -> extended.emeraldContainer
                        else -> MaterialTheme.colorScheme.surface
                    },
                ) {
                    Text(
                        text = when {
                            isCurrent -> strings.activeBadge
                            isUnlocked -> strings.unlockedBadge
                            else -> strings.lockedBadge
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isCurrent -> Color.White
                            isUnlocked -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Starter (level 0) is free by default; Levels 1..10 are purchased using Local Currency
            if (!isUnlocked && levelSpec.level > 0) {
                Button(
                    onClick = onBuyLevelWithCoins,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.gold,
                        contentColor = Color(0xFF1A1200),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("buy_level_${levelSpec.level}_local"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.buyLevelLocalCta(country.formatAmount(localPrice)),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = strings.levelTasksHeader,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Level-Specific Non-Tap Tasks
            levelSpec.exclusiveTasks.forEach { task ->
                val isClaimed = task.id in uiState.claimedTaskKeysToday
                val displayReward = (task.baseCoins * if (isUnlocked) activeMultiplier else levelSpec.rewardMultiplier).roundToInt()

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = when {
                                isClaimed -> Icons.Rounded.CheckCircle
                                !isUnlocked -> Icons.Rounded.Lock
                                else -> Icons.Rounded.Star
                            },
                            contentDescription = null,
                            tint = when {
                                isClaimed -> extended.emerald
                                !isUnlocked -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> extended.gold
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title(language),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = task.description(language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onStartLevelTask(task) },
                            enabled = isUnlocked && !isClaimed,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extended.gold,
                                contentColor = Color(0xFF1A1200),
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("level_task_${task.id}"),
                        ) {
                            Text(
                                text = when {
                                    isClaimed -> strings.claimedLabel
                                    isUnlocked -> "${strings.startTaskCta}\n+$displayReward"
                                    else -> "+$displayReward"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelChallengeDialog(
    task: LevelTaskSpec,
    rewardCoins: Int,
    language: com.example.localization.AppLanguage,
    onDismiss: () -> Unit,
    onSolved: () -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    var selectedIdx by remember { mutableIntStateOf(-1) }
    var wrongAttempt by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.MonetizationOn,
                contentDescription = null,
                tint = extended.gold,
                modifier = Modifier.size(36.dp),
            )
        },
        title = {
            Text(
                text = task.title(language),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = task.prompt(language),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                task.options.forEachIndexed { idx, option ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectedIdx == idx) extended.gold.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (selectedIdx == idx) extended.gold else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedIdx = idx
                                wrongAttempt = false
                            },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            RadioButton(
                                selected = selectedIdx == idx,
                                onClick = {
                                    selectedIdx = idx
                                    wrongAttempt = false
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = extended.gold),
                            )
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                if (wrongAttempt) {
                    Text(
                        text = strings.wrongAnswerRetry,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(strings.cancelCta)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedIdx == task.correctOptionIndex) {
                        onSolved()
                    } else {
                        wrongAttempt = true
                    }
                },
                enabled = selectedIdx >= 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = extended.gold,
                    contentColor = Color(0xFF1A1200),
                ),
                modifier = Modifier.testTag("submit_level_challenge_button"),
            ) {
                Text("${strings.submitAnswerCta} (+$rewardCoins)", fontWeight = FontWeight.Bold)
            }
        },
    )
}
