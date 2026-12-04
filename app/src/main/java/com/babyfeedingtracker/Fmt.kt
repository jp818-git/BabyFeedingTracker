package com.babyfeedingtracker

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Small formatting helpers shared by the UI and notifications. */
object Fmt {
    private val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

    fun time(millis: Long): String =
        timeFormatter.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

    fun minutesOfDay(minutes: Int): String =
        timeFormatter.format(LocalTime.of(minutes / 60, minutes % 60))

    fun interval(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "$h h $m min"
            h > 0 -> "$h h"
            else -> "$m min"
        }
    }

    fun countdown(ms: Long): String {
        val total = (ms / 60_000).coerceAtLeast(0)
        val h = total / 60
        val m = total % 60
        return when {
            h > 0 && m > 0 -> "in $h h $m min"
            h > 0 -> "in $h h"
            m > 0 -> "in $m min"
            else -> "in less than a minute"
        }
    }

    fun overdue(ms: Long): String {
        val total = (ms / 60_000).coerceAtLeast(0)
        val h = total / 60
        val m = total % 60
        return when {
            total < 1 -> "Right now"
            h > 0 -> "Overdue by $h h $m min"
            else -> "Overdue by $m min"
        }
    }
}
