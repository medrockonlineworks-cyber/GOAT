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
    version = 4,
    exportSchema = false,
)
abstract class BirrTapDatabase : RoomDatabase() {
    abstract fun birrTapDao(): BirrTapDao

    companion object {
        @Volatile
        private var INSTANCE: BirrTapDatabase? = null

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE wallet_transactions ADD COLUMN userPhone TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE wallet_transactions ADD COLUMN description TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE wallet_transactions ADD COLUMN screenshotBase64 TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE wallet_transactions ADD COLUMN taxRef TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE wallet_transactions ADD COLUMN taxScreenshotBase64 TEXT NOT NULL DEFAULT ''")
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
        }

        fun getInstance(context: Context): BirrTapDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BirrTapDatabase::class.java,
                    "goat_platform_database.db",
                )
                    .addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
