package com.example.domain

import androidx.compose.ui.graphics.Color
import com.example.localization.AppLanguage
import com.example.localization.AppStrings

object BirrTapConfig {
    const val TAPS_PER_COIN: Int = 50
    const val USD_PER_COIN: Double = 0.08 // Canonical anchor: 1 GOAT Coin = $0.08 USD (= 10 ETB in Ethiopia)
    const val DEFAULT_MIN_WITHDRAWAL_COINS: Int = 5
    const val DAILY_TAP_GOAL: Int = 250
}

enum class PaymentCategory {
    LOCAL_COUNTRY,
    UNIVERSAL_GLOBAL,
}

enum class PayoutInputType {
    BANK_ACCOUNT,
    MOBILE_PHONE,
    EMAIL,
    CRYPTO_TRC20,
    CARD_NUMBER,
    IBAN_OR_SWIFT,
}

enum class ProcessingTier {
    INSTANT,
    BANK_HOURS,
    INTERNATIONAL,
}

data class PaymentProvider(
    val id: String,
    val shortCode: String,
    val nameEn: String,
    val nameAm: String,
    val countryIso: String, // "GLOBAL" for universal methods, or ISO code like "ET", "KE", "US", etc.
    val category: PaymentCategory,
    val inputType: PayoutInputType,
    val brandColor: Color,
    val minCoinsEquivalent: Int = BirrTapConfig.DEFAULT_MIN_WITHDRAWAL_COINS,
    val processingTier: ProcessingTier,
    val placeholder: String,
) {
    fun localizedName(language: AppLanguage): String =
        if (language == AppLanguage.AMHARIC) nameAm else nameEn

    fun processingLabel(strings: AppStrings): String = when (processingTier) {
        ProcessingTier.INSTANT -> strings.instantProcessing
        ProcessingTier.BANK_HOURS -> strings.fastBankTransfer
        ProcessingTier.INTERNATIONAL -> strings.internationalTransfer
    }
}

object PaymentCatalog {

