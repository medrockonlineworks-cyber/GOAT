package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        SavedPayoutAccountEntity::class,
        WalletTransactionEntity::class,
        UsedVerificationCodeEntity::class,
        GeneratedCodeEntity::class,
        TaskClaimEntity::class,
        LeaderboardPeerEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class BirrTapDatabase : RoomDatabase() {
    abstract fun birrTapDao(): BirrTapDao

    companion object {
        private const val DB_NAME = "goat_platform_database.db"

        @Volatile
        private var INSTANCE: BirrTapDatabase? = null

        private fun upgradeToV5(db: SupportSQLiteDatabase) {
            val existingColumns = mutableSetOf<String>()
            db.query("PRAGMA table_info(`wallet_transactions`)").use { cursor ->
                val nameIdx = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIdx >= 0) {
                        existingColumns.add(cursor.getString(nameIdx))
                    }
                }
            }

            // Rebuild wallet_transactions with the exact v5 column definitions (including DEFAULT '')
            // so upgrades from v3, early v4 (without DEFAULT ''), and late v4 all match Room validation
            // while preserving every existing transaction row.
            db.execSQL("DROP TABLE IF EXISTS `wallet_transactions_v5_tmp`")
            db.execSQL(
                "CREATE TABLE `wallet_transactions_v5_tmp` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`referenceCode` TEXT NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`providerId` TEXT NOT NULL, " +
                    "`title` TEXT NOT NULL, " +
                    "`accountHolderName` TEXT NOT NULL, " +
                    "`accountIdentifier` TEXT NOT NULL, " +
                    "`coinsDelta` INTEGER NOT NULL, " +
                    "`localAmountDelta` REAL NOT NULL, " +
                    "`currencyCode` TEXT NOT NULL, " +
                    "`usdEquivalent` REAL NOT NULL, " +
                    "`status` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, " +
                    "`userPhone` TEXT NOT NULL DEFAULT '', " +
                    "`description` TEXT NOT NULL DEFAULT '', " +
                    "`screenshotBase64` TEXT NOT NULL DEFAULT '', " +
                    "`taxRef` TEXT NOT NULL DEFAULT '', " +
                    "`taxScreenshotBase64` TEXT NOT NULL DEFAULT '')"
            )

            val coreColumnsPresent = listOf(
                "id", "referenceCode", "type", "providerId", "title",
                "accountHolderName", "accountIdentifier", "coinsDelta",
                "localAmountDelta", "currencyCode", "usdEquivalent", "status", "createdAt",
            ).all { it in existingColumns }

            if (coreColumnsPresent) {
                val userPhoneExpr = if ("userPhone" in existingColumns) "COALESCE(`userPhone`, '')" else "''"
                val descExpr = if ("description" in existingColumns) "COALESCE(`description`, '')" else "''"
                val shotExpr = if ("screenshotBase64" in existingColumns) "COALESCE(`screenshotBase64`, '')" else "''"
                val taxRefExpr = if ("taxRef" in existingColumns) "COALESCE(`taxRef`, '')" else "''"
                val taxShotExpr = if ("taxScreenshotBase64" in existingColumns) "COALESCE(`taxScreenshotBase64`, '')" else "''"

                db.execSQL(
                    "INSERT INTO `wallet_transactions_v5_tmp` (" +
                        "`id`, `referenceCode`, `type`, `providerId`, `title`, " +
                        "`accountHolderName`, `accountIdentifier`, `coinsDelta`, " +
                        "`localAmountDelta`, `currencyCode`, `usdEquivalent`, `status`, `createdAt`, " +
                        "`userPhone`, `description`, `screenshotBase64`, `taxRef`, `taxScreenshotBase64`) " +
                        "SELECT `id`, `referenceCode`, `type`, `providerId`, `title`, " +
                        "`accountHolderName`, `accountIdentifier`, `coinsDelta`, " +
                        "`localAmountDelta`, `currencyCode`, `usdEquivalent`, `status`, `createdAt`, " +
                        "$userPhoneExpr, $descExpr, $shotExpr, $taxRefExpr, $taxShotExpr " +
                        "FROM `wallet_transactions`"
                )
            }

            db.execSQL("DROP TABLE IF EXISTS `wallet_transactions`")
            db.execSQL("ALTER TABLE `wallet_transactions_v5_tmp` RENAME TO `wallet_transactions`")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `used_verification_codes` (" +
                    "`code` TEXT NOT NULL, " +
                    "`txId` INTEGER NOT NULL, " +
                    "`usedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`code`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `generated_verification_codes` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`code` TEXT NOT NULL, " +
                    "`phone` TEXT NOT NULL, " +
                    "`amount` TEXT NOT NULL, " +
                    "`reference` TEXT NOT NULL, " +
                    "`expiryTime` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL)"
            )
        }

        internal val MIGRATION_3_5 = object : Migration(3, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                upgradeToV5(db)
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                upgradeToV5(db)
            }
        }

        fun getInstance(context: Context): BirrTapDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BirrTapDatabase::class.java,
                    DB_NAME,
                )
                    .addMigrations(MIGRATION_3_5, MIGRATION_4_5)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
