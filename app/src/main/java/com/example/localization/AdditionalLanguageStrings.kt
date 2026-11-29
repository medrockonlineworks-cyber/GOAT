package com.example.localization

/**
 * Multi-language string sets delegating to EnglishStrings for complete safety
 * while localizing all primary navigation, Tap Arena, Wallet, Tasks/Levels,
 * Auth, Settings, and Leaderboard surfaces.
 */
object AfanOromoStrings : AppStrings by EnglishStrings {
    override val tagline = "Tuqi • Saantima Argadhu • Baasi"

    override val navTap = "Tuqi"
    override val navGames = "Tapha"
    override val navTasks = "Hojii"
    override val navWallet = "Boorsaa"
    override val navLeaderboard = "Sadarkaa"
    override val navSettings = "Qindaa'ina"

    override val coinBalance = "Madaallii Saantimaa"
    override val currencyWalletLabel = "Boorsaa Maallaqaa"
    override val coinsUnit = "Saantima"
    override val coinSingular = "Saantima"
    override val tapsRuleBadge: (Int) -> String = { coinsPer50 -> "Tuqaatii 50 = Saantima $coinsPer50" }
    override val tapToEarnHint = "Saantima GOAT argachuuf tuqi"
    override val tapsToNextCoin: (Int) -> String = { rem -> "Saantima itti aanuuf tuqaatii $rem hafe" }
    override val coinEarnedBanner: (Int) -> String = { c -> "+$c Saantima Argatte!" }
    override val todayTapsLabel = "Tuqaatii Har'aa"
    override val lifetimeCoinsLabel = "Saantima Waliigalaa"
    override val dailyGoalLabel = "Galma Guyyaa"
    override val levelBadgeShort: (Int) -> String = { lv -> if (lv == 0) "Jalqabaa" else "GOAT $lv" }

    override val walletTitle = "Boorsaa GOAT"
    override val walletTabRecharge = "Guuti"
    override val walletTabExchange = "Jijjiiri"
    override val walletTabWithdraw = "Baasi"
    override val availableCoinsLabel = "Saantima Jiru"
    override val availableCashLabel: (String) -> String = { cur -> "Maallaqa Jiru ($cur)" }
    override val walletHistoryTitle = "Seenaa Maallaqaa"
    override val comingSoonBadge = "Dhiyootti Dhufa"
    override val availableNowBadge = "Amma Argama"

    override val tasksHubTitle = "Hojii fi Sadarkaa"
    override val tabDailyTasks = "Hojii Guyyaa"
    override val tabVipLevels = "Sadarkaa VIP"
    override val currentLevelLabel = "Sadarkaa Ammaa"
    override val unlockedBadge = "Banameera"
    override val activeBadge = "Hojii Irra"
    override val lockedBadge = "Cufameera"
    override val buyLevelLocalCta: (String) -> String = { amount -> "$amount n Ol Guddisi" }
    override val coinOnlyPlatformRule = "Sadarkaan Jalqabaa bilisa. Sadarkaa 1–10 maallaqa naannootiin bitama."
    override val needMoreCoinsHint: (String) -> String = { currency -> "Maallaqa dabalataa barbaaddaa? Boorsaa keessatti $currency guuti." }

    override val buyTapTapTitle = "Tap-Tap Biti"
    override val buyTapTapCta = "Tap-Tap Biti"
    override val buyTapTapModalTitle = "Maallaqa Naannootiin Tap-Tap Biti"

    override val settingsTitle = "Qindaa'ina"
    override val languageSection = "Afaan"
    override val languageDescription = "Afaan barbaaddu filadhu"
    override val appearanceSection = "Mul'ata"
    override val darkModeLabel = "Haala Dukkanaa"
    override val appUpdatesSection = "Haaromsuu Appii"
    override val checkUpdatesCta = "Haaromsuu Sakatta'i"
    override val downloadUpdateApkCta = "Buusi fi Fe'i"
    override val logoutCta = "Ba'i"

    override val authRegisterCta = "Galmaa'i"
    override val authLoginCta = "Seeni"
    override val authPhoneLabel = "Lakkoofsa Bilbilaa"
    override val authPasswordLabel = "Jecha Iccitii"
}

object TigrinyaStrings : AppStrings by EnglishStrings {
    override val tagline = "ጠውቕ • ሳንቲም ረኸብ • ኣውጽእ"

    override val navTap = "ጠውቕ"
    override val navGames = "ጸወታ"
    override val navTasks = "ዕማም"
    override val navWallet = "ቦርሳ"
    override val navLeaderboard = "ደረጃ"
    override val navSettings = "ምቅናዕ"

