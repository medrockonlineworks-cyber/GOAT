package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.localization.AppLanguage
import com.example.ui.audio.TapSoundEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates a high-graphic, 4-page illustrated PDF user guide natively on Android using
 * [PdfDocument], [Canvas], real live APK screenshots captured via [GoatGuideApkScreenCapturer],
 * smartphone mockups, vector graphics, charts, and full Unicode/RTL text shaping via [StaticLayout]
 * for all 8 supported GOAT languages.
 *
 * Strictly omits withdrawal tax payment details and leaderboard/rankings per PDF specification.
 */
object GoatGuidePdfGenerator {
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 34f
    private const val CONTENT_W = PAGE_W - (MARGIN * 2f)
    private const val GUIDE_PDF_VERSION = 4

    // Brand Palette
    private val NAVY_DARK = Color.parseColor("#0B1320")
    private val NAVY_MID = Color.parseColor("#142238")
    private val NAVY_CARD = Color.parseColor("#192840")
    private val GOLD = Color.parseColor("#F5B700")
    private val GOLD_DEEP = Color.parseColor("#C88A00")
    private val GOLD_SOFT_BG = Color.parseColor("#FFF8E1")
    private val EMERALD = Color.parseColor("#00A86B")
    private val EMERALD_SOFT_BG = Color.parseColor("#E8F8F1")
    private val ROYAL_BLUE = Color.parseColor("#1D5FD6")
    private val PURPLE = Color.parseColor("#6E3CBC")
    private val PAGE_BG = Color.parseColor("#F7F9FC")
    private val CARD_WHITE = Color.WHITE
    private val BORDER_LIGHT = Color.parseColor("#DCE3EE")
    private val TEXT_DARK = Color.parseColor("#121A26")
    private val TEXT_MUTED = Color.parseColor("#4B596E")

