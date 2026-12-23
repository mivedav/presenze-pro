package com.presenzepro.app.core

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

/** Formattazione italiana di importi (€) e date, equivalente a Extensions.swift dell'app iOS. */
object Fmt {
    private val locale = Locale.ITALY
    private val zone: ZoneId get() = ZoneId.systemDefault()

    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", locale)
    private val shortTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val dayMonthFormatter = DateTimeFormatter.ofPattern("d MMM", locale)
    private val weekdayFormatter = DateTimeFormatter.ofPattern("EEE", locale)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    private val longDateFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", locale)

    fun euro(amount: Double): String {
        val formatter = NumberFormat.getCurrencyInstance(locale)
        formatter.currency = java.util.Currency.getInstance("EUR")
        formatter.maximumFractionDigits = 2
        formatter.minimumFractionDigits = 2
        return formatter.format(amount)
    }

    fun euroRounded(amount: Double): String = euro(kotlin.math.round(amount))

    fun shortDate(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().format(shortDateFormatter)

    fun shortTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalTime().format(shortTimeFormatter)

    fun dayMonth(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().format(dayMonthFormatter)

    fun weekdayShort(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().format(weekdayFormatter)
            .replaceFirstChar { it.titlecase(locale) }

    fun monthYear(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().format(monthYearFormatter)
            .replaceFirstChar { it.titlecase(locale) }

    fun longDate(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().format(longDateFormatter)
            .replaceFirstChar { it.titlecase(locale) }

    /** weekday in stile Foundation: 1 = domenica ... 7 = sabato. */
    fun weekdayName(weekday: Int): String = when (weekday) {
        1 -> "Domenica"
        2 -> "Lunedì"
        3 -> "Martedì"
        4 -> "Mercoledì"
        5 -> "Giovedì"
        6 -> "Venerdì"
        7 -> "Sabato"
        else -> "—"
    }

    fun weekdayShortName(weekday: Int): String = when (weekday) {
        1 -> "Dom"
        2 -> "Lun"
        3 -> "Mar"
        4 -> "Mer"
        5 -> "Gio"
        6 -> "Ven"
        7 -> "Sab"
        else -> "—"
    }

    /** Converte DayOfWeek (ISO lunedì=1) nel weekday Foundation (domenica=1). */
    fun foundationWeekday(day: DayOfWeek): Int = if (day == DayOfWeek.SUNDAY) 1 else day.value + 1

    fun dayOfWeek(weekday: Int): DayOfWeek = when (weekday) {
        1 -> DayOfWeek.SUNDAY
        2 -> DayOfWeek.MONDAY
        3 -> DayOfWeek.TUESDAY
        4 -> DayOfWeek.WEDNESDAY
        5 -> DayOfWeek.THURSDAY
        6 -> DayOfWeek.FRIDAY
        7 -> DayOfWeek.SATURDAY
        else -> DayOfWeek.MONDAY
    }
}

fun now(): Long = System.currentTimeMillis()

fun Double.euro(): String = Fmt.euro(this)

fun weekdayName(weekday: Int): String = Fmt.weekdayName(weekday)
fun weekdayShortName(weekday: Int): String = Fmt.weekdayShortName(weekday)

fun Long.shortDate(): String = Fmt.shortDate(this)
fun Long.shortTime(): String = Fmt.shortTime(this)
fun Long.dayMonth(): String = Fmt.dayMonth(this)
fun Long.weekdayShort(): String = Fmt.weekdayShort(this)
fun Long.monthYear(): String = Fmt.monthYear(this)
fun Long.longDate(): String = Fmt.longDate(this)

fun Long.startOfDay(): Long {
    val date = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

fun Long.endOfDay(): Long = startOfDay() + DAY_MILLIS

fun Long.startOfWeek(): Long {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()
    val firstDay = WeekFields.of(Locale.ITALY).firstDayOfWeek
    val diff = (date.dayOfWeek.value - firstDay.value + 7) % 7
    return date.minusDays(diff.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
}

fun Long.addDays(days: Int): Long {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(this).atZone(zone).toLocalDate().plusDays(days.toLong())
    return date.atStartOfDay(zone).toInstant().toEpochMilli()
}

/** Aggiunge giorni mantenendo l'ora locale (come Calendar.date(byAdding: .day)). */
fun Long.addDaysKeepingTime(days: Int): Long {
    val zone = ZoneId.systemDefault()
    return Instant.ofEpochMilli(this).atZone(zone).plusDays(days.toLong()).toInstant().toEpochMilli()
}

fun Long.withTime(hour: Int, minute: Int): Long {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()
    return date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
}

fun Long.daysBetween(other: Long): Int {
    val zone = ZoneId.systemDefault()
    val from = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()
    val to = Instant.ofEpochMilli(other).atZone(zone).toLocalDate()
    return ChronoUnit.DAYS.between(from, to).toInt()
}

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

fun LocalDate.toEpochMillis(): Long =
    atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun Long.sameDay(other: Long): Boolean = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate() ==
    Instant.ofEpochMilli(other).atZone(ZoneId.systemDefault()).toLocalDate()

fun Long.isToday(): Boolean = sameDay(now())

const val DAY_MILLIS: Long = 24L * 60L * 60L * 1000L

val String.trimmed: String get() = trim()
