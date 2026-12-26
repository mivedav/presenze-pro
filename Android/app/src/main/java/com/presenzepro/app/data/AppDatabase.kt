package com.presenzepro.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        LocationEntity::class,
        RoomEntity::class,
        MemberEntity::class,
        MembershipPlanEntity::class,
        MembershipEntity::class,
        CheckInEntity::class,
        PaymentEntity::class,
        CourseEntity::class,
        CourseSessionEntity::class,
        BookingEntity::class,
        InstructorEntity::class,
        StaffUserEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        const val DB_NAME = "presenze_pro.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