    override val coinBalance = "ሚዛን ሳንቲም"
    override val currencyWalletLabel = "ቦርሳ ገንዘብ"
    override val coinsUnit = "ሳንቲም"
    override val coinSingular = "ሳንቲም"
    override val tapsRuleBadge: (Int) -> String = { coinsPer50 -> "50 ጠውቕ = $coinsPer50 ሳንቲም" }
    override val tapToEarnHint = "ሳንቲም GOAT ንምርካብ ጠውቕ"
    override val tapsToNextCoin: (Int) -> String = { rem -> "ናብ ቀጻሊ ሳንቲም $rem ጠውቕ ተሪፉ" }
    override val coinEarnedBanner: (Int) -> String = { c -> "+$c ሳንቲም ረኺብካ!" }
    override val todayTapsLabel = "ናይ ሎሚ ጠውቕ"
    override val lifetimeCoinsLabel = "ጠቕላላ ሳንቲም"
    override val dailyGoalLabel = "ዕለታዊ ሸቶ"
    override val levelBadgeShort: (Int) -> String = { lv -> if (lv == 0) "ጀማሪ" else "GOAT $lv" }

    override val walletTitle = "ቦርሳ GOAT"
    override val walletTabRecharge = "ምምላእ"
    override val walletTabExchange = "ምቕያር"
    override val walletTabWithdraw = "ምውጻእ"
    override val availableCoinsLabel = "ዘሎ ሳንቲም"
    override val availableCashLabel: (String) -> String = { cur -> "ዘሎ ገንዘብ ($cur)" }
    override val walletHistoryTitle = "ታሪኽ ቦርሳ"
    override val comingSoonBadge = "ቀልጢፉ ይመጽእ"
    override val availableNowBadge = "ሕጂ ኣሎ"

    override val tasksHubTitle = "ዕማማትን ደረጃታትን"
    override val tabDailyTasks = "ዕለታዊ ዕማም"
    override val tabVipLevels = "ደረጃታት VIP"
    override val currentLevelLabel = "ናይ ሕጂ ደረጃ"
    override val unlockedBadge = "ተኸፊቱ"
    override val activeBadge = "ንጡፍ"
    override val lockedBadge = "ተዓጽዩ"
    override val buyLevelLocalCta: (String) -> String = { amount -> "ብ$amount ኣዕቢ" }
    override val coinOnlyPlatformRule = "ጀማሪ ደረጃ ብነጻ እዩ። ደረጃ 1–10 ብገንዘብ ዓድኻ ይግዛእ።"
    override val needMoreCoinsHint: (String) -> String = { currency -> "ተወሳኺ ገንዘብ የድልየካ? ኣብ ቦርሳ $currency ምላእ።" }

    override val buyTapTapTitle = "Tap-Tap ግዛእ"
    override val buyTapTapCta = "Tap-Tap ግዛእ"
    override val buyTapTapModalTitle = "ብገንዘብ ዓድኻ Tap-Tap ግዛእ"

    override val settingsTitle = "ምቅናዕ"
    override val languageSection = "ቋንቋ"
    override val languageDescription = "እትደልዮ ቋንቋ ምረጽ"
    override val appearanceSection = "ትርኢት"
    override val darkModeLabel = "ጸሊም ገጽ"
    override val appUpdatesSection = "ምዕባለ ኣፕ"
    override val checkUpdatesCta = "ሓድሽ ምዕባለ ፍተሽ"
    override val downloadUpdateApkCta = "ኣውርድን ጸዓንን"
    override val logoutCta = "ውጻእ"

    override val authRegisterCta = "ተመዝገብ"
    override val authLoginCta = "እቶ"
    override val authPhoneLabel = "ቁጽሪ ስልኪ"
    override val authPasswordLabel = "መሕለፊ ቃል"
}

object SomaliStrings : AppStrings by EnglishStrings {
    override val tagline = "Taabo • Kasbo Qadaadiic • La Bax"

    override val navTap = "Taabo"
    override val navGames = "Ciyaaro"
    override val navTasks = "Hawlo"
    override val navWallet = "Boorso"
    override val navLeaderboard = "Kala Sarrayn"
    override val navSettings = "Dejinta"