    // Universal Global Payment Methods available in EVERY country
    val universalProviders: List<PaymentProvider> = listOf(
        PaymentProvider(
            id = "visa_mc",
            shortCode = "CARD",
            nameEn = "Visa / Mastercard",
            nameAm = "ቪዛ / ማስተርካርድ (Card)",
            countryIso = "GLOBAL",
            category = PaymentCategory.UNIVERSAL_GLOBAL,
            inputType = PayoutInputType.CARD_NUMBER,
            brandColor = Color(0xFF1A1F71),
            minCoinsEquivalent = 5,
            processingTier = ProcessingTier.INSTANT,
            placeholder = "4532 •••• •••• 1234",
        ),
        PaymentProvider(
            id = "paypal",
            shortCode = "PP",
            nameEn = "PayPal",
            nameAm = "ፔይፓል (PayPal)",
            countryIso = "GLOBAL",
            category = PaymentCategory.UNIVERSAL_GLOBAL,
            inputType = PayoutInputType.EMAIL,
            brandColor = Color(0xFF0070BA),
            minCoinsEquivalent = 5,
            processingTier = ProcessingTier.INSTANT,
            placeholder = "you@email.com",
        ),
        PaymentProvider(
            id = "wise",
            shortCode = "WSE",
            nameEn = "Wise (Global Transfer)",
            nameAm = "ዋይዝ (Wise)",
            countryIso = "GLOBAL",
            category = PaymentCategory.UNIVERSAL_GLOBAL,
            inputType = PayoutInputType.EMAIL,
            brandColor = Color(0xFF00B9FF),
            minCoinsEquivalent = 5,
            processingTier = ProcessingTier.INTERNATIONAL,
            placeholder = "you@email.com",
        ),
        PaymentProvider(
            id = "payoneer",
            shortCode = "PYN",
            nameEn = "Payoneer",
            nameAm = "ፔዮኒር (Payoneer)",
            countryIso = "GLOBAL",
            category = PaymentCategory.UNIVERSAL_GLOBAL,
            inputType = PayoutInputType.EMAIL,
            brandColor = Color(0xFFFF4800),
            minCoinsEquivalent = 10,
            processingTier = ProcessingTier.INTERNATIONAL,
            placeholder = "you@email.com",
        ),
        PaymentProvider(
            id = "skrill",
            shortCode = "SKR",
            nameEn = "Skrill Wallet",
            nameAm = "ስክሪል (Skrill)",
            countryIso = "GLOBAL",
            category = PaymentCategory.UNIVERSAL_GLOBAL,
            inputType = PayoutInputType.EMAIL,
            brandColor = Color(0xFF811E68),
            minCoinsEquivalent = 5,
            processingTier = ProcessingTier.INSTANT,
            placeholder = "you@email.com",
        ),
        PaymentProvider(
            id = "google_apple_pay",
            shortCode = "PAY",
            nameEn = "Google Pay / Apple Pay",
            nameAm = "ጉግል ፔይ / አፕል ፔይ",
            countryIso = "GLOBAL",
            category = PaymentCategory.UNIVERSAL_GLOBAL,
            inputType = PayoutInputType.EMAIL,
            brandColor = Color(0xFF202124),
            minCoinsEquivalent = 5,
            processingTier = ProcessingTier.INSTANT,
            placeholder = "wallet@email.com",
        ),
        PaymentProvider(
            id = "binance_pay",
            shortCode = "BNB",
            nameEn = "Binance Pay",
            nameAm = "ባይናንስ ፔይ (Binance)",
            countryIso = "GLOBAL",
            category = PaymentCategory.UNIVERSAL_GLOBAL,
            inputType = PayoutInputType.EMAIL,
            brandColor = Color(0xFFF3BA2F),
            minCoinsEquivalent = 5,
            processingTier = ProcessingTier.INSTANT,
            placeholder = "Binance ID or Email",
        ),
        PaymentProvider(
            id = "usdt",
            shortCode = "USDT",
            nameEn = "USDT (TRC-20)",
            nameAm = "ዩኤስዲቲ (TRC-20)",
            countryIso = "GLOBAL",
            category = PaymentCategory.UNIVERSAL_GLOBAL,
            inputType = PayoutInputType.CRYPTO_TRC20,
            brandColor = Color(0xFF26A17B),
            minCoinsEquivalent = 10,
            processingTier = ProcessingTier.INSTANT,
            placeholder = "TXyz... (34 chars)",
        ),
        PaymentProvider(
            id = "swift_wire",
            shortCode = "SWFT",
            nameEn = "SWIFT International Wire",
            nameAm = "ዓለም አቀፍ የባንክ ዝውውር (SWIFT)",
            countryIso = "GLOBAL",
            category = PaymentCategory.UNIVERSAL_GLOBAL,
            inputType = PayoutInputType.IBAN_OR_SWIFT,
            brandColor = Color(0xFF37474F),
            minCoinsEquivalent = 20,
            processingTier = ProcessingTier.INTERNATIONAL,
            placeholder = "IBAN / SWIFT BIC + Account",
        ),
    )

