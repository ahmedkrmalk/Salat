package com.salatiplus.app.alarms

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.salatiplus.app.prayer.PrayerTimesCalculator
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object AlarmScheduler {
    const val CHANNEL_ID = "prayer_adhan_v2"
    private val prayers = listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء")
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(CHANNEL_ID, "الأذان وتنبيهات الصلاة", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "أذان الصلاة والتنبيه قبلها بربع ساعة"
                setSound(null, null) // Audio is played by the foreground alarm service.
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }
    fun scheduleDay(context: Context, date: LocalDate, latitude: Double, longitude: Double, preAlert: Boolean = true) {
        createChannel(context)
        val times = PrayerTimesCalculator.calculate(date, latitude, longitude)
        val values = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
        values.forEachIndexed { index, value ->
            val time = LocalTime.parse(value)
            val at = date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (at > System.currentTimeMillis()) schedule(context, at, prayers[index], 100 + index * 2, false)
            val before = at - 15 * 60 * 1000L
            if (preAlert && before > System.currentTimeMillis()) schedule(context, before, prayers[index], 101 + index * 2, true)
        }
    }
    fun schedule(context: Context, triggerAtMillis: Long, prayer: String, requestCode: Int, isPreAlert: Boolean) {
        val intent = Intent(context, PrayerAlarmReceiver::class.java)
            .putExtra("prayer", prayer).putExtra("preAlert", isPreAlert)
        val pending = PendingIntent.getBroadcast(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) return
        manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
    }
    fun requestExactAlarmPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= 31) {
            val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!manager.canScheduleExactAlarms()) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        }
    }
}
