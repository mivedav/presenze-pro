package com.presenzepro.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AppDatabase
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.MembershipPlanEntity
import com.presenzepro.app.domain.AppError
import com.presenzepro.app.domain.PlanType
import org.junit.Assert.fail

/** Utilità comuni dei test (equivalente di TestSupport.swift). Database Room in memoria. */
object TestSupport {

    fun makeDatabase(): AppDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    suspend fun makeLocation(dao: AppDao, name: String = "Sede Test", price: Double = 12.0): LocationEntity {
        val location = LocationEntity(name = name, singleEntryPrice = price)
        dao.upsertLocation(location)
        return location
    }

    suspend fun makeMember(
        dao: AppDao,
        first: String = "Mario",
        last: String = "Rossi",
        cardCode: String = "T-0001"
    ): MemberEntity {
        val member = MemberEntity(firstName = first, lastName = last, cardCode = cardCode)
        dao.upsertMember(member)
        return member
    }

    fun makeCreditsPlan(credits: Int = 5, validityDays: Int = 30): MembershipPlanEntity =
        MembershipPlanEntity(
            name = "Pacchetto $credits",
            type = PlanType.credits,
            price = 50.0,
            credits = credits,
            durationDays = 0,
            validityDays = validityDays,
            maxFreezes = 1
        )

    fun makeTimePlan(durationDays: Int = 30, price: Double = 60.0): MembershipPlanEntity =
        MembershipPlanEntity(
            name = "Mensile",
            type = PlanType.time,
            price = price,
            credits = 0,
            durationDays = durationDays,
            validityDays = 0,
            maxFreezes = 2
        )

    /** Esegue [block] attendendosi un [AppError] e lo restituisce. */
    suspend fun expectAppError(block: suspend () -> Unit): AppError {
        try {
            block()
        } catch (e: AppError) {
            return e
        } catch (e: Throwable) {
            fail("Atteso AppError, ricevuto $e")
            throw e
        }
        fail("Atteso AppError, nessuna eccezione lanciata")
        throw IllegalStateException("unreachable")
    }
}
