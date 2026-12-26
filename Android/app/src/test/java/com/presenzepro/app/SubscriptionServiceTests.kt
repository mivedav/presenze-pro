package com.presenzepro.app

import com.presenzepro.app.core.addDaysKeepingTime
import com.presenzepro.app.core.now
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AppDatabase
import com.presenzepro.app.domain.MembershipStatus
import com.presenzepro.app.domain.PaymentMethod
import com.presenzepro.app.domain.canFreeze
import com.presenzepro.app.domain.daysRemaining
import com.presenzepro.app.domain.expiryDescription
import com.presenzepro.app.domain.isUsable
import com.presenzepro.app.domain.status
import com.presenzepro.app.services.SubscriptionService
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SubscriptionServiceTests {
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
    fun testSellCreatesMembershipAndPayment() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeCreditsPlan(credits = 10, validityDays = 90)
        dao.upsertPlan(plan)
        val start = now().startOfDay()

        val membership = SubscriptionService.sell(
            dao = dao,
            member = member,
            plan = plan,
            location = location,
            startDate = start,
            price = 80.0,
            method = PaymentMethod.card,
            operatorName = "Test"
        )
        val saved = dao.membership(membership.id)!!

        assertEquals(10, saved.creditsRemaining)
        assertEquals(80.0, saved.pricePaid, 0.001)
        assertEquals(plan.graceDays, saved.graceDays)
        assertEquals(start.addDaysKeepingTime(90), saved.endDate)
        assertEquals(member.id, saved.memberId)

        val payments = dao.payments()
        assertEquals(1, payments.size)
        assertEquals(80.0, payments.first().amount, 0.001)
        assertEquals(PaymentMethod.card, payments.first().method)
        assertEquals("membership", payments.first().kind)
        assertEquals(saved.id, payments.first().membershipId)
        assertEquals(location.id, payments.first().locationId)
    }

    @Test
    fun testTimePlanHasDurationExpiry() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeTimePlan(durationDays = 30)
        dao.upsertPlan(plan)
        val start = now().startOfDay()

        val membership = SubscriptionService.create(
            dao = dao,
            member = member,
            plan = plan,
            locationId = location.id,
            startDate = start,
            price = 60.0
        )
        val saved = dao.membership(membership.id)!!

        assertEquals(0, saved.creditsRemaining)
        assertEquals(start.addDaysKeepingTime(30), saved.endDate)
        assertEquals(MembershipStatus.active, saved.status(plan))
        assertTrue(saved.isUsable(plan))
    }

    @Test
    fun testCreditsPlanWithoutValidityNeverExpires() = runBlocking {
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeCreditsPlan(credits = 5, validityDays = 0)
        dao.upsertPlan(plan)

        val membership = SubscriptionService.create(
            dao = dao,
            member = member,
            plan = plan,
            locationId = null,
            startDate = now().startOfDay(),
            price = 45.0
        )
        val saved = dao.membership(membership.id)!!

        assertNull(saved.endDate)
        assertEquals("Nessuna scadenza", saved.expiryDescription())
        assertEquals(MembershipStatus.active, saved.status(plan))
    }

    @Test
    fun testExpiredMembershipStatus() = runBlocking {
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeTimePlan(durationDays = 30)
        dao.upsertPlan(plan)
        val longAgo = now().startOfDay().addDaysKeepingTime(-60)

        val membership = SubscriptionService.create(
            dao = dao,
            member = member,
            plan = plan,
            locationId = null,
            startDate = longAgo,
            price = 60.0
        )
        val saved = dao.membership(membership.id)!!

        assertEquals(MembershipStatus.expired, saved.status(plan))
        assertFalse(saved.isUsable(plan))
    }

    @Test
    fun testGraceDaysKeepMembershipUsable() = runBlocking {
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeTimePlan(durationDays = 30).copy(graceDays = 5)
        dao.upsertPlan(plan)
        val start = now().startOfDay().addDaysKeepingTime(-33)

        val membership = SubscriptionService.create(
            dao = dao,
            member = member,
            plan = plan,
            locationId = null,
            startDate = start,
            price = 60.0
        )
        val saved = dao.membership(membership.id)!!

        assertEquals(5, saved.graceDays)
        assertNotEquals(MembershipStatus.expired, saved.status(plan))
        assertTrue(saved.isUsable(plan))
    }

    @Test
    fun testExpiringMembershipDetectedWithinLeadDays() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeTimePlan(durationDays = 30)
        dao.upsertPlan(plan)
        val start = now().startOfDay().addDaysKeepingTime(-27)

        val membership = SubscriptionService.create(
            dao = dao,
            member = member,
            plan = plan,
            locationId = location.id,
            startDate = start,
            price = 60.0
        )
        SubscriptionService.sell(
            dao = dao,
            member = TestSupport.makeMember(dao, first = "Anna", last = "Bianchi", cardCode = "T-0002"),
            plan = plan,
            location = location,
            startDate = now().startOfDay(),
            price = 60.0,
            method = PaymentMethod.cash,
            operatorName = "Test"
        )

        val all = dao.memberships()
        val expiring = SubscriptionService.expiring(
            memberships = all,
            plans = dao.plans(),
            withinDays = 7,
            locationId = location.id
        )
        assertEquals(1, expiring.size)
        assertEquals(membership.id, expiring.first().id)
        val saved = dao.membership(membership.id)!!
        assertEquals(MembershipStatus.expiring, saved.status(plan))
        assertEquals(3, saved.daysRemaining())
    }

    @Test
    fun testFreezeAndUnfreezeExtendEndDate() = runBlocking {
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeTimePlan(durationDays = 30).copy(maxFreezes = 1)
        dao.upsertPlan(plan)
        val start = now().startOfDay()

        val membership = SubscriptionService.create(
            dao = dao,
            member = member,
            plan = plan,
            locationId = null,
            startDate = start,
            price = 60.0
        )
        val originalEnd = membership.endDate

        SubscriptionService.freeze(dao, membership)
        val frozen = dao.membership(membership.id)!!
        assertTrue(frozen.isSuspended)
        assertEquals(MembershipStatus.suspended, frozen.status(plan))
        assertEquals(1, frozen.freezeCount)
        assertFalse(frozen.canFreeze(plan))
        assertFalse(frozen.isUsable(plan))

        // Simula una sospensione iniziata 10 giorni fa.
        val suspendedEarlier = frozen.copy(
            suspendedAt = now().startOfDay().addDaysKeepingTime(-10)
        )
        dao.upsertMembership(suspendedEarlier)

        SubscriptionService.unfreeze(dao, suspendedEarlier)
        val unfrozen = dao.membership(membership.id)!!
        assertFalse(unfrozen.isSuspended)
        assertNull(unfrozen.suspendedAt)
        assertEquals(originalEnd!!.addDaysKeepingTime(10), unfrozen.endDate)
    }

    @Test
    fun testCancelMakesMembershipUnusable() = runBlocking {
        val member = TestSupport.makeMember(dao)
        val plan = TestSupport.makeCreditsPlan(credits = 5)
        dao.upsertPlan(plan)
        val membership = SubscriptionService.create(
            dao = dao,
            member = member,
            plan = plan,
            locationId = null,
            startDate = now().startOfDay(),
            price = 50.0
        )

        SubscriptionService.cancel(dao, membership)
        val cancelled = dao.membership(membership.id)!!
        assertEquals(MembershipStatus.cancelled, cancelled.status(plan))
        assertFalse(cancelled.isUsable(plan))
        assertNull(
            SubscriptionService.bestMembership(
                memberId = member.id,
                memberships = dao.memberships(),
                plans = dao.plans(),
                locationId = null
            )
        )
    }

    @Test
    fun testBestMembershipPrefersEarliestExpiryAndLocation() = runBlocking {
        val locationA = TestSupport.makeLocation(dao, name = "A")
        val locationB = TestSupport.makeLocation(dao, name = "B")
        val member = TestSupport.makeMember(dao)
        val monthly = TestSupport.makeTimePlan(durationDays = 30)
        val quarterly = TestSupport.makeTimePlan(durationDays = 90)
        dao.upsertPlan(monthly)
        dao.upsertPlan(quarterly)

        SubscriptionService.create(
            dao = dao,
            member = member,
            plan = quarterly,
            locationId = locationA.id,
            startDate = now().startOfDay(),
            price = 160.0
        )
        val shorter = SubscriptionService.create(
            dao = dao,
            member = member,
            plan = monthly,
            locationId = locationB.id,
            startDate = now().startOfDay(),
            price = 60.0
        )

        val memberships = dao.memberships()
        val plans = dao.plans()
        assertEquals(
            shorter.id,
            SubscriptionService.bestMembership(member.id, memberships, plans, locationB.id)?.id
        )
        assertEquals(
            shorter.id,
            SubscriptionService.bestMembership(member.id, memberships, plans, null)?.id
        )
        assertNotNull(
            SubscriptionService.bestMembership(member.id, memberships, plans, locationA.id)
        )
    }
}
