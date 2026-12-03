package chat.buccanet.android.ui

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The moment a message was written, on this phone's clock; the core gives it in RFC 3339. */
fun localTime(at: String, zone: ZoneId): ZonedDateTime = OffsetDateTime.parse(at).atZoneSameInstant(zone)

private val Clock24: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val ClockLocal: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val Weekday: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE")
private val DayInYear: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
private val LongDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM")
private val FullDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy")

/** The time of day as the phone's locale writes it; Terminal always writes 24 hours. */
fun clockTime(at: String, zone: ZoneId, twentyFour: Boolean): String =
    localTime(at, zone).format(if (twentyFour) Clock24 else ClockLocal)

/** A day separator in a conversation: Today, Yesterday, or the date. */
fun dayLabel(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> day.format(if (day.year == today.year) LongDay else FullDate)
}

/** The time a room row shows: the clock for today, then Yesterday, the weekday within a week, then the date. */
fun listTime(at: String, zone: ZoneId, today: LocalDate, twentyFour: Boolean): String {
    val time = localTime(at, zone)
    val day = time.toLocalDate()
    return when {
        day == today -> time.format(if (twentyFour) Clock24 else ClockLocal)
        day == today.minusDays(1) -> "Yesterday"
        day.isAfter(today.minusDays(7)) -> time.format(Weekday)
        else -> time.format(DayInYear)
    }
}
