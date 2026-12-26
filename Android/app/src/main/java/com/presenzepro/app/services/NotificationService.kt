package com.presenzepro.app.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.presenzepro.app.MainActivity
import com.presenzepro.app.R
import com.presenzepro.app.core.DAY_MILLIS
import com.presenzepro.app.core.now
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.MembershipEntity
import com.presenzepro.app.data.MembershipPlanEntity
import com.presenzepro.app.domain.PlanType
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.isUsable
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Promemoria locali per scadenze abbonamenti e crediti in esaurimento, pianificati con WorkManager
 * (equivalente di NotificationService.swift basato su UNUserNotificationCenter).
 */
object NotificationService {
    private const val TAG = "presenze_notifications"
    const val CHANNEL_ID = "presenze_reminders"
    private const val CHANNEL_NAME = "Scadenze e crediti"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Promemoria su abbonamenti in scadenza e crediti residui"
        }
        manager.createNotificationChannel(channel)
    }

    fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
    }

    fun scheduleAll(
        context: Context,
        memberships: List<MembershipEntity>,
        plans: List<MembershipPlanEntity>,
        members: List<MemberEntity>,
        leadDays: Int,
        lowCreditsThreshold: Int,
        at: Long = now()
    ) {
        ensureChannel(context)
        val workManager = WorkManager.getInstance(context)
        workManager.cancelAllWorkByTag(TAG)
        if (!hasPermission(context)) return

        val planById = plans.associateBy { it.id }
        val memberById = members.associateBy { it.id }
        val zone = ZoneId.systemDefault()

        for (membership in memberships) {
            val plan = membership.planId?.let { planById[it] }
            if (!membership.isUsable(plan, at)) continue
            val memberName = membership.memberId?.let { memberById[it] }?.fullName ?: continue

            membership.endDate?.let { endDate ->
                val leads = (setOf(leadDays, 7, 1, 0) + leadDays).filter { it >= 0 }.distinct()
                for (lead in leads) {
                    val fireDate = fireMillis(endDate, -lead, 9, 0, zone)
                    if (fireDate <= at) continue
                    val body = when (lead) {
                        0 -> "L'abbonamento di $memberName scade oggi."
                        1 -> "L'abbonamento di $memberName scade domani."
                        else -> "L'abbonamento di $memberName scade tra $lead giorni."
                    }
                    enqueue(
                        context = context,
                        uniqueName = "presenze.expiry.${membership.id}.$lead",
                        title = "Abbonamento in scadenza",
                        body = body,
                        fireAt = fireDate,
                        at = at
                    )
                }
            }

            if (plan?.type == PlanType.credits && membership.creditsRemaining <= lowCreditsThreshold) {
                val fireDate = (at.startOfDay() + DAY_MILLIS).let { tomorrow ->
                    // Domani alle 9:00 ora locale
                    val date = Instant.ofEpochMilli(tomorrow).atZone(zone).toLocalDate()
                    date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
                }
                if (fireDate > at) {
                    enqueue(
                        context = context,
                        uniqueName = "presenze.credits.${membership.id}",
                        title = "Crediti in esaurimento",
                        body = "$memberName ha ${membership.creditsRemaining} ingressi residui.",
                        fireAt = fireDate,
                        at = at
                    )
                }
            }
        }
    }

    private fun fireMillis(dateMillis: Long, offsetDays: Int, hour: Int, minute: Int, zone: ZoneId): Long {
        val date = Instant.ofEpochMilli(dateMillis).atZone(zone).toLocalDate().plusDays(offsetDays.toLong())
        return date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
    }

    private fun enqueue(context: Context, uniqueName: String, title: String, body: String, fireAt: Long, at: Long) {
        val delay = (fireAt - at).coerceAtLeast(1_000L)
        val data = Data.Builder()
            .putString(NotificationWorker.KEY_TITLE, title)
            .putString(NotificationWorker.KEY_BODY, body)
            .putInt(NotificationWorker.KEY_ID, uniqueName.hashCode())
            .build()
        val request = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag(TAG)
            .build()
        try {
            WorkManager.getInstance(context).enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, request)
        } catch (_: Exception) {
            // WorkManager non inizializzato (es. test): ignora.
        }
    }
}

class NotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    override fun doWork(): Result {
        if (!NotificationService.hasPermission(applicationContext)) return Result.success()
        val title = inputData.getString(KEY_TITLE) ?: return Result.success()
        val body = inputData.getString(KEY_BODY).orEmpty()
        val id = inputData.getInt(KEY_ID, title.hashCode())

        NotificationService.ensureChannel(applicationContext)
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, NotificationService.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_presenze)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        return try {
            NotificationManagerCompat.from(applicationContext).notify(id, notification)
            Result.success()
        } catch (_: SecurityException) {
            Result.success()
        }
    }

    companion object {
        const val KEY_TITLE = "title"
        const val KEY_BODY = "body"
        const val KEY_ID = "id"
    }
}
