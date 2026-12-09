package com.example.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.localization.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates a high-graphic, 4-page illustrated PDF user guide natively on Android using
 * [PdfDocument], [Canvas], vector illustrations, gradients, charts, and full Unicode/RTL
 * text shaping via [StaticLayout] for all 8 supported GOAT languages.
 *
 * Strictly omits withdrawal tax payment details and leaderboard/rankings per PDF specification.
 */
object GoatGuidePdfGenerator {
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 34f
    private const val CONTENT_W = PAGE_W - (MARGIN * 2f)
    private const val GUIDE_PDF_VERSION = 3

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
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val guidesDir = File(context.cacheDir, "guides").apply { mkdirs() }
            val outFile = File(guidesDir, "GOAT_Guide_${language.code}_v${GUIDE_PDF_VERSION}.pdf")
            val copy = GoatGuideStrings.forLanguage(language)

            val doc = PdfDocument()
            try {
                drawPage1CoverAndAuth(doc, copy)
                drawPage2TapBoostAndWheel(doc, copy)
                drawPage3TasksVipAndInvitation(doc, copy)
                drawPage4WalletAndWithdrawal(doc, copy)

                FileOutputStream(outFile).use { fos ->
                    doc.writeTo(fos)
                    fos.flush()
                }
            } finally {
                doc.close()
            }
            outFile
        }.getOrNull()
    }

    // -------------------------------------------------------------------------
    // PAGE 1: Hero Cover Banner + 4 KPI Cards + 5-Step Journey + Registration
    // -------------------------------------------------------------------------
    private fun drawPage1CoverAndAuth(doc: PdfDocument, copy: GoatGuideCopy) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        val c = page.canvas
        drawPageBackground(c)

        // Hero Dark Gradient Cover Banner
        val heroH = 196f
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, PAGE_W.toFloat(), heroH, NAVY_DARK, NAVY_MID, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, PAGE_W.toFloat(), heroH, heroPaint)

        // Decorative glowing gold orbs & rings
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(495f, 92f, 118f, Color.argb(95, 245, 183, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        c.drawCircle(495f, 92f, 118f, glowPaint)
        val ringStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.argb(65, 245, 183, 0)
        }
        c.drawCircle(495f, 92f, 66f, ringStroke)
        c.drawCircle(495f, 92f, 82f, ringStroke)

        // Vector GOAT Golden Shield Emblem on right side of hero
        drawGoatEmblem(c, cx = 495f, cy = 92f, radius = 44f)

        // Gold accent stripe at bottom of hero
        c.drawRect(0f, heroH - 4f, PAGE_W.toFloat(), heroH, fillPaint(GOLD))

        // Language pill inside cover
        val pillRect = RectF(MARGIN, 24f, MARGIN + 126f, 44f)
        c.drawRoundRect(pillRect, 10f, 10f, fillPaint(Color.argb(45, 245, 183, 0)))
        c.drawRoundRect(pillRect, 10f, 10f, strokePaint(GOLD, 1f))
        drawCenteredSingleLine(
            c, "${copy.language.shortBadge} • ${copy.language.nativeLabel}",
            pillRect.centerX(), pillRect.centerY() + 3.5f, 9f, GOLD, bold = true
        )

        // Cover Title & Subtitle
        drawWrappedText(
            c, copy.coverTitle, MARGIN, 56f, 380f, 22f, GOLD,
            bold = true, isRtl = copy.isRtl
        )
        drawWrappedText(
            c, copy.coverSubtitle, MARGIN, 92f, 380f, 11.5f, Color.WHITE,
            bold = false, isRtl = copy.isRtl
        )
        drawWrappedText(
            c, copy.coverTagline, MARGIN, 134f, 385f, 8.6f, Color.parseColor("#A7B8D0"),
            bold = false, isRtl = copy.isRtl
        )

        // 4 KPI Metric Cards Row
        var y = heroH + 18f
        val kpis = listOf(
            Triple(copy.kpiTapsTitle, copy.kpiTapsVal, GOLD_DEEP),
            Triple(copy.kpiCoinTitle, copy.kpiCoinVal, EMERALD),
            Triple(copy.kpiRechargeTitle, copy.kpiRechargeVal, ROYAL_BLUE),
            Triple(copy.kpiWithdrawTitle, copy.kpiWithdrawVal, PURPLE),
        )
        val gap = 10f
        val kpiW = (CONTENT_W - gap * 3f) / 4f
        val kpiH = 62f
        kpis.forEachIndexed { idx, (title, value, accent) ->
            val left = MARGIN + idx * (kpiW + gap)
            val rect = RectF(left, y, left + kpiW, y + kpiH)
            drawElevatedCard(c, rect, CARD_WHITE, BORDER_LIGHT)
            c.drawRoundRect(RectF(left, y, left + kpiW, y + 5f), 4f, 4f, fillPaint(accent))
            drawCenteredSingleLine(c, title, rect.centerX(), y + 23f, 7.6f, TEXT_MUTED, bold = true)
            drawCenteredSingleLine(c, value, rect.centerX(), y + 44f, 10f, TEXT_DARK, bold = true)
        }
        y += kpiH + 18f

        // 5-Step Journey Roadmap Infographic Card
        val roadH = 104f
        val roadRect = RectF(MARGIN, y, MARGIN + CONTENT_W, y + roadH)
        drawElevatedCard(c, roadRect, CARD_WHITE, BORDER_LIGHT)
        drawCenteredSingleLine(c, copy.roadmapHeading, roadRect.centerX(), y + 22f, 9.5f, NAVY_MID, bold = true)

        val stepCount = copy.roadmapSteps.size.coerceAtLeast(1)
        val nodeSpacing = (CONTENT_W - 60f) / (stepCount - 1).coerceAtLeast(1)
        val nodeY = y + 54f
        // Connecting gradient line
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 3f
            shader = LinearGradient(MARGIN + 30f, nodeY, MARGIN + CONTENT_W - 30f, nodeY, GOLD, EMERALD, Shader.TileMode.CLAMP)
        }
        c.drawLine(MARGIN + 30f, nodeY, MARGIN + CONTENT_W - 30f, nodeY, linePaint)

        copy.roadmapSteps.forEachIndexed { i, label ->
            val cx = MARGIN + 30f + i * nodeSpacing
            val nodeColor = if (i % 2 == 0) GOLD else EMERALD
            c.drawCircle(cx, nodeY, 16f, fillPaint(NAVY_DARK))
            c.drawCircle(cx, nodeY, 16f, strokePaint(nodeColor, 2.2f))
            drawCenteredSingleLine(c, "${i + 1}", cx, nodeY + 4f, 10.5f, nodeColor, bold = true)
            drawWrappedText(
                c, label, cx - 46f, nodeY + 21f, 92f, 7.8f, TEXT_DARK,
                bold = true, align = Layout.Alignment.ALIGN_CENTER
            )
        }
        y += roadH + 18f

        // Section 1: Registration, Login & Passkey Security
        y = drawSectionHeader(c, copy.sec1Title, y, copy.isRtl)
        val authCardTop = y
        val authCardRect = RectF(MARGIN, authCardTop, MARGIN + CONTENT_W, 774f)
        drawElevatedCard(c, authCardRect, CARD_WHITE, BORDER_LIGHT)

        // Draw Vector Security Shield on top-right of Auth Card
        drawSecurityPadlockGraphic(c, cx = MARGIN + CONTENT_W - 46f, cy = authCardTop + 48f)

        var cy = authCardTop + 16f
        copy.sec1Items.forEachIndexed { idx, (lead, body) ->
            val textW = if (idx == 0) CONTENT_W - 108f else CONTENT_W - 32f
            // Number badge
            c.drawCircle(MARGIN + 22f, cy + 8f, 9f, fillPaint(EMERALD_SOFT_BG))
            c.drawCircle(MARGIN + 22f, cy + 8f, 9f, strokePaint(EMERALD, 1f))
            drawCenteredSingleLine(c, "${idx + 1}", MARGIN + 22f, cy + 11.5f, 8.5f, EMERALD, bold = true)

            val h1 = drawWrappedText(c, lead, MARGIN + 38f, cy, textW - 22f, 10f, NAVY_DARK, bold = true, isRtl = copy.isRtl)
            val h2 = drawWrappedText(c, body, MARGIN + 38f, cy + h1 + 2f, textW - 22f, 9f, TEXT_MUTED, bold = false, isRtl = copy.isRtl)
            cy += h1 + h2 + 16f
        }

        // 20-Minute Passkey Security Alert Callout Box inside Auth Card
        val badgeRect = RectF(MARGIN + 16f, (cy + 4f).coerceAtMost(714f), MARGIN + CONTENT_W - 16f, 758f)
        c.drawRoundRect(badgeRect, 10f, 10f, fillPaint(GOLD_SOFT_BG))
        c.drawRoundRect(badgeRect, 10f, 10f, strokePaint(GOLD_DEEP, 1f))
        c.drawRoundRect(RectF(badgeRect.left, badgeRect.top, badgeRect.left + 5f, badgeRect.bottom), 3f, 3f, fillPaint(GOLD))
        drawWrappedText(
            c, copy.passkeyBadge, badgeRect.left + 14f, badgeRect.top + 10f,
            badgeRect.width() - 24f, 8.8f, Color.parseColor("#6B4700"), bold = true, isRtl = copy.isRtl
        )

        drawFooter(c, copy, 1, 4)
        doc.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // PAGE 2: Tap Arena Shield Graphic + 9 Boost Packages + Fortune Wheel Graphic
    // -------------------------------------------------------------------------
    private fun drawPage2TapBoostAndWheel(doc: PdfDocument, copy: GoatGuideCopy) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 2).create())
        val c = page.canvas
        drawPageBackground(c)
        drawSubPageHeader(c, copy)

        var y = 44f
        y = drawSectionHeader(c, copy.sec2Title, y, copy.isRtl)

        // Tap Arena Graphic + Bullets Card
        val tapCardH = 122f
        val tapRect = RectF(MARGIN, y, MARGIN + CONTENT_W, y + tapCardH)
        drawElevatedCard(c, tapRect, CARD_WHITE, BORDER_LIGHT)
        drawTapRingIllustration(c, cx = MARGIN + 58f, cy = y + 61f, radius = 40f)

        var by = y + 14f
        copy.sec2TapBullets.forEach { bullet ->
            val bh = drawWrappedText(
                c, "• $bullet", MARGIN + 114f, by, CONTENT_W - 130f, 8.9f, TEXT_DARK,
                bold = false, isRtl = copy.isRtl
            )
            by += bh + 7f
        }
        y += tapCardH + 12f

        // 9 Fixed Tap-Tap Boost Packages Table Card
        drawWrappedText(c, copy.boostTableTitle, MARGIN, y, CONTENT_W, 9.2f, NAVY_MID, bold = true, isRtl = copy.isRtl)
        y += 16f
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
            y, rowH = 20f
        )

        // One-Time Per VIP Level Highlight Box
        val noteRect = RectF(MARGIN, y + 4f, MARGIN + CONTENT_W, y + 44f)
        c.drawRoundRect(noteRect, 8f, 8f, fillPaint(EMERALD_SOFT_BG))
        c.drawRoundRect(noteRect, 8f, 8f, strokePaint(EMERALD, 1f))
        drawWrappedText(
            c, copy.boostOneTimeNote, noteRect.left + 12f, noteRect.top + 8f,
            noteRect.width() - 24f, 8.4f, Color.parseColor("#0B5E3E"), bold = true, isRtl = copy.isRtl
        )
        y += 58f

        // Section 3: Fortune Bet Wheel with Full Vector Wheel Graphic
        y = drawSectionHeader(c, copy.sec3Title, y, copy.isRtl)
        val wheelCardRect = RectF(MARGIN, y, MARGIN + CONTENT_W, 774f)
        drawElevatedCard(c, wheelCardRect, CARD_WHITE, BORDER_LIGHT)

        // Draw 8-Slice Colorful Fortune Wheel on Left
        drawFortuneWheelIllustration(c, cx = MARGIN + 92f, cy = y + 98f, radius = 66f)

        // Spin badge pill under wheel
        val spinBadgeRect = RectF(MARGIN + 18f, y + 178f, MARGIN + 168f, y + 198f)
        c.drawRoundRect(spinBadgeRect, 10f, 10f, fillPaint(NAVY_DARK))
        drawCenteredSingleLine(c, "15s SPIN • UP TO 5x", spinBadgeRect.centerX(), spinBadgeRect.centerY() + 3f, 8f, GOLD, bold = true)

        // Bet chips visual + Bullets on right side
        val rightX = MARGIN + 186f
        val rightW = CONTENT_W - 200f
        var wy = y + 16f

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
                c, "• $bullet", rightX, wy, rightW, 8.9f, TEXT_DARK,
                bold = false, isRtl = copy.isRtl
            )
            wy += bh + 8f
        }

        drawFooter(c, copy, 2, 4)
        doc.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // PAGE 3: Daily Streak & VIP 1-10 Chart + Crystal-Clear Invitation & Gift
    // -------------------------------------------------------------------------
    private fun drawPage3TasksVipAndInvitation(doc: PdfDocument, copy: GoatGuideCopy) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 3).create())
        val c = page.canvas
        drawPageBackground(c)
        drawSubPageHeader(c, copy)

        var y = 44f
        y = drawSectionHeader(c, copy.sec4Title, y, copy.isRtl)

        // 7-Day Streak Pill Bar Card
        val streakCardH = 88f
        val streakRect = RectF(MARGIN, y, MARGIN + CONTENT_W, y + streakCardH)
        drawElevatedCard(c, streakRect, CARD_WHITE, BORDER_LIGHT)
        drawWrappedText(c, copy.streakTitle, MARGIN + 12f, y + 8f, CONTENT_W - 24f, 8.8f, NAVY_MID, bold = true, isRtl = copy.isRtl)

        val streakRewards = listOf("+1", "+1", "+2", "+2", "+3", "+4", "+5")
        val pillGap = 6f
        val pillW = (CONTENT_W - 24f - pillGap * 6f) / 7f
        streakRewards.forEachIndexed { idx, reward ->
            val px = MARGIN + 12f + idx * (pillW + pillGap)
            val pr = RectF(px, y + 25f, px + pillW, y + 54f)
            val isDay7 = idx == 6
            c.drawRoundRect(pr, 7f, 7f, fillPaint(if (isDay7) GOLD else NAVY_MID))
            drawCenteredSingleLine(c, "D${idx + 1}", pr.centerX(), pr.top + 11f, 7.2f, if (isDay7) NAVY_DARK else Color.parseColor("#A7B8D0"), bold = true)
            drawCenteredSingleLine(c, reward, pr.centerX(), pr.top + 23f, 9f, if (isDay7) NAVY_DARK else GOLD, bold = true)
        }
        drawWrappedText(
            c, copy.missionsSummary, MARGIN + 12f, y + 60f, CONTENT_W - 24f, 7.9f, TEXT_MUTED,
            bold = false, isRtl = copy.isRtl
        )
        y += streakCardH + 10f

        // VIP Levels Table with Visual Multiplier Progress Bars
        drawWrappedText(c, copy.vipTableTitle, MARGIN, y, CONTENT_W, 8.8f, NAVY_MID, bold = true, isRtl = copy.isRtl)
        y += 14f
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
        y = drawVipProgressTable(c, copy.vipHeaders, vipRows, y)
        y += 12f

        // Section 5: CRYSTAL-CLEAR INVITATION & GIFT BONUS (+5 GOAT COINS)
        y = drawSectionHeader(c, copy.sec5Title, y, copy.isRtl)
        val hIntro = drawWrappedText(c, copy.inviteIntro, MARGIN, y, CONTENT_W, 8.8f, TEXT_DARK, bold = true, isRtl = copy.isRtl)
        y += hIntro + 8f

        // 3 Connected Illustrated Cards (Inviter -> Friend -> Redeem +5 Coins)
        val stepGap = 10f
        val stepW = (CONTENT_W - stepGap * 2f) / 3f
        val stepH = 114f
        val stepCards = listOf(
            Triple(copy.inviteStep1Title, copy.inviteStep1Body, GOLD_DEEP),
            Triple(copy.inviteStep2Title, copy.inviteStep2Body, ROYAL_BLUE),
            Triple(copy.inviteStep3Title, copy.inviteStep3Body, EMERALD),
        )
        stepCards.forEachIndexed { idx, (stTitle, stBody, accent) ->
            val sx = MARGIN + idx * (stepW + stepGap)
            val sr = RectF(sx, y, sx + stepW, y + stepH)
            drawElevatedCard(c, sr, CARD_WHITE, accent)
            c.drawRoundRect(RectF(sx, y, sx + stepW, y + 22f), 8f, 8f, fillPaint(accent))
            drawCenteredSingleLine(c, stTitle, sr.centerX(), y + 14.5f, 7.6f, Color.WHITE, bold = true)
            drawWrappedText(
                c, stBody, sx + 8f, y + 28f, stepW - 16f, 7.9f, TEXT_DARK,
                bold = false, isRtl = copy.isRtl
            )
            // Draw golden connector arrow between cards
            if (idx < 2) {
                val ax = sx + stepW + 1f
                val ay = y + stepH / 2f
                c.drawCircle(ax + 4f, ay, 7f, fillPaint(NAVY_DARK))
                drawCenteredSingleLine(c, ">", ax + 4f, ay + 3f, 9f, GOLD, bold = true)
            }
        }
        y += stepH + 10f

        // Golden Rules Box for Invitation & Gift Bonus
        val rulesRect = RectF(MARGIN, y, MARGIN + CONTENT_W, 778f)
        c.drawRoundRect(rulesRect, 10f, 10f, fillPaint(GOLD_SOFT_BG))
        c.drawRoundRect(rulesRect, 10f, 10f, strokePaint(GOLD_DEEP, 1.1f))
        c.drawRoundRect(RectF(rulesRect.left, rulesRect.top, rulesRect.left + 5f, rulesRect.bottom), 3f, 3f, fillPaint(GOLD))
        var ry = rulesRect.top + 8f
        val rtH = drawWrappedText(
            c, copy.inviteRulesTitle, rulesRect.left + 14f, ry, rulesRect.width() - 24f, 8.6f,
            Color.parseColor("#6B4700"), bold = true, isRtl = copy.isRtl
        )
        ry += rtH + 4f
        copy.inviteRules.forEach { rule ->
            val rh = drawWrappedText(
                c, "• $rule", rulesRect.left + 14f, ry, rulesRect.width() - 24f, 8.0f,
                Color.parseColor("#2B2314"), bold = false, isRtl = copy.isRtl
            )
            ry += rh + 3f
        }

        drawFooter(c, copy, 3, 4)
        doc.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // PAGE 4: 3-Wallet Architecture + Recharge/VIP Transfer + Clean Withdrawal
    //         (STRICTLY NO TAX PAYMENT & NO LEADERBOARD!)
    // -------------------------------------------------------------------------
    private fun drawPage4WalletAndWithdrawal(doc: PdfDocument, copy: GoatGuideCopy) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 4).create())
        val c = page.canvas
        drawPageBackground(c)
        drawSubPageHeader(c, copy)

        var y = 44f
        y = drawSectionHeader(c, copy.sec6Title, y, copy.isRtl)

        // 3 Color-Coded Wallet Architecture Cards
        val wGap = 10f
        val wCardW = (CONTENT_W - wGap * 2f) / 3f
        val wCardH = 92f
        val wallets = listOf(
            Triple(copy.wallet1Title, copy.wallet1Body, GOLD_DEEP),
            Triple(copy.wallet2Title, copy.wallet2Body, EMERALD),
            Triple(copy.wallet3Title, copy.wallet3Body, PURPLE),
        )
        wallets.forEachIndexed { idx, (wTitle, wBody, accent) ->
            val wx = MARGIN + idx * (wCardW + wGap)
            val wr = RectF(wx, y, wx + wCardW, y + wCardH)
            drawElevatedCard(c, wr, CARD_WHITE, BORDER_LIGHT)
            c.drawRoundRect(RectF(wx, y, wx + wCardW, y + 22f), 8f, 8f, fillPaint(accent))
            drawCenteredSingleLine(c, wTitle, wr.centerX(), y + 14.5f, 8.2f, Color.WHITE, bold = true)
            drawWrappedText(
                c, wBody, wx + 9f, y + 29f, wCardW - 18f, 8.1f, TEXT_DARK,
                bold = false, isRtl = copy.isRtl
            )
        }
        y += wCardH + 10f

        // CBE Recharge & VIP Transfer Split Card
        val splitH = 96f
        val splitW = (CONTENT_W - 10f) / 2f
        val rRect = RectF(MARGIN, y, MARGIN + splitW, y + splitH)
        drawElevatedCard(c, rRect, CARD_WHITE, BORDER_LIGHT)
        c.drawRoundRect(RectF(rRect.left, rRect.top, rRect.left + 4f, rRect.bottom), 2f, 2f, fillPaint(ROYAL_BLUE))
        val rt1 = drawWrappedText(c, copy.rechargeTitle, rRect.left + 12f, rRect.top + 10f, splitW - 20f, 8.8f, ROYAL_BLUE, bold = true, isRtl = copy.isRtl)
        drawWrappedText(c, copy.rechargeBody, rRect.left + 12f, rRect.top + 12f + rt1, splitW - 20f, 7.9f, TEXT_MUTED, bold = false, isRtl = copy.isRtl)

        val vRect = RectF(MARGIN + splitW + 10f, y, MARGIN + CONTENT_W, y + splitH)
        drawElevatedCard(c, vRect, CARD_WHITE, BORDER_LIGHT)
        c.drawRoundRect(RectF(vRect.left, vRect.top, vRect.left + 4f, vRect.bottom), 2f, 2f, fillPaint(GOLD_DEEP))
        val vt1 = drawWrappedText(c, copy.vipTransferTitle, vRect.left + 12f, vRect.top + 10f, splitW - 20f, 8.8f, GOLD_DEEP, bold = true, isRtl = copy.isRtl)
        drawWrappedText(c, copy.vipTransferBody, vRect.left + 12f, vRect.top + 12f + vt1, splitW - 20f, 7.9f, TEXT_MUTED, bold = false, isRtl = copy.isRtl)
        y += splitH + 16f

        // Section 7: Clean Withdrawal Flow (0-72 Hours — ZERO tax mention!)
        y = drawSectionHeader(c, copy.sec7Title, y, copy.isRtl)
        val wdCardTop = y
        val wdCardH = 226f
        val wdRect = RectF(MARGIN, wdCardTop, MARGIN + CONTENT_W, wdCardTop + wdCardH)
        drawElevatedCard(c, wdRect, CARD_WHITE, EMERALD)

        // Payout Channel Badges Row
        val badgeGap = 8f
        val bW = (CONTENT_W - 28f - badgeGap * 3f) / 4f
        val badgeColors = listOf(Color.parseColor("#009FE3"), Color.parseColor("#6B2D8B"), Color.parseColor("#1F3C88"), Color.parseColor("#00897B"))
        copy.withdrawBadges.forEachIndexed { idx, name ->
            val bx = MARGIN + 14f + idx * (bW + badgeGap)
            val br = RectF(bx, wdCardTop + 14f, bx + bW, wdCardTop + 38f)
            c.drawRoundRect(br, 10f, 10f, fillPaint(badgeColors[idx % badgeColors.size]))
            drawCenteredSingleLine(c, name, br.centerX(), br.centerY() + 3.5f, 8.5f, Color.WHITE, bold = true)
        }

        var wy = wdCardTop + 50f
        copy.withdrawSteps.forEachIndexed { idx, (stepTitle, stepBody) ->
            c.drawCircle(MARGIN + 24f, wy + 8f, 9.5f, fillPaint(NAVY_DARK))
            drawCenteredSingleLine(c, "${idx + 1}", MARGIN + 24f, wy + 11.5f, 8.5f, GOLD, bold = true)
            val sh1 = drawWrappedText(c, stepTitle, MARGIN + 42f, wy, CONTENT_W - 58f, 9.4f, NAVY_DARK, bold = true, isRtl = copy.isRtl)
            val sh2 = drawWrappedText(c, stepBody, MARGIN + 42f, wy + sh1 + 2f, CONTENT_W - 58f, 8.6f, TEXT_MUTED, bold = false, isRtl = copy.isRtl)
            wy += sh1 + sh2 + 13f
        }
        y = wdCardTop + wdCardH + 16f

        // Section 8: Push Notifications, In-App Updates & Support (NO Leaderboard mention!)
        y = drawSectionHeader(c, copy.sec8Title, y, copy.isRtl)
        val s8Rect = RectF(MARGIN, y, MARGIN + CONTENT_W, 774f)
        drawElevatedCard(c, s8Rect, NAVY_DARK, GOLD)
        var s8y = y + 16f
        copy.sec8Bullets.forEach { b ->
            val bh = drawWrappedText(
                c, "★  $b", MARGIN + 16f, s8y, CONTENT_W - 32f, 8.9f, Color.parseColor("#EEF3FA"),
                bold = false, isRtl = copy.isRtl
            )
            s8y += bh + 12f
        }

        drawFooter(c, copy, 4, 4)
        doc.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // CUSTOM VECTOR GRAPHICS & COMPONENTS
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

        // Inner dark crest + crown bars
        c.drawCircle(cx, cy - 2f, radius * 0.52f, fillPaint(NAVY_DARK))
        c.drawCircle(cx, cy - 2f, radius * 0.52f, strokePaint(GOLD, 1.5f))
        drawCenteredSingleLine(c, "GOAT", cx, cy + 3f, 12.5f, GOLD, bold = true)
    }

    private fun drawSecurityPadlockGraphic(c: Canvas, cx: Float, cy: Float) {
        c.drawCircle(cx, cy, 30f, fillPaint(EMERALD_SOFT_BG))
        c.drawCircle(cx, cy, 30f, strokePaint(EMERALD, 1.6f))
        // Shackle arc
        val shackle = RectF(cx - 10f, cy - 18f, cx + 10f, cy + 2f)
        c.drawArc(shackle, 180f, 180f, false, strokePaint(NAVY_DARK, 3f))
        // Lock body
        c.drawRoundRect(RectF(cx - 14f, cy - 6f, cx + 14f, cy + 16f), 4f, 4f, fillPaint(NAVY_DARK))
        c.drawCircle(cx, cy + 3f, 3f, fillPaint(GOLD))
        c.drawRect(cx - 1.3f, cy + 4f, cx + 1.3f, cy + 11f, fillPaint(GOLD))
    }

    private fun drawTapRingIllustration(c: Canvas, cx: Float, cy: Float, radius: Float) {
        // Outer glow & progress arc (78% full)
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
        // Outer golden rim
        c.drawCircle(cx, cy, radius, strokePaint(GOLD, 4f))
        // Center coin medallion
        c.drawCircle(cx, cy, 17f, fillPaint(NAVY_DARK))
        c.drawCircle(cx, cy, 17f, strokePaint(GOLD, 2.5f))
        drawCenteredSingleLine(c, "$", cx, cy + 4.5f, 12f, GOLD, bold = true)

        // Top Golden Pointer Triangle
        val ptr = Path().apply {
            moveTo(cx, cy - radius + 7f)
            lineTo(cx - 8f, cy - radius - 9f)
            lineTo(cx + 8f, cy - radius - 9f)
            close()
        }
        c.drawPath(ptr, fillPaint(GOLD))
        c.drawPath(ptr, strokePaint(NAVY_DARK, 1f))
    }

    private fun drawVipProgressTable(
        c: Canvas,
        headers: List<String>,
        rows: List<Triple<String, String, Pair<Int, String>>>,
        startY: Float,
    ): Float {
        val colW = floatArrayOf(92f, 100f, 245f, CONTENT_W - 437f)
        val rowH = 17.5f
        var y = startY

        // Header
        c.drawRoundRect(RectF(MARGIN, y, MARGIN + CONTENT_W, y + rowH + 2f), 5f, 5f, fillPaint(NAVY_MID))
        var cx = MARGIN + 8f
        headers.forEachIndexed { i, h ->
            drawSingleLine(c, h, cx, y + 13f, 7.8f, GOLD, bold = true)
            cx += colW[i]
        }
        y += rowH + 2f

        rows.forEachIndexed { idx, (tier, price, multAndSpins) ->
            val (mult, spins) = multAndSpins
            val bg = if (idx % 2 == 1) Color.parseColor("#EEF3FA") else CARD_WHITE
            c.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + rowH, fillPaint(bg))
            c.drawLine(MARGIN, y + rowH, MARGIN + CONTENT_W, y + rowH, strokePaint(BORDER_LIGHT, 0.5f))

            drawSingleLine(c, tier, MARGIN + 8f, y + 12f, 8f, NAVY_DARK, bold = true)
            drawSingleLine(c, price, MARGIN + colW[0] + 8f, y + 12f, 8f, TEXT_DARK, bold = false)

            // Multiplier Visual Bar + Label
            val barX = MARGIN + colW[0] + colW[1] + 8f
            val barMaxW = 148f
            val barFillW = ((mult / 100f).coerceIn(0.06f, 1f)) * barMaxW
            c.drawRoundRect(RectF(barX, y + 5f, barX + barMaxW, y + 12f), 3.5f, 3.5f, fillPaint(BORDER_LIGHT))
            val barGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(barX, y, barX + barMaxW, y, GOLD, EMERALD, Shader.TileMode.CLAMP)
            }
            c.drawRoundRect(RectF(barX, y + 5f, barX + barFillW, y + 12f), 3.5f, 3.5f, barGrad)
            drawSingleLine(c, "${mult}x", barX + barMaxW + 8f, y + 12f, 8f, EMERALD, bold = true)

            drawSingleLine(c, spins, MARGIN + colW[0] + colW[1] + colW[2] + 10f, y + 12f, 8f, TEXT_MUTED, bold = true)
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
            drawSingleLine(c, h, hx, y + 14f, 8f, GOLD, bold = true)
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
                drawSingleLine(c, cell, rx, y + 13.5f, 8.2f, color, bold = cIdx <= 1)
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
        c.drawRect(0f, 0f, PAGE_W.toFloat(), 28f, fillPaint(NAVY_DARK))
        c.drawRect(0f, 28f, PAGE_W.toFloat(), 30.5f, fillPaint(GOLD))
        drawSingleLine(
            c, "${copy.coverTitle}  •  ${copy.language.nativeLabel}",
            MARGIN, 18.5f, 8.5f, Color.parseColor("#D8E2F0"), bold = true
        )
    }

    private fun drawSectionHeader(c: Canvas, title: String, y: Float, isRtl: Boolean): Float {
        val barH = 22f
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
            c, title, rect.left + 12f, rect.top + 5f, rect.width() - 24f, 9.6f, Color.WHITE,
            bold = true, isRtl = isRtl
        )
        return y + barH + 10f
    }

    private fun drawFooter(c: Canvas, copy: GoatGuideCopy, pageNum: Int, totalPages: Int) {
        val lineY = PAGE_H - 36f
        c.drawLine(MARGIN, lineY, PAGE_W - MARGIN, lineY, strokePaint(BORDER_LIGHT, 0.8f))
        drawSingleLine(c, copy.footerText, MARGIN, PAGE_H - 18f, 7.8f, TEXT_MUTED, bold = false)
        val pg = copy.pageLabel(pageNum, totalPages)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 8f
            color = NAVY_MID
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        c.drawText(pg, PAGE_W - MARGIN, PAGE_H - 18f, paint)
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
            .setLineSpacing(1.5f, 1.05f)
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
