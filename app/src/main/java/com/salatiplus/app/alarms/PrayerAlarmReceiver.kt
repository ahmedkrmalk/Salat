package com.salatiplus.app.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val service = Intent(context, AdhanService::class.java)
            .putExtra("prayer", intent.getStringExtra("prayer") ?: "الصلاة")
            .putExtra("preAlert", intent.getBooleanExtra("preAlert", false))
        if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(service) else context.startService(service)
        val prefs = context.getSharedPreferences("salati_settings", Context.MODE_PRIVATE)
        val lat = prefs.getFloat("latitude", 30.0444f).toDouble()
        val lon = prefs.getFloat("longitude", 31.2357f).toDouble()
        AlarmScheduler.scheduleDay(context, java.time.LocalDate.now().plusDays(2), lat, lon, prefs.getBoolean("pre_alert", true))
    }
}