    // Country-Specific Local Banks & Transfer Methods
    private val localProvidersByCountry: Map<String, List<PaymentProvider>> = mapOf(
        "ET" to listOf(
            PaymentProvider("cbe", "CBE", "Commercial Bank of Ethiopia", "የኢትዮጵያ ንግድ ባንክ (CBE)", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF6B2D8B), 5, ProcessingTier.BANK_HOURS, "1000123456789"),
            PaymentProvider("telebirr", "TB", "Telebirr", "ቴሌብር (Telebirr)", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.MOBILE_PHONE, Color(0xFF009FE3), 5, ProcessingTier.INSTANT, "0911234567"),
            PaymentProvider("awash", "AWB", "Awash Bank", "አዋሽ ባንክ", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF1A4B8C), 5, ProcessingTier.BANK_HOURS, "01320123456700"),
            PaymentProvider("boa", "BoA", "Bank of Abyssinia", "አቢሲኒያ ባንክ", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFFC88A12), 5, ProcessingTier.BANK_HOURS, "102345678"),
            PaymentProvider("dashen", "DSH", "Dashen Bank", "ዳሽን ባንክ", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF1F3C88), 5, ProcessingTier.BANK_HOURS, "5012345678011"),
            PaymentProvider("cbebirr", "CB", "CBE Birr", "ሲቢኢ ብር (CBE Birr)", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.MOBILE_PHONE, Color(0xFF7B3294), 5, ProcessingTier.INSTANT, "0911234567"),
            PaymentProvider("mpesa_et", "MP", "M-Pesa Ethiopia", "ኤም-ፔሳ ኢትዮጵያ", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.MOBILE_PHONE, Color(0xFF1DB954), 5, ProcessingTier.INSTANT, "0712345678"),
            PaymentProvider("coop", "COOP", "Cooperative Bank of Oromia", "የኦሮሚያ ኅብረት ሥራ ባንክ", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF0094D4), 5, ProcessingTier.BANK_HOURS, "1000012345678"),
            PaymentProvider("amole", "AML", "Amole Wallet", "አሞሌ (Amole)", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.MOBILE_PHONE, Color(0xFF28559A), 5, ProcessingTier.INSTANT, "0911234567"),
            PaymentProvider("chapa", "CHP", "Chapa Pay", "ቻፓ (Chapa)", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.EMAIL, Color(0xFF3E9C35), 5, ProcessingTier.INSTANT, "name@example.com"),
            PaymentProvider("wegagen", "WGB", "Wegagen Bank", "ወጋገን ባንክ", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFFD95B16), 5, ProcessingTier.BANK_HOURS, "004567891012"),
            PaymentProvider("hibret", "HBT", "Hibret Bank", "ኅብረት ባንክ", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF007F7F), 5, ProcessingTier.BANK_HOURS, "108012345678"),
            PaymentProvider("zemen", "ZMN", "Zemen Bank", "ዘመን ባንክ", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFFB71C1C), 5, ProcessingTier.BANK_HOURS, "1032410012345011"),
            PaymentProvider("nib", "NIB", "Nib International Bank", "ንብ ኢንተርናሽናል ባንክ", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF8C5319), 5, ProcessingTier.BANK_HOURS, "7000012345678"),
            PaymentProvider("abay", "ABY", "Abay Bank", "አባይ ባንክ", "ET", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF0B6E4F), 5, ProcessingTier.BANK_HOURS, "1234567890123"),
        ),
        "KE" to listOf(
            PaymentProvider("mpesa_ke", "MP", "M-Pesa Kenya", "ኤም-ፔሳ ኬንያ", "KE", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.MOBILE_PHONE, Color(0xFF1DB954), 5, ProcessingTier.INSTANT, "0712345678"),
            PaymentProvider("equity_ke", "EQT", "Equity Bank Kenya", "ኢኩዊቲ ባንክ ኬንያ", "KE", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF8C2D19), 5, ProcessingTier.BANK_HOURS, "0123456789012"),
            PaymentProvider("kcb_ke", "KCB", "KCB Bank Kenya", "ኬሲቢ ባንክ ኬንያ", "KE", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF2E7D32), 5, ProcessingTier.BANK_HOURS, "1123456789"),
            PaymentProvider("coop_ke", "COOP", "Co-operative Bank Kenya", "ኮኦፕሬቲቭ ባንክ ኬንያ", "KE", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF00695C), 5, ProcessingTier.BANK_HOURS, "01100123456700"),
            PaymentProvider("airtel_ke", "AIR", "Airtel Money Kenya", "ኤርቴል ገንዘብ ኬንያ", "KE", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.MOBILE_PHONE, Color(0xFFD32F2F), 5, ProcessingTier.INSTANT, "0733123456"),
        ),
        "NG" to listOf(
            PaymentProvider("opay_ng", "OPAY", "OPay Nigeria", "ኦፔይ (OPay)", "NG", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.MOBILE_PHONE, Color(0xFF00B876), 5, ProcessingTier.INSTANT, "08012345678"),
            PaymentProvider("gtbank_ng", "GTB", "GTBank (Guaranty Trust)", "ጂቲ ባንክ (GTBank)", "NG", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFFD84315), 5, ProcessingTier.BANK_HOURS, "0123456789"),
            PaymentProvider("access_ng", "ACC", "Access Bank Nigeria", "አክሰስ ባንክ", "NG", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF1565C0), 5, ProcessingTier.BANK_HOURS, "0012345678"),
            PaymentProvider("zenith_ng", "ZEN", "Zenith Bank", "ዘኒት ባንክ", "NG", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFFC62828), 5, ProcessingTier.BANK_HOURS, "2012345678"),
            PaymentProvider("kuda_ng", "KUD", "Kuda Microfinance Bank", "ኩዳ ባንክ (Kuda)", "NG", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF4A148C), 5, ProcessingTier.INSTANT, "2001234567"),
        ),
        "US" to listOf(
            PaymentProvider("zelle_us", "ZLL", "Zelle Instant Transfer", "ዜሌ (Zelle)", "US", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.EMAIL, Color(0xFF6D1ED4), 5, ProcessingTier.INSTANT, "you@email.com"),
            PaymentProvider("cashapp_us", "CASH", "Cash App", "ካሽ አፕ (Cash App)", "US", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.EMAIL, Color(0xFF00D632), 5, ProcessingTier.INSTANT, "you@email.com"),
            PaymentProvider("chase_us", "CHS", "JPMorgan Chase (ACH)", "ቼዝ ባንክ (Chase)", "US", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF117ACA), 5, ProcessingTier.BANK_HOURS, "123456789012"),
            PaymentProvider("bofa_us", "BOA", "Bank of America (ACH)", "ባንክ ኦፍ አሜሪካ", "US", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFFD32F2F), 5, ProcessingTier.BANK_HOURS, "001234567890"),
            PaymentProvider("wells_us", "WFB", "Wells Fargo (ACH)", "ዌልስ ፋርጎ ባንክ", "US", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFFB71C1C), 5, ProcessingTier.BANK_HOURS, "9876543210"),
        ),
        "GB" to listOf(
            PaymentProvider("barclays_gb", "BAR", "Barclays UK (Faster Payments)", "ባርክሌይስ ባንክ (UK)", "GB", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF00AEEF), 5, ProcessingTier.INSTANT, "20123412345678"),
            PaymentProvider("hsbc_gb", "HSBC", "HSBC UK", "ኤችኤስቢሲ ባንክ (UK)", "GB", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFFDB0011), 5, ProcessingTier.BANK_HOURS, "40123412345678"),
            PaymentProvider("lloyds_gb", "LLY", "Lloyds Bank", "ሎይድስ ባንክ", "GB", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF006A4D), 5, ProcessingTier.BANK_HOURS, "30123412345678"),
            PaymentProvider("monzo_gb", "MNZ", "Monzo UK", "ሞንዞ (Monzo)", "GB", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFFFF4F5E), 5, ProcessingTier.INSTANT, "04000412345678"),
            PaymentProvider("revolut_gb", "REV", "Revolut UK", "ሪቮሉት (Revolut)", "GB", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.EMAIL, Color(0xFF191C1F), 5, ProcessingTier.INSTANT, "you@email.com"),
        ),
        "EU" to listOf(
            PaymentProvider("sepa_eu", "SEPA", "SEPA Instant Bank Transfer", "ሴፓ የባንክ ዝውውር (SEPA)", "EU", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.IBAN_OR_SWIFT, Color(0xFF003399), 5, ProcessingTier.INSTANT, "DE89370400440532013000"),
            PaymentProvider("deutsche_eu", "DB", "Deutsche Bank", "ዶይቸ ባንክ", "EU", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.IBAN_OR_SWIFT, Color(0xFF0018A8), 5, ProcessingTier.BANK_HOURS, "DE44500105175407324931"),
            PaymentProvider("bnp_eu", "BNP", "BNP Paribas", "ቢኤንፒ ፓሪባስ", "EU", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.IBAN_OR_SWIFT, Color(0xFF00915A), 5, ProcessingTier.BANK_HOURS, "FR7630006000011234567890189"),
            PaymentProvider("revolut_eu", "REV", "Revolut EU", "ሪቮሉት አውሮፓ", "EU", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.EMAIL, Color(0xFF191C1F), 5, ProcessingTier.INSTANT, "you@email.com"),
            PaymentProvider("n26_eu", "N26", "N26 Digital Bank", "ኤን26 ባንክ (N26)", "EU", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.IBAN_OR_SWIFT, Color(0xFF36A18B), 5, ProcessingTier.INSTANT, "DE12100110012621234567"),
        ),
        "AE" to listOf(
            PaymentProvider("enbd_ae", "ENBD", "Emirates NBD", "ኤሚሬትስ ኤንቢዲ ባንክ", "AE", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.IBAN_OR_SWIFT, Color(0xFF072447), 5, ProcessingTier.BANK_HOURS, "AE070331234567890123456"),
            PaymentProvider("fab_ae", "FAB", "First Abu Dhabi Bank (FAB)", "ፈርስት አቡዳቢ ባንክ", "AE", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.IBAN_OR_SWIFT, Color(0xFF0033A0), 5, ProcessingTier.BANK_HOURS, "AE260211000000230064016"),
            PaymentProvider("adcb_ae", "ADCB", "Abu Dhabi Commercial Bank", "አቡዳቢ ንግድ ባንክ", "AE", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.IBAN_OR_SWIFT, Color(0xFFC8102E), 5, ProcessingTier.BANK_HOURS, "AE460030010203040506070"),
            PaymentProvider("eand_ae", "e&", "e& money UAE", "ኢ-ኤንድ መኒ (e& money)", "AE", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.MOBILE_PHONE, Color(0xFFE00800), 5, ProcessingTier.INSTANT, "+971501234567"),
        ),
        "SA" to listOf(
            PaymentProvider("alrajhi_sa", "ARB", "Al Rajhi Bank", "አል ራጂ ባንክ", "SA", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.IBAN_OR_SWIFT, Color(0xFF005EB8), 5, ProcessingTier.BANK_HOURS, "SA0380000000608010167519"),
            PaymentProvider("snb_sa", "SNB", "Saudi National Bank (SNB)", "የሳውዲ ብሔራዊ ባንክ", "SA", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.IBAN_OR_SWIFT, Color(0xFF006C35), 5, ProcessingTier.BANK_HOURS, "SA4420000001234567891234"),
            PaymentProvider("stcpay_sa", "STC", "STC Pay", "ኤስቲሲ ፔይ (STC Pay)", "SA", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.MOBILE_PHONE, Color(0xFF4F008C), 5, ProcessingTier.INSTANT, "+966501234567"),
            PaymentProvider("riyad_sa", "RYB", "Riyad Bank", "ሪያድ ባንክ", "SA", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.IBAN_OR_SWIFT, Color(0xFF1A4B8C), 5, ProcessingTier.BANK_HOURS, "SA1520000001234567891234"),
        ),
        "ZA" to listOf(
            PaymentProvider("fnb_za", "FNB", "First National Bank (FNB)", "ኤፍኤንቢ ባንክ (FNB)", "ZA", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF009999), 5, ProcessingTier.BANK_HOURS, "62123456789"),
            PaymentProvider("std_za", "SBSA", "Standard Bank SA", "ስታንዳርድ ባንክ", "ZA", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF0033A1), 5, ProcessingTier.BANK_HOURS, "0123456789"),
            PaymentProvider("capitec_za", "CAP", "Capitec Bank", "ካፒቴክ ባንክ", "ZA", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF004B87), 5, ProcessingTier.INSTANT, "1412345678"),
            PaymentProvider("absa_za", "ABSA", "Absa Bank South Africa", "አብሳ ባንክ", "ZA", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFFAF144B), 5, ProcessingTier.BANK_HOURS, "4012345678"),
        ),
        "IN" to listOf(
            PaymentProvider("upi_in", "UPI", "UPI (GPay / PhonePe / Paytm)", "ዩፒአይ ፈጣን ክፍያ (UPI)", "IN", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.EMAIL, Color(0xFF5F259F), 5, ProcessingTier.INSTANT, "name@upi"),
            PaymentProvider("sbi_in", "SBI", "State Bank of India (SBI)", "ስቴት ባንክ ኦፍ ኢንዲያ", "IN", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF1C4E9C), 5, ProcessingTier.BANK_HOURS, "20123456789"),
            PaymentProvider("hdfc_in", "HDFC", "HDFC Bank", "ኤችዲኤፍሲ ባንክ", "IN", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF004C8F), 5, ProcessingTier.BANK_HOURS, "50100123456789"),
            PaymentProvider("icici_in", "ICIC", "ICICI Bank", "አይሲአይሲአይ ባንክ", "IN", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFFB02A30), 5, ProcessingTier.BANK_HOURS, "000405123456"),
        ),
        "CA" to listOf(
            PaymentProvider("interac_ca", "INT", "Interac e-Transfer", "ኢንተራክ (Interac)", "CA", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.EMAIL, Color(0xFFF5B700), 5, ProcessingTier.INSTANT, "you@email.com"),
            PaymentProvider("rbc_ca", "RBC", "RBC Royal Bank", "አርቢሲ ሮያል ባንክ", "CA", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF005DAA), 5, ProcessingTier.BANK_HOURS, "003123456789"),
            PaymentProvider("td_ca", "TD", "TD Canada Trust", "ቲዲ ካናዳ ባንክ", "CA", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFF008A00), 5, ProcessingTier.BANK_HOURS, "004123456789"),
            PaymentProvider("scotia_ca", "BNS", "Scotiabank", "ስኮሻ ባንክ", "CA", PaymentCategory.LOCAL_COUNTRY, PayoutInputType.BANK_ACCOUNT, Color(0xFFEC111A), 5, ProcessingTier.BANK_HOURS, "002123456789"),
        ),
    )

    fun localProvidersForCountry(isoCode: String): List<PaymentProvider> =
        localProvidersByCountry[CountryRegistry.normalizeIso(isoCode)]
            ?: localProvidersByCountry["ET"].orEmpty()

    val allProviders: List<PaymentProvider> =
        localProvidersByCountry.values.flatten() + universalProviders

    fun findById(id: String): PaymentProvider? = allProviders.firstOrNull { it.id == id }

    fun validateIdentifier(provider: PaymentProvider, rawInput: String): Boolean {
        val cleaned = rawInput.trim().replace(" ", "").replace("-", "")
        return when (provider.inputType) {
            PayoutInputType.BANK_ACCOUNT -> cleaned.length in 8..20 && cleaned.all { it.isDigit() }
            PayoutInputType.MOBILE_PHONE -> {
                val digitsOnly = cleaned.removePrefix("+")
                digitsOnly.length in 9..15 && digitsOnly.all { it.isDigit() }
            }
            PayoutInputType.EMAIL -> {
                val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+(\\.[A-Za-z]{2,})?$")
                emailRegex.matches(rawInput.trim()) && rawInput.trim().contains("@")
            }
            PayoutInputType.CRYPTO_TRC20 -> {
                cleaned.startsWith("T") && cleaned.length == 34 && cleaned.all { it.isLetterOrDigit() }
            }
            PayoutInputType.CARD_NUMBER -> {
                cleaned.length in 13..19 && cleaned.all { it.isDigit() }
            }
            PayoutInputType.IBAN_OR_SWIFT -> {
                cleaned.length in 10..34 && cleaned.all { it.isLetterOrDigit() }
            }
        }
    }
}
