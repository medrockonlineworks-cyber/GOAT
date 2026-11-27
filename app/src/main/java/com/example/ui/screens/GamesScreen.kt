package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Dangerous
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.LevelCatalog
import com.example.localization.LocalStrings
import com.example.ui.BirrTapUiState
import com.example.ui.components.formatWholeNumber
import com.example.ui.theme.LocalBirrTapColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private enum class MiniGameTab {
    SPIN_WHEEL,
    COIN_CATCHER,
}

private enum class FallingItemType {
    GOLD_COIN,
    EMERALD_GEM,
    RED_TRAP,
}

private data class FallingItem(
    val id: Long,
    val xFraction: Float, // 0.08..0.92
    var yFraction: Float, // 0..1
    val speed: Float,
    val type: FallingItemType,
)

private data class WheelBetSlice(
    val label: String,
    val baseMultiplier: Double,
    val color: Color,
    val isLoss: Boolean,
)

private data class SpinBetOutcome(
    val stake: Int,
    val payout: Int,
    val landedLabel: String,
)

private enum class CatcherEndReason {
    WON,
    TARGET_MISSED,
    OUT_OF_HEARTS,
}

private data class CatcherBetOutcome(
    val stake: Int,
    val payout: Int,
    val score: Int,
    val reason: CatcherEndReason,
)

private val StakePresets = listOf(1, 5, 10, 25, 50)
private const val CATCHER_TARGET_SCORE = 15
private const val CATCHER_MEGA_SCORE = 25
private const val CATCHER_MAX_HEARTS = 3