    override val coinBalance = "Hadhaaga Qadaadiicda"
    override val currencyWalletLabel = "Boorsada Lacagta"
    override val coinsUnit = "Qadaadiic"
    override val coinSingular = "Qadaadiic"
    override val tapsRuleBadge: (Int) -> String = { coinsPer50 -> "50 Taabasho = $coinsPer50 Qadaadiic" }
    override val tapToEarnHint = "Taabo si aad u kasbato GOAT"
    override val tapsToNextCoin: (Int) -> String = { rem -> "$rem taabasho ayaa ka hadhay" }
    override val coinEarnedBanner: (Int) -> String = { c -> "+$c Qadaadiic ayaad heshay!" }
    override val todayTapsLabel = "Taabashada Maanta"
    override val lifetimeCoinsLabel = "Wadarta Qadaadiicda"
    override val dailyGoalLabel = "Yoolka Maalinlaha"
    override val levelBadgeShort: (Int) -> String = { lv -> if (lv == 0) "Bilow" else "GOAT $lv" }

    override val walletTitle = "Boorsada GOAT"
    override val walletTabRecharge = "Ku Shub"
    override val walletTabExchange = "Sarif"
    override val walletTabWithdraw = "La Bax"
    override val availableCoinsLabel = "Qadaadiicda Diyaarka ah"
    override val availableCashLabel: (String) -> String = { cur -> "Lacagta ($cur)" }
    override val walletHistoryTitle = "Taariikhda Boorsada"
    override val comingSoonBadge = "Dhawaan imanaya"
    override val availableNowBadge = "Hadda Diyaar"

    override val tasksHubTitle = "Hawlaha & Heerarka"
    override val tabDailyTasks = "Hawlaha Maanta"
    override val tabVipLevels = "Heerarka VIP"
    override val currentLevelLabel = "Heerka Hadda"
    override val unlockedBadge = "Furan"
    override val activeBadge = "Shaqaynaya"
    override val lockedBadge = "Xidhan"
    override val buyLevelLocalCta: (String) -> String = { amount -> "Ku Iibso $amount" }
    override val coinOnlyPlatformRule = "Heerka Bilowga waa bilaash. Heerarka 1–10 waxaa lagu iibsadaa lacagta maxalliga ah."
    override val needMoreCoinsHint: (String) -> String = { currency -> "Lacag dheeraad ah ma u baahan tahay? Ku shub $currency boorsada." }

    override val buyTapTapTitle = "Iibso Tap-Tap"
    override val buyTapTapCta = "Iibso Tap-Tap"

    override val settingsTitle = "Dejinta"
    override val languageSection = "Luqadda"
    override val languageDescription = "Dooro luqadda aad rabto"
    override val appearanceSection = "Muuqaalka"
    override val darkModeLabel = "Habka Madow"
    override val appUpdatesSection = "Cusboonaysiinta App-ka"
    override val checkUpdatesCta = "Hubi Cusboonaysiinta"
    override val downloadUpdateApkCta = "Soo Deji & Rakib"
    override val logoutCta = "Ka Bax"

    override val authRegisterCta = "Isdiiwaangeli"
    override val authLoginCta = "Gal"
    override val authPhoneLabel = "Lambarka Taleefanka"
    override val authPasswordLabel = "Eraysirka"
}

object ArabicStrings : AppStrings by EnglishStrings {
    override val tagline = "انقر • اربح العملات • اسحب"

    override val navTap = "انقر"
    override val navGames = "ألعاب"
    override val navTasks = "المهام"
    override val navWallet = "المحفظة"
    override val navLeaderboard = "المتصدرين"
    override val navSettings = "الإعدادات"

    override val coinBalance = "رصيد العملات"
    override val currencyWalletLabel = "محفظة النقد"
    override val coinsUnit = "عملة"
    override val coinSingular = "عملة"
    override val tapsRuleBadge: (Int) -> String = { coinsPer50 -> "50 نقرة = $coinsPer50 عملات" }
    override val tapToEarnHint = "انقر لربح عملات GOAT"
    override val tapsToNextCoin: (Int) -> String = { rem -> "متبقي $rem نقرة للعملة التالية" }
    override val coinEarnedBanner: (Int) -> String = { c -> "+$c عملة جديدة!" }
    override val todayTapsLabel = "نقرات اليوم"
    override val lifetimeCoinsLabel = "إجمالي العملات"
    override val dailyGoalLabel = "الهدف اليومي"
    override val levelBadgeShort: (Int) -> String = { lv -> if (lv == 0) "مبتدئ" else "GOAT $lv" }

