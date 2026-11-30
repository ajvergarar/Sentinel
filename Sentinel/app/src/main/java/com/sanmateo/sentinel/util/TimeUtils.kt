package com.sanmateo.sentinel.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeUtils {

    fun clock(millis: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))

    fun dateTime(millis: Long): String =
        SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date(millis))

    /** Recibe un valor nullable: si no hay dato muestra "—". */
    fun seconds(value: Double?): String =
        value?.let { String.format(Locale.getDefault(), "%.1f s", it) } ?: "—"
}
