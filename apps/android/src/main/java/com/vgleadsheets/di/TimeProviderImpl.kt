package com.vgleadsheets.di

import kotlinx.datetime.LocalDate
import net.sigmabeta.sage.time.TimeProvider
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * JVM/Android [TimeProvider]. Shared code deals in kotlinx-datetime / kotlin.time types; the
 * locale-aware date formatting is done here with java.time (available on minSdk 26+ and desktop JVM).
 * Replaces the old threeten-based ThreeTenImpl.
 */
class TimeProviderImpl(
    // Injectable so the benchmark build can pin "now"; every read of the time here goes through it.
    private val clock: Clock = Clock.System,
) : TimeProvider {
    override fun now(): Instant = clock.now()

    override fun localDateFromString(date: String): LocalDate? = runCatching { LocalDate.parse(date) }.getOrNull()

    override fun longDateTextFromMillis(timestamp: Long): String? {
        val ms = if (timestamp == 0L) clock.now().toEpochMilliseconds() else timestamp
        return LONG_DATE.format(java.time.Instant.ofEpochMilli(ms))
    }

    override fun longDateTimeText(instant: Instant): String =
        MEDIUM_DATE_TIME.format(java.time.Instant.ofEpochMilli(instant.toEpochMilliseconds()))

    private companion object {
        private val LONG_DATE: DateTimeFormatter = DateTimeFormatter
            .ofLocalizedDate(FormatStyle.LONG)
            .withLocale(Locale.getDefault())
            .withZone(ZoneId.systemDefault())

        private val MEDIUM_DATE_TIME: DateTimeFormatter = DateTimeFormatter
            .ofLocalizedDateTime(FormatStyle.MEDIUM)
            .withLocale(Locale.getDefault())
            .withZone(ZoneId.systemDefault())
    }
}
