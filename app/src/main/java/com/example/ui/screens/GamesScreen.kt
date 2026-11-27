package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.drawscope.rotate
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
import com.example.ui.theme.LocalBirrTapColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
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

@Composable
fun GamesScreen(
    uiState: BirrTapUiState,
    onRecordGameReward: (gameTitle: String, coinsWon: Int, isSpinWheel: Boolean, catcherScore: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val levelSpec = LevelCatalog.forLevel(uiState.profile.currentLevel)
    var selectedGame by remember { mutableStateOf(MiniGameTab.SPIN_WHEEL) }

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
            // Header + Level Multiplier Pill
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
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = extended.emeraldContainer,
                        border = BorderStroke(1.dp, extended.emerald.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = extended.emerald,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${levelSpec.rewardMultiplier}x",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }

            // Game Mode Selector: Fortune Spin | Coin Catcher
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
                            onClick = { selectedGame = MiniGameTab.SPIN_WHEEL },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("game_tab_spin"),
                        )
                        GameSelectorTab(
                            label = strings.gameCatcherTab,
                            icon = Icons.Rounded.SportsEsports,
                            selected = selectedGame == MiniGameTab.COIN_CATCHER,
                            onClick = { selectedGame = MiniGameTab.COIN_CATCHER },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("game_tab_catcher"),
                        )
                    }
                }
            }

            item(key = "active_game_body") {
                when (selectedGame) {
                    MiniGameTab.SPIN_WHEEL -> {
                        AxumSpinWheelCard(
                            uiState = uiState,
                            onWonSpin = { coins ->
                                onRecordGameReward("GOAT Fortune Wheel", coins, true, 0)
                            },
                        )
                    }

                    MiniGameTab.COIN_CATCHER -> {
                        GoldCoinCatcherCard(
                            uiState = uiState,
                            onRoundFinished = { score, coins ->
                                onRecordGameReward("Gold Coin Catcher", coins, false, score)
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
private fun AxumSpinWheelCard(
    uiState: BirrTapUiState,
    onWonSpin: (Int) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val levelSpec = LevelCatalog.forLevel(uiState.profile.currentLevel)
    val baseSlices = remember { listOf(1, 2, 3, 5, 2, 8, 3, 12) }
    val slicePrizes = remember(levelSpec.rewardMultiplier) {
        baseSlices.map { (it * levelSpec.rewardMultiplier).roundToInt().coerceAtLeast(1) }
    }
    val sliceColors = remember {
        listOf(
            Color(0xFF1F3C88),
            Color(0xFF00895A),
            Color(0xFFD98B00),
            Color(0xFFB71C1C),
            Color(0xFF5E35B1),
            Color(0xFF00796B),
            Color(0xFFC25E00),
            Color(0xFF2E7D32),
        )
    }

    val spinsLeft = (levelSpec.dailySpinsAllowance - uiState.profile.dailySpinsUsed).coerceAtLeast(0)
    val rotation = remember { Animatable(0f) }
    var isSpinning by remember { mutableStateOf(false) }
    var lastWinCoins by remember { mutableStateOf<Int?>(null) }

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
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = strings.spinWheelTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = strings.spinsRemainingLabel(spinsLeft, levelSpec.dailySpinsAllowance),
                style = MaterialTheme.typography.bodySmall,
                color = if (spinsLeft > 0) extended.emerald else MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Wheel Canvas + Pointer
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier.size(276.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .size(260.dp)
                        .align(Alignment.Center),
                ) {
                    val radius = size.minDimension / 2f - 8.dp.toPx()
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val sweep = 360f / slicePrizes.size

                    // Outer Gold Rim
                    drawCircle(
                        brush = Brush.linearGradient(listOf(extended.goldGlow, extended.gold, extended.emerald)),
                        radius = radius + 6.dp.toPx(),
                        center = center,
                    )

                    rotate(degrees = rotation.value, pivot = center) {
                        slicePrizes.forEachIndexed { index, _ ->
                            val startAngle = -90f + index * sweep
                            drawArc(
                                color = sliceColors[index % sliceColors.size],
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

                            // Draw decorative gold dots on each slice perimeter
                            val midAngleRad = ((startAngle + sweep / 2f) * PI / 180.0)
                            val dotX = center.x + (radius * 0.72f) * cos(midAngleRad).toFloat()
                            val dotY = center.y + (radius * 0.72f) * sin(midAngleRad).toFloat()
                            drawCircle(
                                color = extended.goldGlow,
                                radius = 6.dp.toPx(),
                                center = Offset(dotX, dotY),
                            )
                        }
                    }

                    // Center hub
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

                // Center Emblem Text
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

            // Prize Legend Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                slicePrizes.distinct().sorted().forEach { prize ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.3f)),
                    ) {
                        Text(
                            text = "+$prize",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = extended.gold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedVisibility(
                visible = lastWinCoins != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = extended.emeraldContainer,
                    border = BorderStroke(1.dp, extended.emerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = extended.gold,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.spinWonBanner(lastWinCoins ?: 0),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (!isSpinning && spinsLeft > 0) {
                        isSpinning = true
                        lastWinCoins = null
                        if (uiState.preferences.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        val winningIndex = Random.nextInt(slicePrizes.size)
                        val sliceAngle = 360f / slicePrizes.size
                        // Center of winning slice sits under top pointer (-90 deg) when rotated clockwise by:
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
                            val won = slicePrizes[winningIndex]
                            lastWinCoins = won
                            onWonSpin(won)
                            isSpinning = false
                        }
                    }
                },
                enabled = !isSpinning && spinsLeft > 0,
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
                    text = when {
                        isSpinning -> strings.spinningLabel
                        spinsLeft <= 0 -> strings.noSpinsLeftLabel
                        else -> strings.spinNowCta
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun GoldCoinCatcherCard(
    uiState: BirrTapUiState,
    onRoundFinished: (score: Int, coinsWon: Int) -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val haptic = LocalHapticFeedback.current
    val levelSpec = LevelCatalog.forLevel(uiState.profile.currentLevel)

    var isPlaying by remember { mutableStateOf(false) }
    var timeLeftSec by remember { mutableIntStateOf(20) }
    var score by remember { mutableIntStateOf(0) }
    var basketX by remember { mutableFloatStateOf(0.5f) } // 0.12..0.88
    var lastRoundCoins by remember { mutableStateOf<Int?>(null) }
    var nextItemId by remember { mutableLongStateOf(0L) }
    val fallingItems = remember { mutableStateListOf<FallingItem>() }

    // 20-second countdown & 60fps falling physics loop
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        score = 0
        timeLeftSec = 20
        lastRoundCoins = null
        fallingItems.clear()

        var elapsedMs = 0L
        var spawnAccumulatorMs = 0L
        val tickMs = 25L

        while (isPlaying && elapsedMs < 20_000L) {
            delay(tickMs)
            elapsedMs += tickMs
            spawnAccumulatorMs += tickMs
            timeLeftSec = ((20_000L - elapsedMs) / 1000L).toInt().coerceAtLeast(0)

            // Spawn a new item roughly every 380ms
            if (spawnAccumulatorMs >= 380L) {
                spawnAccumulatorMs = 0L
                val roll = Random.nextFloat()
                val type = when {
                    roll < 0.62f -> FallingItemType.GOLD_COIN
                    roll < 0.80f -> FallingItemType.EMERALD_GEM
                    else -> FallingItemType.RED_TRAP
                }
                fallingItems.add(
                    FallingItem(
                        id = ++nextItemId,
                        xFraction = Random.nextFloat() * 0.82f + 0.09f,
                        yFraction = 0.0f,
                        speed = when (type) {
                            FallingItemType.EMERALD_GEM -> 0.022f
                            FallingItemType.RED_TRAP -> 0.019f
                            FallingItemType.GOLD_COIN -> 0.016f
                        },
                        type = type,
                    )
                )
            }

            // Advance physics & check basket collisions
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
            fallingItems.clear()
            val baseCoins = (score / 3).coerceAtLeast(if (score > 0) 1 else 0)
            val boostedCoins = (baseCoins * levelSpec.rewardMultiplier).roundToInt()
            lastRoundCoins = boostedCoins
            onRoundFinished(score, boostedCoins)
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
            // HUD Row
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        color = extended.emeraldContainer,
                    ) {
                        Text(
                            text = strings.scoreLabel(score),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = strings.catcherInstructions,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.bestScoreLabel(uiState.profile.bestCatcherScore),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = extended.gold,
                )
            }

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
                    // Draw falling coins, gems, and traps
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
                                    radius = 14.dp.toPx(),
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

                    // Draw Golden Ethiopian Catcher Basket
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

                // Overlay when not playing
                if (!isPlaying) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xCC0D1115))
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                    ) {
                        if (lastRoundCoins != null) {
                            Text(
                                text = strings.catcherFinishTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.catcherCoinsWon(lastRoundCoins ?: 0),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = extended.gold,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        Button(
                            onClick = { isPlaying = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extended.emerald,
                                contentColor = Color(0xFF002114),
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
                                text = if (lastRoundCoins == null) strings.startCatcherCta else strings.playAgainCta,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
        }
    }
}
