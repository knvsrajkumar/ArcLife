package com.arclife.app.ui.common

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import java.time.LocalDate

/** Date picker. Future dates are blocked unless [allowFuture] (calendar, one-time reminders). */
fun showDatePicker(context: Context, initialEpochDay: Long?, allowFuture: Boolean = false, onPick: (Long) -> Unit) {
    val d = LocalDate.ofEpochDay(initialEpochDay ?: LocalDate.of(2000, 1, 1).toEpochDay())
    DatePickerDialog(
        context,
        { _, y, m, day -> onPick(LocalDate.of(y, m + 1, day).toEpochDay()) },
        d.year, d.monthValue - 1, d.dayOfMonth
    ).apply { if (!allowFuture) datePicker.maxDate = System.currentTimeMillis() }.show()
}

fun showTimePicker(context: Context, initialMinutes: Int?, onPick: (Int) -> Unit) {
    val m = initialMinutes ?: 0
    TimePickerDialog(context, { _, h, min -> onPick(h * 60 + min) }, m / 60, m % 60, false).show()
}
