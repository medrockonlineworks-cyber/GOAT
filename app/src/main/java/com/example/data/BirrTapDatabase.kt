package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        SavedPayoutAccountEntity::class,
        WalletTransactionEntity::class,
        TaskClaimEntity::class,
        LeaderboardPeerEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class BirrTapDatabase : RoomDatabase() {
    abstract fun birrTapDao(): BirrTapDao

    companion object {
        @Volatile
        private var INSTANCE: BirrTapDatabase? = null

        fun getInstance(context: Context): BirrTapDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BirrTapDatabase::class.java,
                    "goat_platform_database.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