    override val walletTitle = "محفظة GOAT"
    override val walletTabRecharge = "شحن"
    override val walletTabExchange = "تحويل"
    override val walletTabWithdraw = "سحب"
    override val availableCoinsLabel = "العملات المتاحة"
    override val availableCashLabel: (String) -> String = { cur -> "الرصيد النقدي ($cur)" }
    override val walletHistoryTitle = "سجل المعاملات"
    override val comingSoonBadge = "قريباً"
    override val availableNowBadge = "متاح الآن"

    override val tasksHubTitle = "المهام والمستويات"
    override val tabDailyTasks = "المهام اليومية"
    override val tabVipLevels = "مستويات VIP"
    override val currentLevelLabel = "المستوى الحالي"
    override val unlockedBadge = "مفتوح"
    override val activeBadge = "نشط"
    override val lockedBadge = "مقفل"
    override val buyLevelLocalCta: (String) -> String = { amount -> "ترقية مقابل $amount" }
    override val coinOnlyPlatformRule = "المستوى المبتدئ مجاني. يتم شراء المستويات 1–10 بالعملة المحلية."
    override val needMoreCoinsHint: (String) -> String = { currency -> "تحتاج رصيداً إضافياً؟ قم بشحن $currency في المحفظة." }

    override val buyTapTapTitle = "شراء Tap-Tap"
    override val buyTapTapCta = "شراء Tap-Tap"

    override val settingsTitle = "الإعدادات"
    override val languageSection = "اللغة"
    override val languageDescription = "اختر لغة التطبيق المفضلة"
    override val appearanceSection = "المظهر"
    override val darkModeLabel = "الوضع الداكن"
    override val appUpdatesSection = "تحديثات التطبيق"
    override val checkUpdatesCta = "التحقق من التحديثات"
    override val downloadUpdateApkCta = "تنزيل وتثبيت التحديث"
    override val logoutCta = "تسجيل الخروج"

    override val authRegisterCta = "إنشاء حساب"
    override val authLoginCta = "تسجيل الدخول"
    override val authPhoneLabel = "رقم الهاتف"
    override val authPasswordLabel = "كلمة المرور"
}

object FrenchStrings : AppStrings by EnglishStrings {
    override val tagline = "Tapez • Gagnez • Retirez"

    override val navTap = "Taper"
    override val navGames = "Jeux"
    override val navTasks = "Tâches"
    override val navWallet = "Portefeuille"
    override val navLeaderboard = "Classement"
    override val navSettings = "Paramètres"

    override val coinBalance = "Solde de Pièces"
    override val currencyWalletLabel = "Portefeuille Cash"
    override val coinsUnit = "Pièces"
    override val coinSingular = "Pièce"
    override val tapsRuleBadge: (Int) -> String = { coinsPer50 -> "50 Taps = $coinsPer50 ${if (coinsPer50 == 1) "Pièce" else "Pièces"}" }
    override val tapToEarnHint = "Tapez pour gagner des pièces GOAT"
    override val tapsToNextCoin: (Int) -> String = { rem -> "$rem taps avant la prochaine pièce" }
    override val coinEarnedBanner: (Int) -> String = { c -> "+$c Pièces Gagnées !" }
    override val todayTapsLabel = "Taps d'aujourd'hui"
    override val lifetimeCoinsLabel = "Total des Pièces"
    override val dailyGoalLabel = "Objectif Quotidien"
    override val levelBadgeShort: (Int) -> String = { lv -> if (lv == 0) "Débutant" else "GOAT $lv" }

    override val walletTitle = "Portefeuille GOAT"
    override val walletTabRecharge = "Recharger"
    override val walletTabExchange = "Échanger"
    override val walletTabWithdraw = "Retirer"
    override val availableCoinsLabel = "Pièces Disponibles"
    override val availableCashLabel: (String) -> String = { cur -> "Solde Cash ($cur)" }
    override val walletHistoryTitle = "Historique"
    override val comingSoonBadge = "Bientôt"
    override val availableNowBadge = "Disponible"

    override val tasksHubTitle = "Tâches & Niveaux"
    override val tabDailyTasks = "Tâches du Jour"
    override val tabVipLevels = "Niveaux VIP"
    override val currentLevelLabel = "Niveau Actuel"
    override val unlockedBadge = "Débloqué"
    override val activeBadge = "Actif"
    override val lockedBadge = "Verrouillé"
    override val buyLevelLocalCta: (String) -> String = { amount -> "Débloquer pour $amount" }
    override val coinOnlyPlatformRule = "Le niveau Débutant est gratuit. Les niveaux 1–10 s'achètent en devise locale."
    override val needMoreCoinsHint: (String) -> String = { currency -> "Besoin de fonds ? Rechargez $currency dans le Portefeuille." }

