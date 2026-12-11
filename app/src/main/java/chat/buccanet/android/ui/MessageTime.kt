package chat.buccanet.android.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/** The moment a message was written, on this phone's clock; the core gives it in RFC 3339. */
fun localTime(at: String, zone: ZoneId): ZonedDateTime = OffsetDateTime.parse(at).atZoneSameInstant(zone)

/** A moment the core gives in milliseconds since the epoch, on this phone's clock. */
fun localTime(epochMs: Long, zone: ZoneId): ZonedDateTime = Instant.ofEpochMilli(epochMs).atZone(zone)

/** The words and formats of dates in the phone's language, and whether its clock shows 24 hours. */
class DateWords(val today: String, val yesterday: String, val locale: Locale, val twentyFour: Boolean) {
    private fun pattern(skeleton: String) =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

    val clock: DateTimeFormatter = pattern(if (twentyFour) "Hm" else "hm")
    val weekday: DateTimeFormatter = pattern("EEE")
    val shortDate: DateTimeFormatter = pattern("dMMM")
    val numericDate: DateTimeFormatter = pattern("dMyy")
    val longDay: DateTimeFormatter = pattern("EEEEdMMMM")
    val fullDate: DateTimeFormatter = pattern("dMMMMyyyy")
    val dayAndClock: DateTimeFormatter = pattern(if (twentyFour) "dMMMHm" else "dMMMhm")
}

/** The date words of the phone's language. Terminal asks for a 24 hour clock whatever the phone shows. */
@Composable
fun rememberDateWords(forceTwentyFour: Boolean = false): DateWords {
    val today = stringResource(R.string.time_today)
    val yesterday = stringResource(R.string.time_yesterday)
    val locale = LocalLocale.current.platformLocale
    val twentyFour = forceTwentyFour || DateFormat.is24HourFormat(LocalContext.current)
    return remember(today, yesterday, locale, twentyFour) { DateWords(today, yesterday, locale, twentyFour) }
}

/**
 * Today on this phone, which moves at midnight while the screen stays open. It looks again each minute, since a
 * phone asleep through midnight wakes later than a timer set for it.
 */
@Composable
fun rememberToday(zone: ZoneId): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now(zone)) }
    LaunchedEffect(zone) {
        while (true) {
            val midnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone)
            val untilMidnight = Duration.between(ZonedDateTime.now(zone), midnight).toMillis()
            delay(untilMidnight.coerceIn(1L, MINUTE_MS))
            today = LocalDate.now(zone)
        }
    }
    return today
}

private const val MINUTE_MS = 60_000L

/** The time of day a bubble shows, in the clock the words carry. */
fun clockTime(at: String, zone: ZoneId, words: DateWords): String = localTime(at, zone).format(words.clock)

/** When something happened, for a detail screen: the clock for today, else the day and the clock. */
fun momentTime(time: ZonedDateTime, today: LocalDate, words: DateWords): String =
    time.format(if (time.toLocalDate() == today) words.clock else words.dayAndClock)

/** A day separator in a conversation: Today, Yesterday, the weekday and date this year, then the full date. */
fun dayLabel(day: LocalDate, today: LocalDate, words: DateWords): String = when (day) {
    today -> words.today
    today.minusDays(1) -> words.yesterday
    else -> day.format(if (day.year == today.year) words.longDay else words.fullDate)
}

/** The time a room row shows: the clock for today, then Yesterday, the weekday within a week, then a short date. */
fun listTime(time: ZonedDateTime, today: LocalDate, words: DateWords): String {
    val day = time.toLocalDate()
    return when {
        day == today -> time.format(words.clock)
        day == today.minusDays(1) -> words.yesterday
        day.isAfter(today.minusDays(7)) -> time.format(words.weekday)
        day.year == today.year -> time.format(words.shortDate)
        else -> time.format(words.numericDate)
    }
}
