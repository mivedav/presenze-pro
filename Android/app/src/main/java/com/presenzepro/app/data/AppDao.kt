package com.presenzepro.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    // ---------------------------------------------------------------- locations
    @Query("SELECT * FROM locations ORDER BY name COLLATE NOCASE ASC")
    fun observeLocations(): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations ORDER BY name COLLATE NOCASE ASC")
    suspend fun locations(): List<LocationEntity>

    @Query("SELECT * FROM locations WHERE id = :id LIMIT 1")
    suspend fun location(id: String): LocationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocation(item: LocationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocations(items: List<LocationEntity>)

    @Delete
    suspend fun deleteLocation(item: LocationEntity)

    @Query("DELETE FROM locations")
    suspend fun clearLocations()

    // -------------------------------------------------------------------- rooms
    @Query("SELECT * FROM rooms ORDER BY name COLLATE NOCASE ASC")
    fun observeRooms(): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms ORDER BY name COLLATE NOCASE ASC")
    suspend fun rooms(): List<RoomEntity>

    @Query("SELECT * FROM rooms WHERE id = :id LIMIT 1")
    suspend fun room(id: String): RoomEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoom(item: RoomEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRooms(items: List<RoomEntity>)

    @Delete
    suspend fun deleteRoom(item: RoomEntity)

    @Query("DELETE FROM rooms")
    suspend fun clearRooms()

    // ------------------------------------------------------------------ members
    @Query("SELECT * FROM members ORDER BY lastName COLLATE NOCASE ASC, firstName COLLATE NOCASE ASC")
    fun observeMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members ORDER BY lastName COLLATE NOCASE ASC, firstName COLLATE NOCASE ASC")
    suspend fun members(): List<MemberEntity>

    @Query("SELECT * FROM members WHERE id = :id LIMIT 1")
    suspend fun member(id: String): MemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMember(item: MemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembers(items: List<MemberEntity>)

    @Delete
    suspend fun deleteMember(item: MemberEntity)

    @Query("DELETE FROM members")
    suspend fun clearMembers()

    // -------------------------------------------------------------------- plans
    @Query("SELECT * FROM plans ORDER BY name COLLATE NOCASE ASC")
    fun observePlans(): Flow<List<MembershipPlanEntity>>

    @Query("SELECT * FROM plans ORDER BY name COLLATE NOCASE ASC")
    suspend fun plans(): List<MembershipPlanEntity>

    @Query("SELECT * FROM plans WHERE id = :id LIMIT 1")
    suspend fun plan(id: String): MembershipPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(item: MembershipPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlans(items: List<MembershipPlanEntity>)

    @Delete
    suspend fun deletePlan(item: MembershipPlanEntity)

    @Query("DELETE FROM plans")
    suspend fun clearPlans()

    // --------------------------------------------------------------- memberships
    @Query("SELECT * FROM memberships ORDER BY startDate DESC")
    fun observeMemberships(): Flow<List<MembershipEntity>>

    @Query("SELECT * FROM memberships ORDER BY startDate DESC")
    suspend fun memberships(): List<MembershipEntity>

    @Query("SELECT * FROM memberships WHERE id = :id LIMIT 1")
    suspend fun membership(id: String): MembershipEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembership(item: MembershipEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemberships(items: List<MembershipEntity>)

    @Delete
    suspend fun deleteMembership(item: MembershipEntity)

    @Query("DELETE FROM memberships")
    suspend fun clearMemberships()

    // ------------------------------------------------------------------ checkins
    @Query("SELECT * FROM checkins ORDER BY date DESC")
    fun observeCheckIns(): Flow<List<CheckInEntity>>

    @Query("SELECT * FROM checkins ORDER BY date DESC")
    suspend fun checkIns(): List<CheckInEntity>

    @Query("SELECT * FROM checkins WHERE id = :id LIMIT 1")
    suspend fun checkIn(id: String): CheckInEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckIn(item: CheckInEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckIns(items: List<CheckInEntity>)

    @Delete
    suspend fun deleteCheckIn(item: CheckInEntity)

    @Query("DELETE FROM checkins")
    suspend fun clearCheckIns()

    // ------------------------------------------------------------------ payments
    @Query("SELECT * FROM payments ORDER BY date DESC")
    fun observePayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY date DESC")
    suspend fun payments(): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE id = :id LIMIT 1")
    suspend fun payment(id: String): PaymentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayment(item: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayments(items: List<PaymentEntity>)

    @Delete
    suspend fun deletePayment(item: PaymentEntity)

    @Query("DELETE FROM payments")
    suspend fun clearPayments()

    // ------------------------------------------------------------------- courses
    @Query("SELECT * FROM courses ORDER BY name COLLATE NOCASE ASC")
    fun observeCourses(): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses ORDER BY name COLLATE NOCASE ASC")
    suspend fun courses(): List<CourseEntity>

    @Query("SELECT * FROM courses WHERE id = :id LIMIT 1")
    suspend fun course(id: String): CourseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCourse(item: CourseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCourses(items: List<CourseEntity>)

    @Delete
    suspend fun deleteCourse(item: CourseEntity)

    @Query("DELETE FROM courses")
    suspend fun clearCourses()

    // ------------------------------------------------------------------ sessions
    @Query("SELECT * FROM sessions ORDER BY startDate ASC")
    fun observeSessions(): Flow<List<CourseSessionEntity>>

    @Query("SELECT * FROM sessions ORDER BY startDate ASC")
    suspend fun sessions(): List<CourseSessionEntity>

    @Query("SELECT * FROM sessions WHERE id = :id LIMIT 1")
    suspend fun session(id: String): CourseSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(item: CourseSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessions(items: List<CourseSessionEntity>)

    @Delete
    suspend fun deleteSession(item: CourseSessionEntity)

    @Query("DELETE FROM sessions")
    suspend fun clearSessions()

    // ------------------------------------------------------------------ bookings
    @Query("SELECT * FROM bookings ORDER BY createdAt ASC")
    fun observeBookings(): Flow<List<BookingEntity>>

    @Query("SELECT * FROM bookings ORDER BY createdAt ASC")
    suspend fun bookings(): List<BookingEntity>

    @Query("SELECT * FROM bookings WHERE id = :id LIMIT 1")
    suspend fun booking(id: String): BookingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBooking(item: BookingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookings(items: List<BookingEntity>)

    @Delete
    suspend fun deleteBooking(item: BookingEntity)

    @Query("DELETE FROM bookings")
    suspend fun clearBookings()

    // --------------------------------------------------------------- instructors
    @Query("SELECT * FROM instructors ORDER BY firstName COLLATE NOCASE ASC, lastName COLLATE NOCASE ASC")
    fun observeInstructors(): Flow<List<InstructorEntity>>

    @Query("SELECT * FROM instructors ORDER BY firstName COLLATE NOCASE ASC, lastName COLLATE NOCASE ASC")
    suspend fun instructors(): List<InstructorEntity>

    @Query("SELECT * FROM instructors WHERE id = :id LIMIT 1")
    suspend fun instructor(id: String): InstructorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstructor(item: InstructorEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstructors(items: List<InstructorEntity>)

    @Delete
    suspend fun deleteInstructor(item: InstructorEntity)

    @Query("DELETE FROM instructors")
    suspend fun clearInstructors()

    // --------------------------------------------------------------------- staff
    @Query("SELECT * FROM staff ORDER BY name COLLATE NOCASE ASC")
    fun observeStaff(): Flow<List<StaffUserEntity>>

    @Query("SELECT * FROM staff ORDER BY name COLLATE NOCASE ASC")
    suspend fun staff(): List<StaffUserEntity>

    @Query("SELECT * FROM staff WHERE id = :id LIMIT 1")
    suspend fun staffUser(id: String): StaffUserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStaff(item: StaffUserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStaffList(items: List<StaffUserEntity>)

    @Delete
    suspend fun deleteStaff(item: StaffUserEntity)

    @Query("DELETE FROM staff")
    suspend fun clearStaff()

    // -------------------------------------------------------------------- audits
    @Query("SELECT * FROM audits ORDER BY date DESC")
    fun observeAudits(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audits ORDER BY date DESC")
    suspend fun audits(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAudit(item: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAudits(items: List<AuditLogEntity>)

    @Delete
    suspend fun deleteAudit(item: AuditLogEntity)

    @Query("DELETE FROM audits")
    suspend fun clearAudits()

    /**
     * Sostituisce l'intero database in un'unica transazione: se una qualsiasi scrittura
     * fallisce, Room annulla anche le cancellazioni e i dati precedenti restano intatti.
     */
    @Transaction
    suspend fun replaceAll(
        locations: List<LocationEntity>,
        rooms: List<RoomEntity>,
        members: List<MemberEntity>,
        plans: List<MembershipPlanEntity>,
        memberships: List<MembershipEntity>,
        checkIns: List<CheckInEntity>,
        payments: List<PaymentEntity>,
        courses: List<CourseEntity>,
        sessions: List<CourseSessionEntity>,
        bookings: List<BookingEntity>,
        instructors: List<InstructorEntity>,
        staff: List<StaffUserEntity>,
        audits: List<AuditLogEntity>
    ) {
        replaceSections(
            locations = locations,
            rooms = rooms,
            members = members,
            plans = plans,
            memberships = memberships,
            checkIns = checkIns,
            payments = payments,
            courses = courses,
            sessions = sessions,
            bookings = bookings,
            instructors = instructors,
            staff = staff,
            audits = audits
        )
    }

    /**
     * Sostituisce solo le sezioni il cui elenco è diverso da null; i parametri null restano
     * invariati. L'intera operazione è racchiusa in un'unica transazione Room.
     */
    @Transaction
    suspend fun replaceSections(
        locations: List<LocationEntity>? = null,
        rooms: List<RoomEntity>? = null,
        members: List<MemberEntity>? = null,
        plans: List<MembershipPlanEntity>? = null,
        memberships: List<MembershipEntity>? = null,
        checkIns: List<CheckInEntity>? = null,
        payments: List<PaymentEntity>? = null,
        courses: List<CourseEntity>? = null,
        sessions: List<CourseSessionEntity>? = null,
        bookings: List<BookingEntity>? = null,
        instructors: List<InstructorEntity>? = null,
        staff: List<StaffUserEntity>? = null,
        audits: List<AuditLogEntity>? = null
    ) {
        if (bookings != null) {
            clearBookings()
            if (bookings.isNotEmpty()) upsertBookings(bookings)
        }
        if (checkIns != null) {
            clearCheckIns()
            if (checkIns.isNotEmpty()) upsertCheckIns(checkIns)
        }
        if (payments != null) {
            clearPayments()
            if (payments.isNotEmpty()) upsertPayments(payments)
        }
        if (sessions != null) {
            clearSessions()
            if (sessions.isNotEmpty()) upsertSessions(sessions)
        }
        if (courses != null) {
            clearCourses()
            if (courses.isNotEmpty()) upsertCourses(courses)
        }
        if (memberships != null) {
            clearMemberships()
            if (memberships.isNotEmpty()) upsertMemberships(memberships)
        }
        if (plans != null) {
            clearPlans()
            if (plans.isNotEmpty()) upsertPlans(plans)
        }
        if (members != null) {
            clearMembers()
            if (members.isNotEmpty()) upsertMembers(members)
        }
        if (rooms != null) {
            clearRooms()
            if (rooms.isNotEmpty()) upsertRooms(rooms)
        }
        if (locations != null) {
            clearLocations()
            if (locations.isNotEmpty()) upsertLocations(locations)
        }
        if (instructors != null) {
            clearInstructors()
            if (instructors.isNotEmpty()) upsertInstructors(instructors)
        }
        if (staff != null) {
            clearStaff()
            if (staff.isNotEmpty()) upsertStaffList(staff)
        }
        if (audits != null) {
            clearAudits()
            if (audits.isNotEmpty()) upsertAudits(audits)
        }
    }
}