    override val buyTapTapTitle = "Acheter Tap-Tap"
    override val buyTapTapCta = "Acheter Tap-Tap"

    override val settingsTitle = "Paramètres"
    override val languageSection = "Langue"
    override val languageDescription = "Choisissez votre langue préférée"
    override val appearanceSection = "Apparence"
    override val darkModeLabel = "Mode Sombre"
    override val appUpdatesSection = "Mises à Jour"
    override val checkUpdatesCta = "Vérifier les Mises à Jour"
    override val downloadUpdateApkCta = "Télécharger & Installer"
    override val logoutCta = "Déconnexion"

    override val authRegisterCta = "S'inscrire"
    override val authLoginCta = "Se Connecter"
    override val authPhoneLabel = "Numéro de Téléphone"
    override val authPasswordLabel = "Mot de Passe"
}

object SwahiliStrings : AppStrings by EnglishStrings {
    override val tagline = "Gonga • Pata Sarafu • Toa Pesa"

    override val navTap = "Gonga"
    override val navGames = "Michezo"
    override val navTasks = "Kazi"
    override val navWallet = "Pochi"
    override val navLeaderboard = "Orodha"
    override val navSettings = "Mipangilio"

    override val coinBalance = "Salio la Sarafu"
    override val currencyWalletLabel = "Pochi ya Fedha"
    override val coinsUnit = "Sarafu"
    override val coinSingular = "Sarafu"
    override val tapsRuleBadge: (Int) -> String = { coinsPer50 -> "Gonga 50 = Sarafu $coinsPer50" }
    override val tapToEarnHint = "Gonga ili kupata Sarafu za GOAT"
    override val tapsToNextCoin: (Int) -> String = { rem -> "Bado gonga $rem kupata sarafu" }
    override val coinEarnedBanner: (Int) -> String = { c -> "+$c Sarafu Umepata!" }
    override val todayTapsLabel = "Gonga za Leo"
    override val lifetimeCoinsLabel = "Jumla ya Sarafu"
    override val dailyGoalLabel = "Lengo la Siku"
    override val levelBadgeShort: (Int) -> String = { lv -> if (lv == 0) "Mwanzo" else "GOAT $lv" }

    override val walletTitle = "Pochi ya GOAT"
    override val walletTabRecharge = "Weka Pesa"
    override val walletTabExchange = "Badilisha"
    override val walletTabWithdraw = "Toa Pesa"
    override val availableCoinsLabel = "Sarafu Zilizopo"
    override val availableCashLabel: (String) -> String = { cur -> "Salio ($cur)" }
    override val walletHistoryTitle = "Historia ya Pochi"
    override val comingSoonBadge = "Inakuja Hivi Karibuni"
    override val availableNowBadge = "Inapatikana"

    override val tasksHubTitle = "Kazi na Ngazi"
    override val tabDailyTasks = "Kazi za Kila Siku"
    override val tabVipLevels = "Ngazi za VIP"
    override val currentLevelLabel = "Ngazi ya Sasa"
    override val unlockedBadge = "Imefunguliwa"
    override val activeBadge = "Inatumika"
    override val lockedBadge = "Imefungwa"
    override val buyLevelLocalCta: (String) -> String = { amount -> "Panda Ngazi kwa $amount" }
    override val coinOnlyPlatformRule = "Ngazi ya Mwanzo ni bure. Ngazi 1–10 hununuliwa kwa fedha ya ndani."
    override val needMoreCoinsHint: (String) -> String = { currency -> "Unahitaji fedha zaidi? Weka $currency kwenye Pochi." }

    override val buyTapTapTitle = "Nunua Tap-Tap"
    override val buyTapTapCta = "Nunua Tap-Tap"

    override val settingsTitle = "Mipangilio"
    override val languageSection = "Lugha"
    override val languageDescription = "Chagua lugha unayopendelea"
    override val appearanceSection = "Muonekano"
    override val darkModeLabel = "Hali ya Giza"
    override val appUpdatesSection = "Masasisho ya App"
    override val checkUpdatesCta = "Angalia Masasisho"
    override val downloadUpdateApkCta = "Pakua na Sakinisha"
    override val logoutCta = "Toka"

    override val authRegisterCta = "Jisajili"
    override val authLoginCta = "Ingia"
    override val authPhoneLabel = "Nambari ya Simu"
    override val authPasswordLabel = "Nenosiri"
}
