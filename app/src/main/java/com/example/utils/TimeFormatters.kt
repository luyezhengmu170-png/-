package com.example.utils

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object TimeFormatters {
    private val dateKeyFormat get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val timeFormat get() = SimpleDateFormat("HH:mm", Locale.JAPAN)
    private val jpDayHeaderFormat get() = SimpleDateFormat("M月d日（E）", Locale.JAPAN)
    private val jpMonthHeaderFormat get() = SimpleDateFormat("yyyy年M月", Locale.JAPAN)

    fun todayKey(): String = dateKeyFormat.format(Date())

    fun dateKeyOf(year: Int, monthZeroBased: Int, day: Int): String {
        val cal = Calendar.getInstance()
        cal.set(year, monthZeroBased, day, 0, 0, 0)
        return dateKeyFormat.format(cal.time)
    }

    fun formatMonthHeader(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance()
        cal.set(year, monthZeroBased, 1)
        return jpMonthHeaderFormat.format(cal.time)
    }

    fun formatDayHeader(dateKey: String): String {
        return try {
            val d = dateKeyFormat.parse(dateKey) ?: return dateKey
            jpDayHeaderFormat.format(d)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatClock(timestamp: Timestamp?): String {
        val d = timestamp?.toDate() ?: return "今"
        return timeFormat.format(d)
    }

    fun formatRelative(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "たった今"
        val diffMs = System.currentTimeMillis() - date.time
        val minutes = (diffMs / 60_000L).coerceAtLeast(0L)
        return when {
            minutes < 1 -> "たった今"
            minutes < 60 -> "${minutes}分前"
            minutes < 24 * 60 -> "${minutes / 60}時間前"
            else -> "${minutes / (24 * 60)}日前"
        }
    }

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (r * c).roundToInt()
    }

    fun formatDistance(meters: Int): String {
        return if (meters < 1000) "${meters}m" else String.format(Locale.US, "%.1fkm", meters / 1000.0)
    }
}
