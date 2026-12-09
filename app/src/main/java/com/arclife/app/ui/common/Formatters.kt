package com.arclife.app.ui.common

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

fun formatDate(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

fun formatMinutes(minutesFromMidnight: Int): String =
    LocalTime.ofSecondOfDay(Math.floorMod(minutesFromMidnight, 24 * 60) * 60L).format(DateTimeFormatter.ofPattern("h:mm a"))

fun formatKg(kg: Float): String = "%.1f kg".format(kg)
