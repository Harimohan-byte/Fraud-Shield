package com.fraudshield.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.fraudshield.data.db.dao.FlaggedMessageDao
import com.fraudshield.data.db.dao.ReportedNumberDao
import com.fraudshield.data.db.dao.CallLogDao
import com.fraudshield.data.db.dao.BlacklistDao
import com.fraudshield.data.db.entities.FlaggedMessage
import com.fraudshield.data.db.entities.ReportedNumber
import com.fraudshield.data.db.entities.CallLog
import com.fraudshield.data.db.entities.BlacklistedNumber
import com.fraudshield.data.db.dao.FraudReportDao
import com.fraudshield.data.db.entities.FraudReport


@Database(
    entities = [
        FlaggedMessage::class,
        ReportedNumber::class,
        CallLog::class,
        BlacklistedNumber::class,
        FraudReport::class
    ],
    version = 3,
    exportSchema = false
)
abstract class FraudShieldDatabase : RoomDatabase() {

    abstract fun flaggedMessageDao(): FlaggedMessageDao
    abstract fun reportedNumberDao(): ReportedNumberDao
    abstract fun callLogDao(): CallLogDao
    abstract fun blacklistDao(): BlacklistDao

    abstract fun fraudReportDao(): FraudReportDao

    companion object {
        @Volatile
        private var INSTANCE: FraudShieldDatabase? = null

        fun getDatabase(context: Context): FraudShieldDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FraudShieldDatabase::class.java,
                    "fraud_shield_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
