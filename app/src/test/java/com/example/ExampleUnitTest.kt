package com.example

import com.example.auth.PasswordSecurity
import com.example.auth.VerificationCodeEngine
import com.example.auth.VerificationResult
import com.example.domain.CountryRegistry
import com.example.domain.LevelCatalog
import com.example.domain.PaymentCatalog
import com.example.localization.AppLanguage
import com.example.localization.stringsFor
import com.example.update.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun verificationCodeEngine_roundTripAndReplayProtection() {
        val now = 1_800_000_000L
        val generated = VerificationCodeEngine.generateCode(
            phone = "+251 926 193 920",
            amount = "500.00",
            reference = "TX-998877",
            expiryMinutesFromNow = 60,
            nowSeconds = now,
        )
        assertEquals(11, generated.code.length)
        assertEquals('-', generated.code[5])

        val valid = VerificationCodeEngine.verifyCode(
            enteredCode = generated.code,
            userPhone = "0926193920",
            amount = 500.0,
            reference = "tx-998877",
            usedCodes = emptySet(),
            nowSeconds = now + 60,
        )
        assertTrue(valid is VerificationResult.Valid)

        val replay = VerificationCodeEngine.verifyCode(
            enteredCode = generated.code,
            userPhone = "0926193920",
            amount = 500.0,
            reference = "tx-998877",
            usedCodes = setOf(generated.code),
            nowSeconds = now + 60,
        )
        assertEquals(VerificationResult.AlreadyUsed, replay)

        val expired = VerificationCodeEngine.verifyCode(
            enteredCode = generated.code,
            userPhone = "0926193920",
            amount = 500.0,
            reference = "tx-998877",
            usedCodes = emptySet(),
            nowSeconds = now + 7_200,
        )
        assertEquals(VerificationResult.Expired, expired)
    }

    @Test
    fun adminPhoneRecognition_acceptsFormattedVariantsAndRejectsOthers() {
        assertTrue(PasswordSecurity.isReservedAdminPhone("0926193920"))
        assertTrue(PasswordSecurity.isReservedAdminPhone("+251926193920"))
        assertTrue(PasswordSecurity.isReservedAdminPhone("251926193920"))
        assertFalse(PasswordSecurity.isReservedAdminPhone("0911223344"))
        assertFalse(PasswordSecurity.isReservedAdminPhone("ALL"))
    }

    @Test
    fun catalogsAndLocalization_initializeCleanly() {
        val et = CountryRegistry.byIso("ET")
        assertEquals("ETB", et.currencyCode)
        assertTrue(PaymentCatalog.localProvidersForCountry("ET").isNotEmpty())
        assertNotNull(PaymentCatalog.findById("cbe"))
        assertTrue(LevelCatalog.levels.isNotEmpty())
        assertTrue(LevelCatalog.dailyTasks.isNotEmpty())

        val en = stringsFor(AppLanguage.ENGLISH)
        val am = stringsFor(AppLanguage.AMHARIC)
        assertEquals("GOAT", en.appName)
        assertEquals("GOAT", am.appName)
        assertTrue(AppUpdateChecker.compareVersions("1.0.5", "1.0") > 0)
        assertEquals(0, AppUpdateChecker.compareVersions("v1.0", "1.0.0"))
    }
}
