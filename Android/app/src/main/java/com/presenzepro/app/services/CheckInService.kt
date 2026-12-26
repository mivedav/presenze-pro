package com.presenzepro.app.services

import com.presenzepro.app.core.euro
import com.presenzepro.app.core.now
import com.presenzepro.app.core.sameDay
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.CheckInEntity
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.MembershipEntity
import com.presenzepro.app.data.PaymentEntity
import com.presenzepro.app.domain.AppError
import com.presenzepro.app.domain.AuditActions
import com.presenzepro.app.domain.CheckInKind
import com.presenzepro.app.domain.MembershipStatus
import com.presenzepro.app.domain.PaymentMethod
import com.presenzepro.app.domain.PlanType
import com.presenzepro.app.domain.displayName
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.isUsable
import com.presenzepro.app.domain.isValidFor
import com.presenzepro.app.domain.status

object CheckInService {

    /**
     * Registra un ingresso con abbonamento applicando le stesse regole dell'app iOS:
     * iscritto attivo, abbonamento valido per la sede, non scaduto/esaurito, blocco duplicati,
     * scalatura di un credito per i piani a ingressi.
     */
    suspend fun checkIn(
        dao: AppDao,
        member: MemberEntity,
        location: LocationEntity,
        membership: MembershipEntity?,
        blockDuplicates: Boolean,
        operatorName: String,
        at: Long = now()
    ): CheckInEntity {
        if (!member.isActive) throw AppError.MemberInactive

        val resolved = membership ?: SubscriptionService.bestMembership(
            memberId = member.id,
            memberships = dao.memberships(),
            plans = dao.plans(),
            locationId = location.id,
            at = at
        ) ?: throw AppError.NoActiveMembership

        val plan = resolved.planId?.let { dao.plan(it) }
        if (!resolved.isValidFor(plan, location.id)) throw AppError.WrongLocation
        if (!resolved.isUsable(plan, at)) {
            throw if (resolved.status(plan, at) == MembershipStatus.exhausted) AppError.NoCredits
            else AppError.MembershipExpired
        }

        if (blockDuplicates && hasCheckedInToday(dao.checkIns(), member.id, location.id, at)) {
            throw AppError.AlreadyCheckedIn
        }

        var updated = resolved
        if (plan?.type == PlanType.credits) {
            if (updated.creditsRemaining <= 0) throw AppError.NoCredits
            updated = updated.copy(creditsRemaining = updated.creditsRemaining - 1)
            dao.upsertMembership(updated)
        }

        val checkIn = CheckInEntity(
            date = at,
            kind = CheckInKind.membership,
            memberId = member.id,
            membershipId = updated.id,
            locationId = location.id,
            operatorName = operatorName
        )
        dao.upsertCheckIn(checkIn)
        AuditService.log(
            dao,
            action = AuditActions.CHECK_IN,
            details = "${member.fullName} · ${location.name}",
            actor = operatorName,
            at = at
        )
        return checkIn
    }

    /** Vende un ingresso singolo (iscritto o ospite) registrando pagamento e ingresso. */
    suspend fun sellSingleEntry(
        dao: AppDao,
        member: MemberEntity?,
        guestName: String,
        location: LocationEntity,
        amount: Double,
        method: PaymentMethod,
        operatorName: String,
        at: Long = now()
    ): CheckInEntity {
        if (member == null && guestName.trim().isEmpty()) throw AppError.MissingMember

        val note = if (member == null) guestName.trim() else ""
        val payment = PaymentEntity(
            date = at,
            amount = amount,
            method = method,
            memberId = member?.id,
            locationId = location.id,
            receiptNumber = ReceiptService.nextReceiptNumber(dao, at),
            kind = "singleEntry",
            note = note
        )
        dao.upsertPayment(payment)

        val checkIn = CheckInEntity(
            date = at,
            kind = CheckInKind.singleEntry,
            memberId = member?.id,
            locationId = location.id,
            amountPaid = amount,
            operatorName = operatorName,
            note = note
        )
        dao.upsertCheckIn(checkIn)
        AuditService.log(
            dao,
            action = AuditActions.SINGLE_ENTRY,
            details = "${member?.fullName ?: guestName.trim()} · ${location.name} · ${amount.euro()}",
            actor = operatorName,
            at = at
        )
        return checkIn
    }

    fun hasCheckedInToday(
        checkIns: List<CheckInEntity>,
        memberId: String,
        locationId: String?,
        at: Long = now()
    ): Boolean = checkIns.any { checkIn ->
        checkIn.memberId == memberId &&
            checkIn.date.sameDay(at) &&
            (locationId == null || checkIn.locationId == locationId)
    }

    fun checkInsToday(
        checkIns: List<CheckInEntity>,
        locationId: String?,
        at: Long = now()
    ): List<CheckInEntity> = checkIns
        .filter { checkIn ->
            checkIn.date.sameDay(at) && (locationId == null || checkIn.locationId == locationId)
        }
        .sortedByDescending { it.date }

    fun displayName(checkIn: CheckInEntity, member: MemberEntity?): String = checkIn.displayName(member)
}