    suspend fun generateGuidePdf(
        context: Context,
        language: AppLanguage,
        sharedSoundEngine: TapSoundEngine? = null,
        forceRegenerate: Boolean = false,
    ): File? {
        val guidesDir = File(context.cacheDir, "guides").apply { mkdirs() }
        val outFile = File(guidesDir, "GOAT_Guide_${language.code}_v${GUIDE_PDF_VERSION}.pdf")
        if (!forceRegenerate && outFile.exists() && outFile.length() > 12_000L) {
            return outFile
        }

        // Step 1: Capture real live screenshots of the actual GOAT APK screens in this language
        val screenshots = runCatching {
            GoatGuideApkScreenCapturer.captureAllScreens(
                context = context,
                language = language,
                sharedSoundEngine = sharedSoundEngine,
            )
        }.getOrDefault(emptyMap())

        // Step 2: Compose and write the 4-page illustrated PDF on IO dispatcher, then recycle bitmaps
        return withContext(Dispatchers.IO) {
            try {
                runCatching {
                    val copy = GoatGuideStrings.forLanguage(language)

                    val doc = PdfDocument()
                    try {
                        drawPage1CoverAndAuth(doc, copy, screenshots[GuideScreenShotKey.AUTH])
                        drawPage2TapBoostAndWheel(
                            doc,
                            copy,
                            screenshots[GuideScreenShotKey.TAP_ARENA],
                            screenshots[GuideScreenShotKey.GAMES],
                        )
                        drawPage3TasksVipAndInvitation(
                            doc,
                            copy,
                            screenshots[GuideScreenShotKey.TASKS_VIP],
                            screenshots[GuideScreenShotKey.GIFT],
                        )
                        drawPage4WalletAndWithdrawal(
                            doc,
                            copy,
                            screenshots[GuideScreenShotKey.WALLET],
                        )

                        FileOutputStream(outFile).use { fos ->
                            doc.writeTo(fos)
                            fos.flush()
                        }
                    } finally {
                        doc.close()
                    }
                    outFile
                }.getOrNull()
            } finally {
                screenshots.values.forEach { bmp ->
                    if (!bmp.isRecycled) bmp.recycle()
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // PAGE 1: Hero Cover Banner + 4 KPI Cards + 5-Step Journey + Registration + Live APK Screenshot
    // -------------------------------------------------------------------------
    private fun drawPage1CoverAndAuth(
        doc: PdfDocument,
        copy: GoatGuideCopy,
        authScreenshot: Bitmap?,
    ) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        val c = page.canvas
        drawPageBackground(c)

        // Hero Dark Gradient Cover Banner
        val heroH = 186f
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, PAGE_W.toFloat(), heroH, NAVY_DARK, NAVY_MID, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, PAGE_W.toFloat(), heroH, heroPaint)

        // Decorative glowing gold orbs & rings
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(495f, 88f, 114f, Color.argb(95, 245, 183, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        c.drawCircle(495f, 88f, 114f, glowPaint)
        val ringStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.argb(65, 245, 183, 0)
        }
        c.drawCircle(495f, 88f, 64f, ringStroke)
        c.drawCircle(495f, 88f, 78f, ringStroke)
        drawGoatEmblem(c, cx = 495f, cy = 88f, radius = 42f)
        c.drawRect(0f, heroH - 4f, PAGE_W.toFloat(), heroH, fillPaint(GOLD))

        // Language pill inside cover
        val pillRect = RectF(MARGIN, 20f, MARGIN + 132f, 40f)
        c.drawRoundRect(pillRect, 10f, 10f, fillPaint(Color.argb(45, 245, 183, 0)))
        c.drawRoundRect(pillRect, 10f, 10f, strokePaint(GOLD, 1f))
        drawCenteredSingleLine(
            c, "${copy.language.shortBadge} • ${copy.language.nativeLabel}",
            pillRect.centerX(), pillRect.centerY() + 3.5f, 8.8f, GOLD, bold = true
        )

        drawWrappedText(c, copy.coverTitle, MARGIN, 50f, 380f, 21f, GOLD, bold = true, isRtl = copy.isRtl)
        drawWrappedText(c, copy.coverSubtitle, MARGIN, 84f, 380f, 11f, Color.WHITE, bold = false, isRtl = copy.isRtl)
        drawWrappedText(c, copy.coverTagline, MARGIN, 124f, 385f, 8.4f, Color.parseColor("#A7B8D0"), bold = false, isRtl = copy.isRtl)

        // 4 KPI Metric Cards Row
        var y = heroH + 14f
        val kpis = listOf(
            Triple(copy.kpiTapsTitle, copy.kpiTapsVal, GOLD_DEEP),
            Triple(copy.kpiCoinTitle, copy.kpiCoinVal, EMERALD),
            Triple(copy.kpiRechargeTitle, copy.kpiRechargeVal, ROYAL_BLUE),
            Triple(copy.kpiWithdrawTitle, copy.kpiWithdrawVal, PURPLE),
        )
        val gap = 10f
        val kpiW = (CONTENT_W - gap * 3f) / 4f
        val kpiH = 56f
        kpis.forEachIndexed { idx, (title, value, accent) ->
            val left = MARGIN + idx * (kpiW + gap)
            val rect = RectF(left, y, left + kpiW, y + kpiH)
            drawElevatedCard(c, rect, CARD_WHITE, BORDER_LIGHT)
            c.drawRoundRect(RectF(left, y, left + kpiW, y + 5f), 4f, 4f, fillPaint(accent))
            drawCenteredSingleLine(c, title, rect.centerX(), y + 21f, 7.4f, TEXT_MUTED, bold = true)
            drawCenteredSingleLine(c, value, rect.centerX(), y + 40f, 9.6f, TEXT_DARK, bold = true)
        }
        y += kpiH + 12f

        // 5-Step Journey Roadmap Infographic Card
        val roadH = 92f
        val roadRect = RectF(MARGIN, y, MARGIN + CONTENT_W, y + roadH)
        drawElevatedCard(c, roadRect, CARD_WHITE, BORDER_LIGHT)
        drawCenteredSingleLine(c, copy.roadmapHeading, roadRect.centerX(), y + 18f, 9.2f, NAVY_MID, bold = true)

        val stepCount = copy.roadmapSteps.size.coerceAtLeast(1)
        val nodeSpacing = (CONTENT_W - 60f) / (stepCount - 1).coerceAtLeast(1)
        val nodeY = y + 47f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 3f
            shader = LinearGradient(MARGIN + 30f, nodeY, MARGIN + CONTENT_W - 30f, nodeY, GOLD, EMERALD, Shader.TileMode.CLAMP)
        }
        c.drawLine(MARGIN + 30f, nodeY, MARGIN + CONTENT_W - 30f, nodeY, linePaint)

        copy.roadmapSteps.forEachIndexed { i, label ->
            val cx = MARGIN + 30f + i * nodeSpacing
            val nodeColor = if (i % 2 == 0) GOLD else EMERALD
            c.drawCircle(cx, nodeY, 14.5f, fillPaint(NAVY_DARK))
            c.drawCircle(cx, nodeY, 14.5f, strokePaint(nodeColor, 2f))
            drawCenteredSingleLine(c, "${i + 1}", cx, nodeY + 3.8f, 9.8f, nodeColor, bold = true)
            drawWrappedText(
                c, label, cx - 46f, nodeY + 18f, 92f, 7.5f, TEXT_DARK,
                bold = true, align = Layout.Alignment.ALIGN_CENTER
            )
        }
        y += roadH + 14f

        // Section 1: Registration, Login & Passkey Security + REAL APK AUTH SCREENSHOT
        y = drawSectionHeader(c, copy.sec1Title, y, copy.isRtl)
        val authCardTop = y
        val authCardRect = RectF(MARGIN, authCardTop, MARGIN + CONTENT_W, 786f)
        drawElevatedCard(c, authCardRect, CARD_WHITE, BORDER_LIGHT)

        val hasShot = authScreenshot != null && !authScreenshot.isRecycled
        val phoneW = 148f
        val phoneH = 264f
        val phoneLeft = authCardRect.right - phoneW - 14f
        val phoneTop = authCardTop + 14f

        if (hasShot) {
            drawPhoneScreenshotFrame(
                c = c,
                screenshot = authScreenshot!!,
                frameRect = RectF(phoneLeft, phoneTop, phoneLeft + phoneW, phoneTop + phoneH),
                badgeText = "GOAT • AUTH",
            )
        } else {
            drawSecurityPadlockGraphic(c, cx = authCardRect.right - 46f, cy = authCardTop + 48f)
        }

        val leftTextMaxW = if (hasShot) (phoneLeft - MARGIN - 48f) else (CONTENT_W - 110f)
        var cy = authCardTop + 14f
        copy.sec1Items.forEachIndexed { idx, (lead, body) ->
            val itemW = if (hasShot) leftTextMaxW else if (idx == 0) CONTENT_W - 108f else CONTENT_W - 48f
            c.drawCircle(MARGIN + 20f, cy + 7.5f, 8.5f, fillPaint(EMERALD_SOFT_BG))
            c.drawCircle(MARGIN + 20f, cy + 7.5f, 8.5f, strokePaint(EMERALD, 1f))
            drawCenteredSingleLine(c, "${idx + 1}", MARGIN + 20f, cy + 10.8f, 8f, EMERALD, bold = true)

            val h1 = drawWrappedText(c, lead, MARGIN + 34f, cy, itemW, 9.4f, NAVY_DARK, bold = true, isRtl = copy.isRtl)
            val h2 = drawWrappedText(c, body, MARGIN + 34f, cy + h1 + 1.5f, itemW, 8.3f, TEXT_MUTED, bold = false, isRtl = copy.isRtl)
            cy += h1 + h2 + 10f
        }

        // 20-Minute Passkey Security Alert Callout Box inside bottom of Auth Card
        val badgeTop = (cy + 4f).coerceIn(authCardTop + 286f, 728f)
        val badgeRect = RectF(MARGIN + 14f, badgeTop, authCardRect.right - 14f, 774f)
        c.drawRoundRect(badgeRect, 9f, 9f, fillPaint(GOLD_SOFT_BG))
        c.drawRoundRect(badgeRect, 9f, 9f, strokePaint(GOLD_DEEP, 1f))
        c.drawRoundRect(RectF(badgeRect.left, badgeRect.top, badgeRect.left + 5f, badgeRect.bottom), 3f, 3f, fillPaint(GOLD))
        drawWrappedText(
            c, copy.passkeyBadge, badgeRect.left + 13f, badgeRect.top + 8f,
            badgeRect.width() - 22f, 8.4f, Color.parseColor("#6B4700"), bold = true, isRtl = copy.isRtl
        )

        drawFooter(c, copy, 1, 4)
        doc.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // PAGE 2: Tap Arena (with Real APK Screenshot) + 9 Boost Packages + Fortune Wheel (Real APK Screenshot)
    // -------------------------------------------------------------------------
    private fun drawPage2TapBoostAndWheel(
        doc: PdfDocument,
        copy: GoatGuideCopy,
        tapScreenshot: Bitmap?,
        gamesScreenshot: Bitmap?,
    ) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 2).create())
        val c = page.canvas
        drawPageBackground(c)
        drawSubPageHeader(c, copy)

        var y = 40f
        y = drawSectionHeader(c, copy.sec2Title, y, copy.isRtl)

        // Tap Arena Card with Real APK Screenshot on Left + Bullets & One-Time Boost Note on Right
        val tapCardH = 194f
        val tapRect = RectF(MARGIN, y, MARGIN + CONTENT_W, y + tapCardH)
        drawElevatedCard(c, tapRect, CARD_WHITE, BORDER_LIGHT)

        val hasTapShot = tapScreenshot != null && !tapScreenshot.isRecycled
        val tapPhoneW = 98f
        val tapPhoneH = 172f
        if (hasTapShot) {
            drawPhoneScreenshotFrame(
                c = c,
                screenshot = tapScreenshot!!,
                frameRect = RectF(MARGIN + 12f, y + 10f, MARGIN + 12f + tapPhoneW, y + 10f + tapPhoneH),
                badgeText = "GOAT • TAP",
            )
        } else {
            drawTapRingIllustration(c, cx = MARGIN + 58f, cy = y + 92f, radius = 40f)
        }

        val bulletsLeft = MARGIN + 124f
        val bulletsW = CONTENT_W - 138f
        var by = y + 12f
        copy.sec2TapBullets.forEach { bullet ->
            val bh = drawWrappedText(
                c, "• $bullet", bulletsLeft, by, bulletsW, 8.4f, TEXT_DARK,
                bold = false, isRtl = copy.isRtl
            )
            by += bh + 5.5f
        }

        // One-Time Per VIP Level Highlight Box inside right side of Tap Card
        val noteTop = (by + 2f).coerceAtMost(y + tapCardH - 46f)
        val noteRect = RectF(bulletsLeft, noteTop, tapRect.right - 12f, y + tapCardH - 10f)
        c.drawRoundRect(noteRect, 7f, 7f, fillPaint(EMERALD_SOFT_BG))
        c.drawRoundRect(noteRect, 7f, 7f, strokePaint(EMERALD, 0.9f))
        drawWrappedText(
            c, copy.boostOneTimeNote, noteRect.left + 9f, noteRect.top + 6f,
            noteRect.width() - 18f, 7.7f, Color.parseColor("#0B5E3E"), bold = true, isRtl = copy.isRtl
        )
        y += tapCardH + 10f

        // 9 Fixed Tap-Tap Boost Packages Table
        drawWrappedText(c, copy.boostTableTitle, MARGIN, y, CONTENT_W, 8.8f, NAVY_MID, bold = true, isRtl = copy.isRtl)
        y += 14f
        val boostRows = listOf(
            listOf("500 ETB", "+12,500", "+62", "+125", "+6,250"),
            listOf("1,000 ETB", "+25,000", "+125", "+250", "+12,500"),
            listOf("2,000 ETB", "+50,000", "+250", "+500", "+25,000"),
            listOf("3,000 ETB", "+75,000", "+375", "+750", "+37,500"),
            listOf("5,000 ETB", "+125,000", "+625", "+1,250", "+62,500"),
            listOf("10,000 ETB", "+250,000", "+1,250", "+2,500", "+125,000"),
            listOf("15,000 ETB", "+375,000", "+1,875", "+3,750", "+187,500"),
            listOf("25,000 ETB", "+625,000", "+3,125", "+6,250", "+312,500"),
            listOf("50,000 ETB", "+1,250,000", "+6,250", "+12,500", "+625,000"),
        )
        y = drawStyledTable(
            c, copy.boostHeaders, boostRows,
            floatArrayOf(96f, 108f, 102f, 102f, CONTENT_W - 408f),
            y, rowH = 16.5f
        )
        y += 12f

        // Section 3: Fortune Bet Wheel + REAL APK GAMES SCREENSHOT
        y = drawSectionHeader(c, copy.sec3Title, y, copy.isRtl)
        val wheelCardRect = RectF(MARGIN, y, MARGIN + CONTENT_W, 786f)
        drawElevatedCard(c, wheelCardRect, CARD_WHITE, BORDER_LIGHT)

        val hasGamesShot = gamesScreenshot != null && !gamesScreenshot.isRecycled
        val gPhoneW = 144f
        val gPhoneH = (wheelCardRect.height() - 28f).coerceAtMost(254f)
        if (hasGamesShot) {
            drawPhoneScreenshotFrame(
                c = c,
                screenshot = gamesScreenshot!!,
                frameRect = RectF(MARGIN + 14f, y + 12f, MARGIN + 14f + gPhoneW, y + 12f + gPhoneH),
                badgeText = "GOAT • GAMES",
            )
        } else {
            drawFortuneWheelIllustration(c, cx = MARGIN + 92f, cy = y + 104f, radius = 64f)
        }

        val rightX = MARGIN + 174f
        val rightW = CONTENT_W - 188f
        var wy = y + 16f

        // Spin badge pill
        val spinBadgeRect = RectF(rightX, wy, rightX + 150f, wy + 22f)
        c.drawRoundRect(spinBadgeRect, 11f, 11f, fillPaint(NAVY_DARK))
        drawCenteredSingleLine(c, "15s SPIN • UP TO 5x", spinBadgeRect.centerX(), spinBadgeRect.centerY() + 3f, 8f, GOLD, bold = true)
        wy += 32f

        // Visual Preset Chips Row (1, 5, 10, 25, 50)
        val presets = listOf("1", "5", "10", "25", "50")
        val chipW = 46f
        presets.forEachIndexed { idx, txt ->
            val cx = rightX + idx * (chipW + 7f)
            val isHighlight = idx == 2
            val r = RectF(cx, wy, cx + chipW, wy + 24f)
            c.drawRoundRect(r, 7f, 7f, fillPaint(if (isHighlight) GOLD else NAVY_MID))
            drawCenteredSingleLine(
                c, txt, r.centerX(), r.centerY() + 3.5f, 9f,
                if (isHighlight) NAVY_DARK else Color.WHITE, bold = true
            )
        }
        wy += 34f

        copy.sec3WheelBullets.forEach { bullet ->
            val bh = drawWrappedText(
                c, "• $bullet", rightX, wy, rightW, 8.8f, TEXT_DARK,
                bold = false, isRtl = copy.isRtl
            )
            wy += bh + 8f
        }

        drawFooter(c, copy, 2, 4)
        doc.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // PAGE 3: Daily Streak + VIP 1-10 (with Real APK Screenshot) + Invitation & Gift (Real APK Screenshot)
    // -------------------------------------------------------------------------
    private fun drawPage3TasksVipAndInvitation(
        doc: PdfDocument,
        copy: GoatGuideCopy,
        tasksVipScreenshot: Bitmap?,
        giftScreenshot: Bitmap?,
    ) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 3).create())
        val c = page.canvas
        drawPageBackground(c)
        drawSubPageHeader(c, copy)

        var y = 40f
        y = drawSectionHeader(c, copy.sec4Title, y, copy.isRtl)

        // 7-Day Streak Pill Bar Card
        val streakCardH = 74f
        val streakRect = RectF(MARGIN, y, MARGIN + CONTENT_W, y + streakCardH)
        drawElevatedCard(c, streakRect, CARD_WHITE, BORDER_LIGHT)
        drawWrappedText(c, copy.streakTitle, MARGIN + 12f, y + 6f, CONTENT_W - 24f, 8.4f, NAVY_MID, bold = true, isRtl = copy.isRtl)

        val streakRewards = listOf("+1", "+1", "+2", "+2", "+3", "+4", "+5")
        val pillGap = 6f
        val pillW = (CONTENT_W - 24f - pillGap * 6f) / 7f
        streakRewards.forEachIndexed { idx, reward ->
            val px = MARGIN + 12f + idx * (pillW + pillGap)
            val pr = RectF(px, y + 21f, px + pillW, y + 48f)
            val isDay7 = idx == 6
            c.drawRoundRect(pr, 6f, 6f, fillPaint(if (isDay7) GOLD else NAVY_MID))
            drawCenteredSingleLine(c, "D${idx + 1}", pr.centerX(), pr.top + 10f, 7f, if (isDay7) NAVY_DARK else Color.parseColor("#A7B8D0"), bold = true)
            drawCenteredSingleLine(c, reward, pr.centerX(), pr.top + 21.5f, 8.6f, if (isDay7) NAVY_DARK else GOLD, bold = true)
        }
        drawWrappedText(
            c, copy.missionsSummary, MARGIN + 12f, y + 52f, CONTENT_W - 24f, 7.6f, TEXT_MUTED,
            bold = false, isRtl = copy.isRtl
        )
        y += streakCardH + 8f

        // VIP Levels Table (Left) + REAL APK VIP LEVELS SCREENSHOT (Right)
        val hasVipShot = tasksVipScreenshot != null && !tasksVipScreenshot.isRecycled
        val vipShotW = if (hasVipShot) 132f else 0f
        val tableW = if (hasVipShot) (CONTENT_W - vipShotW - 12f) else CONTENT_W

        drawWrappedText(c, copy.vipTableTitle, MARGIN, y, tableW, 8.5f, NAVY_MID, bold = true, isRtl = copy.isRtl)
        val tableStartY = y + 13f
        val vipRows = listOf(
            Triple("Starter (L0)", "Free", Pair(1, "5")),
            Triple("GOAT 1", "1,000 ETB", Pair(2, "7")),
            Triple("GOAT 2", "3,500 ETB", Pair(4, "9")),
            Triple("GOAT 3", "7,000 ETB", Pair(6, "11")),
            Triple("GOAT 4", "15,000 ETB", Pair(10, "13")),
            Triple("GOAT 5", "25,000 ETB", Pair(15, "15")),
            Triple("GOAT 6", "50,000 ETB", Pair(25, "18")),
            Triple("GOAT 7", "75,000 ETB", Pair(35, "20")),
            Triple("GOAT 8", "100,000 ETB", Pair(50, "24")),
            Triple("GOAT 9", "150,000 ETB", Pair(70, "28")),
            Triple("GOAT 10", "200,000 ETB", Pair(100, "35")),
        )
        val tableEndY = drawVipProgressTable(c, copy.vipHeaders, vipRows, tableStartY, tableW)

        if (hasVipShot) {
            val shotX = MARGIN + tableW + 12f
            val shotH = (tableEndY - y).coerceIn(200f, 232f)
            drawPhoneScreenshotFrame(
                c = c,
                screenshot = tasksVipScreenshot!!,
                frameRect = RectF(shotX, y + 2f, shotX + vipShotW, y + 2f + shotH),
                badgeText = "GOAT • VIP",
            )
        }
        y = maxOf(tableEndY, if (hasVipShot) y + 236f else tableEndY) + 10f

        // Section 5: CRYSTAL-CLEAR INVITATION & GIFT BONUS + REAL APK GIFT SCREENSHOT
        y = drawSectionHeader(c, copy.sec5Title, y, copy.isRtl)
        val giftCardRect = RectF(MARGIN, y, MARGIN + CONTENT_W, 786f)
        drawElevatedCard(c, giftCardRect, CARD_WHITE, BORDER_LIGHT)

        val hasGiftShot = giftScreenshot != null && !giftScreenshot.isRecycled
        val giftPhoneW = 144f
        val giftPhoneH = (giftCardRect.height() - 48f).coerceAtMost(254f)

        if (hasGiftShot) {
            drawPhoneScreenshotFrame(
                c = c,
                screenshot = giftScreenshot!!,
                frameRect = RectF(MARGIN + 12f, y + 12f, MARGIN + 12f + giftPhoneW, y + 12f + giftPhoneH),
                badgeText = "GOAT • GIFT",
            )
            // +5 COINS badge below phone
            val bonusPill = RectF(MARGIN + 18f, y + 12f + giftPhoneH + 10f, MARGIN + 12f + giftPhoneW - 6f, y + 12f + giftPhoneH + 30f)
            c.drawRoundRect(bonusPill, 10f, 10f, fillPaint(GOLD))
            drawCenteredSingleLine(c, "+5 GOAT COINS", bonusPill.centerX(), bonusPill.centerY() + 3f, 8.2f, NAVY_DARK, bold = true)
        }

        val gRightX = if (hasGiftShot) (MARGIN + 12f + giftPhoneW + 14f) else (MARGIN + 12f)
        val gRightW = giftCardRect.right - gRightX - 12f
        var gy = y + 10f

        val hIntro = drawWrappedText(c, copy.inviteIntro, gRightX, gy, gRightW, 8.3f, NAVY_DARK, bold = true, isRtl = copy.isRtl)
        gy += hIntro + 7f

        // 3 Numbered Step Strips (Inviter -> Friend -> Redeem +5 Coins)
        val stepCards = listOf(
            Triple(copy.inviteStep1Title, copy.inviteStep1Body, GOLD_DEEP),
            Triple(copy.inviteStep2Title, copy.inviteStep2Body, ROYAL_BLUE),
            Triple(copy.inviteStep3Title, copy.inviteStep3Body, EMERALD),
        )
        stepCards.forEach { (stTitle, stBody, accent) ->
            val stTop = gy
            val titleH = drawWrappedText(c, stTitle, gRightX + 12f, stTop + 5f, gRightW - 18f, 8.1f, accent, bold = true, isRtl = copy.isRtl)
            val bodyH = drawWrappedText(c, stBody, gRightX + 12f, stTop + 6f + titleH, gRightW - 18f, 7.6f, TEXT_DARK, bold = false, isRtl = copy.isRtl)
            val boxH = (titleH + bodyH + 12f).coerceAtLeast(38f)
            val sr = RectF(gRightX, stTop, gRightX + gRightW, stTop + boxH)
            c.drawRoundRect(sr, 7f, 7f, strokePaint(accent, 0.9f))
            c.drawRoundRect(RectF(sr.left, sr.top, sr.left + 4f, sr.bottom), 2f, 2f, fillPaint(accent))
            gy = stTop + boxH + 6f
        }

        // Golden Rules Box at bottom right of Invitation card
        val rulesTop = (gy + 2f).coerceAtMost(giftCardRect.bottom - 88f)
        val rulesRect = RectF(gRightX, rulesTop, gRightX + gRightW, giftCardRect.bottom - 10f)
        c.drawRoundRect(rulesRect, 8f, 8f, fillPaint(GOLD_SOFT_BG))
        c.drawRoundRect(rulesRect, 8f, 8f, strokePaint(GOLD_DEEP, 0.9f))
        var ry = rulesRect.top + 6f
        val rtH = drawWrappedText(
            c, copy.inviteRulesTitle, rulesRect.left + 10f, ry, rulesRect.width() - 18f, 8f,
            Color.parseColor("#6B4700"), bold = true, isRtl = copy.isRtl
        )
        ry += rtH + 3f
        copy.inviteRules.forEach { rule ->
            if (ry < rulesRect.bottom - 10f) {
                val rh = drawWrappedText(
                    c, "• $rule", rulesRect.left + 10f, ry, rulesRect.width() - 18f, 7.3f,
                    Color.parseColor("#2B2314"), bold = false, isRtl = copy.isRtl
                )
                ry += rh + 2f
            }
        }

        drawFooter(c, copy, 3, 4)
        doc.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // PAGE 4: 3-Wallet Architecture + Recharge/Transfer + Withdraw (Real APK Screenshot) + Settings
    //         (STRICTLY NO TAX PAYMENT & NO LEADERBOARD!)
    // -------------------------------------------------------------------------
    private fun drawPage4WalletAndWithdrawal(
        doc: PdfDocument,
        copy: GoatGuideCopy,
        walletScreenshot: Bitmap?,
    ) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 4).create())
        val c = page.canvas
        drawPageBackground(c)
        drawSubPageHeader(c, copy)

        var y = 40f
        y = drawSectionHeader(c, copy.sec6Title, y, copy.isRtl)

        // 3 Color-Coded Wallet Architecture Cards
        val wGap = 10f
        val wCardW = (CONTENT_W - wGap * 2f) / 3f
        val wCardH = 84f
        val wallets = listOf(
            Triple(copy.wallet1Title, copy.wallet1Body, GOLD_DEEP),
            Triple(copy.wallet2Title, copy.wallet2Body, EMERALD),
            Triple(copy.wallet3Title, copy.wallet3Body, PURPLE),
        )
        wallets.forEachIndexed { idx, (wTitle, wBody, accent) ->
            val wx = MARGIN + idx * (wCardW + wGap)
            val wr = RectF(wx, y, wx + wCardW, y + wCardH)
            drawElevatedCard(c, wr, CARD_WHITE, BORDER_LIGHT)
            c.drawRoundRect(RectF(wx, y, wx + wCardW, y + 20f), 8f, 8f, fillPaint(accent))
            drawCenteredSingleLine(c, wTitle, wr.centerX(), y + 13.5f, 8f, Color.WHITE, bold = true)
            drawWrappedText(
                c, wBody, wx + 8f, y + 26f, wCardW - 16f, 7.8f, TEXT_DARK,
                bold = false, isRtl = copy.isRtl
            )
        }
        y += wCardH + 8f

        // CBE Recharge & VIP Transfer Split Card
        val splitH = 86f
        val splitW = (CONTENT_W - 10f) / 2f
        val rRect = RectF(MARGIN, y, MARGIN + splitW, y + splitH)
        drawElevatedCard(c, rRect, CARD_WHITE, BORDER_LIGHT)
        c.drawRoundRect(RectF(rRect.left, rRect.top, rRect.left + 4f, rRect.bottom), 2f, 2f, fillPaint(ROYAL_BLUE))
        val rt1 = drawWrappedText(c, copy.rechargeTitle, rRect.left + 12f, rRect.top + 8f, splitW - 20f, 8.5f, ROYAL_BLUE, bold = true, isRtl = copy.isRtl)
        drawWrappedText(c, copy.rechargeBody, rRect.left + 12f, rRect.top + 10f + rt1, splitW - 20f, 7.6f, TEXT_MUTED, bold = false, isRtl = copy.isRtl)

        val vRect = RectF(MARGIN + splitW + 10f, y, MARGIN + CONTENT_W, y + splitH)
        drawElevatedCard(c, vRect, CARD_WHITE, BORDER_LIGHT)
        c.drawRoundRect(RectF(vRect.left, vRect.top, vRect.left + 4f, vRect.bottom), 2f, 2f, fillPaint(GOLD_DEEP))
        val vt1 = drawWrappedText(c, copy.vipTransferTitle, vRect.left + 12f, vRect.top + 8f, splitW - 20f, 8.5f, GOLD_DEEP, bold = true, isRtl = copy.isRtl)
        drawWrappedText(c, copy.vipTransferBody, vRect.left + 12f, vRect.top + 10f + vt1, splitW - 20f, 7.6f, TEXT_MUTED, bold = false, isRtl = copy.isRtl)
        y += splitH + 12f

        // Section 7: Clean Withdrawal Flow (0-72 Hours — ZERO tax mention!) + REAL APK WALLET SCREENSHOT
        y = drawSectionHeader(c, copy.sec7Title, y, copy.isRtl)
        val wdCardTop = y
        val wdCardH = 310f
        val wdRect = RectF(MARGIN, wdCardTop, MARGIN + CONTENT_W, wdCardTop + wdCardH)
        drawElevatedCard(c, wdRect, CARD_WHITE, EMERALD)

        val hasWalletShot = walletScreenshot != null && !walletScreenshot.isRecycled
        val wPhoneW = 154f
        val wPhoneH = 274f
        val wPhoneLeft = wdRect.right - wPhoneW - 14f
        if (hasWalletShot) {
            drawPhoneScreenshotFrame(
                c = c,
                screenshot = walletScreenshot!!,
                frameRect = RectF(wPhoneLeft, wdCardTop + 14f, wPhoneLeft + wPhoneW, wdCardTop + 14f + wPhoneH),
                badgeText = "GOAT • WALLET",
            )
        }

        val wdLeftW = if (hasWalletShot) (wPhoneLeft - MARGIN - 24f) else (CONTENT_W - 28f)

        // Payout Channel Badges (2x2 clean grid when screenshot is shown, 4-across otherwise)
        val badgeColors = listOf(
            Color.parseColor("#009FE3"),
            Color.parseColor("#6B2D8B"),
            Color.parseColor("#1F3C88"),
            Color.parseColor("#00897B"),
        )
        var wy = wdCardTop + 14f
        if (hasWalletShot) {
            val cols = 2
            val bGap = 8f
            val bW = (wdLeftW - bGap) / cols
            copy.withdrawBadges.forEachIndexed { idx, name ->
                val col = idx % cols
                val row = idx / cols
                val bx = MARGIN + 14f + col * (bW + bGap)
                val by = wy + row * 28f
                val br = RectF(bx, by, bx + bW, by + 22f)
                c.drawRoundRect(br, 8f, 8f, fillPaint(badgeColors[idx % badgeColors.size]))
                drawCenteredSingleLine(c, name, br.centerX(), br.centerY() + 3f, 8.2f, Color.WHITE, bold = true)
            }
            wy += 64f
        } else {
            val badgeGap = 8f
            val bW = (wdLeftW - badgeGap * 3f) / 4f
            copy.withdrawBadges.forEachIndexed { idx, name ->
                val bx = MARGIN + 14f + idx * (bW + badgeGap)
                val br = RectF(bx, wy, bx + bW, wy + 24f)
                c.drawRoundRect(br, 10f, 10f, fillPaint(badgeColors[idx % badgeColors.size]))
                drawCenteredSingleLine(c, name, br.centerX(), br.centerY() + 3.5f, 8.5f, Color.WHITE, bold = true)
            }
            wy += 36f
        }

        copy.withdrawSteps.forEachIndexed { idx, (stepTitle, stepBody) ->
            c.drawCircle(MARGIN + 22f, wy + 8f, 9f, fillPaint(NAVY_DARK))
            drawCenteredSingleLine(c, "${idx + 1}", MARGIN + 22f, wy + 11.2f, 8.2f, GOLD, bold = true)
            val sh1 = drawWrappedText(c, stepTitle, MARGIN + 38f, wy, wdLeftW - 26f, 9f, NAVY_DARK, bold = true, isRtl = copy.isRtl)
            val sh2 = drawWrappedText(c, stepBody, MARGIN + 38f, wy + sh1 + 2f, wdLeftW - 26f, 8.2f, TEXT_MUTED, bold = false, isRtl = copy.isRtl)
            wy += sh1 + sh2 + 12f
        }
        y = wdCardTop + wdCardH + 12f

        // Section 8: Push Notifications, In-App Updates & Support (NO Leaderboard mention!)
        y = drawSectionHeader(c, copy.sec8Title, y, copy.isRtl)
        val s8Rect = RectF(MARGIN, y, MARGIN + CONTENT_W, 786f)
        drawElevatedCard(c, s8Rect, NAVY_DARK, GOLD)
        var s8y = y + 12f
        copy.sec8Bullets.forEach { b ->
            val bh = drawWrappedText(
                c, "★  $b", MARGIN + 14f, s8y, CONTENT_W - 28f, 8.4f, Color.parseColor("#EEF3FA"),
                bold = false, isRtl = copy.isRtl
            )
            s8y += bh + 8f
        }

        drawFooter(c, copy, 4, 4)
        doc.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // SMARTPHONE MOCKUP FRAME FOR LIVE CAPTURED APK SCREENSHOTS
    // -------------------------------------------------------------------------
    private fun drawPhoneScreenshotFrame(
        c: Canvas,
        screenshot: Bitmap,
        frameRect: RectF,
        badgeText: String,
    ) {
        val outerRadius = 15f
        val bezel = 4.5f
        val topBezel = 11f
        val bottomBezel = 10f

        // Soft drop shadow
        c.drawRoundRect(
            RectF(frameRect.left + 2.5f, frameRect.top + 3.5f, frameRect.right + 2.5f, frameRect.bottom + 3.5f),
            outerRadius,
            outerRadius,
            fillPaint(Color.argb(42, 11, 19, 32)),
        )

        // Metallic phone chassis
        c.drawRoundRect(frameRect, outerRadius, outerRadius, fillPaint(Color.parseColor("#0D1524")))
        c.drawRoundRect(frameRect, outerRadius, outerRadius, strokePaint(GOLD, 1.3f))

        // Speaker slot & camera punch-dot on top bezel
        val speakerW = frameRect.width() * 0.24f
        c.drawRoundRect(
            RectF(
                frameRect.centerX() - speakerW / 2f,
                frameRect.top + 4.2f,
                frameRect.centerX() + speakerW / 2f,
                frameRect.top + 6.8f,
            ),
            2f,
            2f,
            fillPaint(Color.parseColor("#2B3B54")),
        )
        c.drawCircle(frameRect.centerX() + speakerW / 2f + 6f, frameRect.top + 5.5f, 1.8f, fillPaint(Color.parseColor("#3B5175")))

        // Inner rounded screen area
        val screenRect = RectF(
            frameRect.left + bezel,
            frameRect.top + topBezel,
            frameRect.right - bezel,
            frameRect.bottom - bottomBezel,
        )
        val screenPath = Path().apply {
            addRoundRect(screenRect, 10f, 10f, Path.Direction.CW)
        }

        // Top-aligned aspect-fit crop so the top header & hero UI of the APK screenshot are never clipped
        val bmpW = screenshot.width.coerceAtLeast(1)
        val bmpH = screenshot.height.coerceAtLeast(1)
        val targetRatio = screenRect.width() / screenRect.height().coerceAtLeast(1f)
        val srcRatio = bmpW.toFloat() / bmpH.toFloat()
        val srcRect = if (srcRatio > targetRatio) {
            // Bitmap is wider -> center horizontally, full height
            val cropW = (bmpH * targetRatio).toInt().coerceIn(1, bmpW)
            val left = (bmpW - cropW) / 2
            Rect(left, 0, left + cropW, bmpH)
        } else {
            // Bitmap is taller -> full width, top-aligned crop
            val cropH = (bmpW / targetRatio).toInt().coerceIn(1, bmpH)
            Rect(0, 0, bmpW, cropH)
        }

        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.save()
        c.clipPath(screenPath)
        c.drawRect(screenRect, fillPaint(NAVY_DARK))
        c.drawBitmap(screenshot, srcRect, screenRect, bmpPaint)
        c.restore()

        // Crisp subtle inner screen border
        c.drawRoundRect(screenRect, 10f, 10f, strokePaint(Color.argb(80, 255, 255, 255), 0.6f))

        // Bottom gesture indicator pill
        val homeW = frameRect.width() * 0.30f
        c.drawRoundRect(
            RectF(
                frameRect.centerX() - homeW / 2f,
                frameRect.bottom - 5.5f,
                frameRect.centerX() + homeW / 2f,
                frameRect.bottom - 3.3f,
            ),
            1.5f,
            1.5f,
            fillPaint(Color.parseColor("#556A8A")),
        )

        // Small golden live-screen caption pill overlapping bottom-right of bezel
        val pillW = (frameRect.width() * 0.72f).coerceAtMost(96f)
        val pillH = 14f
        val pillRect = RectF(
            frameRect.centerX() - pillW / 2f,
            frameRect.bottom - 8f,
            frameRect.centerX() + pillW / 2f,
            frameRect.bottom - 8f + pillH,
        )
        c.drawRoundRect(pillRect, 7f, 7f, fillPaint(NAVY_DARK))
        c.drawRoundRect(pillRect, 7f, 7f, strokePaint(GOLD, 0.9f))
        drawCenteredSingleLine(c, badgeText, pillRect.centerX(), pillRect.centerY() + 2.6f, 6.6f, GOLD, bold = true)
    }

    // -------------------------------------------------------------------------
    // CUSTOM VECTOR GRAPHICS & FALLBACK ILLUSTRATIONS
    // -------------------------------------------------------------------------
    private fun drawGoatEmblem(c: Canvas, cx: Float, cy: Float, radius: Float) {
        val shield = Path().apply {
            moveTo(cx, cy - radius)
            lineTo(cx + radius * 0.84f, cy - radius * 0.56f)
            lineTo(cx + radius * 0.72f, cy + radius * 0.34f)
            quadTo(cx, cy + radius * 1.04f, cx, cy + radius * 1.04f)
            quadTo(cx, cy + radius * 1.04f, cx - radius * 0.72f, cy + radius * 0.34f)
            lineTo(cx - radius * 0.84f, cy - radius * 0.56f)
            close()
        }
        val grad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx - radius, cy - radius, cx + radius, cy + radius, GOLD, GOLD_DEEP, Shader.TileMode.CLAMP)
        }
        c.drawPath(shield, grad)
        c.drawPath(shield, strokePaint(Color.WHITE, 1.5f))

        c.drawCircle(cx, cy - 2f, radius * 0.52f, fillPaint(NAVY_DARK))
        c.drawCircle(cx, cy - 2f, radius * 0.52f, strokePaint(GOLD, 1.5f))
        drawCenteredSingleLine(c, "GOAT", cx, cy + 3f, 12f, GOLD, bold = true)
    }

    private fun drawSecurityPadlockGraphic(c: Canvas, cx: Float, cy: Float) {
        c.drawCircle(cx, cy, 30f, fillPaint(EMERALD_SOFT_BG))
        c.drawCircle(cx, cy, 30f, strokePaint(EMERALD, 1.6f))
        val shackle = RectF(cx - 10f, cy - 18f, cx + 10f, cy + 2f)
        c.drawArc(shackle, 180f, 180f, false, strokePaint(NAVY_DARK, 3f))
        c.drawRoundRect(RectF(cx - 14f, cy - 6f, cx + 14f, cy + 16f), 4f, 4f, fillPaint(NAVY_DARK))
        c.drawCircle(cx, cy + 3f, 3f, fillPaint(GOLD))
        c.drawRect(cx - 1.3f, cy + 4f, cx + 1.3f, cy + 11f, fillPaint(GOLD))
    }

    private fun drawTapRingIllustration(c: Canvas, cx: Float, cy: Float, radius: Float) {
        val arcRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        c.drawCircle(cx, cy, radius, strokePaint(BORDER_LIGHT, 6f))
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
            color = GOLD
        }
        c.drawArc(arcRect, -90f, 285f, false, arcPaint)
        c.drawCircle(cx, cy, radius - 9f, fillPaint(NAVY_DARK))
        drawCenteredSingleLine(c, "200", cx, cy - 1f, 14f, GOLD, bold = true)
        drawCenteredSingleLine(c, "TAPS = 1", cx, cy + 11f, 6.8f, Color.WHITE, bold = true)
    }

    private fun drawFortuneWheelIllustration(c: Canvas, cx: Float, cy: Float, radius: Float) {
        val slices = listOf(
            "0x" to Color.parseColor("#B71C1C"),
            "2x" to Color.parseColor("#00895A"),
            "0x" to Color.parseColor("#2B343D"),
            "1.5x" to Color.parseColor("#1F3C88"),
            "0x" to Color.parseColor("#C62828"),
            "3x" to Color.parseColor("#D98B00"),
            "0.5x" to Color.parseColor("#5E35B1"),
            "5x" to Color.parseColor("#00B876"),
        )
        val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val sweep = 360f / slices.size
        slices.forEachIndexed { idx, (label, color) ->
            val startAngle = -90f + idx * sweep
            c.drawArc(oval, startAngle, sweep, true, fillPaint(color))
            c.drawArc(oval, startAngle, sweep, true, strokePaint(Color.WHITE, 1.2f))
            val midRad = Math.toRadians((startAngle + sweep / 2f).toDouble())
            val tx = cx + (radius * 0.66f) * cos(midRad).toFloat()
            val ty = cy + (radius * 0.66f) * sin(midRad).toFloat() + 3f
            drawCenteredSingleLine(c, label, tx, ty, 7.6f, Color.WHITE, bold = true)
        }
        c.drawCircle(cx, cy, radius, strokePaint(GOLD, 4f))
        c.drawCircle(cx, cy, 17f, fillPaint(NAVY_DARK))
        c.drawCircle(cx, cy, 17f, strokePaint(GOLD, 2.5f))
        drawCenteredSingleLine(c, "$", cx, cy + 4.5f, 12f, GOLD, bold = true)
    }

    private fun drawVipProgressTable(
        c: Canvas,
        headers: List<String>,
        rows: List<Triple<String, String, Pair<Int, String>>>,
        startY: Float,
        tableW: Float = CONTENT_W,
    ): Float {
        val compact = tableW < CONTENT_W - 40f
        val colW = if (compact) {
            floatArrayOf(72f, 76f, 174f, (tableW - 322f).coerceAtLeast(48f))
        } else {
            floatArrayOf(92f, 100f, 245f, CONTENT_W - 437f)
        }
        val rowH = 17.5f
        var y = startY

        c.drawRoundRect(RectF(MARGIN, y, MARGIN + tableW, y + rowH + 2f), 5f, 5f, fillPaint(NAVY_MID))
        var cx = MARGIN + 6f
        headers.forEachIndexed { i, h ->
            drawSingleLine(c, h, cx, y + 13f, if (compact) 7.1f else 7.8f, GOLD, bold = true)
            cx += colW[i]
        }
        y += rowH + 2f

        rows.forEachIndexed { idx, (tier, price, multAndSpins) ->
            val (mult, spins) = multAndSpins
            val bg = if (idx % 2 == 1) Color.parseColor("#EEF3FA") else CARD_WHITE
            c.drawRect(MARGIN, y, MARGIN + tableW, y + rowH, fillPaint(bg))
            c.drawLine(MARGIN, y + rowH, MARGIN + tableW, y + rowH, strokePaint(BORDER_LIGHT, 0.5f))

            drawSingleLine(c, tier, MARGIN + 6f, y + 12f, if (compact) 7.4f else 8f, NAVY_DARK, bold = true)
            drawSingleLine(c, price, MARGIN + colW[0] + 6f, y + 12f, if (compact) 7.3f else 8f, TEXT_DARK, bold = false)

            val barX = MARGIN + colW[0] + colW[1] + 6f
            val barMaxW = if (compact) 114f else 148f
            val barFillW = ((mult / 100f).coerceIn(0.06f, 1f)) * barMaxW
            c.drawRoundRect(RectF(barX, y + 5f, barX + barMaxW, y + 12f), 3.5f, 3.5f, fillPaint(BORDER_LIGHT))
            val barGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(barX, y, barX + barMaxW, y, GOLD, EMERALD, Shader.TileMode.CLAMP)
            }
            c.drawRoundRect(RectF(barX, y + 5f, barX + barFillW, y + 12f), 3.5f, 3.5f, barGrad)
            drawSingleLine(c, "${mult}x", barX + barMaxW + 6f, y + 12f, if (compact) 7.4f else 8f, EMERALD, bold = true)

            drawSingleLine(c, spins, MARGIN + colW[0] + colW[1] + colW[2] + 6f, y + 12f, if (compact) 7.4f else 8f, TEXT_MUTED, bold = true)
            y += rowH
        }
        return y
    }

    private fun drawStyledTable(
        c: Canvas,
        headers: List<String>,
        rows: List<List<String>>,
        colW: FloatArray,
        startY: Float,
        rowH: Float,
    ): Float {
        var y = startY
        c.drawRoundRect(RectF(MARGIN, y, MARGIN + CONTENT_W, y + rowH + 2f), 5f, 5f, fillPaint(NAVY_MID))
        var hx = MARGIN + 8f
        headers.forEachIndexed { i, h ->
            drawSingleLine(c, h, hx, y + 12.5f, 7.8f, GOLD, bold = true)
            hx += colW[i]
        }
        y += rowH + 2f

        rows.forEachIndexed { rIdx, row ->
            val bg = if (rIdx % 2 == 1) Color.parseColor("#EEF3FA") else CARD_WHITE
            c.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + rowH, fillPaint(bg))
            c.drawLine(MARGIN, y + rowH, MARGIN + CONTENT_W, y + rowH, strokePaint(BORDER_LIGHT, 0.5f))
            var rx = MARGIN + 8f
            row.forEachIndexed { cIdx, cell ->
                val color = if (cIdx == 1) EMERALD else if (cIdx == 0) NAVY_DARK else TEXT_DARK
                drawSingleLine(c, cell, rx, y + 11.8f, 7.9f, color, bold = cIdx <= 1)
                rx += colW[cIdx]
            }
            y += rowH
        }
        return y
    }

    // -------------------------------------------------------------------------
    // SHARED LAYOUT & TEXT HELPERS (Full Unicode + RTL Support via StaticLayout)
    // -------------------------------------------------------------------------
    private fun drawPageBackground(c: Canvas) {
        c.drawRect(0f, 0f, PAGE_W.toFloat(), PAGE_H.toFloat(), fillPaint(PAGE_BG))
    }

    private fun drawSubPageHeader(c: Canvas, copy: GoatGuideCopy) {
        c.drawRect(0f, 0f, PAGE_W.toFloat(), 26f, fillPaint(NAVY_DARK))
        c.drawRect(0f, 26f, PAGE_W.toFloat(), 28.5f, fillPaint(GOLD))
        drawSingleLine(
            c, "${copy.coverTitle}  •  ${copy.language.nativeLabel}",
            MARGIN, 17.5f, 8.3f, Color.parseColor("#D8E2F0"), bold = true
        )
    }

    private fun drawSectionHeader(c: Canvas, title: String, y: Float, isRtl: Boolean): Float {
        val barH = 21f
        val rect = RectF(MARGIN, y, MARGIN + CONTENT_W, y + barH)
        val grad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.top, NAVY_DARK, NAVY_CARD, Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(rect, 6f, 6f, grad)
        val accentRect = if (isRtl) {
            RectF(rect.right - 5f, rect.top, rect.right, rect.bottom)
        } else {
            RectF(rect.left, rect.top, rect.left + 5f, rect.bottom)
        }
        c.drawRoundRect(accentRect, 3f, 3f, fillPaint(GOLD))
        drawWrappedText(
            c, title, rect.left + 12f, rect.top + 4.5f, rect.width() - 24f, 9.4f, Color.WHITE,
            bold = true, isRtl = isRtl
        )
        return y + barH + 8f
    }

    private fun drawFooter(c: Canvas, copy: GoatGuideCopy, pageNum: Int, totalPages: Int) {
        val lineY = PAGE_H - 34f
        c.drawLine(MARGIN, lineY, PAGE_W - MARGIN, lineY, strokePaint(BORDER_LIGHT, 0.8f))
        drawSingleLine(c, copy.footerText, MARGIN, PAGE_H - 17f, 7.6f, TEXT_MUTED, bold = false)
        val pg = copy.pageLabel(pageNum, totalPages)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 7.8f
            color = NAVY_MID
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        c.drawText(pg, PAGE_W - MARGIN, PAGE_H - 17f, paint)
    }

    private fun drawElevatedCard(c: Canvas, rect: RectF, fillColor: Int, strokeColor: Int) {
        c.drawRoundRect(RectF(rect.left + 1.5f, rect.top + 2f, rect.right + 1.5f, rect.bottom + 2f), 10f, 10f, fillPaint(Color.argb(18, 11, 19, 32)))
        c.drawRoundRect(rect, 10f, 10f, fillPaint(fillColor))
        c.drawRoundRect(rect, 10f, 10f, strokePaint(strokeColor, 0.9f))
    }

    private fun drawWrappedText(
        c: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        textSizeSp: Float,
        color: Int,
        bold: Boolean,
        isRtl: Boolean = false,
        align: Layout.Alignment? = null,
    ): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSizeSp
            this.color = color
            this.typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val effectiveAlign = align ?: if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, tp, width.toInt().coerceAtLeast(16))
            .setAlignment(effectiveAlign)
            .setLineSpacing(1.2f, 1.03f)
            .setIncludePad(false)
            .build()
        c.save()
        c.translate(x, y)
        layout.draw(c)
        c.restore()
        return layout.height.toFloat()
    }

    private fun drawSingleLine(c: Canvas, text: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        c.drawText(text, x, y, p)
    }

    private fun drawCenteredSingleLine(c: Canvas, text: String, cx: Float, y: Float, size: Float, color: Int, bold: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        c.drawText(text, cx, y, p)
    }

    private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    private fun strokePaint(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        this.color = color
    }
}
