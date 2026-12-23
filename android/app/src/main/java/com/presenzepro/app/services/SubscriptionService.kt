package com.presenzepro.app.services

import com.presenzepro.app.core.addDaysKeepingTime
import com.presenzepro.app.core.daysBetween
import com.presenzepro.app.core.euro
import com.presenzepro.app.core.now
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.MembershipEntity
import com.presenzepro.app.data.MembershipPlanEntity
import com.presenzepro.app.data.PaymentEntity
import com.presenzepro.app.domain.AuditActions
import com.presenzepro.app.domain.PlanType
import com.presenzepro.app.domain.canFreeze
import com.presenzepro.app.domain.daysRemaining
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.isUsable
import com.presenzepro.app.domain.isValidFor
import kotlin.math.max

object SubscriptionService {

    /**
     * Crea un abbonamento (senza pagamento).
     * Data fine: piani a tempo → start + durationDays; a ingressi → start + validityDays se > 0, altrimenti nessuna scadenza.
     */
    suspend fun create(
        dao: AppDao,
        member: MemberEntity,
        plan: MembershipPlanEntity,
        locationId: String?,
        startDate: Long,
        price: Double,
        actor: String = "Sistema",
        at: Long = now()
    ): MembershipEntity {
        val endDate: Long? = when (plan.type) {
            PlanType.time -> startDate.addDaysKeepingTime(max(plan.durationDays, 1))
            PlanType.credits -> if (plan.validityDays > 0) startDate.addDaysKeepingTime(plan.validityDays) else null
        }

        val membership = MembershipEntity(
            memberId = member.id,
            planId = plan.id,
            startDate = startDate,
            endDate = endDate,
            creditsRemaining = if (plan.type == PlanType.credits) plan.credits else 0,
            pricePaid = price,
            purchasedAtLocationId = locationId,
            graceDays = plan.graceDays,
            createdAt = at
        )
        dao.upsertMembership(membership)
        AuditService.log(
            dao,
            action = AuditActions.NEW_MEMBERSHIP,
            details = "${member.fullName} · ${plan.name} · ${price.euro()}",
            actor = actor,
            at = at
        )
        return membership
    }

    /** Vende un abbonamento: crea la membership e registra il pagamento con numero ricevuta. */
    suspend fun sell(
        dao: AppDao,
        member: MemberEntity,
        plan: MembershipPlanEntity,
        location: LocationEntity,
        startDate: Long,
        price: Double,
        method: com.presenzepro.app.domain.PaymentMethod,
        operatorName: String,
        at: Long = now()
    ): MembershipEntity {
        val membership = create(
            dao = dao,
            member = member,
            plan = plan,
            locationId = location.id,
            startDate = startDate,
            price = price,
            actor = "Sistema",
            at = at
        )

        val payment = PaymentEntity(
            date = at,
            amount = price,
            method = method,
            memberId = member.id,
            membershipId = membership.id,
            locationId = location.id,
            receiptNumber = ReceiptService.nextReceiptNumber(dao, at),
            kind = "membership",
            note = plan.name
        )
        dao.upsertPayment(payment)
        return membership
    }

    suspend fun freeze(dao: AppDao, membership: MembershipEntity, at: Long = now()) {
        val plan = membership.planId?.let { dao.plan(it) }
        if (!membership.canFreeze(plan)) return
        val updated = membership.copy(
            isSuspended = true,
            suspendedAt = at,
            freezeCount = membership.freezeCount + 1
        )
        dao.upsertMembership(updated)
        AuditService.log(
            dao,
            action = AuditActions.FREEZE,
            details = membership.memberId?.let { dao.member(it) }?.fullName ?: "—",
            actor = "Sistema",
            at = at
        )
    }

    suspend fun unfreeze(dao: AppDao, membership: MembershipEntity, at: Long = now()) {
        if (!membership.isSuspended) return
        var newEnd = membership.endDate
        val suspendedAt = membership.suspendedAt
        if (suspendedAt != null && newEnd != null) {
            val frozenDays = suspendedAt.startOfDay().daysBetween(at.startOfDay())
            if (frozenDays > 0) {
                newEnd = newEnd.addDaysKeepingTime(frozenDays)
            }
        }
        val updated = membership.copy(
            isSuspended = false,
            suspendedAt = null,
            endDate = newEnd
        )
        dao.upsertMembership(updated)
        AuditService.log(
            dao,
            action = AuditActions.UNFREEZE,
            details = membership.memberId?.let { dao.member(it) }?.fullName ?: "—",
            actor = "Sistema",
            at = at
        )
    }

    suspend fun cancel(dao: AppDao, membership: MembershipEntity, at: Long = now()) {
        val updated = membership.copy(isCancelled = true, isSuspended = false)
        dao.upsertMembership(updated)
        AuditService.log(
            dao,
            action = AuditActions.CANCEL_MEMBERSHIP,
            details = membership.memberId?.let { dao.member(it) }?.fullName ?: "—",
            actor = "Sistema",
            at = at
        )
    }

    /** Miglior abbonamento utilizzabile per un iscritto (scadenza più vicina, filtro sede). */
    fun bestMembership(
        memberId: String,
        memberships: List<MembershipEntity>,
        plans: List<MembershipPlanEntity>,
        locationId: String?,
        at: Long = now()
    ): MembershipEntity? {
        val planById = plans.associateBy { it.id }
        return memberships
            .filter { it.memberId == memberId }
            .filter { membership ->
                val plan = membership.planId?.let { planById[it] }
                if (!membership.isUsable(plan, at)) return@filter false
                if (locationId == null) return@filter true
                membership.isValidFor(plan, locationId)
            }
            .minByOrNull { it.endDate ?: Long.MAX_VALUE }
    }

    /** Abbonamenti in scadenza entro [days] giorni. */
    fun expiring(
        memberships: List<MembershipEntity>,
        plans: List<MembershipPlanEntity>,
        withinDays: Int,
        locationId: String? = null,
        at: Long = now()
    ): List<MembershipEntity> {
        val planById = plans.associateBy { it.id }
        return memberships
            .filter { membership ->
                val plan = membership.planId?.let { planById[it] }
                if (!membership.isUsable(plan, at)) return@filter false
                val remaining = membership.daysRemaining(at) ?: return@filter false
                if (remaining < 0 || remaining > withinDays) return@filter false
                if (locationId != null) membership.isValidFor(plan, locationId) else true
            }
            .sortedBy { it.daysRemaining(at) ?: 0 }
    }
}