@Composable
fun GamesScreen(
    uiState: BirrTapUiState,
    onPlaceGameBet: (gameTitle: String, stakeCoins: Int, isSpinWheel: Boolean, onResult: (Long) -> Unit) -> Unit,
    onSettleGameBet: (txId: Int, stakeCoins: Int, payoutCoins: Int, catcherScore: Int) -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val coinBalance = uiState.profile.coinBalance
    val levelSpec = LevelCatalog.forLevel(uiState.profile.currentLevel)
    // VIP levels add a small bonus on winning multipliers (0x lose slices ALWAYS remain 0x!)
    val vipWinBoost = uiState.profile.currentLevel * 0.1

    var selectedGame by remember { mutableStateOf(MiniGameTab.SPIN_WHEEL) }
    var selectedStake by remember { mutableIntStateOf(5) }
    var activeRoundLocked by remember { mutableStateOf(false) }

    val canAffordStake = coinBalance >= selectedStake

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
            // Header + Live GOAT Coin Balance Pill
            item(key = "games_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.gamesTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = strings.gamesSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = extended.gold.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, extended.gold),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MonetizationOn,
                                contentDescription = null,
                                tint = extended.gold,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = formatWholeNumber(coinBalance.toLong()),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = extended.gold,
                                modifier = Modifier.testTag("games_coin_balance"),
                            )
                        }
                    }
                }
            }

            // Game Mode Selector: Fortune Bet | Catcher Bet
            item(key = "game_tabs") {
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
                        GameSelectorTab(
                            label = strings.gameSpinTab,
                            icon = Icons.Rounded.Casino,
                            selected = selectedGame == MiniGameTab.SPIN_WHEEL,
                            enabled = !activeRoundLocked,
                            onClick = { selectedGame = MiniGameTab.SPIN_WHEEL },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("game_tab_spin"),
                        )
                        GameSelectorTab(
                            label = strings.gameCatcherTab,
                            icon = Icons.Rounded.SportsEsports,
                            selected = selectedGame == MiniGameTab.COIN_CATCHER,
                            enabled = !activeRoundLocked,
                            onClick = { selectedGame = MiniGameTab.COIN_CATCHER },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("game_tab_catcher"),
                        )
                    }
                }
            }

            // Bet Stake Selector Card
            item(key = "stake_selector") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (canAffordStake) extended.gold.copy(alpha = 0.38f) else extended.crimson.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = strings.selectStakeLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            val maxMult = if (selectedGame == MiniGameTab.SPIN_WHEEL) 5.0 + vipWinBoost else 3.0 + vipWinBoost
                            val maxWin = (selectedStake * maxMult).roundToInt()
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = extended.emeraldContainer,
                            ) {
                                Text(
                                    text = strings.maxWinPreview(maxWin),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StakePresets.forEach { preset ->
                                val isSelected = selectedStake == preset
                                val affordable = coinBalance >= preset
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        isSelected -> extended.gold
                                        else -> MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = when {
                                            isSelected -> extended.gold
                                            affordable -> MaterialTheme.colorScheme.outlineVariant
                                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                        },
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = !activeRoundLocked) {
                                            selectedStake = preset
                                        }
                                        .testTag("stake_chip_$preset"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$preset",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = when {
                                                isSelected -> Color(0xFF1A1200)
                                                affordable -> MaterialTheme.colorScheme.onSurface
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        if (!canAffordStake) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = strings.needCoinsToBetHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = onNavigateToWallet,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("games_go_wallet_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountBalanceWallet,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.navWallet, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = extended.crimson,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.riskWarningNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "active_game_body") {
                when (selectedGame) {
                    MiniGameTab.SPIN_WHEEL -> {
                        FortuneBetWheelCard(
                            uiState = uiState,
                            stakeCoins = selectedStake,
                            canAffordStake = canAffordStake,
                            vipWinBoost = vipWinBoost,
                            levelBadge = "${strings.levelBadgeShort(levelSpec.level)} +${String.format(java.util.Locale.US, "%.1f", vipWinBoost)}x",
                            onRoundActiveChanged = { activeRoundLocked = it },
                            onPlaceBet = { stake, onTxReady ->
                                onPlaceGameBet("GOAT Fortune Bet Wheel", stake, true, onTxReady)
                            },
                            onSettleBet = { txId, stake, payout ->
                                onSettleGameBet(txId, stake, payout, 0)
                            },
                        )
                    }

                    MiniGameTab.COIN_CATCHER -> {
                        CatcherBetCard(
                            uiState = uiState,
                            stakeCoins = selectedStake,
                            canAffordStake = canAffordStake,
                            vipWinBoost = vipWinBoost,
                            onRoundActiveChanged = { activeRoundLocked = it },
                            onPlaceBet = { stake, onTxReady ->
                                onPlaceGameBet("High-Stakes Coin Catcher", stake, false, onTxReady)
                            },
                            onSettleBet = { txId, stake, payout, score ->
                                onSettleGameBet(txId, stake, payout, score)
                            },
                        )
                    }
                }
            }

            item(key = "games_bottom_spacer") {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun GameSelectorTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    enabled: Boolean,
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
            .clickable(enabled = enabled, onClick = onClick),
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
private fun FortuneBetWheelCard(
    uiState: BirrTapUiState,
    stakeCoins: Int,
    canAffordStake: Boolean,
    vipWinBoost: Double,
    levelBadge: String,
    onRoundActiveChanged: (Boolean) -> Unit,
    onPlaceBet: (stake: Int, onTxReady: (Long) -> Unit) -> Unit,
    onSettleBet: (txId: Int, stake: Int, payout: Int) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // 8 slices: 3 full-loss (0x) slices, 1 partial-loss (0.5x), 4 winning multipliers (1.5x, 2x, 3x, 5x)
    val slices = remember {
        listOf(
            WheelBetSlice("0x LOSE", 0.0, Color(0xFFB71C1C), isLoss = true),
            WheelBetSlice("2x", 2.0, Color(0xFF00895A), isLoss = false),
            WheelBetSlice("0x LOSE", 0.0, Color(0xFF2B343D), isLoss = true),
            WheelBetSlice("1.5x", 1.5, Color(0xFF1F3C88), isLoss = false),
            WheelBetSlice("0x LOSE", 0.0, Color(0xFFC62828), isLoss = true),
            WheelBetSlice("3x", 3.0, Color(0xFFD98B00), isLoss = false),
            WheelBetSlice("0.5x", 0.5, Color(0xFF5E35B1), isLoss = true),
            WheelBetSlice("5x", 5.0, Color(0xFF00B876), isLoss = false),
        )
    }

    val rotation = remember { Animatable(0f) }
    var isSpinning by remember { mutableStateOf(false) }
    var lastOutcome by remember { mutableStateOf<SpinBetOutcome?>(null) }

    val sliceTextPaint = remember {
        Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.spinWheelTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (vipWinBoost > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = extended.emeraldContainer,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = extended.emerald,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = levelBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Wheel Canvas + Drawn Multipliers & LOSE Slices + Top Pointer
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier.size(282.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .size(266.dp)
                        .align(Alignment.Center),
                ) {
                    val radius = size.minDimension / 2f - 8.dp.toPx()
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val sweep = 360f / slices.size
                    sliceTextPaint.textSize = 13.dp.toPx()

                    // Outer Gold/Crimson Ring
                    drawCircle(
                        brush = Brush.linearGradient(listOf(extended.goldGlow, extended.gold, extended.crimson)),
                        radius = radius + 6.dp.toPx(),
                        center = center,
                    )

                    rotate(degrees = rotation.value, pivot = center) {
                        slices.forEachIndexed { index, slice ->
                            val startAngle = -90f + index * sweep
                            drawArc(
                                color = slice.color,
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = true,
                                topLeft = Offset(center.x - radius, center.y - radius),
                                size = Size(radius * 2, radius * 2),
                            )
                            drawArc(
                                color = Color.White.copy(alpha = 0.25f),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = true,
                                topLeft = Offset(center.x - radius, center.y - radius),
                                size = Size(radius * 2, radius * 2),
                                style = Stroke(width = 2.dp.toPx()),
                            )

                            // Draw Slice Label (0x, 2x, 3x, 5x, etc.) radially inside each wedge
                            val midAngleDeg = startAngle + sweep / 2f
                            val midAngleRad = midAngleDeg * PI / 180.0
                            val textRadius = radius * 0.66f
                            val tx = center.x + textRadius * cos(midAngleRad).toFloat()
                            val ty = center.y + textRadius * sin(midAngleRad).toFloat()

                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.save()
                                canvas.nativeCanvas.rotate(midAngleDeg + 90f, tx, ty)
                                canvas.nativeCanvas.drawText(
                                    slice.label,
                                    tx,
                                    ty + 4.dp.toPx(),
                                    sliceTextPaint,
                                )
                                canvas.nativeCanvas.restore()
                            }
                        }
                    }

                    // Center Hub
                    drawCircle(
                        color = Color(0xFF141A20),
                        radius = 30.dp.toPx(),
                        center = center,
                    )
                    drawCircle(
                        color = extended.gold,
                        radius = 30.dp.toPx(),
                        center = center,
                        style = Stroke(width = 4.dp.toPx()),
                    )
                }

                // Top Downward Gold Pointer Triangle
                Canvas(
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.TopCenter),
                ) {
                    val path = Path().apply {
                        moveTo(size.width / 2f, size.height)
                        lineTo(0f, 0f)
                        lineTo(size.width, 0f)
                        close()
                    }
                    drawPath(path = path, color = extended.gold)
                }

                Icon(
                    imageVector = Icons.Rounded.MonetizationOn,
                    contentDescription = null,
                    tint = extended.gold,
                    modifier = Modifier
                        .size(30.dp)
                        .align(Alignment.Center),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Odds Legend Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                listOf(
                    "0x" to extended.crimsonText,
                    "0.5x" to Color(0xFF7B52E8),
                    "1.5x" to Color(0xFF2B6FE0),
                    "2x" to extended.emeraldText,
                    "3x" to extended.goldText,
                    "5x" to extended.emeraldText,
                ).forEach { (txt, tint) ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = tint.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = txt,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = tint,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Win / Partial Loss / Bust Outcome Banner
            AnimatedVisibility(
                visible = lastOutcome != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                lastOutcome?.let { outcome ->
                    val isWin = outcome.payout > outcome.stake
                    val isFullLoss = outcome.payout == 0
                    val bg = when {
                        isWin -> extended.emeraldContainer
                        isFullLoss -> extended.crimson.copy(alpha = 0.18f)
                        else -> extended.gold.copy(alpha = 0.18f)
                    }
                    val border = when {
                        isWin -> extended.emerald
                        isFullLoss -> extended.crimson
                        else -> extended.gold
                    }
                    val bannerText = when {
                        isWin -> strings.spinWonBanner(outcome.payout, outcome.payout - outcome.stake)
                        isFullLoss -> strings.spinLostBanner(outcome.stake)
                        else -> strings.spinPartialLossBanner(outcome.payout, outcome.stake - outcome.payout)
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = bg,
                        border = BorderStroke(1.5.dp, border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("spin_outcome_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (isWin) Icons.Rounded.EmojiEvents else Icons.Rounded.Dangerous,
                                contentDescription = null,
                                tint = border,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (!isSpinning && canAffordStake) {
                        val activeStake = stakeCoins
                        isSpinning = true
                        onRoundActiveChanged(true)
                        lastOutcome = null

                        onPlaceBet(activeStake) { txId ->
                            if (txId <= 0L) {
                                isSpinning = false
                                onRoundActiveChanged(false)
                                return@onPlaceBet
                            }
                            if (uiState.preferences.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            val winningIndex = Random.nextInt(slices.size)
                            val sliceAngle = 360f / slices.size
                            val targetSliceCenter = winningIndex * sliceAngle + sliceAngle / 2f
                            val desiredMod = (360f - targetSliceCenter) % 360f
                            val currentMod = ((rotation.value % 360f) + 360f) % 360f
                            val deltaToTarget = (desiredMod - currentMod + 360f) % 360f
                            val extraSpins = 360f * Random.nextInt(5, 7)
                            val targetDegrees = rotation.value + extraSpins + deltaToTarget

                            scope.launch {
                                rotation.animateTo(
                                    targetValue = targetDegrees,
                                    animationSpec = tween(
                                        durationMillis = 3200,
                                        easing = CubicBezierEasing(0.12f, 0.85f, 0.22f, 1f),
                                    ),
                                )
                                val landed = slices[winningIndex]
                                val effectiveMultiplier = if (landed.baseMultiplier >= 1.5) {
                                    landed.baseMultiplier + vipWinBoost
                                } else {
                                    landed.baseMultiplier
                                }
                                val payoutCoins = when {
                                    landed.baseMultiplier <= 0.0 -> 0
                                    landed.baseMultiplier < 1.0 -> floor(activeStake * landed.baseMultiplier).toInt()
                                    else -> (activeStake * effectiveMultiplier).roundToInt().coerceAtLeast(activeStake + 1)
                                }
                                onSettleBet(txId.toInt(), activeStake, payoutCoins)
                                if (uiState.preferences.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                lastOutcome = SpinBetOutcome(
                                    stake = activeStake,
                                    payout = payoutCoins,
                                    landedLabel = landed.label,
                                )
                                isSpinning = false
                                onRoundActiveChanged(false)
                            }
                        }
                    }
                },
                enabled = !isSpinning && canAffordStake,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = extended.gold,
                    contentColor = Color(0xFF1A1200),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 54.dp)
                    .testTag("spin_wheel_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Casino,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isSpinning) strings.spinningLabel else strings.spinBetCta(stakeCoins),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun CatcherBetCard(
    uiState: BirrTapUiState,
    stakeCoins: Int,
    canAffordStake: Boolean,
    vipWinBoost: Double,
    onRoundActiveChanged: (Boolean) -> Unit,
    onPlaceBet: (stake: Int, onTxReady: (Long) -> Unit) -> Unit,
    onSettleBet: (txId: Int, stake: Int, payout: Int, score: Int) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val haptic = LocalHapticFeedback.current

    var isPlaying by remember { mutableStateOf(false) }
    var activeBetTxId by remember { mutableIntStateOf(-1) }
    var activeRoundStake by remember { mutableIntStateOf(0) }
    var timeLeftSec by remember { mutableIntStateOf(20) }
    var score by remember { mutableIntStateOf(0) }
    var hearts by remember { mutableIntStateOf(CATCHER_MAX_HEARTS) }
    var basketX by remember { mutableFloatStateOf(0.5f) }
    var lastOutcome by remember { mutableStateOf<CatcherBetOutcome?>(null) }
    var nextItemId by remember { mutableLongStateOf(0L) }
    val fallingItems = remember { mutableStateListOf<FallingItem>() }

    // 20-second High-Stakes Catcher loop with 3 Hearts & 15-pt Win Threshold
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        score = 0
        hearts = CATCHER_MAX_HEARTS
        timeLeftSec = 20
        lastOutcome = null
        fallingItems.clear()

        var elapsedMs = 0L
        var spawnAccumulatorMs = 0L
        val tickMs = 25L
        var bustedByHearts = false

        while (isPlaying && elapsedMs < 20_000L && hearts > 0) {
            delay(tickMs)
            elapsedMs += tickMs
            spawnAccumulatorMs += tickMs
            timeLeftSec = ((20_000L - elapsedMs) / 1000L).toInt().coerceAtLeast(0)

            // Spawn slightly faster with genuine red trap hazard rate (30%)
            if (spawnAccumulatorMs >= 340L) {
                spawnAccumulatorMs = 0L
                val roll = Random.nextFloat()
                val type = when {
                    roll < 0.52f -> FallingItemType.GOLD_COIN
                    roll < 0.70f -> FallingItemType.EMERALD_GEM
                    else -> FallingItemType.RED_TRAP
                }
                fallingItems.add(
                    FallingItem(
                        id = ++nextItemId,
                        xFraction = Random.nextFloat() * 0.82f + 0.09f,
                        yFraction = 0.0f,
                        speed = when (type) {
                            FallingItemType.EMERALD_GEM -> 0.023f
                            FallingItemType.RED_TRAP -> 0.021f
                            FallingItemType.GOLD_COIN -> 0.017f
                        },
                        type = type,
                    )
                )
            }

            val iterator = fallingItems.listIterator()
            while (iterator.hasNext()) {
                val item = iterator.next()
                val nextY = item.yFraction + item.speed
                if (nextY in 0.82f..0.93f && abs(item.xFraction - basketX) < 0.14f) {
                    when (item.type) {
                        FallingItemType.GOLD_COIN -> {
                            score += 1
                            if (uiState.preferences.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        FallingItemType.EMERALD_GEM -> {
                            score += 3
                            if (uiState.preferences.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                        FallingItemType.RED_TRAP -> {
                            score = (score - 2).coerceAtLeast(0)
                            hearts = (hearts - 1).coerceAtLeast(0)
                            if (uiState.preferences.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            if (hearts <= 0) {
                                bustedByHearts = true
                            }
                        }
                    }
                    iterator.remove()
                } else if (nextY > 1.02f) {
                    iterator.remove()
                } else {
                    iterator.set(item.copy(yFraction = nextY))
                }
            }
        }

        if (isPlaying) {
            isPlaying = false
            onRoundActiveChanged(false)
            fallingItems.clear()

            val (payout, reason) = when {
                bustedByHearts || hearts <= 0 -> 0 to CatcherEndReason.OUT_OF_HEARTS
                score >= CATCHER_MEGA_SCORE -> {
                    ((activeRoundStake * (3.0 + vipWinBoost)).roundToInt()) to CatcherEndReason.WON
                }
                score >= CATCHER_TARGET_SCORE -> {
                    ((activeRoundStake * (2.0 + vipWinBoost)).roundToInt()) to CatcherEndReason.WON
                }
                else -> 0 to CatcherEndReason.TARGET_MISSED
            }

            onSettleBet(activeBetTxId, activeRoundStake, payout, score)
            lastOutcome = CatcherBetOutcome(
                stake = activeRoundStake,
                payout = payout,
                score = score,
                reason = reason,
            )
            activeBetTxId = -1
        }
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(1.dp, extended.emerald.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Title + Hearts + Timer + Score Target HUD
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.catcherTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(CATCHER_MAX_HEARTS) { idx ->
                        Icon(
                            imageVector = if (idx < hearts) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = if (idx < hearts) extended.crimson else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = extended.gold,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.timeLeftLabel(timeLeftSec),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (score >= CATCHER_TARGET_SCORE) extended.emeraldContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (score >= CATCHER_TARGET_SCORE) extended.emerald else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Text(
                        text = strings.scoreTargetLabel(score, CATCHER_TARGET_SCORE),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (score >= CATCHER_TARGET_SCORE) extended.emerald else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Text(
                    text = strings.bestScoreLabel(uiState.profile.bestCatcherScore),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = extended.gold,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = strings.catcherWinRulesTag,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = strings.catcherInstructions,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Interactive Arcade Canvas Playfield
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0A1016), Color(0xFF14212B), Color(0xFF0E171E))
                        )
                    )
                    .pointerInput(isPlaying) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            if (isPlaying) {
                                change.consume()
                                val deltaFraction = dragAmount / size.width.toFloat().coerceAtLeast(1f)
                                basketX = (basketX + deltaFraction).coerceIn(0.12f, 0.88f)
                            }
                        }
                    }
                    .pointerInput(isPlaying) {
                        detectTapGestures { offset ->
                            if (isPlaying) {
                                basketX = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0.12f, 0.88f)
                            }
                        }
                    }
                    .testTag("coin_catcher_arena"),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    fallingItems.forEach { item ->
                        val cx = item.xFraction * size.width
                        val cy = item.yFraction * size.height
                        when (item.type) {
                            FallingItemType.GOLD_COIN -> {
                                drawCircle(
                                    color = Color(0xFFF5B700),
                                    radius = 15.dp.toPx(),
                                    center = Offset(cx, cy),
                                )
                                drawCircle(
                                    color = Color(0xFFFFE082),
                                    radius = 9.dp.toPx(),
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                            }
                            FallingItemType.EMERALD_GEM -> {
                                val r = 15.dp.toPx()
                                val diamond = Path().apply {
                                    moveTo(cx, cy - r)
                                    lineTo(cx + r, cy)
                                    lineTo(cx, cy + r)
                                    lineTo(cx - r, cy)
                                    close()
                                }
                                drawPath(diamond, color = Color(0xFF00D68F))
                            }
                            FallingItemType.RED_TRAP -> {
                                drawCircle(
                                    color = Color(0xFFE0484A),
                                    radius = 15.dp.toPx(),
                                    center = Offset(cx, cy),
                                )
                                drawLine(
                                    color = Color.White,
                                    start = Offset(cx - 6.dp.toPx(), cy - 6.dp.toPx()),
                                    end = Offset(cx + 6.dp.toPx(), cy + 6.dp.toPx()),
                                    strokeWidth = 3.dp.toPx(),
                                )
                                drawLine(
                                    color = Color.White,
                                    start = Offset(cx + 6.dp.toPx(), cy - 6.dp.toPx()),
                                    end = Offset(cx - 6.dp.toPx(), cy + 6.dp.toPx()),
                                    strokeWidth = 3.dp.toPx(),
                                )
                            }
                        }
                    }

                    // Golden Basket
                    val basketW = size.width * 0.24f
                    val basketH = 22.dp.toPx()
                    val bx = (basketX * size.width) - basketW / 2f
                    val by = size.height * 0.86f
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFFB88100), Color(0xFFF5B700), Color(0xFFFFD54F))
                        ),
                        topLeft = Offset(bx, by),
                        size = Size(basketW, basketH),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                    )
                    drawRoundRect(
                        color = Color(0xFF00B876),
                        topLeft = Offset(bx + 6.dp.toPx(), by + 4.dp.toPx()),
                        size = Size(basketW - 12.dp.toPx(), 4.dp.toPx()),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                }

                // Active Bet Badge inside Playfield while running
                if (isPlaying) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xAA0D1115),
                        border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = strings.betAmountTag(activeRoundStake),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = extended.gold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // Start / Outcome Overlay when not playing
                if (!isPlaying) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xDD0D1115))
                            .padding(horizontal = 22.dp, vertical = 18.dp),
                    ) {
                        lastOutcome?.let { outcome ->
                            val won = outcome.reason == CatcherEndReason.WON
                            val title = when (outcome.reason) {
                                CatcherEndReason.WON -> strings.catcherWonTitle
                                CatcherEndReason.TARGET_MISSED -> strings.catcherLostTitle
                                CatcherEndReason.OUT_OF_HEARTS -> strings.catcherBustedTitle
                            }
                            val sub = if (won) {
                                strings.catcherCoinsWon(outcome.payout, outcome.payout - outcome.stake)
                            } else {
                                strings.catcherCoinsLost(outcome.stake)
                            }

                            Icon(
                                imageVector = if (won) Icons.Rounded.EmojiEvents else Icons.Rounded.Dangerous,
                                contentDescription = null,
                                tint = if (won) extended.emerald else extended.crimson,
                                modifier = Modifier.size(32.dp),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (won) extended.emerald else extended.crimson,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (won) extended.gold else Color.White,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        Button(
                            onClick = {
                                if (canAffordStake) {
                                    val stakeToPlay = stakeCoins
                                    onPlaceBet(stakeToPlay) { txId ->
                                        if (txId > 0L) {
                                            activeBetTxId = txId.toInt()
                                            activeRoundStake = stakeToPlay
                                            onRoundActiveChanged(true)
                                            isPlaying = true
                                        }
                                    }
                                }
                            },
                            enabled = canAffordStake,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extended.gold,
                                contentColor = Color(0xFF1A1200),
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 50.dp)
                                .testTag("start_catcher_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (lastOutcome == null) {
                                    strings.startCatcherBetCta(stakeCoins)
                                } else {
                                    strings.playAgainBetCta(stakeCoins)
                                },
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
        }
    }
}
