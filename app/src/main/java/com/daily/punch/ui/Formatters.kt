package com.daily.punch.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timestampFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)
private val dateStampFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private val monthYearFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
private val fullDateFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH)
private val detailDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)

fun LocalDate.stampLabel(): String =
    format(dateStampFormatter).uppercase(Locale.ENGLISH)

fun LocalDate.monthHeaderLabel(): String =
    format(monthYearFormatter).uppercase(Locale.ENGLISH)

fun LocalDate.detailLabel(): String =
    format(detailDateFormatter).uppercase(Locale.ENGLISH)

fun LocalDate.fullLabel(): String =
    format(fullDateFormatter)

fun Long.timestampLabel(): String =
    Instant.ofEpochMilli(this)
        .atZone(ZoneId.systemDefault())
        .format(timestampFormatter)
