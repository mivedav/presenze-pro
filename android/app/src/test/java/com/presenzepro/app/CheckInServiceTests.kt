package com.presenzepro.app

import com.presenzepro.app.core.DAY_MILLIS
import com.presenzepro.app.core.now
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AppDatabase
import com.presenzepro.app.data.CheckInEntity
import com.presenzepro.app.domain.AppError
import com.presenzepro.app.domain.CheckInKind
import com.presenzepro.app.domain.PaymentMethod
import com.presenzepro.app.domain.displayName
import com.presenzepro.app.services.CheckInService
import com.presenzepro.app.services.SubscriptionService
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CheckInServiceTests {
    private lateinit var db: AppDatabase
    private lateinit var dao: AppDao

    @Before
    fun setUp() {
        db = TestSupport.makeDatabase()
        dao = db.dao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun testCheckInDecrementsCredits() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeCreditsPlan(credits = 5)
        dao.upsertPlan(plan)
        val membership = SubscriptionService.sell(
            dao, member, plan, location, now().startOfDay(), 50.0, PaymentMethod.cash, "Test"
        )

        val checkIn = CheckInService.checkIn(
            dao = dao,
            member = member,
            location = location,
            membership = membership,
            blockDuplicates = true,
            operatorName = "Test"
        )

        assertEquals(CheckInKind.membership, checkIn.kind)
        assertEquals(4, dao.membership(membership.id)!!.creditsRemaining)
        assertEquals(location.id, checkIn.locationId)
        assertEquals(1, dao.checkIns().size)
    }

    @Test
    fun testTimeBasedCheckInDoesNotUseCredits() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeTimePlan()
        dao.upsertPlan(plan)
        val membership = SubscriptionService.sell(
            dao, member, plan, location, now().startOfDay(), 60.0, PaymentMethod.card, "Test"
        )

        CheckInService.checkIn(dao, member, location, membership, false, "Test")
        CheckInService.checkIn(dao, member, location, membership, false, "Test")

        assertEquals(0, dao.membership(membership.id)!!.creditsRemaining)
        assertEquals(2, dao.checkIns().size)
    }

    @Test
    fun testDuplicateCheckInIsBlocked() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeCreditsPlan(credits = 5)
        dao.upsertPlan(plan)
        val membership = SubscriptionService.sell(
            dao, member, plan, location, now().startOfDay(), 50.0, PaymentMethod.cash, "Test"
        )

        CheckInService.checkIn(dao, member, location, membership, true, "Test")

        val error = TestSupport.expectAppError {
            CheckInService.checkIn(dao, member, location, membership, true, "Test")
        }
        assertEquals(AppError.AlreadyCheckedIn, error)
        assertEquals(4, dao.membership(membership.id)!!.creditsRemaining)
    }

    @Test
    fun testCheckInWithoutMembershipThrows() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val member = TestSupport.makeMember(dao)

        val error = TestSupport.expectAppError {
            CheckInService.checkIn(dao, member, location, null, true, "Test")
        }
        assertEquals(AppError.NoActiveMembership, error)
    }

    @Test
    fun testExhaustedCreditsThrow() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeCreditsPlan(credits = 1)
        dao.upsertPlan(plan)
        val membership = SubscriptionService.sell(
            dao, member, plan, location, now().startOfDay(), 20.0, PaymentMethod.cash, "Test"
        )

        CheckInService.checkIn(dao, member, location, membership, false, "Test")
        val exhausted = dao.membership(membership.id)!!

        val error = TestSupport.expectAppError {
            CheckInService.checkIn(dao, member, location, exhausted, false, "Test")
        }
        assertEquals(AppError.NoCredits, error)
        assertEquals(0, dao.membership(membership.id)!!.creditsRemaining)
    }

    @Test
    fun testWrongLocationIsRejected() = runBlocking {
        val locationA = TestSupport.makeLocation(dao, name = "A")
        val locationB = TestSupport.makeLocation(dao, name = "B")
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeCreditsPlan(credits = 5).copy(allowedLocationIDs = listOf(locationA.id))
        dao.upsertPlan(plan)
        val membership = SubscriptionService.sell(
            dao, member, plan, locationA, now().startOfDay(), 50.0, PaymentMethod.cash, "Test"
        )

        val error = TestSupport.expectAppError {
            CheckInService.checkIn(dao, member, locationB, membership, true, "Test")
        }
        assertEquals(AppError.WrongLocation, error)
        assertEquals(5, dao.membership(membership.id)!!.creditsRemaining)
    }

    @Test
    fun testSellSingleEntryForGuest() = runBlocking {
        val location = TestSupport.makeLocation(dao, price = 12.0)

        val checkIn = CheckInService.sellSingleEntry(
            dao = dao,
            member = null,
            guestName = "Ospite Prova",
            location = location,
            amount = 12.0,
            method = PaymentMethod.cash,
            operatorName = "Test"
        )

        val payments = dao.payments()
        assertEquals(CheckInKind.singleEntry, checkIn.kind)
        assertEquals("Ospite Prova", checkIn.displayName(null))
        assertEquals(12.0, checkIn.amountPaid, 0.001)
        assertEquals(1, payments.size)
        assertEquals(12.0, payments.first().amount, 0.001)
        assertEquals("singleEntry", payments.first().kind)
        assertTrue(payments.first().receiptNumber.startsWith("RIC-"))
    }

    @Test
    fun testCheckInsTodayFiltersByLocation() = runBlocking {
        val locationA = TestSupport.makeLocation(dao, name = "A")
        val locationB = TestSupport.makeLocation(dao, name = "B")
        val current = now()
        dao.upsertCheckIn(CheckInEntity(date = current, locationId = locationA.id))
        dao.upsertCheckIn(CheckInEntity(date = current, locationId = locationB.id))
        dao.upsertCheckIn(CheckInEntity(date = current - DAY_MILLIS, locationId = locationA.id))

        val all = dao.checkIns()
        val todayA = CheckInService.checkInsToday(all, locationA.id)
        assertEquals(1, todayA.size)
        assertEquals(locationA.id, todayA.first().locationId)
        assertEquals(2, CheckInService.checkInsToday(all, null).size)
    }
}
